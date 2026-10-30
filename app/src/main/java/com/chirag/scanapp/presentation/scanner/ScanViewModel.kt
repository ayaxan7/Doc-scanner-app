package com.chirag.scanapp.presentation.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.fold
import com.chirag.scanapp.core.ui.UiText
import com.chirag.scanapp.domain.model.AnalysedCapture
import com.chirag.scanapp.domain.model.Quad
import com.chirag.scanapp.domain.usecase.AnalyseCaptureUseCase
import com.chirag.scanapp.domain.usecase.ProcessCaptureUseCase
import com.chirag.scanapp.domain.usecase.SaveScanSessionUseCase
import com.chirag.scanapp.domain.usecase.ScanSessionUseCase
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
    private val saveScanSession: SaveScanSessionUseCase,
    private val analyseCaptureUseCase: AnalyseCaptureUseCase,
    private val processCaptureUseCase: ProcessCaptureUseCase,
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

    fun resetSession() {
        viewModelScope.launch {
            scanSession.discard()
            _uiState.value = ScannerUiState()
        }
    }

    fun saveSession() {
        val pages = _uiState.value.pages
        if (pages.isEmpty()) return
        viewModelScope.launch {
            saveScanSession(pages).fold(
                onSuccess = { documentId ->
                    _uiState.value = ScannerUiState()
                    _events.send(ScannerEvent.Saved(documentId))
                },
                onFailure = { error ->
                    _events.send(
                        ScannerEvent.Failed(
                            UiText.Literal(error.message ?: "Could not save the scan"),
                        ),
                    )
                },
            )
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
