package com.docnest.app.workers

import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.docnest.app.DocNestApplication
import com.docnest.app.data.remote.ApiClient
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink

class FileUploadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uriString = inputData.getString(KEY_URI) ?: return Result.failure()
        val folderId = inputData.getString(KEY_FOLDER_ID)
        val organizationId = inputData.getString(KEY_ORG_ID)
        val useCloudinary = inputData.getBoolean(KEY_USE_CLOUDINARY, false)

        val uri = Uri.parse(uriString)
        val (fileName, mimeType, bytes) = readFileFromUri(uri)
            ?: return Result.failure(workDataOf(KEY_ERROR to "Unable to read selected file"))

        setForeground(createForegroundInfo("Uploading $fileName", 10))
        setProgress(workDataOf(KEY_PROGRESS to 10, KEY_FILE_NAME to fileName))

        return try {
            val api = ApiClient.getApi(applicationContext)
            if (useCloudinary) {
                val partBody = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
                val part = MultipartBody.Part.createFormData("file", fileName, partBody)
                val folderPart = folderId?.toRequestBody("text/plain".toMediaTypeOrNull())
                val orgPart = organizationId?.toRequestBody("text/plain".toMediaTypeOrNull())
                setProgress(workDataOf(KEY_PROGRESS to 60, KEY_FILE_NAME to fileName))
                val resp = api.uploadMediaToCloudinary(part, folderPart, orgPart)
                val fileId = resp.data?.file?.id.orEmpty()
                setProgress(workDataOf(KEY_PROGRESS to 100, KEY_FILE_NAME to fileName))
                Result.success(workDataOf(KEY_FILE_ID to fileId, KEY_FILE_NAME to fileName))
            } else {
                val presign = api.presignUpload(mapOf("fileName" to fileName, "contentType" to mimeType))
                val progressBody = ProgressRequestBody(bytes, mimeType) { pct ->
                    val scaled = 15 + (pct * 0.7).toInt()
                    setProgressAsync(workDataOf(KEY_PROGRESS to scaled, KEY_FILE_NAME to fileName))
                }
                val putResp = api.uploadToPresignedUrl(presign.url, mimeType, progressBody)
                if (!putResp.isSuccessful) {
                    return Result.failure(workDataOf(KEY_ERROR to "Storage upload failed (${putResp.code()})"))
                }

                setProgress(workDataOf(KEY_PROGRESS to 90, KEY_FILE_NAME to fileName))
                val regResp = api.registerFile(
                    mapOf(
                        "name" to fileName,
                        "originalName" to fileName,
                        "mimeType" to mimeType,
                        "size" to bytes.size.toLong(),
                        "s3Key" to presign.key,
                        "folderId" to folderId,
                        "organizationId" to organizationId,
                        "lastOperation" to "UPLOAD"
                    )
                )
                val fileId = regResp.data?.file?.id.orEmpty()
                setProgress(workDataOf(KEY_PROGRESS to 100, KEY_FILE_NAME to fileName))
                Result.success(
                    workDataOf(
                        KEY_FILE_ID to fileId,
                        KEY_FILE_NAME to fileName,
                        KEY_S3_KEY to presign.key
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Upload failed")))
        }
    }

    private fun readFileFromUri(uri: Uri): Triple<String, String, ByteArray>? {
        return try {
            val resolver = applicationContext.contentResolver
            var name = "file_${System.currentTimeMillis()}"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = cursor.getString(idx) ?: name
                }
            }
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            Triple(name, mime, bytes)
        } catch (_: Exception) {
            null
        }
    }

    private fun createForegroundInfo(title: String, progress: Int): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, DocNestApplication.CHANNEL_TRANSFERS)
            .setContentTitle(title)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setOngoing(true)
            .setProgress(100, progress, false)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                id.hashCode(),
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(id.hashCode(), notification)
        }
    }

    private class ProgressRequestBody(
        private val data: ByteArray,
        private val contentType: String,
        private val onProgress: (Int) -> Unit
    ) : RequestBody() {
        override fun contentType() = contentType.toMediaTypeOrNull()
        override fun contentLength() = data.size.toLong()
        override fun writeTo(sink: BufferedSink) {
            val chunkSize = 8192
            var offset = 0
            while (offset < data.size) {
                val count = minOf(chunkSize, data.size - offset)
                sink.write(data, offset, count)
                offset += count
                val pct = ((offset * 100L) / data.size.coerceAtLeast(1)).toInt()
                onProgress(pct)
            }
        }
    }

    companion object {
        const val KEY_URI = "uri"
        const val KEY_FOLDER_ID = "folder_id"
        const val KEY_ORG_ID = "org_id"
        const val KEY_USE_CLOUDINARY = "use_cloudinary"
        const val KEY_PROGRESS = "progress"
        const val KEY_FILE_NAME = "file_name"
        const val KEY_FILE_ID = "file_id"
        const val KEY_S3_KEY = "s3_key"
        const val KEY_ERROR = "error"
    }
}
