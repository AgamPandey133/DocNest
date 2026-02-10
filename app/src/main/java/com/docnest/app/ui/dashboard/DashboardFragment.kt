package com.docnest.app.ui.dashboard

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.docnest.app.R
import com.docnest.app.data.model.FileItemDto
import com.docnest.app.databinding.FragmentDashboardBinding
import com.docnest.app.ui.adapters.FileAdapter
import com.docnest.app.ui.adapters.HistoryAdapter
import com.docnest.app.ui.main.MainActivity
import com.docnest.app.ui.viewer.ImageEditorActivity
import com.docnest.app.ui.viewer.PdfViewerActivity
import com.docnest.app.utils.FormatUtils
import com.docnest.app.workers.FileUploadWorker
import com.docnest.app.workers.WorkScheduler
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!
    private val viewModel: DashboardViewModel by viewModels()

    private lateinit var recentAdapter: FileAdapter
    private lateinit var historyAdapter: HistoryAdapter

    private val safUploadLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@registerForActivityResult
        val mime = requireContext().contentResolver.getType(uri).orEmpty()
        if (mime.startsWith("image/")) {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Choose Storage Provider")
                .setItems(arrayOf("AWS S3 / Presigned Storage", "Cloudinary Media Cloud")) { _, which ->
                    viewModel.uploadFile(uri, useCloudinary = (which == 1))
                }
                .show()
        } else {
            viewModel.uploadFile(uri, useCloudinary = false)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recentAdapter = FileAdapter(
            onClick = { openPreview(it) },
            onStarClick = { viewModel.toggleStar(it) },
            onMoreClick = { file, _ -> openPreview(file) }
        )
        historyAdapter = HistoryAdapter()

        binding.rvRecentFiles.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = recentAdapter
            isNestedScrollingEnabled = false
        }
        binding.rvUploadHistory.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = historyAdapter
            isNestedScrollingEnabled = false
        }

        binding.swipeRefresh.setOnRefreshListener { viewModel.loadDashboard() }
        binding.btnQuickUpload.setOnClickListener {
            safUploadLauncher.launch(arrayOf("*/*"))
        }
        binding.btnQuickTools.setOnClickListener {
            (activity as? MainActivity)?.navigateToTab(R.id.toolsFragment)
        }

        observeViewModel()
        viewModel.loadDashboard()
    }

    private fun observeViewModel() {
        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            binding.swipeRefresh.isRefreshing = loading
        }

        viewModel.dashboard.observe(viewLifecycleOwner) { data ->
            data ?: return@observe
            val name = data.user?.fullName?.takeIf { it.isNotBlank() } ?: "DocNest User"
            binding.tvGreeting.text = "Hello, $name"
            binding.chipPlan.text = data.user?.plan ?: "FREE"

            val used = data.storage.usedBytes
            val quota = data.storage.quotaBytes.coerceAtLeast(1L)
            val pct = ((used * 100L) / quota).toInt().coerceIn(0, 100)
            binding.progressStorage.progress = pct
            binding.tvStorageSummary.text =
                "${FormatUtils.formatBytes(used)} of ${FormatUtils.formatBytes(quota)} used (${data.storage.totalFiles} files)"

            val b = data.storage.categoryBreakdown
            binding.tvBreakdown.text =
                "PDF: ${b["PDF"] ?: 0}  •  Images: ${b["IMAGE"] ?: 0}  •  Docs: ${b["DOCUMENT"] ?: 0}  •  Media: ${b["MEDIA"] ?: 0}"

            recentAdapter.submitList(data.recentFiles)
            binding.tvEmptyRecent.visibility = if (data.recentFiles.isEmpty()) View.VISIBLE else View.GONE

            historyAdapter.submitList(data.uploadHistory)
            binding.tvEmptyHistory.visibility = if (data.uploadHistory.isEmpty()) View.VISIBLE else View.GONE
        }

        viewModel.activeWorkId.observe(viewLifecycleOwner) { workId ->
            workId ?: return@observe
            WorkManager.getInstance(requireContext())
                .getWorkInfoByIdLiveData(workId)
                .observe(viewLifecycleOwner) { info ->
                    if (info == null) return@observe
                    when (info.state) {
                        WorkInfo.State.RUNNING, WorkInfo.State.ENQUEUED -> {
                            binding.cardUploadProgress.visibility = View.VISIBLE
                            val pct = info.progress.getInt(FileUploadWorker.KEY_PROGRESS, 15)
                            val fileName = info.progress.getString(FileUploadWorker.KEY_FILE_NAME) ?: "Uploading..."
                            binding.tvUploadProgressTitle.text = "Uploading $fileName ($pct%)"
                            binding.progressUpload.progress = pct
                        }
                        WorkInfo.State.SUCCEEDED -> {
                            binding.cardUploadProgress.visibility = View.GONE
                            Snackbar.make(binding.root, "Upload completed!", Snackbar.LENGTH_SHORT).show()
                            viewModel.loadDashboard()
                        }
                        WorkInfo.State.FAILED -> {
                            binding.cardUploadProgress.visibility = View.GONE
                            val err = info.outputData.getString(FileUploadWorker.KEY_ERROR) ?: "Upload failed"
                            Snackbar.make(binding.root, err, Snackbar.LENGTH_LONG).show()
                        }
                        else -> Unit
                    }
                }
        }

        viewModel.message.observe(viewLifecycleOwner) { msg ->
            if (!msg.isNullOrBlank()) {
                Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
                viewModel.clearMessage()
            }
        }
    }

    private fun openPreview(file: FileItemDto) {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.getDownloadUrl(file.id)
                .onSuccess { dl ->
                    val intent = when (file.category.uppercase()) {
                        "PDF" -> Intent(requireContext(), PdfViewerActivity::class.java)
                        "IMAGE" -> Intent(requireContext(), ImageEditorActivity::class.java)
                        else -> null
                    }
                    if (intent != null) {
                        intent.putExtra("FILE_URL", dl.url)
                        intent.putExtra("FILE_NAME", file.name)
                        intent.putExtra("CLOUDINARY_PUBLIC_ID", file.cloudinaryPublicId)
                        startActivity(intent)
                    } else {
                        WorkScheduler.enqueueDownload(
                            requireContext(),
                            fileId = file.id,
                            fileName = file.name
                        )
                        Snackbar.make(binding.root, "Downloading ${file.name} in background...", Snackbar.LENGTH_SHORT).show()
                    }
                }
                .onFailure {
                    Snackbar.make(binding.root, it.message ?: "Unable to open file", Snackbar.LENGTH_LONG).show()
                }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
