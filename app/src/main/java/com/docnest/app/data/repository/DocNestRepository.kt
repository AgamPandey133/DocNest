package com.docnest.app.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.docnest.app.data.local.TokenManager
import com.docnest.app.data.model.*
import com.docnest.app.data.remote.ApiClient
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import retrofit2.HttpException
import java.io.File
import java.io.FileOutputStream

class DocNestRepository(private val context: Context) {

    private val api get() = ApiClient.getApi(context)
    val tokenManager: TokenManager get() = ApiClient.getTokenManager(context)

    suspend fun login(email: String, password: String): Result<UserDto> = safeCall {
        val resp = api.login(mapOf("email" to email, "password" to password))
        val data = resp.data ?: error(resp.message ?: "Login failed")
        val token = data.accessToken ?: error("Missing access token")
        tokenManager.saveTokens(token, data.refreshToken)
        val user = data.loggedInUser ?: data.user ?: api.getCurrentUser().data ?: UserDto(email = email)
        tokenManager.saveUser(user)
        user
    }

    suspend fun googleMobileLogin(idToken: String): Result<UserDto> = safeCall {
        val resp = api.googleMobileLogin(mapOf("idToken" to idToken))
        val data = resp.data ?: error(resp.message ?: "Google login failed")
        val token = data.accessToken ?: error("Missing access token")
        tokenManager.saveTokens(token, data.refreshToken)
        val user = data.loggedInUser ?: data.user ?: UserDto()
        tokenManager.saveUser(user)
        user
    }

    suspend fun sendRegistrationOtp(email: String): Result<String> = safeCall {
        val resp = api.registerEmail(mapOf("email" to email))
        resp.message ?: "Verification OTP sent"
    }

    suspend fun verifyRegistrationOtp(email: String, otp: String): Result<String> = safeCall {
        val resp = api.verifyEmailOtp(mapOf("email" to email, "otp" to otp))
        resp.data?.registrationToken ?: error(resp.message ?: "Invalid OTP")
    }

    suspend fun completeRegistration(
        fullName: String,
        email: String,
        password: String,
        registrationToken: String
    ): Result<UserDto> = safeCall {
        val resp = api.registerUser(
            mapOf(
                "fullName" to fullName,
                "email" to email,
                "password" to password,
                "registrationToken" to registrationToken
            )
        )
        val data = resp.data ?: error(resp.message ?: "Registration failed")
        val token = data.accessToken ?: error("Missing access token")
        tokenManager.saveTokens(token, data.refreshToken)
        val user = data.loggedInUser ?: data.user ?: UserDto(fullName = fullName, email = email)
        tokenManager.saveUser(user)
        user
    }

    suspend fun requestPasswordReset(email: String): Result<String> = safeCall {
        val resp = api.requestPasswordReset(mapOf("email" to email))
        resp.message ?: "Password reset instructions sent"
    }

    suspend fun fetchCurrentUser(): Result<UserDto> = safeCall {
        val user = api.getCurrentUser().data ?: error("Unable to fetch profile")
        tokenManager.saveUser(user)
        user
    }

    suspend fun logout(): Result<Unit> = safeCall {
        runCatching { api.logout() }
        tokenManager.clear()
    }

    suspend fun getDashboard(): Result<DashboardData> = safeCall {
        api.getDashboard().data ?: DashboardData()
    }

    suspend fun listFiles(
        folderId: String? = null,
        category: String? = null,
        search: String? = null,
        starred: Boolean? = null,
        organizationId: String? = null,
        sharedWithMe: Boolean? = null
    ): Result<List<FileItemDto>> = safeCall {
        api.listFiles(folderId, category, search, starred, organizationId, sharedWithMe).data?.files ?: emptyList()
    }

    suspend fun listFolders(parentId: String? = null, organizationId: String? = null): Result<List<FolderDto>> = safeCall {
        api.listFolders(parentId, organizationId).data?.folders ?: emptyList()
    }

    suspend fun createFolder(
        name: String,
        category: String = "ALL",
        color: String = "#2563EB",
        parentId: String? = null,
        organizationId: String? = null
    ): Result<FolderDto> = safeCall {
        api.createFolder(
            mapOf(
                "name" to name,
                "category" to category,
                "color" to color,
                "parentId" to parentId,
                "organizationId" to organizationId
            )
        ).data?.folder ?: error("Failed to create folder")
    }

    suspend fun deleteFolder(folderId: String): Result<Unit> = safeCall {
        api.deleteFolder(folderId)
    }

    suspend fun updateFile(
        fileId: String,
        name: String? = null,
        folderId: String? = null,
        isStarred: Boolean? = null,
        category: String? = null
    ): Result<FileItemDto> = safeCall {
        val body = mutableMapOf<String, Any?>()
        if (name != null) body["name"] = name
        if (folderId != null) body["folderId"] = folderId
        if (isStarred != null) body["isStarred"] = isStarred
        if (category != null) body["category"] = category
        api.updateFile(fileId, body).data?.file ?: error("Failed to update file")
    }

    suspend fun deleteFile(fileId: String): Result<Unit> = safeCall {
        api.deleteFile(fileId)
    }

    suspend fun shareFile(
        fileId: String,
        email: String?,
        permission: String = "VIEW",
        isPublicLink: Boolean? = null
    ): Result<FileItemDto> = safeCall {
        val body = mutableMapOf<String, Any?>("permission" to permission)
        if (!email.isNullOrBlank()) body["email"] = email
        if (isPublicLink != null) body["isPublicLink"] = isPublicLink
        api.shareFile(fileId, body).data?.file ?: error("Failed to share file")
    }

    suspend fun getFileDownloadUrl(fileId: String): Result<DownloadUrlData> = safeCall {
        api.getFileDownloadUrl(fileId).data ?: error("No download URL")
    }

    suspend fun listOrganizations(): Result<List<OrganizationDto>> = safeCall {
        api.listOrganizations().data?.organizations ?: emptyList()
    }

    suspend fun createOrganization(name: String, description: String): Result<OrganizationDto> = safeCall {
        api.createOrganization(mapOf("name" to name, "description" to description))
            .data?.organization ?: error("Failed to create organization")
    }

    suspend fun addOrgMember(orgId: String, email: String, role: String): Result<OrganizationDto> = safeCall {
        api.addOrgMember(orgId, mapOf("email" to email, "role" to role))
            .data?.organization ?: error("Failed to update member")
    }

    suspend fun removeOrgMember(orgId: String, memberId: String): Result<OrganizationDto> = safeCall {
        api.removeOrgMember(orgId, memberId)
            .data?.organization ?: error("Failed to remove member")
    }

    suspend fun uploadLocalFileToPresignedS3(uri: Uri): Result<Triple<String, String, Long>> = safeCall {
        val (name, mime, bytes) = readUriBytes(uri)
        val presign = api.presignUpload(mapOf("fileName" to name, "contentType" to mime))
        val body = bytes.toRequestBody(mime.toMediaTypeOrNull())
        val putResp = api.uploadToPresignedUrl(presign.url, mime, body)
        if (!putResp.isSuccessful) error("Upload failed with HTTP ${putResp.code()}")
        Triple(presign.key, name, bytes.size.toLong())
    }

    suspend fun compressPdf(s3Key: String, fileName: String, level: Int): Result<JobQueuedData> = safeCall {
        api.compressPdf(mapOf("s3Key" to s3Key, "originalFileName" to fileName, "compressionLevel" to level))
            .data ?: error("Compression failed")
    }

    suspend fun mergePdfs(s3Keys: List<String>, fileNames: List<String>): Result<JobQueuedData> = safeCall {
        api.mergePdf(mapOf("s3Keys" to s3Keys, "originalFileNames" to fileNames))
            .data ?: error("Merge failed")
    }

    suspend fun splitPdf(s3Key: String, fileName: String, pageRanges: String): Result<JobQueuedData> = safeCall {
        api.splitPdf(mapOf("s3Key" to s3Key, "originalFileName" to fileName, "pageRanges" to pageRanges))
            .data ?: error("Split failed")
    }

    suspend fun watermarkPdf(s3Key: String, fileName: String, text: String): Result<JobQueuedData> = safeCall {
        api.watermarkPdf(mapOf("s3Key" to s3Key, "originalFileName" to fileName, "text" to text))
            .data ?: error("Watermark failed")
    }

    suspend fun rotatePdf(s3Key: String, fileName: String, angle: Int): Result<JobQueuedData> = safeCall {
        api.rotatePdf(mapOf("s3Key" to s3Key, "originalFileName" to fileName, "angle" to angle))
            .data ?: error("Rotate failed")
    }

    suspend fun protectPdf(s3Key: String, fileName: String, password: String): Result<JobQueuedData> = safeCall {
        api.protectPdf(mapOf("s3Key" to s3Key, "originalFileName" to fileName, "password" to password))
            .data ?: error("Protect failed")
    }

    suspend fun unlockPdf(s3Key: String, fileName: String, password: String): Result<JobQueuedData> = safeCall {
        api.unlockPdf(mapOf("s3Key" to s3Key, "originalFileName" to fileName, "password" to password))
            .data ?: error("Unlock failed")
    }

    suspend fun convertImagesToPdf(uris: List<Uri>, mergeInOne: Boolean = true): Result<JobQueuedData> = safeCall {
        val parts = uris.mapIndexed { idx, uri ->
            val (name, mime, bytes) = readUriBytes(uri)
            val body = bytes.toRequestBody(mime.toMediaTypeOrNull())
            MultipartBody.Part.createFormData("IMAGEFILE", name.ifBlank { "image_$idx.jpg" }, body)
        }
        val mergeBody = mergeInOne.toString().toRequestBody("text/plain".toMediaTypeOrNull())
        api.convertImagesToPdf(parts, mergeBody).data ?: error("Image to PDF conversion failed")
    }

    suspend fun getJobStatus(jobId: String): Result<JobStatusData> = safeCall {
        api.getJobStatus(jobId).data ?: error("Unable to read job status")
    }

    suspend fun downloadToCache(url: String, fileName: String): Result<File> = safeCall {
        val resp = api.downloadStreaming(url)
        if (!resp.isSuccessful) error("Download failed: HTTP ${resp.code()}")
        val body = resp.body() ?: error("Empty download response")
        val target = File(context.cacheDir, "downloads/$fileName").apply { parentFile?.mkdirs() }
        body.byteStream().use { input ->
            FileOutputStream(target).use { output ->
                input.copyTo(output)
            }
        }
        target
    }

    fun readUriBytes(uri: Uri): Triple<String, String, ByteArray> {
        val resolver = context.contentResolver
        var fileName = "document_${System.currentTimeMillis()}"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) fileName = cursor.getString(idx) ?: fileName
            }
        }
        val mimeType = resolver.getType(uri) ?: "application/octet-stream"
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read selected file")
        return Triple(fileName, mimeType, bytes)
    }

    private suspend fun <T> safeCall(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: HttpException) {
            val raw = e.response()?.errorBody()?.string()
            val msg = runCatching { JSONObject(raw ?: "{}").optString("message") }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: "Server error (${e.code()})"
            Result.failure(Exception(msg, e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
