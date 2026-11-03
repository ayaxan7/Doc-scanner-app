package com.chirag.scanapp.presentation.scanner

import com.chirag.scanapp.core.ui.UiText

data class ScannerUiState(
    /** Paths of finished (cropped + warped) page images, in capture order. */
    val pages: List<String> = emptyList(),
    val isFlashOn: Boolean = false,
)

sealed interface ScannerEvent {

    /** The scan session was committed (cached); the document is written to Room on Save. */
    object Saved : ScannerEvent

    data class Failed(val message: UiText) : ScannerEvent
}
