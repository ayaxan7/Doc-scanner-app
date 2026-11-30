package com.kagzio.doc.domain.model

/**
 * Domain model for a document currently residing in the Trash bin.
 * Items remain in Trash for up to 30 days before permanent deletion.
 */
data class TrashDocument(
    val id: Long,
    val originalDocumentId: Long,
    val title: String,
    val createdAt: Long,
    val deletedAt: Long,
    val pageCount: Int,
    val totalSizeBytes: Long,
    val thumbnailPath: String?,
    val hashtags: List<String>,
    val documentType: DocumentType,
    val folderId: String?,
)
