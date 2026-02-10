package com.docnest.app.workers

import android.content.Context
import android.net.Uri
import androidx.work.*
import java.util.UUID

object WorkScheduler {

    fun enqueueUpload(
        context: Context,
        uri: Uri,
        folderId: String? = null,
        organizationId: String? = null,
        useCloudinary: Boolean = false
    ): UUID {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val data = workDataOf(
            FileUploadWorker.KEY_URI to uri.toString(),
            FileUploadWorker.KEY_FOLDER_ID to folderId,
            FileUploadWorker.KEY_ORG_ID to organizationId,
            FileUploadWorker.KEY_USE_CLOUDINARY to useCloudinary
        )

        val request = OneTimeWorkRequestBuilder<FileUploadWorker>()
            .setConstraints(constraints)
            .setInputData(data)
            .addTag(TAG_UPLOAD)
            .build()

        WorkManager.getInstance(context).enqueue(request)
        return request.id
    }

    fun enqueueDownload(
        context: Context,
        fileId: String? = null,
        directUrl: String? = null,
        targetUri: Uri? = null,
        fileName: String
    ): UUID {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val data = workDataOf(
            FileDownloadWorker.KEY_FILE_ID to fileId,
            FileDownloadWorker.KEY_DIRECT_URL to directUrl,
            FileDownloadWorker.KEY_TARGET_URI to targetUri?.toString(),
            FileDownloadWorker.KEY_FILE_NAME to fileName
        )

        val request = OneTimeWorkRequestBuilder<FileDownloadWorker>()
            .setConstraints(constraints)
            .setInputData(data)
            .addTag(TAG_DOWNLOAD)
            .build()

        WorkManager.getInstance(context).enqueue(request)
        return request.id
    }

    fun enqueuePdfJobPoll(context: Context, jobId: String): UUID {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<PdfJobPollWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(PdfJobPollWorker.KEY_JOB_ID to jobId))
            .addTag(TAG_PDF_JOB)
            .build()

        WorkManager.getInstance(context).enqueue(request)
        return request.id
    }

    const val TAG_UPLOAD = "docnest_upload"
    const val TAG_DOWNLOAD = "docnest_download"
    const val TAG_PDF_JOB = "docnest_pdf_job"
}
