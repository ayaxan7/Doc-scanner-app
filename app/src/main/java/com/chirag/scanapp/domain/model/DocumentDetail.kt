package com.chirag.scanapp.domain.model

/**
 * Everything the review screen needs: the stored pages plus whatever analysis
 * has been persisted for them. [analysis] is null until the AI has run.
 */
data class DocumentDetail(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val pagePaths: List<String>,
    val analysis: DocumentAnalysis? = null,
    /** The kind of document this is; drives which editor is shown. */
    val documentType: DocumentType = DocumentType.SCANNED,
    /** For non-image documents (e.g. CSV), the path of the stored source file. */
    val sourcePath: String? = null,
    /** Path of a rendered thumbnail preview image for CSV/XLSX documents. */
    val thumbnailPath: String? = null,
    /** The id of the folder this document is filed under, or null if uncategorized. */
    val folderId: String? = null,
)
