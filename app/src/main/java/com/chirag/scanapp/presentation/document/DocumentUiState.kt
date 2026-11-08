package com.chirag.scanapp.presentation.document

import com.chirag.scanapp.core.ui.UiText
import com.chirag.scanapp.domain.model.PageFilter

data class DocumentUiState(
    val documentId: Long = 0L,
    val isAnalysing: Boolean = true,
    val title: String = "",
    val pagePaths: List<String> = emptyList(),
    val summary: String = "",
    val keyPoints: List<String> = emptyList(),
    val hashtags: List<String> = emptyList(),
    val isExporting: Boolean = false,
    /** Original image path per page index, used when re-entering crop mode. Session-only (not persisted). */
    val originalPagePaths: Map<Int, String> = emptyMap(),
    /** Active filter per page index. Session-only. */
    val pageFilters: Map<Int, PageFilter> = emptyMap(),
    /** Set when analysis failed and the user can still inspect the pages. */
    val analysisError: UiText? = null,
) {
    val hasAnalysis: Boolean get() = summary.isNotBlank() || keyPoints.isNotEmpty()

    /** Tab index inside the review pager. */
    val pageCount: Int get() = 2
}

sealed interface DocumentEvent {

    data class Saved(val fileName: String) : DocumentEvent

    data class Downloaded(val fileName: String, val uri: String) : DocumentEvent

    data class ShareReady(val uri: String, val fileName: String) : DocumentEvent

    data class Deleted(val documentId: Long) : DocumentEvent

    data class Failed(val message: UiText) : DocumentEvent
}
