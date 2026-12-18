package com.kagzio.doc.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kagzio.doc.domain.model.DocumentType

/**
 * Room entity representing a soft-deleted document stored in the Trash bin.
 * Retains all metadata and file paths so the document can be restored to its
 * original folder or permanently purged after 30 days.
 */
@Entity(tableName = "trash_documents")
data class TrashDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "original_document_id") val originalDocumentId: Long,
    val title: String,
    val createdAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long,
    val pageCount: Int,
    val pagePaths: List<String>,
    @ColumnInfo(name = "pdf_path") val pdfPath: String? = null,
    val summary: String? = null,
    val keyPoints: List<String>? = null,
    val hashtags: List<String>? = null,
    @ColumnInfo(name = "document_type") val documentType: Int = DocumentType.SCANNED.storedValue,
    @ColumnInfo(name = "source_path") val sourcePath: String? = null,
    @ColumnInfo(name = "thumbnail_path") val thumbnailPath: String? = null,
    @ColumnInfo(name = "folder_id") val folderId: String? = null,
    @ColumnInfo(name = "owner_user_id", defaultValue = "") val ownerUserId: String = "",
    @ColumnInfo(name = "sync_id", defaultValue = "''") val syncId: String = "",
    @ColumnInfo(name = "drive_file_id") val driveFileId: String? = null,
)
