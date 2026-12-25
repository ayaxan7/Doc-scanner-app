package com.kagzio.doc.presentation.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.domain.model.AnalysedCapture
import com.kagzio.doc.domain.model.Quad
import com.kagzio.doc.domain.usecase.AnalyseCaptureUseCase
import com.kagzio.doc.domain.usecase.ProcessCaptureUseCase
import com.kagzio.doc.domain.usecase.ScanSessionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val scanSession: ScanSessionUseCase,
    private val analyseCaptureUseCase: AnalyseCaptureUseCase,
    private val processCaptureUseCase: ProcessCaptureUseCase,
    private val pendingScanPages: PendingScanPagesHolder? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private val _events = Channel<ScannerEvent>(Channel.BUFFERED)
    val events: Flow<ScannerEvent> = _events.receiveAsFlow()

    fun toggleFlash() {
        _uiState.update { it.copy(isFlashOn = !it.isFlashOn) }
    }

    /** Destination file for the next raw camera capture. */
    fun newCaptureFile(): String = scanSession.newCaptureFile()

    /** Destination file for the next finished page. */
    fun newPageFile(): String = scanSession.newPageFile()

    fun onPageCropped(warpedPath: String) {
        val pages = scanSession.addPage(warpedPath)
        _uiState.update { it.copy(pages = pages) }
    }

    fun onPageCaptured(path: String) {
        scanSession.addPage(path)
        _uiState.update { it.copy(pages = it.pages + path) }
    }

    fun removeCapturedPage(path: String) {
        _uiState.update { it.copy(pages = it.pages.filterNot { page -> page == path }) }
    }

    /** Clears the current scan state and session files so new scans start clean. */
    fun clearSession() {
        _uiState.value = ScannerUiState()
        viewModelScope.launch {
            scanSession.commitSession()
        }
    }

    fun resetSession() {
        viewModelScope.launch {
            scanSession.discard()
            _uiState.value = ScannerUiState()
        }
    }

    fun saveSession() {
        val pages = _uiState.value.pages
        if (pages.isEmpty()) return
        val targetDocumentId = pendingScanPages?.appendToDocumentId?.value
        // Keep appendToDocumentId until DocumentScreen consumes the pending pages.
        viewModelScope.launch {
            pendingScanPages?.paths?.value = pages.toList()
            _uiState.value = ScannerUiState()
            scanSession.commitSession()
            _events.send(ScannerEvent.Saved(targetDocumentId, pages.toList()))
        }
    }

    suspend fun analyseCapture(sourcePath: String): AppResult<AnalysedCapture> =
        analyseCaptureUseCase(sourcePath)

    suspend fun processCapture(
        sourcePath: String,
        quad: Quad,
        outputPath: String,
    ): AppResult<String> = processCaptureUseCase(sourcePath, quad, outputPath)
}
