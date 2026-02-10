package com.docnest.app.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.docnest.app.data.remote.ApiClient
import kotlinx.coroutines.delay

class PdfJobPollWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val jobId = inputData.getString(KEY_JOB_ID) ?: return Result.failure()
        val api = ApiClient.getApi(applicationContext)

        repeat(60) {
            try {
                val resp = api.getJobStatus(jobId)
                val status = resp.data?.status ?: "queued"
                val progress = resp.data?.progress ?: 0
                setProgress(workDataOf(KEY_PROGRESS to progress, KEY_STATUS to status))

                when (status.lowercase()) {
                    "completed" -> {
                        val base = ApiClient.getTokenManager(applicationContext).getBaseUrl()
                        val downloadUrl = "${base}api/v1/download/$jobId"
                        return Result.success(
                            workDataOf(
                                KEY_JOB_ID to jobId,
                                KEY_STATUS to "completed",
                                KEY_DOWNLOAD_URL to downloadUrl
                            )
                        )
                    }
                    "failed", "cancelled" -> {
                        val err = resp.data?.error ?: resp.data?.message ?: "PDF job failed"
                        return Result.failure(workDataOf(KEY_ERROR to err))
                    }
                }
            } catch (_: Exception) {
                // Retry on transient network hiccup
            }
            delay(2000)
        }

        return Result.failure(workDataOf(KEY_ERROR to "Job polling timed out"))
    }

    companion object {
        const val KEY_JOB_ID = "job_id"
        const val KEY_PROGRESS = "progress"
        const val KEY_STATUS = "status"
        const val KEY_DOWNLOAD_URL = "download_url"
        const val KEY_ERROR = "error"
    }
}
