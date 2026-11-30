package com.kagzio.doc.domain.model

data class Document(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val pageCount: Int,
    val totalSizeBytes: Long,
    val thumbnailPath: String? = null,
    val hashtags: List<String> = emptyList(),
    val documentType: DocumentType = DocumentType.SCANNED,
    /** The id of the folder this document is filed under, or null if uncategorized. */
    val folderId: String? = null,
    /** Whether this document has been marked as a favourite by the user. */
    val isFavourite: Boolean = false,
)
