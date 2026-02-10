package com.docnest.app.ui.dashboard

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.docnest.app.data.model.DashboardData
import com.docnest.app.data.model.FileItemDto
import com.docnest.app.data.repository.DocNestRepository
import com.docnest.app.workers.WorkScheduler
import kotlinx.coroutines.launch
import java.util.UUID

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = DocNestRepository(application)

    private val _dashboard = MutableLiveData<DashboardData?>()
    val dashboard: LiveData<DashboardData?> = _dashboard

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    private val _activeWorkId = MutableLiveData<UUID?>()
    val activeWorkId: LiveData<UUID?> = _activeWorkId

    fun loadDashboard() {
        _loading.value = true
        viewModelScope.launch {
            repo.getDashboard()
                .onSuccess { _dashboard.value = it }
                .onFailure { _message.value = it.message ?: "Failed to load dashboard" }
            _loading.value = false
        }
    }

    fun uploadFile(uri: Uri, useCloudinary: Boolean = false) {
        _activeWorkId.value = WorkScheduler.enqueueUpload(
            getApplication(),
            uri = uri,
            useCloudinary = useCloudinary
        )
    }

    fun toggleStar(file: FileItemDto) {
        viewModelScope.launch {
            repo.updateFile(file.id, isStarred = !file.isStarred)
                .onSuccess { loadDashboard() }
                .onFailure { _message.value = it.message }
        }
    }

    suspend fun getDownloadUrl(fileId: String) = repo.getFileDownloadUrl(fileId)

    fun clearMessage() {
        _message.value = null
    }
}
