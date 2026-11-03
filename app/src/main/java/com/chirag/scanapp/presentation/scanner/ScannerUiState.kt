package com.chirag.scanapp.presentation.scanner

import com.chirag.scanapp.core.ui.UiText

data class ScannerUiState(
    /** Paths of finished (cropped + warped) page images, in capture order. */
    val pages: List<String> = emptyList(),
    val isFlashOn: Boolean = false,
)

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
