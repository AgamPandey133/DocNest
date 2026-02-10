package com.docnest.app.ui.files

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.docnest.app.data.model.FileItemDto
import com.docnest.app.data.model.FolderDto
import com.docnest.app.data.repository.DocNestRepository
import com.docnest.app.workers.WorkScheduler
import kotlinx.coroutines.launch
import java.util.UUID

class FilesViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = DocNestRepository(application)

    private val _files = MutableLiveData<List<FileItemDto>>(emptyList())
    val files: LiveData<List<FileItemDto>> = _files

    private val _folders = MutableLiveData<List<FolderDto>>(emptyList())
    val folders: LiveData<List<FolderDto>> = _folders

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    private val _activeWorkId = MutableLiveData<UUID?>()
    val activeWorkId: LiveData<UUID?> = _activeWorkId

    var currentFolderId: String? = null
        private set
    var currentFolderName: String = "All Files"
        private set
    var currentCategory: String = "ALL"
        private set
    var currentSearch: String = ""
        private set
    var sharedWithMeOnly: Boolean = false
        private set
    var starredOnly: Boolean = false
        private set

    fun refresh() {
        _loading.value = true
        viewModelScope.launch {
            val folderParam = currentFolderId ?: "root"
            repo.listFolders(parentId = folderParam)
                .onSuccess { _folders.value = it }

            val fileFolderParam = if (sharedWithMeOnly || starredOnly || currentCategory != "ALL") {
                currentFolderId
            } else {
                currentFolderId ?: "root"
            }

            repo.listFiles(
                folderId = fileFolderParam,
                category = currentCategory.takeIf { it != "ALL" },
                search = currentSearch.takeIf { it.isNotBlank() },
                starred = starredOnly.takeIf { it },
                sharedWithMe = sharedWithMeOnly.takeIf { it }
            )
                .onSuccess { _files.value = it }
                .onFailure { _message.value = it.message ?: "Failed to load files" }

            _loading.value = false
        }
    }

    fun openFolder(folder: FolderDto?) {
        currentFolderId = folder?.id
        currentFolderName = folder?.name ?: "All Files"
        refresh()
    }

    fun setFilter(category: String, shared: Boolean = false, starred: Boolean = false) {
        currentCategory = category
        sharedWithMeOnly = shared
        starredOnly = starred
        refresh()
    }

    fun setSearch(query: String) {
        currentSearch = query
        refresh()
    }

    fun createFolder(name: String, category: String) {
        viewModelScope.launch {
            repo.createFolder(name = name, category = category, parentId = currentFolderId)
                .onSuccess {
                    _message.value = "Folder '${it.name}' created"
                    refresh()
                }
                .onFailure { _message.value = it.message }
        }
    }

    fun deleteFolder(folder: FolderDto) {
        viewModelScope.launch {
            repo.deleteFolder(folder.id)
                .onSuccess {
                    _message.value = "Folder deleted"
                    refresh()
                }
                .onFailure { _message.value = it.message }
        }
    }

    fun uploadFile(uri: Uri, useCloudinary: Boolean) {
        _activeWorkId.value = WorkScheduler.enqueueUpload(
            getApplication(),
            uri = uri,
            folderId = currentFolderId,
            useCloudinary = useCloudinary
        )
    }

    fun toggleStar(file: FileItemDto) {
        viewModelScope.launch {
            repo.updateFile(file.id, isStarred = !file.isStarred)
                .onSuccess { refresh() }
                .onFailure { _message.value = it.message }
        }
    }

    fun renameFile(file: FileItemDto, newName: String) {
        viewModelScope.launch {
            repo.updateFile(file.id, name = newName)
                .onSuccess {
                    _message.value = "Renamed to $newName"
                    refresh()
                }
                .onFailure { _message.value = it.message }
        }
    }

    fun deleteFile(file: FileItemDto) {
        viewModelScope.launch {
            repo.deleteFile(file.id)
                .onSuccess {
                    _message.value = "File deleted"
                    refresh()
                }
                .onFailure { _message.value = it.message }
        }
    }

    fun shareFile(file: FileItemDto, email: String?, permission: String, isPublic: Boolean?) {
        viewModelScope.launch {
            repo.shareFile(file.id, email, permission, isPublic)
                .onSuccess {
                    _message.value = "Sharing updated for ${file.name}"
                    refresh()
                }
                .onFailure { _message.value = it.message }
        }
    }

    suspend fun getDownloadUrl(fileId: String) = repo.getFileDownloadUrl(fileId)

    fun clearMessage() {
        _message.value = null
    }
}
