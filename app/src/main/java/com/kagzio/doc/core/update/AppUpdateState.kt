package com.kagzio.doc.core.update

/**
 * Reactive UI state exposed by [AppUpdateManager] so composables can react lifecycle-aware.
 * No simulated values: every transition is driven by the actual Play Core install state.
 */
sealed class AppUpdateUiState {
    object Idle : AppUpdateUiState()
    object Checking : AppUpdateUiState()
    object NoUpdate : AppUpdateUiState()
    object UpdateAvailable : AppUpdateUiState()
    data class Downloading(val progress: Float) : AppUpdateUiState()
    object Downloaded : AppUpdateUiState()
    data class Error(val message: String) : AppUpdateUiState()
}
