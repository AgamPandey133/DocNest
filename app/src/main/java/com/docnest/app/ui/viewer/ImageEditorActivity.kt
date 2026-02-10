package com.docnest.app.ui.viewer

import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.docnest.app.data.remote.ApiClient
import com.docnest.app.data.repository.DocNestRepository
import com.docnest.app.databinding.ActivityImageEditorBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ImageEditorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityImageEditorBinding
    private lateinit var repo: DocNestRepository
    private var currentBitmap: Bitmap? = null
    private var cloudinaryPublicId: String? = null
    private var displayName: String = "image.jpg"

    private val saveImageLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("image/jpeg")
    ) { targetUri ->
        targetUri ?: return@registerForActivityResult
        val bmp = currentBitmap ?: return@registerForActivityResult
        lifecycleScope.launch(Dispatchers.IO) {
            contentResolver.openOutputStream(targetUri)?.use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            withContext(Dispatchers.Main) {
                Snackbar.make(binding.root, "Processed image saved!", Snackbar.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityImageEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)
        repo = DocNestRepository(this)

        displayName = intent.getStringExtra("FILE_NAME") ?: "image.jpg"
        cloudinaryPublicId = intent.getStringExtra("CLOUDINARY_PUBLIC_ID")
        binding.toolbar.title = displayName
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.btnCloudEnhance.visibility =
            if (!cloudinaryPublicId.isNullOrBlank()) View.VISIBLE else View.GONE

        setupActions()
        loadImage()
    }

    private fun setupActions() {
        binding.btnRotate90.setOnClickListener {
            val src = currentBitmap ?: return@setOnClickListener
            val matrix = Matrix().apply { postRotate(90f) }
            currentBitmap = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
            binding.ivPreview.setImageBitmap(currentBitmap)
        }

        binding.btnGrayscale.setOnClickListener {
            val src = currentBitmap ?: return@setOnClickListener
            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val cm = ColorMatrix().apply { setSaturation(0f) }
            val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
            canvas.drawBitmap(src, 0f, 0f, paint)
            currentBitmap = out
            binding.ivPreview.setImageBitmap(currentBitmap)
        }

        binding.btnResizeHalf.setOnClickListener {
            val src = currentBitmap ?: return@setOnClickListener
            val w = (src.width / 2).coerceAtLeast(100)
            val h = (src.height / 2).coerceAtLeast(100)
            currentBitmap = Bitmap.createScaledBitmap(src, w, h, true)
            binding.ivPreview.setImageBitmap(currentBitmap)
            Snackbar.make(binding.root, "Resized to ${w}x$h", Snackbar.LENGTH_SHORT).show()
        }

        binding.btnCloudEnhance.setOnClickListener {
            val pubId = cloudinaryPublicId ?: return@setOnClickListener
            binding.progressBar.visibility = View.VISIBLE
            lifecycleScope.launch {
                try {
                    val resp = ApiClient.getApi(this@ImageEditorActivity).transformCloudinaryMedia(
                        mapOf("publicId" to pubId, "effect" to "improve", "quality" to "auto")
                    )
                    val newUrl = resp.data?.transformedUrl.orEmpty()
                    if (newUrl.isNotBlank()) {
                        val file = repo.downloadToCache(newUrl, "cloud_${System.currentTimeMillis()}.jpg").getOrThrow()
                        currentBitmap = BitmapFactory.decodeFile(file.absolutePath)
                        binding.ivPreview.setImageBitmap(currentBitmap)
                        Snackbar.make(binding.root, "Applied Cloudinary auto-improve!", Snackbar.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Snackbar.make(binding.root, e.message ?: "Cloudinary transform failed", Snackbar.LENGTH_LONG).show()
                } finally {
                    binding.progressBar.visibility = View.GONE
                }
            }
        }

        binding.btnSaveImage.setOnClickListener {
            saveImageLauncher.launch("edited_$displayName")
        }
    }

    private fun loadImage() {
        val localUriStr = intent.getStringExtra("LOCAL_URI")
        val remoteUrl = intent.getStringExtra("FILE_URL")
        binding.progressBar.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {
                val bmp = withContext(Dispatchers.IO) {
                    when {
                        !localUriStr.isNullOrBlank() -> {
                            contentResolver.openInputStream(Uri.parse(localUriStr))?.use {
                                BitmapFactory.decodeStream(it)
                            }
                        }
                        !remoteUrl.isNullOrBlank() -> {
                            val file: File = repo.downloadToCache(remoteUrl, "img_${System.currentTimeMillis()}").getOrThrow()
                            BitmapFactory.decodeFile(file.absolutePath)
                        }
                        else -> null
                    }
                }
                currentBitmap = bmp
                binding.ivPreview.setImageBitmap(bmp)
            } catch (e: Exception) {
                Snackbar.make(binding.root, e.message ?: "Failed to load image", Snackbar.LENGTH_LONG).show()
            } finally {
                binding.progressBar.visibility = View.GONE
            }
        }
    }
}
