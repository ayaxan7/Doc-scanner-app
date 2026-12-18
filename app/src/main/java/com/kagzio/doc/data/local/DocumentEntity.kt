package com.kagzio.doc.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kagzio.doc.domain.model.DocumentType

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long,
    val pageCount: Int,
    val pagePaths: List<String>,
    /** Path of a saved PDF rendition of this document, stored in app storage. */
    @ColumnInfo(name = "pdf_path") val pdfPath: String? = null,
    /** AI results; null until the document has been analysed. */
    val summary: String? = null,
    val keyPoints: List<String>? = null,
    val hashtags: List<String>? = null,
    /** How the document's contents are stored/presented; defaults to SCANNED for old rows. */
    @ColumnInfo(name = "document_type") val documentType: Int = DocumentType.SCANNED.storedValue,
    /** For non-image documents (e.g. CSV), the path of the stored source file. */
    @ColumnInfo(name = "source_path") val sourcePath: String? = null,
    /** Path of a rendered thumbnail preview image for CSV/XLSX documents. */
    @ColumnInfo(name = "thumbnail_path") val thumbnailPath: String? = null,
    /** The id of the folder this document is filed under, or null if uncategorized. */
    @ColumnInfo(name = "folder_id") val folderId: String? = null,
    /** Whether this document has been marked as a favourite by the user. */
    @ColumnInfo(name = "is_favourite") val isFavourite: Boolean = false,
    @ColumnInfo(name = "sync_id", defaultValue = "''") val syncId: String = java.util.UUID.randomUUID().toString(),
    @ColumnInfo(name = "sync_revision", defaultValue = "0") val syncRevision: Long = 0,
    @ColumnInfo(name = "sync_fingerprint") val syncFingerprint: String? = null,
    @ColumnInfo(name = "original_file_name", defaultValue = "") val originalFileName: String = "",
    @ColumnInfo(name = "owner_user_id", defaultValue = "") val ownerUserId: String = "",
    @ColumnInfo(name = "updated_at", defaultValue = "0") val updatedAt: Long = createdAt,
    @ColumnInfo(name = "drive_file_id") val driveFileId: String? = null,
    @ColumnInfo(name = "drive_metadata_version", defaultValue = "1") val driveMetadataVersion: Int = 1,
)
