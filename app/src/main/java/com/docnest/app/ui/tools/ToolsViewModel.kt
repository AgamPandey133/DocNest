package com.docnest.app.ui.tools

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.docnest.app.data.repository.DocNestRepository
import com.docnest.app.workers.WorkScheduler
import kotlinx.coroutines.launch
import java.util.UUID

class ToolsViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = DocNestRepository(application)

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    private val _statusText = MutableLiveData<String?>()
    val statusText: LiveData<String?> = _statusText

    private val _pollWorkId = MutableLiveData<UUID?>()
    val pollWorkId: LiveData<UUID?> = _pollWorkId

    fun runSinglePdfTool(uri: Uri, operation: String, param: String = "") {
        _busy.value = true
        _statusText.value = "Uploading PDF for $operation..."
        viewModelScope.launch {
            val uploaded = repo.uploadLocalFileToPresignedS3(uri)
            uploaded.onFailure {
                _statusText.value = it.message ?: "Upload failed"
                _busy.value = false
                return@launch
            }
            val (s3Key, fileName, _) = uploaded.getOrThrow()
            _statusText.value = "Queuing $operation job..."

            val jobResult = when (operation) {
                "COMPRESS" -> repo.compressPdf(s3Key, fileName, param.toIntOrNull() ?: 2)
                "SPLIT" -> repo.splitPdf(s3Key, fileName, param.ifBlank { "1" })
                "WATERMARK" -> repo.watermarkPdf(s3Key, fileName, param.ifBlank { "DocNest" })
                "ROTATE" -> repo.rotatePdf(s3Key, fileName, param.toIntOrNull() ?: 90)
                "PROTECT" -> repo.protectPdf(s3Key, fileName, param)
                "UNLOCK" -> repo.unlockPdf(s3Key, fileName, param)
                else -> Result.failure(IllegalArgumentException("Unknown operation"))
            }

            jobResult
                .onSuccess { queued ->
                    _statusText.value = "Processing $operation in background..."
                    _pollWorkId.value = WorkScheduler.enqueuePdfJobPoll(getApplication(), queued.jobId)
                }
                .onFailure {
                    _statusText.value = it.message ?: "Failed to queue $operation"
                    _busy.value = false
                }
        }
    }

    fun runMergePdfs(uris: List<Uri>) {
        if (uris.size < 2) {
            _statusText.value = "Select at least 2 PDF files to merge"
            return
        }
        _busy.value = true
        _statusText.value = "Uploading ${uris.size} PDFs..."
        viewModelScope.launch {
            val keys = mutableListOf<String>()
            val names = mutableListOf<String>()
            for (uri in uris) {
                val res = repo.uploadLocalFileToPresignedS3(uri)
                if (res.isFailure) {
                    _statusText.value = res.exceptionOrNull()?.message ?: "Upload failed"
                    _busy.value = false
                    return@launch
                }
                val (key, name, _) = res.getOrThrow()
                keys.add(key)
                names.add(name)
            }
            _statusText.value = "Queuing merge job..."
            repo.mergePdfs(keys, names)
                .onSuccess { queued ->
                    _pollWorkId.value = WorkScheduler.enqueuePdfJobPoll(getApplication(), queued.jobId)
                }
                .onFailure {
                    _statusText.value = it.message ?: "Merge failed"
                    _busy.value = false
                }
        }
    }

    fun runImagesToPdf(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _busy.value = true
        _statusText.value = "Converting ${uris.size} image(s) to PDF..."
        viewModelScope.launch {
            repo.convertImagesToPdf(uris, mergeInOne = true)
                .onSuccess { queued ->
                    _pollWorkId.value = WorkScheduler.enqueuePdfJobPoll(getApplication(), queued.jobId)
                }
                .onFailure {
                    _statusText.value = it.message ?: "Conversion failed"
                    _busy.value = false
                }
        }
    }

    fun markJobFinished() {
        _busy.value = false
    }
}
