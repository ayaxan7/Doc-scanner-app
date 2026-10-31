package com.chirag.scanapp.presentation.document

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.ui.UiText
import com.chirag.scanapp.domain.model.DocumentDetail
import com.chirag.scanapp.domain.model.ExportTarget
import com.chirag.scanapp.domain.usecase.AnalyseDocumentUseCase
import com.chirag.scanapp.domain.usecase.ExportDocumentPdfUseCase
import com.chirag.scanapp.domain.usecase.GetDocumentDetailUseCase
import com.chirag.scanapp.domain.usecase.SaveDocumentAnalysisUseCase
import com.chirag.scanapp.presentation.navigation.Routes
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
class DocumentViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getDocumentDetail: GetDocumentDetailUseCase,
    private val analyseDocument: AnalyseDocumentUseCase,
    private val saveDocumentAnalysis: SaveDocumentAnalysisUseCase,
    private val exportDocumentPdf: ExportDocumentPdfUseCase,
) : ViewModel() {

    private val documentId: Long = savedStateHandle.get<Long>(Routes.ARG_DOCUMENT_ID)
        ?: savedStateHandle.get<String>(Routes.ARG_DOCUMENT_ID)?.toLongOrNull()
        ?: 0L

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

    private fun loadAndAnalyse() {
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalysing = true, analysisError = null) }
            when (val result = getDocumentDetail(documentId)) {
                is AppResult.Failure -> {
                    val message = errorText(result.error)
                    _uiState.update { it.copy(isAnalysing = false, analysisError = message) }
                    _events.send(DocumentEvent.Failed(message))
                }

                is AppResult.Success -> {
                    document = result.value
                    _uiState.update {
                        it.copy(
                            title = result.value.title,
                            pagePaths = result.value.pagePaths,
                            summary = result.value.analysis?.summary.orEmpty(),
                            keyPoints = result.value.analysis?.keyPoints.orEmpty(),
                            hashtags = result.value.analysis?.hashtags.orEmpty(),
                        )
                    }
                    analysePages(result.value)
                }
            }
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
                saveDocumentAnalysis(documentId, analysis)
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

    private fun export(target: ExportTarget) {
        val loaded = document ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            when (val result = exportDocumentPdf(loaded, loaded.analysis, target)) {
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
}
