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
        _uiState.update {
            if (it.retakeTarget != null) it.copy(retakePages = it.retakePages + path)
            else it.copy(pages = it.pages + path)
        }
    }

    fun removeCapturedPage(path: String) {
        _uiState.update {
            if (it.processing) it
            else if (it.retakeTarget != null) it.copy(retakePages = it.retakePages - path)
            else {
                val pages = it.pages - path
                it.copy(pages = pages, crops = it.crops - path, unreadablePages = it.unreadablePages - path,
                    reviewing = pages.isNotEmpty() && it.reviewing,
                    reviewIndex = it.reviewIndex.coerceAtMost((pages.size - 1).coerceAtLeast(0)))
            }
        }
    }

    val isAppending: Boolean get() = pendingScanPages?.appendToDocumentId?.value != null

    fun openReview() {
        _uiState.update { state ->
            if (state.cameraPages.isEmpty() || state.processing) state
            else if (state.retakeTarget != null) {
                val index = state.pages.indexOf(state.retakeTarget)
                if (index < 0) state else state.copy(
                    pages = state.pages.take(index) + state.retakePages + state.pages.drop(index + 1),
                    crops = state.crops - state.retakeTarget,
                    unreadablePages = state.unreadablePages - state.retakeTarget,
                    retakeTarget = null, retakePages = emptyList(), reviewing = true, reviewIndex = index,
                    error = null)
            } else state.copy(reviewing = true, error = null)
        }
    }

    fun selectReviewPage(index: Int) {
        _uiState.update { it.copy(reviewIndex = index) }
    }

    fun startRetake(path: String) {
        _uiState.update {
            if (it.processing || path !in it.pages) it
            else it.copy(retakeTarget = path, retakePages = emptyList(), reviewing = false, error = null)
        }
    }

    fun cancelRetake() {
        val abandoned = _uiState.value.retakePages
        _uiState.update { it.copy(retakeTarget = null, retakePages = emptyList(), reviewing = true) }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { abandoned.forEach { java.io.File(it).delete() } }
    }

    suspend fun prepareCrop(path: String) {
        if (path in _uiState.value.crops) return
        when (val result = analyseCapture(path)) {
            is AppResult.Success -> _uiState.update {
                if (path !in it.pages || path in it.crops) it
                else it.copy(crops = it.crops + (path to result.value.copy(
                    quad = result.value.quad ?: Quad.fullFrame(1f, 1f))), unreadablePages = it.unreadablePages - path)
            }
            is AppResult.Failure -> _uiState.update {
                if (path !in it.pages) it else it.copy(unreadablePages = it.unreadablePages + path)
            }
        }
    }

    fun updateCrop(path: String, quad: Quad) {
        _uiState.update {
            val crop = it.crops[path]
            if (crop == null || it.processing) it else it.copy(crops = it.crops + (path to crop.copy(quad = quad)))
        }
    }

    /** Apply atomically: a failed page keeps all raw captures and crop selections for retry. */
    fun applyAllCrops() {
        val state = _uiState.value
        if (state.processing || state.pages.isEmpty() || !state.reviewing) return
        _uiState.update { it.copy(processing = true, error = null) }
        viewModelScope.launch {
            val outputs = mutableListOf<String>()
            try {
                for (path in state.pages) {
                    prepareCrop(path)
                    val quad = _uiState.value.crops[path]?.quad
                        ?: error("Could not open page ${state.pages.indexOf(path) + 1}. Please retake or delete it.")
                    val output = newPageFile()
                    outputs += output
                    when (val result = processCapture(path, quad, output)) {
                        is AppResult.Success -> {
                            outputs[outputs.lastIndex] = result.value
                            scanSession.addPage(result.value)
                        }
                        is AppResult.Failure -> error("Could not crop page ${state.pages.indexOf(path) + 1}. Please try again.")
                    }
                }
                publishPages(outputs.toList())
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    outputs.forEach { java.io.File(it).delete() }
                }
                _uiState.update { it.copy(processing = false, error = error.message ?: "Could not crop these pages.") }
            }
        }
    }

    fun discardBatch(onDiscarded: () -> Unit) {
        if (_uiState.value.processing) return
        _uiState.update { it.copy(processing = true) }
        viewModelScope.launch {
            scanSession.discard()
            pendingScanPages?.clear()
            _uiState.value = ScannerUiState()
            onDiscarded()
        }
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
        viewModelScope.launch { publishPages(pages.toList()) }
    }

    private suspend fun publishPages(pages: List<String>) {
        val targetDocumentId = pendingScanPages?.appendToDocumentId?.value
        scanSession.commitSession()
        // Keep the append destination until the existing edit screen consumes these pages.
        pendingScanPages?.paths?.value = pages
        _uiState.value = ScannerUiState()
        _events.send(ScannerEvent.Saved(targetDocumentId, pages))
    }

    suspend fun analyseCapture(sourcePath: String): AppResult<AnalysedCapture> =
        analyseCaptureUseCase(sourcePath)

    suspend fun processCapture(
        sourcePath: String,
        quad: Quad,
        outputPath: String,
    ): AppResult<String> = processCaptureUseCase(sourcePath, quad, outputPath)
}
