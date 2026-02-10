package com.docnest.app.data.remote

import com.docnest.app.data.model.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface DocNestApi {

    // --- Authentication ---
    @POST("api/v1/users/login")
    suspend fun login(@Body body: Map<String, String>): ApiEnvelope<AuthData>

    @POST("api/v1/users/register-email")
    suspend fun registerEmail(@Body body: Map<String, String>): ApiEnvelope<Any>

    @POST("api/v1/users/verify-email-otp")
    suspend fun verifyEmailOtp(@Body body: Map<String, String>): ApiEnvelope<AuthData>

    @POST("api/v1/users/register-user")
    suspend fun registerUser(@Body body: Map<String, String>): ApiEnvelope<AuthData>

    @POST("api/v1/users/google-mobile")
    suspend fun googleMobileLogin(@Body body: Map<String, String>): ApiEnvelope<AuthData>

    @GET("api/v1/users/current-user")
    suspend fun getCurrentUser(): ApiEnvelope<UserDto>

    @POST("api/v1/users/logout")
    suspend fun logout(): ApiEnvelope<Any>

    @POST("api/v1/users/change-password")
    suspend fun changePassword(@Body body: Map<String, String>): ApiEnvelope<Any>

    @POST("api/v1/users/request-password-reset")
    suspend fun requestPasswordReset(@Body body: Map<String, String>): ApiEnvelope<Any>

    // --- Upload & Media (S3 + Cloudinary) ---
    @POST("api/v1/upload/presign")
    suspend fun presignUpload(@Body body: Map<String, String>): PresignResponse

    @PUT
    suspend fun uploadToPresignedUrl(
        @Url url: String,
        @Header("Content-Type") contentType: String,
        @Body fileBody: RequestBody
    ): Response<ResponseBody>

    @Multipart
    @POST("api/v1/media/upload")
    suspend fun uploadMediaToCloudinary(
        @Part file: MultipartBody.Part,
        @Part("folderId") folderId: RequestBody? = null,
        @Part("organizationId") organizationId: RequestBody? = null
    ): ApiEnvelope<SingleFileResponseData>

    @POST("api/v1/media/transform")
    suspend fun transformCloudinaryMedia(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiEnvelope<TransformResponseData>

    // --- Files & Dashboard ---
    @GET("api/v1/files/dashboard")
    suspend fun getDashboard(): ApiEnvelope<DashboardData>

    @GET("api/v1/files")
    suspend fun listFiles(
        @Query("folderId") folderId: String? = null,
        @Query("category") category: String? = null,
        @Query("search") search: String? = null,
        @Query("starred") starred: Boolean? = null,
        @Query("organizationId") organizationId: String? = null,
        @Query("sharedWithMe") sharedWithMe: Boolean? = null
    ): ApiEnvelope<FilesResponseData>

    @POST("api/v1/files")
    suspend fun registerFile(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<SingleFileResponseData>

    @PATCH("api/v1/files/{fileId}")
    suspend fun updateFile(
        @Path("fileId") fileId: String,
        @Body body: Map<String, @JvmSuppressWildcards Any?>
    ): ApiEnvelope<SingleFileResponseData>

    @DELETE("api/v1/files/{fileId}")
    suspend fun deleteFile(@Path("fileId") fileId: String): ApiEnvelope<Any>

    @POST("api/v1/files/{fileId}/share")
    suspend fun shareFile(
        @Path("fileId") fileId: String,
        @Body body: Map<String, @JvmSuppressWildcards Any?>
    ): ApiEnvelope<SingleFileResponseData>

    @GET("api/v1/files/{fileId}/download-url")
    suspend fun getFileDownloadUrl(@Path("fileId") fileId: String): ApiEnvelope<DownloadUrlData>

    // --- Folders ---
    @GET("api/v1/folders")
    suspend fun listFolders(
        @Query("parentId") parentId: String? = null,
        @Query("organizationId") organizationId: String? = null
    ): ApiEnvelope<FoldersResponseData>

    @POST("api/v1/folders")
    suspend fun createFolder(@Body body: Map<String, @JvmSuppressWildcards Any?>): ApiEnvelope<SingleFolderResponseData>

    @DELETE("api/v1/folders/{folderId}")
    suspend fun deleteFolder(@Path("folderId") folderId: String): ApiEnvelope<Any>

    // --- Organizations & RBAC ---
    @GET("api/v1/organizations")
    suspend fun listOrganizations(): ApiEnvelope<OrganizationsResponseData>

    @POST("api/v1/organizations")
    suspend fun createOrganization(@Body body: Map<String, String>): ApiEnvelope<SingleOrganizationResponseData>

    @POST("api/v1/organizations/{orgId}/members")
    suspend fun addOrgMember(
        @Path("orgId") orgId: String,
        @Body body: Map<String, String>
    ): ApiEnvelope<SingleOrganizationResponseData>

    @DELETE("api/v1/organizations/{orgId}/members/{memberId}")
    suspend fun removeOrgMember(
        @Path("orgId") orgId: String,
        @Path("memberId") memberId: String
    ): ApiEnvelope<SingleOrganizationResponseData>

    // --- PDF Tools (Cloud Processing) ---
    @POST("api/v1/pdf-tools/compress")
    suspend fun compressPdf(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiEnvelope<JobQueuedData>

    @POST("api/v1/pdf-tools/merge")
    suspend fun mergePdf(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiEnvelope<JobQueuedData>

    @POST("api/v1/pdf-tools/split")
    suspend fun splitPdf(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiEnvelope<JobQueuedData>

    @POST("api/v1/pdf-tools/watermark/text")
    suspend fun watermarkPdf(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiEnvelope<JobQueuedData>

    @POST("api/v1/pdf-tools/page-numbers")
    suspend fun pageNumbersPdf(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiEnvelope<JobQueuedData>

    @POST("api/v1/pdf-tools/rotate")
    suspend fun rotatePdf(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiEnvelope<JobQueuedData>

    @POST("api/v1/pdf-tools/protect")
    suspend fun protectPdf(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiEnvelope<JobQueuedData>

    @POST("api/v1/pdf-tools/unlock")
    suspend fun unlockPdf(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiEnvelope<JobQueuedData>

    @POST("api/v1/pdf-tools/convert/doc-to-pdf")
    suspend fun convertDocToPdf(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiEnvelope<JobQueuedData>

    @POST("api/v1/pdf-tools/convert/pdf-to-doc")
    suspend fun convertPdfToDoc(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiEnvelope<JobQueuedData>

    @POST("api/v1/pdf-tools/convert/pdf-to-ppt")
    suspend fun convertPdfToPpt(@Body body: Map<String, @JvmSuppressWildcards Any>): ApiEnvelope<JobQueuedData>

    @Multipart
    @POST("api/v1/pdf-tools/convert/images-to-pdf")
    suspend fun convertImagesToPdf(
        @Part images: List<MultipartBody.Part>,
        @Part("mergeImagesInOnePdf") mergeImagesInOnePdf: RequestBody
    ): ApiEnvelope<JobQueuedData>

    @GET("api/v1/download/status/{jobId}")
    suspend fun getJobStatus(@Path("jobId") jobId: String): ApiEnvelope<JobStatusData>

    @Streaming
    @GET
    suspend fun downloadStreaming(@Url url: String): Response<ResponseBody>
}
