package com.kagzio.doc.presentation.document

import com.kagzio.doc.core.legacy.XlsDocument
import com.kagzio.doc.core.xlsx.XlsxDocument
import com.kagzio.doc.core.ui.UiText
import com.kagzio.doc.domain.model.DocumentType

data class DocumentUiState(
    val documentId: Long = 0L,
    val isAnalysing: Boolean = true,
    val isPreparing: Boolean = true,
    val wordPreviewPath: String? = null,
    val previewError: String? = null,
    val title: String = "",
    val pagePaths: List<String> = emptyList(),
    val summary: String = "",
    val keyPoints: List<String> = emptyList(),
    val hashtags: List<String> = emptyList(),
    val isExporting: Boolean = false,
    /** Original image path per page index, used when re-entering crop mode. Session-only (not persisted). */
    val originalPagePaths: Map<Int, String> = emptyMap(),
    /** Set when analysis failed and the user can still inspect the pages. */
    val analysisError: UiText? = null,
    /** The kind of document; drives which editor is shown. */
    val documentType: DocumentType = DocumentType.SCANNED,
    /** For CSV documents, the path of the stored source file. */
    val sourcePath: String? = null,
    /** Path of a rendered thumbnail preview image for CSV/XLSX documents. */
    val thumbnailPath: String? = null,
    /** The id of the folder this document is filed under, or null if uncategorized. */
    val folderId: String? = null,
    /** The raw CSV text being edited in-session. Null for scanned documents. */
    val csvText: String? = null,
    /** True when the in-session CSV edits have not been downloaded/saved yet. */
    val csvDirty: Boolean = false,
    /** The parsed first-sheet XLSX document being edited in-session. Null for scanned documents. */
    val xlsxDocument: XlsxDocument? = null,
    /** True when the in-session XLSX edits have not been downloaded/saved yet. */
    val xlsxDirty: Boolean = false,
    /** The extracted DOCX text being viewed in-session. Null for scanned documents. */
    val docxDocument: String? = null,
    /** The extracted DOC text being viewed in-session. Null for scanned documents. */
    val docDocument: String? = null,
    /** The parsed first-sheet XLS document being viewed in-session. Null for scanned documents. */
    val xlsDocument: XlsDocument? = null,
) {
    val hasAnalysis: Boolean get() = summary.isNotBlank() || keyPoints.isNotEmpty()

    /** Tab index inside the review pager. */
    val pageCount: Int get() = 2

    val isCsv: Boolean get() = documentType == DocumentType.CSV
    val isXlsx: Boolean get() = documentType == DocumentType.XLSX
    val isDocx: Boolean get() = documentType == DocumentType.DOCX
    val isDoc: Boolean get() = documentType == DocumentType.DOC
    val isXls: Boolean get() = documentType == DocumentType.XLS
}

sealed interface DocumentEvent {

    data class Saved(val fileName: String) : DocumentEvent

    data class Downloaded(val fileName: String, val uri: String, val mimeType: String = "application/pdf") : DocumentEvent

    data class ShareReady(val uri: String, val fileName: String) : DocumentEvent

    data class Deleted(val documentId: Long) : DocumentEvent

    data class Failed(val message: UiText) : DocumentEvent
}
