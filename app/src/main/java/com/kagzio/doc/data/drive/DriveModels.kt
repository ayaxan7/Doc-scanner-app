package com.kagzio.doc.data.drive

import com.google.gson.annotations.SerializedName

const val KAGZIO_DRIVE_SCHEMA_VERSION = 1

data class DriveFileDto(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String = "",
    @SerializedName("mimeType") val mimeType: String = "",
    @SerializedName("parents") val parents: List<String>? = null,
    @SerializedName("trashed") val trashed: Boolean = false,
    @SerializedName("modifiedTime") val modifiedTime: String? = null,
    @SerializedName("size") val size: String? = null,
    @SerializedName("md5Checksum") val md5Checksum: String? = null,
    @SerializedName("appProperties") val appProperties: Map<String, String>? = null,
)

data class DriveFileListDto(
    @SerializedName("files") val files: List<DriveFileDto> = emptyList(),
    @SerializedName("nextPageToken") val nextPageToken: String? = null,
)

data class DriveAssetRefV1(
    @SerializedName("role") val role: String, // "page", "pdf", "source", "thumbnail"
    @SerializedName("orderIndex") val orderIndex: Int = 0,
    @SerializedName("fileName") val fileName: String,
    @SerializedName("mimeType") val mimeType: String,
    @SerializedName("driveFileId") val driveFileId: String,
    @SerializedName("sha256") val sha256: String,
    @SerializedName("sizeBytes") val sizeBytes: Long,
)

data class DriveFolderRecordV1(
    @SerializedName("schemaVersion") val schemaVersion: Int = KAGZIO_DRIVE_SCHEMA_VERSION,
    @SerializedName("syncId") val syncId: String,
    @SerializedName("localFolderId") val localFolderId: String,
    @SerializedName("driveFolderId") val driveFolderId: String? = null,
    @SerializedName("label") val label: String,
    @SerializedName("description") val description: String = "",
    @SerializedName("color") val color: Long = 0xFF1E40AF,
    @SerializedName("isSeed") val isSeed: Boolean = false,
    @SerializedName("createdAt") val createdAt: Long = 0L,
    @SerializedName("updatedAt") val updatedAt: Long = 0L,
    @SerializedName("deletedAt") val deletedAt: Long? = null,
)

data class DriveDocumentRecordV1(
    @SerializedName("schemaVersion") val schemaVersion: Int = KAGZIO_DRIVE_SCHEMA_VERSION,
    @SerializedName("syncId") val syncId: String,
    @SerializedName("localDocumentId") val localDocumentId: Long = 0L,
    @SerializedName("kagzioUserId") val kagzioUserId: String,
    @SerializedName("googleAccountId") val googleAccountId: String,
    @SerializedName("title") val title: String,
    @SerializedName("originalFileName") val originalFileName: String,
    @SerializedName("documentType") val documentType: Int,
    @SerializedName("pageCount") val pageCount: Int,
    @SerializedName("folderSyncId") val folderSyncId: String? = null,
    @SerializedName("folderId") val folderId: String? = null,
    @SerializedName("isFavourite") val isFavourite: Boolean = false,
    @SerializedName("createdAt") val createdAt: Long,
    @SerializedName("updatedAt") val updatedAt: Long,
    @SerializedName("summary") val summary: String? = null,
    @SerializedName("keyPoints") val keyPoints: List<String>? = null,
    @SerializedName("hashtags") val hashtags: List<String>? = null,
    @SerializedName("assets") val assets: List<DriveAssetRefV1> = emptyList(),
    @SerializedName("deletedAt") val deletedAt: Long? = null,
)

data class KagzioDriveIndexV1(
    @SerializedName("schemaVersion") val schemaVersion: Int = KAGZIO_DRIVE_SCHEMA_VERSION,
    @SerializedName("kagzioUserId") val kagzioUserId: String,
    @SerializedName("googleAccountId") val googleAccountId: String,
    @SerializedName("updatedAt") val updatedAt: Long = System.currentTimeMillis(),
    @SerializedName("folders") val folders: List<DriveFolderRecordV1> = emptyList(),
    @SerializedName("documents") val documents: List<DriveDocumentRecordV1> = emptyList(),
)
