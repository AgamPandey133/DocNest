package com.docnest.app.data.model

import com.google.gson.annotations.SerializedName

data class ApiEnvelope<T>(
    val statusCode: Int = 200,
    val data: T? = null,
    val message: String? = null,
    val success: Boolean = true
)

data class UserProfileDto(
    val phone: String? = null,
    val company: String? = null,
    val jobTitle: String? = null,
    val avatar: String? = null,
    val bio: String? = null
)

data class UserUsageDto(
    val dailyOperations: Int = 0,
    val monthlyOperations: Int = 0,
    val totalOperations: Int = 0,
    val totalFilesProcessed: Int = 0,
    val totalDataProcessed: Double = 0.0
)

data class UserDto(
    @SerializedName("_id") val id: String = "",
    val fullName: String = "",
    val email: String = "",
    val plan: String = "FREE",
    val isEmailVerified: Boolean = false,
    val loginType: List<String> = emptyList(),
    val profile: UserProfileDto? = null,
    val usage: UserUsageDto? = null
)

data class AuthData(
    val loggedInUser: UserDto? = null,
    val user: UserDto? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val registrationToken: String? = null
)

data class ShareEntryDto(
    val userId: String? = null,
    val email: String = "",
    val permission: String = "VIEW"
)

data class FileItemDto(
    @SerializedName("_id") val id: String = "",
    val name: String = "",
    val originalName: String = "",
    val mimeType: String = "application/octet-stream",
    val size: Long = 0L,
    val category: String = "OTHER",
    val storageProvider: String = "S3",
    val s3Key: String? = null,
    val cloudinaryUrl: String? = null,
    val cloudinaryPublicId: String? = null,
    val thumbnailUrl: String? = null,
    val folderId: String? = null,
    val ownerId: String = "",
    val organizationId: String? = null,
    val tags: List<String> = emptyList(),
    val isStarred: Boolean = false,
    val sharedWith: List<ShareEntryDto> = emptyList(),
    val isPublicLink: Boolean = false,
    val shareLinkToken: String? = null,
    val lastOperation: String? = "UPLOAD",
    val jobId: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

data class FilesResponseData(
    val files: List<FileItemDto> = emptyList()
)

data class SingleFileResponseData(
    val file: FileItemDto? = null
)

data class FolderDto(
    @SerializedName("_id") val id: String = "",
    val name: String = "",
    val color: String = "#2563EB",
    val category: String = "ALL",
    val parentId: String? = null,
    val organizationId: String? = null,
    val createdAt: String? = null
)

data class FoldersResponseData(
    val folders: List<FolderDto> = emptyList()
)

data class SingleFolderResponseData(
    val folder: FolderDto? = null
)

data class OrgMemberDto(
    @SerializedName("_id") val id: String = "",
    val userId: String? = null,
    val email: String = "",
    val fullName: String = "",
    val role: String = "VIEWER"
)

data class OrganizationDto(
    @SerializedName("_id") val id: String = "",
    val name: String = "",
    val description: String = "",
    val ownerId: String = "",
    val myRole: String = "VIEWER",
    val members: List<OrgMemberDto> = emptyList()
)

data class OrganizationsResponseData(
    val organizations: List<OrganizationDto> = emptyList()
)

data class SingleOrganizationResponseData(
    val organization: OrganizationDto? = null
)

data class StorageStatsDto(
    val usedBytes: Long = 0L,
    val quotaBytes: Long = 1073741824L,
    val totalFiles: Int = 0,
    val categoryBreakdown: Map<String, Int> = emptyMap()
)

data class UploadHistoryDto(
    @SerializedName("_id") val id: String = "",
    val fileName: String = "",
    val fileSize: Long = 0L,
    val mimeType: String = "",
    val operation: String = "UPLOAD",
    val status: String = "COMPLETED",
    val storageProvider: String = "S3",
    val jobId: String? = null,
    val s3Key: String? = null,
    val createdAt: String? = null
)

data class DashboardData(
    val user: UserDto? = null,
    val storage: StorageStatsDto = StorageStatsDto(),
    val recentFiles: List<FileItemDto> = emptyList(),
    val uploadHistory: List<UploadHistoryDto> = emptyList()
)

data class PresignResponse(
    val success: Boolean = true,
    val key: String = "",
    val url: String = "",
    val expiresIn: Int = 300
)

data class DownloadUrlData(
    val url: String = "",
    val fileName: String = "",
    val mimeType: String = "application/octet-stream"
)

data class JobQueuedData(
    val jobId: String = "",
    val message: String? = null,
    val statusUrl: String? = null,
    val downloadUrl: String? = null,
    val operation: String? = null
)

data class JobStatusData(
    val jobId: String = "",
    val status: String = "queued",
    val progress: Int = 0,
    val message: String? = null,
    val error: String? = null
)

data class TransformResponseData(
    val transformedUrl: String = ""
)
