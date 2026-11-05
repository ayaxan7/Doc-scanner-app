package com.chirag.scanapp.presentation.document

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.ui.UiText
import com.chirag.scanapp.domain.model.DocumentDetail
import com.chirag.scanapp.domain.model.ExportTarget
import com.chirag.scanapp.domain.repository.DocumentRepository
import com.chirag.scanapp.domain.repository.ScanSessionRepository
import com.chirag.scanapp.domain.usecase.AnalyseDocumentUseCase
import com.chirag.scanapp.domain.usecase.ExportDocumentPdfUseCase
import com.chirag.scanapp.domain.usecase.GetDocumentDetailUseCase
import com.chirag.scanapp.domain.usecase.SaveDocumentAnalysisUseCase
import com.chirag.scanapp.domain.usecase.SaveDocumentPdfUseCase
import com.chirag.scanapp.domain.usecase.ProcessCaptureUseCase
import com.chirag.scanapp.domain.usecase.RotatePageUseCase
import com.chirag.scanapp.domain.model.Quad
import com.chirag.scanapp.presentation.navigation.Routes
import com.chirag.scanapp.presentation.scanner.PendingScanPagesHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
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
class DocumentViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getDocumentDetail: GetDocumentDetailUseCase,
    private val analyseDocument: AnalyseDocumentUseCase,
    private val saveDocumentAnalysis: SaveDocumentAnalysisUseCase,
    private val exportDocumentPdf: ExportDocumentPdfUseCase,
    private val processCapture: ProcessCaptureUseCase? = null,
    private val rotatePage: RotatePageUseCase? = null,
    private val saveDocumentPdf: SaveDocumentPdfUseCase? = null,
    private val documentRepository: DocumentRepository? = null,
    private val scanSessionRepository: ScanSessionRepository? = null,
    private val pendingScanPages: PendingScanPagesHolder? = null,
) : ViewModel() {

    private val documentId: Long = savedStateHandle.get<Long>(Routes.ARG_DOCUMENT_ID)
        ?: savedStateHandle.get<String>(Routes.ARG_DOCUMENT_ID)?.toLongOrNull()
        ?: 0L

    /** True once a Room record exists for this document (i.e. the user tapped Save). */
    private var isSaved = documentId > 0

    /** The Room ID used for persistence. Starts as the route arg; updated after auto-save. */
    private var currentDocumentId: Long = documentId

    private val _uiState = MutableStateFlow(DocumentUiState(documentId = documentId))
    val uiState: StateFlow<DocumentUiState> = _uiState.asStateFlow()

    private val _events = Channel<DocumentEvent>(Channel.BUFFERED)
    val events: Flow<DocumentEvent> = _events.receiveAsFlow()

    private var document: DocumentDetail? = null

    init {
        loadAndAnalyse()
    }

    fun retry() = loadAndAnalyse()

    fun download() = export(ExportTarget.Downloads)

    fun share() = export(ExportTarget.Share)

    /** Persists the current document (possibly cropped) to Room and renders it as a PDF. */
    fun savePdf() {
        val loaded = document ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                val targetId = when {
                    isSaved -> currentDocumentId
                    else -> {
                        scanSessionRepository?.commitSession()
                        documentRepository?.saveDocument(loaded.title, loaded.createdAt, loaded.pagePaths) ?: return@launch
                    }
                }
                if (!isSaved) isSaved = true
                when (val result = saveDocumentPdf?.invoke(loaded.copy(id = targetId))) {
                    is AppResult.Success -> {
                        documentRepository?.updateDocumentPdf(targetId, result.value.uri.removePrefix("file://"))
                        _events.send(DocumentEvent.Saved(result.value.fileName))
                        _uiState.update { it.copy(pagePaths = loaded.pagePaths) }
                    }
                    is AppResult.Failure -> _events.send(DocumentEvent.Failed(errorText(result.error)))
                    null -> {}
                }
            } finally {
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    fun onToolClick(tool: String) {
        // Edit tools (add, rotate, filter, add sign) are placeholders for future passes.
    }

    private fun loadAndAnalyse() {
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalysing = true, analysisError = null) }
            val loaded = when {
                documentId > 0 -> {
                    when (val result = getDocumentDetail(documentId)) {
                        is AppResult.Failure -> {
                            val message = errorText(result.error)
                            _uiState.update { it.copy(isAnalysing = false, analysisError = message) }
                            _events.send(DocumentEvent.Failed(message))
                            return@launch
                        }
                        is AppResult.Success -> result.value
                    }
                }
                else -> {
                    // Unsaved document built from the pages carried by the scan session.
                    val pages = pendingScanPages?.paths?.value ?: emptyList()
                    pendingScanPages?.clear()
                    DocumentDetail(
                        id = 0L,
                        title = "Scanned document",
                        createdAt = System.currentTimeMillis(),
                        pagePaths = pages,
                        analysis = null,
                    )
                }
            }
            document = loaded
            // Auto-persist new unsaved documents to Room immediately (no Save button needed)
            if (documentId == 0L) {
                scanSessionRepository?.commitSession()
                val newId = documentRepository?.saveDocument(loaded.title, loaded.createdAt, loaded.pagePaths) ?: return@launch
                currentDocumentId = newId
                isSaved = true
            }
            _uiState.update {
                it.copy(
                    title = loaded.title,
                    pagePaths = loaded.pagePaths,
                    summary = loaded.analysis?.summary.orEmpty(),
                    keyPoints = loaded.analysis?.keyPoints.orEmpty(),
                    hashtags = loaded.analysis?.hashtags.orEmpty(),
                )
            }
            analysePages(loaded)
        }
    }

    private suspend fun analysePages(loaded: DocumentDetail) {
        if (loaded.analysis != null) {
            _uiState.update { it.copy(isAnalysing = false) }
            return
        }
        when (val result = analyseDocument(loaded.pagePaths)) {
            is AppResult.Failure ->
                _uiState.update {
                    it.copy(isAnalysing = false, analysisError = errorText(result.error))
                }

            is AppResult.Success -> {
                val analysis = result.value
                saveDocumentAnalysis(currentDocumentId, analysis)
                val title = analysis.title.ifBlank { loaded.title }
                document = loaded.copy(title = title, analysis = analysis)
                _uiState.update {
                    it.copy(
                        isAnalysing = false,
                        title = title,
                        summary = analysis.summary,
                        keyPoints = analysis.keyPoints,
                        hashtags = analysis.hashtags,
                        analysisError = null,
                    )
                }
            }
        }
    }

    fun cropPage(pageIndex: Int, quad: List<androidx.compose.ui.geometry.Offset>, onDone: (String) -> Unit = {}) {
        val loaded = document ?: return
        val paths = loaded.pagePaths
        if (pageIndex < 0 || pageIndex >= paths.size) return
        val path = paths[pageIndex]
        viewModelScope.launch {
            val output = File(path).parentFile?.resolve("cropped-${System.currentTimeMillis()}.jpg") ?: return@launch
            val q = Quad.fromList(quad.map { Quad.Point(it.x, it.y) })
            when (val result = processCapture?.invoke(path, q, output.absolutePath)) {
                is AppResult.Success -> {
                    val updated = paths.toMutableList()
                    updated[pageIndex] = result.value
                    document = loaded.copy(pagePaths = updated)
                    _uiState.update { it.copy(pagePaths = updated) }
                    documentRepository?.updateDocument(currentDocumentId, loaded.title, updated.size, updated)
                    onDone(result.value)
                }
                else -> {}
            }
        }
    }

    /** Rotates the page at [pageIndex] 90° clockwise and replaces its path in the document. */
    fun rotatePage(pageIndex: Int) {
        val loaded = document ?: return
        val paths = loaded.pagePaths
        if (pageIndex < 0 || pageIndex >= paths.size) return
        val path = paths[pageIndex]
        viewModelScope.launch {
            val output = File(path).parentFile?.resolve("rotated-${System.currentTimeMillis()}.jpg") ?: return@launch
            when (val result = rotatePage?.invoke(path, 90, output.absolutePath)) {
                is AppResult.Success -> {
                    val updated = paths.toMutableList()
                    updated[pageIndex] = result.value
                    document = loaded.copy(pagePaths = updated)
                    _uiState.update { it.copy(pagePaths = updated) }
                    documentRepository?.updateDocument(currentDocumentId, loaded.title, updated.size, updated)
                }
                else -> {}
            }
        }
    }

    /** Appends scanned pages to the current document and persists to Room. */
    fun appendPages(pagePaths: List<String>) {
        if (pagePaths.isEmpty()) return
        val loaded = document ?: return
        val updated = loaded.pagePaths + pagePaths
        document = loaded.copy(pagePaths = updated)
        _uiState.update { it.copy(pagePaths = updated) }
        viewModelScope.launch {
            documentRepository?.updateDocument(currentDocumentId, loaded.title, updated.size, updated)
        }
    }

    /** Removes the page at [index] and persists to Room. */
    fun deletePage(index: Int) {
        val loaded = document ?: return
        val paths = loaded.pagePaths
        if (index < 0 || index >= paths.size) return
        val updated = paths.toMutableList()
        updated.removeAt(index)
        document = loaded.copy(pagePaths = updated)
        _uiState.update { it.copy(pagePaths = updated) }
        viewModelScope.launch {
            documentRepository?.updateDocument(currentDocumentId, loaded.title, updated.size, updated)
        }
    }

    private fun export(target: ExportTarget) {
        val loaded = document ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            // Exported PDFs should not include the AI summary page
            when (val result = exportDocumentPdf(loaded, null, target)) {
                is AppResult.Failure -> _events.send(DocumentEvent.Failed(errorText(result.error)))
                is AppResult.Success -> {
                    val event = if (target == ExportTarget.Downloads) {
                        DocumentEvent.Downloaded(result.value.fileName)
                    } else {
                        DocumentEvent.ShareReady(result.value.uri, result.value.fileName)
                    }
                    _events.send(event)
                }
            }
            _uiState.update { it.copy(isExporting = false) }
        }
    }

    private fun errorText(error: AppError): UiText =
        UiText.Literal(error.message.orEmpty())

    override fun onCleared() {
        super.onCleared()
        // Persist the latest state when the user leaves the page
        val loaded = document ?: return
        viewModelScope.launch {
            documentRepository?.updateDocument(currentDocumentId, loaded.title, loaded.pagePaths.size, loaded.pagePaths)
            loaded.analysis?.let { analysis ->
                documentRepository?.updateAnalysis(currentDocumentId, analysis)
            }
        }
    }
}
