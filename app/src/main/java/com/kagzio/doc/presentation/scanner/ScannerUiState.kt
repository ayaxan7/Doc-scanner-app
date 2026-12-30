package com.kagzio.doc.presentation.scanner

import com.kagzio.doc.core.ui.UiText

data class ScannerUiState(
    /** Raw captures in review order; replaced with cropped outputs only on Continue. */
    val pages: List<String> = emptyList(),
    val isFlashOn: Boolean = false,
    val reviewing: Boolean = false,
    val retakeTarget: String? = null,
    val retakePages: List<String> = emptyList(),
    val reviewIndex: Int = 0,
    val crops: Map<String, com.kagzio.doc.domain.model.AnalysedCapture> = emptyMap(),
    val unreadablePages: Set<String> = emptySet(),
    val processing: Boolean = false,
    val error: String? = null,
) {
    val cameraPages: List<String> get() = if (retakeTarget != null) retakePages else pages
}

sealed interface ScannerEvent {

    /** The scan session was committed and produced [pagePaths]. When [existingDocumentId] is
     * non-null the pages should be appended to that existing document; otherwise a new
     * unsaved document is opened with them. */
    data class Saved(
        val existingDocumentId: Long?,
        val pagePaths: List<String>,
    ) : ScannerEvent

    data class Failed(val message: UiText) : ScannerEvent
}
