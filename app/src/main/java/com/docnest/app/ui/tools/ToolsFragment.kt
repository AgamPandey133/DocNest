package com.docnest.app.ui.tools

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.docnest.app.databinding.FragmentToolsBinding
import com.docnest.app.ui.viewer.ImageEditorActivity
import com.docnest.app.ui.viewer.PdfViewerActivity
import com.docnest.app.workers.PdfJobPollWorker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

class ToolsFragment : Fragment() {

    private var _binding: FragmentToolsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ToolsViewModel by viewModels()

    private var pendingToolOp: String = ""
    private var pendingToolParam: String = ""

    private val pickSinglePdf = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        if (pendingToolOp == "LOCAL_ANNOTATE") {
            startActivity(
                Intent(requireContext(), PdfViewerActivity::class.java)
                    .putExtra("LOCAL_URI", uri.toString())
                    .putExtra("FILE_NAME", "Local Document.pdf")
            )
        } else {
            viewModel.runSinglePdfTool(uri, pendingToolOp, pendingToolParam)
        }
    }

    private val pickMultiplePdfs = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) viewModel.runMergePdfs(uris)
    }

    private val pickImagesForPdf = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) viewModel.runImagesToPdf(uris)
    }

    private val pickLocalImage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        startActivity(
            Intent(requireContext(), ImageEditorActivity::class.java)
                .putExtra("LOCAL_URI", uri.toString())
                .putExtra("FILE_NAME", "image.jpg")
        )
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentToolsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.cardAnnotatePdf.setOnClickListener {
            pendingToolOp = "LOCAL_ANNOTATE"
            pickSinglePdf.launch(arrayOf("application/pdf"))
        }

        binding.cardImageEditor.setOnClickListener {
            pickLocalImage.launch(arrayOf("image/*"))
        }

        binding.cardMergePdf.setOnClickListener {
            pickMultiplePdfs.launch(arrayOf("application/pdf"))
        }

        binding.cardCompressPdf.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Compression Level")
                .setItems(arrayOf("High Quality (Printer)", "Balanced (Ebook)", "Smallest Size (Screen)")) { _, which ->
                    pendingToolOp = "COMPRESS"
                    pendingToolParam = (which + 1).toString()
                    pickSinglePdf.launch(arrayOf("application/pdf"))
                }
                .show()
        }

        binding.cardSplitPdf.setOnClickListener {
            promptForInput("Split PDF", "Page range (e.g. 1-2)") { value ->
                pendingToolOp = "SPLIT"
                pendingToolParam = value
                pickSinglePdf.launch(arrayOf("application/pdf"))
            }
        }

        binding.cardWatermarkPdf.setOnClickListener {
            promptForInput("Watermark PDF", "Watermark text") { value ->
                pendingToolOp = "WATERMARK"
                pendingToolParam = value
                pickSinglePdf.launch(arrayOf("application/pdf"))
            }
        }

        binding.cardRotatePdf.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Rotate Angle")
                .setItems(arrayOf("90°", "180°", "270°")) { _, which ->
                    pendingToolOp = "ROTATE"
                    pendingToolParam = listOf("90", "180", "270")[which]
                    pickSinglePdf.launch(arrayOf("application/pdf"))
                }
                .show()
        }

        binding.cardProtectPdf.setOnClickListener {
            promptForInput("Protect PDF", "Set PDF password") { value ->
                pendingToolOp = "PROTECT"
                pendingToolParam = value
                pickSinglePdf.launch(arrayOf("application/pdf"))
            }
        }

        binding.cardUnlockPdf.setOnClickListener {
            promptForInput("Unlock PDF", "Enter PDF password") { value ->
                pendingToolOp = "UNLOCK"
                pendingToolParam = value
                pickSinglePdf.launch(arrayOf("application/pdf"))
            }
        }

        binding.cardImagesToPdf.setOnClickListener {
            pickImagesForPdf.launch(arrayOf("image/*"))
        }

        observeViewModel()
    }

    private fun promptForInput(title: String, hintText: String, onSubmit: (String) -> Unit) {
        val et = EditText(requireContext()).apply { hint = hintText }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setView(et)
            .setPositiveButton("Select PDF") { _, _ ->
                onSubmit(et.text.toString().trim())
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun observeViewModel() {
        viewModel.busy.observe(viewLifecycleOwner) { busy ->
            binding.cardJobStatus.visibility = if (busy) View.VISIBLE else View.GONE
        }
        viewModel.statusText.observe(viewLifecycleOwner) { text ->
            binding.tvJobStatus.text = text.orEmpty()
        }
        viewModel.pollWorkId.observe(viewLifecycleOwner) { workId ->
            workId ?: return@observe
            WorkManager.getInstance(requireContext()).getWorkInfoByIdLiveData(workId)
                .observe(viewLifecycleOwner) { info ->
                    if (info == null) return@observe
                    when (info.state) {
                        WorkInfo.State.RUNNING, WorkInfo.State.ENQUEUED -> {
                            val pct = info.progress.getInt(PdfJobPollWorker.KEY_PROGRESS, 20)
                            binding.progressJob.progress = pct
                        }
                        WorkInfo.State.SUCCEEDED -> {
                            viewModel.markJobFinished()
                            val url = info.outputData.getString(PdfJobPollWorker.KEY_DOWNLOAD_URL)
                            if (!url.isNullOrBlank()) {
                                MaterialAlertDialogBuilder(requireContext())
                                    .setTitle("Processing Complete")
                                    .setMessage("Your processed PDF is ready.")
                                    .setPositiveButton("Preview") { _, _ ->
                                        startActivity(
                                            Intent(requireContext(), PdfViewerActivity::class.java)
                                                .putExtra("FILE_URL", url)
                                                .putExtra("FILE_NAME", "processed.pdf")
                                        )
                                    }
                                    .setNegativeButton("Close", null)
                                    .show()
                            }
                        }
                        WorkInfo.State.FAILED -> {
                            viewModel.markJobFinished()
                            val err = info.outputData.getString(PdfJobPollWorker.KEY_ERROR) ?: "Job failed"
                            Snackbar.make(binding.root, err, Snackbar.LENGTH_LONG).show()
                        }
                        else -> Unit
                    }
                }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
