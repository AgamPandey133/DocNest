package com.docnest.app.ui.files

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.Spinner
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.docnest.app.data.model.FileItemDto
import com.docnest.app.databinding.FragmentFilesBinding
import com.docnest.app.ui.adapters.FileAdapter
import com.docnest.app.ui.adapters.FolderAdapter
import com.docnest.app.ui.viewer.ImageEditorActivity
import com.docnest.app.ui.viewer.PdfViewerActivity
import com.docnest.app.workers.FileDownloadWorker
import com.docnest.app.workers.FileUploadWorker
import com.docnest.app.workers.WorkScheduler
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class FilesFragment : Fragment() {

    private var _binding: FragmentFilesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: FilesViewModel by viewModels()

    private lateinit var folderAdapter: FolderAdapter
    private lateinit var fileAdapter: FileAdapter

    private var pendingDownloadFile: FileItemDto? = null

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

    private val safSaveLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { targetUri ->
        val file = pendingDownloadFile ?: return@registerForActivityResult
        pendingDownloadFile = null
        targetUri ?: return@registerForActivityResult
        val workId = WorkScheduler.enqueueDownload(
            requireContext(),
            fileId = file.id,
            targetUri = targetUri,
            fileName = file.name
        )
        observeDownloadWork(workId, file.name)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFilesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        folderAdapter = FolderAdapter(
            onClick = { folder ->
                viewModel.openFolder(folder)
                updateBreadcrumb()
            },
            onLongClick = { folder ->
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Delete Folder")
                    .setMessage("Delete '${folder.name}'? Files inside will move to root.")
                    .setPositiveButton("Delete") { _, _ -> viewModel.deleteFolder(folder) }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        )

        fileAdapter = FileAdapter(
            onClick = { openPreview(it) },
            onStarClick = { viewModel.toggleStar(it) },
            onMoreClick = { file, anchor -> showFileMenu(file, anchor) }
        )

        binding.rvFolders.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = folderAdapter
        }

        binding.rvFiles.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = fileAdapter
        }

        binding.swipeRefresh.setOnRefreshListener { viewModel.refresh() }
        binding.btnRootBreadcrumb.setOnClickListener {
            viewModel.openFolder(null)
            updateBreadcrumb()
        }
        binding.btnNewFolder.setOnClickListener { showCreateFolderDialog() }
        binding.fabUpload.setOnClickListener { safUploadLauncher.launch(arrayOf("*/*")) }

        binding.etSearch.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                viewModel.setSearch(v.text?.toString().orEmpty())
                true
            } else {
                false
            }
        }

        binding.chipGroupCategory.setOnCheckedStateChangeListener { _, checkedIds ->
            when (checkedIds.firstOrNull()) {
                binding.chipAll.id -> viewModel.setFilter("ALL")
                binding.chipPdf.id -> viewModel.setFilter("PDF")
                binding.chipImages.id -> viewModel.setFilter("IMAGE")
                binding.chipDocs.id -> viewModel.setFilter("DOCUMENT")
                binding.chipShared.id -> viewModel.setFilter("ALL", shared = true)
                binding.chipStarred.id -> viewModel.setFilter("ALL", starred = true)
            }
        }

        observeViewModel()
        updateBreadcrumb()
        viewModel.refresh()
    }

    private fun updateBreadcrumb() {
        binding.tvCurrentFolder.text = viewModel.currentFolderName
        binding.btnRootBreadcrumb.visibility =
            if (viewModel.currentFolderId != null) View.VISIBLE else View.GONE
    }

    private fun observeViewModel() {
        viewModel.loading.observe(viewLifecycleOwner) { binding.swipeRefresh.isRefreshing = it }
        viewModel.folders.observe(viewLifecycleOwner) { folders ->
            folderAdapter.submitList(folders)
            binding.rvFolders.visibility = if (folders.isEmpty()) View.GONE else View.VISIBLE
        }
        viewModel.files.observe(viewLifecycleOwner) { files ->
            fileAdapter.submitList(files)
            binding.tvEmptyFiles.visibility = if (files.isEmpty()) View.VISIBLE else View.GONE
        }
        viewModel.message.observe(viewLifecycleOwner) { msg ->
            if (!msg.isNullOrBlank()) {
                Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
                viewModel.clearMessage()
            }
        }
        viewModel.activeWorkId.observe(viewLifecycleOwner) { workId ->
            workId ?: return@observe
            WorkManager.getInstance(requireContext()).getWorkInfoByIdLiveData(workId)
                .observe(viewLifecycleOwner) { info ->
                    if (info == null) return@observe
                    when (info.state) {
                        WorkInfo.State.RUNNING, WorkInfo.State.ENQUEUED -> {
                            val pct = info.progress.getInt(FileUploadWorker.KEY_PROGRESS, 10)
                            binding.progressUpload.visibility = View.VISIBLE
                            binding.progressUpload.progress = pct
                        }
                        WorkInfo.State.SUCCEEDED -> {
                            binding.progressUpload.visibility = View.GONE
                            Snackbar.make(binding.root, "File uploaded!", Snackbar.LENGTH_SHORT).show()
                            viewModel.refresh()
                        }
                        WorkInfo.State.FAILED -> {
                            binding.progressUpload.visibility = View.GONE
                            Snackbar.make(
                                binding.root,
                                info.outputData.getString(FileUploadWorker.KEY_ERROR) ?: "Upload failed",
                                Snackbar.LENGTH_LONG
                            ).show()
                        }
                        else -> Unit
                    }
                }
        }
    }

    private fun observeDownloadWork(workId: java.util.UUID, fileName: String) {
        WorkManager.getInstance(requireContext()).getWorkInfoByIdLiveData(workId)
            .observe(viewLifecycleOwner) { info ->
                if (info?.state == WorkInfo.State.SUCCEEDED) {
                    Snackbar.make(binding.root, "Saved $fileName", Snackbar.LENGTH_SHORT).show()
                } else if (info?.state == WorkInfo.State.FAILED) {
                    val err = info.outputData.getString(FileDownloadWorker.KEY_ERROR) ?: "Download failed"
                    Snackbar.make(binding.root, err, Snackbar.LENGTH_LONG).show()
                }
            }
    }

    private fun showFileMenu(file: FileItemDto, anchor: View) {
        PopupMenu(requireContext(), anchor).apply {
            menu.add(0, 1, 0, "Preview / Edit")
            menu.add(0, 2, 1, "Download (SAF)")
            menu.add(0, 3, 2, "Share & Permissions")
            menu.add(0, 4, 3, "Rename")
            menu.add(0, 5, 4, "Delete")
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> openPreview(file)
                    2 -> {
                        pendingDownloadFile = file
                        safSaveLauncher.launch(file.name)
                    }
                    3 -> showShareDialog(file)
                    4 -> showRenameDialog(file)
                    5 -> viewModel.deleteFile(file)
                }
                true
            }
            show()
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
                        pendingDownloadFile = file
                        safSaveLauncher.launch(file.name)
                    }
                }
                .onFailure {
                    Snackbar.make(binding.root, it.message ?: "Unable to open file", Snackbar.LENGTH_LONG).show()
                }
        }
    }

    private fun showCreateFolderDialog() {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etName = EditText(requireContext()).apply { hint = "Folder name" }
        val spinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                listOf("ALL", "PDF", "IMAGE", "DOCUMENT", "MEDIA")
            )
        }
        container.addView(etName)
        container.addView(spinner)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Create Folder")
            .setView(container)
            .setPositiveButton("Create") { _, _ ->
                val name = etName.text.toString().trim()
                if (name.isNotEmpty()) {
                    viewModel.createFolder(name, spinner.selectedItem.toString())
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showRenameDialog(file: FileItemDto) {
        val et = EditText(requireContext()).apply { setText(file.name) }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Rename File")
            .setView(et)
            .setPositiveButton("Save") { _, _ ->
                val newName = et.text.toString().trim()
                if (newName.isNotEmpty()) viewModel.renameFile(file, newName)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showShareDialog(file: FileItemDto) {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etEmail = EditText(requireContext()).apply { hint = "Collaborator email" }
        val spinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                listOf("VIEW", "EDIT", "ADMIN")
            )
        }
        container.addView(etEmail)
        container.addView(spinner)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Share '${file.name}'")
            .setView(container)
            .setPositiveButton("Share") { _, _ ->
                val email = etEmail.text.toString().trim()
                if (email.isNotEmpty()) {
                    viewModel.shareFile(file, email, spinner.selectedItem.toString(), null)
                }
            }
            .setNeutralButton(if (file.isPublicLink) "Disable Public Link" else "Enable Public Link") { _, _ ->
                viewModel.shareFile(file, null, "VIEW", !file.isPublicLink)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
