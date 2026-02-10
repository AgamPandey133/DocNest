package com.docnest.app.workers

import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.docnest.app.DocNestApplication
import com.docnest.app.data.remote.ApiClient
import java.io.File
import java.io.FileOutputStream

class FileDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val fileId = inputData.getString(KEY_FILE_ID)
        val directUrl = inputData.getString(KEY_DIRECT_URL)
        val targetUriStr = inputData.getString(KEY_TARGET_URI)
        val desiredName = inputData.getString(KEY_FILE_NAME) ?: "docnest_download.pdf"

        setForeground(createForegroundInfo("Downloading $desiredName"))
        setProgress(workDataOf(KEY_PROGRESS to 10))

        return try {
            val api = ApiClient.getApi(applicationContext)
            val downloadUrl = when {
                !directUrl.isNullOrBlank() -> directUrl
                !fileId.isNullOrBlank() -> api.getFileDownloadUrl(fileId).data?.url
                    ?: return Result.failure(workDataOf(KEY_ERROR to "Download URL not available"))
                else -> return Result.failure(workDataOf(KEY_ERROR to "Missing file ID or URL"))
            }

            val resp = api.downloadStreaming(downloadUrl)
            if (!resp.isSuccessful) {
                return Result.failure(workDataOf(KEY_ERROR to "Download failed (${resp.code()})"))
            }
            val body = resp.body() ?: return Result.failure(workDataOf(KEY_ERROR to "Empty file body"))
            val totalBytes = body.contentLength()
            var copied = 0L

            val outputPath: String
            if (!targetUriStr.isNullOrBlank()) {
                val targetUri = Uri.parse(targetUriStr)
                applicationContext.contentResolver.openOutputStream(targetUri)?.use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            copied += read
                            if (totalBytes > 0) {
                                val pct = ((copied * 100L) / totalBytes).toInt().coerceIn(10, 99)
                                setProgressAsync(workDataOf(KEY_PROGRESS to pct))
                            }
                        }
                    }
                } ?: return Result.failure(workDataOf(KEY_ERROR to "Unable to open destination URI"))
                outputPath = targetUriStr
            } else {
                val dest = File(applicationContext.cacheDir, "downloads/$desiredName").apply {
                    parentFile?.mkdirs()
                }
                FileOutputStream(dest).use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            copied += read
                            if (totalBytes > 0) {
                                val pct = ((copied * 100L) / totalBytes).toInt().coerceIn(10, 99)
                                setProgressAsync(workDataOf(KEY_PROGRESS to pct))
                            }
                        }
                    }
                }
                outputPath = dest.absolutePath
            }

            setProgress(workDataOf(KEY_PROGRESS to 100))
            Result.success(workDataOf(KEY_OUTPUT_PATH to outputPath, KEY_FILE_NAME to desiredName))
        } catch (e: Exception) {
            Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Download failed")))
        }
    }

    private fun createForegroundInfo(title: String): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, DocNestApplication.CHANNEL_TRANSFERS)
            .setContentTitle(title)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setProgress(100, 0, true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(id.hashCode(), notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id.hashCode(), notification)
        }
    }

    companion object {
        const val KEY_FILE_ID = "file_id"
        const val KEY_DIRECT_URL = "direct_url"
        const val KEY_TARGET_URI = "target_uri"
        const val KEY_FILE_NAME = "file_name"
        const val KEY_PROGRESS = "progress"
        const val KEY_OUTPUT_PATH = "output_path"
        const val KEY_ERROR = "error"
    }
}
