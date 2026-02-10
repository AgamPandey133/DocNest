package com.docnest.app.ui.viewer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.View
import android.widget.EditText
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.docnest.app.data.repository.DocNestRepository
import com.docnest.app.databinding.ActivityPdfViewerBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class PdfViewerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPdfViewerBinding
    private lateinit var repo: DocNestRepository

    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    private var currentPageIndex = 0
    private var totalPages = 0
    private var zoomScale = 1.0f
    private var displayName = "document.pdf"

    private val exportAnnotatedLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri ?: return@registerForActivityResult
        exportAnnotatedPdf(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPdfViewerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        repo = DocNestRepository(this)

        displayName = intent.getStringExtra("FILE_NAME") ?: "document.pdf"
        binding.toolbar.title = displayName
        binding.toolbar.setNavigationOnClickListener { finish() }

        setupControls()
        loadPdfSource()
    }

    private fun setupControls() {
        binding.btnPrevPage.setOnClickListener {
            if (currentPageIndex > 0) showPage(currentPageIndex - 1)
        }
        binding.btnNextPage.setOnClickListener {
            if (currentPageIndex < totalPages - 1) showPage(currentPageIndex + 1)
        }
        binding.btnZoomIn.setOnClickListener {
            zoomScale = (zoomScale + 0.25f).coerceAtMost(2.5f)
            binding.pdfContainer.scaleX = zoomScale
            binding.pdfContainer.scaleY = zoomScale
        }
        binding.btnZoomOut.setOnClickListener {
            zoomScale = (zoomScale - 0.25f).coerceAtLeast(0.75f)
            binding.pdfContainer.scaleX = zoomScale
            binding.pdfContainer.scaleY = zoomScale
        }

        binding.btnModeView.setOnClickListener {
            binding.annotationOverlay.mode = AnnotationOverlayView.Mode.NONE
            Snackbar.make(binding.root, "View mode", Snackbar.LENGTH_SHORT).show()
        }
        binding.btnModePen.setOnClickListener {
            binding.annotationOverlay.mode = AnnotationOverlayView.Mode.PEN
            Snackbar.make(binding.root, "Draw ink annotation on page", Snackbar.LENGTH_SHORT).show()
        }
        binding.btnModeHighlight.setOnClickListener {
            binding.annotationOverlay.mode = AnnotationOverlayView.Mode.HIGHLIGHT
            Snackbar.make(binding.root, "Highlight mode enabled", Snackbar.LENGTH_SHORT).show()
        }
        binding.btnModeNote.setOnClickListener {
            binding.annotationOverlay.mode = AnnotationOverlayView.Mode.TEXT
            Snackbar.make(binding.root, "Tap anywhere on the page to add a text note", Snackbar.LENGTH_SHORT).show()
        }
        binding.btnUndo.setOnClickListener { binding.annotationOverlay.undo() }
        binding.btnExportAnnotated.setOnClickListener {
            exportAnnotatedLauncher.launch("annotated_$displayName")
        }

        binding.annotationOverlay.onTextTapListener = { xRatio, yRatio ->
            val et = EditText(this).apply { hint = "Enter annotation note" }
            MaterialAlertDialogBuilder(this)
                .setTitle("Add Note")
                .setView(et)
                .setPositiveButton("Add") { _, _ ->
                    val text = et.text.toString().trim()
                    if (text.isNotEmpty()) {
                        binding.annotationOverlay.addTextNote(xRatio, yRatio, text)
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun loadPdfSource() {
        val localUriStr = intent.getStringExtra("LOCAL_URI")
        val remoteUrl = intent.getStringExtra("FILE_URL")

        binding.progressBar.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val localFile: File = when {
                    !localUriStr.isNullOrBlank() -> {
                        val uri = Uri.parse(localUriStr)
                        val tmp = File(cacheDir, "viewer_${System.currentTimeMillis()}.pdf")
                        withContext(Dispatchers.IO) {
                            contentResolver.openInputStream(uri)?.use { input ->
                                FileOutputStream(tmp).use { output -> input.copyTo(output) }
                            }
                        }
                        tmp
                    }
                    !remoteUrl.isNullOrBlank() -> {
                        repo.downloadToCache(remoteUrl, "view_${System.currentTimeMillis()}.pdf")
                            .getOrThrow()
                    }
                    else -> error("No PDF source provided")
                }

                withContext(Dispatchers.IO) {
                    fileDescriptor = ParcelFileDescriptor.open(localFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    pdfRenderer = PdfRenderer(fileDescriptor!!)
                }
                totalPages = pdfRenderer?.pageCount ?: 0
                if (totalPages > 0) {
                    showPage(0)
                } else {
                    Snackbar.make(binding.root, "PDF has 0 pages", Snackbar.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Snackbar.make(binding.root, e.message ?: "Failed to load PDF", Snackbar.LENGTH_LONG).show()
            } finally {
                binding.progressBar.visibility = View.GONE
            }
        }
    }

    private fun showPage(index: Int) {
        val renderer = pdfRenderer ?: return
        currentPageIndex = index
        binding.annotationOverlay.setPage(index)
        binding.tvPageIndicator.text = "Page ${index + 1} / $totalPages"

        lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                renderer.openPage(index).use { page ->
                    val scale = 2
                    val bmp = Bitmap.createBitmap(
                        page.width * scale,
                        page.height * scale,
                        Bitmap.Config.ARGB_8888
                    )
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }
            binding.ivPdfPage.setImageBitmap(bitmap)
        }
    }

    private fun exportAnnotatedPdf(targetUri: Uri) {
        val renderer = pdfRenderer ?: return
        binding.progressBar.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val outDoc = PdfDocument()
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { srcPage ->
                            val pageInfo = PdfDocument.PageInfo.Builder(srcPage.width, srcPage.height, i + 1).create()
                            val outPage = outDoc.startPage(pageInfo)
                            val bmp = Bitmap.createBitmap(srcPage.width * 2, srcPage.height * 2, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val canvas: Canvas = outPage.canvas
                            canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 0, srcPage.width, srcPage.height), null)
                            binding.annotationOverlay.drawPageAnnotations(
                                canvas,
                                i,
                                srcPage.width.toFloat(),
                                srcPage.height.toFloat()
                            )
                            outDoc.finishPage(outPage)
                            bmp.recycle()
                        }
                    }
                    contentResolver.openOutputStream(targetUri)?.use { out ->
                        outDoc.writeTo(out)
                    }
                    outDoc.close()
                }
                Snackbar.make(binding.root, "Annotated PDF exported!", Snackbar.LENGTH_LONG).show()
            } catch (e: Exception) {
                Snackbar.make(binding.root, e.message ?: "Export failed", Snackbar.LENGTH_LONG).show()
            } finally {
                binding.progressBar.visibility = View.GONE
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        pdfRenderer?.close()
        fileDescriptor?.close()
    }
}
