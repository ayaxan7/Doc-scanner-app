package com.chirag.scanapp.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.ui.UiText
import com.chirag.scanapp.domain.model.ExportedFile
import com.chirag.scanapp.domain.model.ExportTarget
import com.chirag.scanapp.domain.repository.DocumentRepository
import com.chirag.scanapp.domain.usecase.ExportDocumentPdfUseCase
import com.chirag.scanapp.domain.usecase.GetDocumentDetailUseCase
import com.chirag.scanapp.domain.usecase.ObserveDocumentsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeDocuments: ObserveDocumentsUseCase,
    private val uiMapper: HomeUiMapper,
    private val documentRepository: DocumentRepository,
    private val exportDocumentPdf: ExportDocumentPdfUseCase,
    private val getDocumentDetail: GetDocumentDetailUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeDocuments()
                .catch { throwable ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = UiText.Literal(
                                throwable.message ?: "Could not load your documents",
                            ),
                        )
                    }
                }
                .collect { documents ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            documents = uiMapper.mapAll(documents),
                            error = null,
                        )
                    }
                }
        }
    }

    /** Removes the document from Room and app storage. The observed list refreshes automatically. */
    fun deleteDocument(documentId: Long) = viewModelScope.launch {
        documentRepository.deleteDocument(documentId)
    }

    /** Exports the document as a PDF and hands the result to [onShareReady] for sharing. */
    fun shareDocument(documentId: Long, onShareReady: (ExportedFile) -> Unit) =
        viewModelScope.launch {
            when (val detailResult = getDocumentDetail(documentId)) {
                is AppResult.Failure -> return@launch
                is AppResult.Success -> {
                    val detail = detailResult.value
                    when (val result = exportDocumentPdf(detail, null, ExportTarget.Share)) {
                        is AppResult.Success -> onShareReady(result.value)
                        is AppResult.Failure -> {
                            _uiState.update {
                                it.copy(error = UiText.Literal("Could not share document"))
                            }
                        }
                    }
                }
            }
        }
}
