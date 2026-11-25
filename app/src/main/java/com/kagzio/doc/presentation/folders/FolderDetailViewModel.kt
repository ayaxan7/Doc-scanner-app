package com.kagzio.doc.presentation.folders

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.core.result.fold
import com.kagzio.doc.core.ui.UiText
import com.kagzio.doc.domain.repository.DocumentRepository
import com.kagzio.doc.domain.repository.FolderRepository
import com.kagzio.doc.domain.usecase.GetFolderDocumentsUseCase
import com.kagzio.doc.presentation.home.HomeUiMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class FolderDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getFolderDocuments: GetFolderDocumentsUseCase,
    private val folderRepository: FolderRepository,
    private val documentRepository: DocumentRepository,
    private val uiMapper: HomeUiMapper,
) : ViewModel() {

    private val folderId: String = savedStateHandle.get<String>(ARG_FOLDER_ID).orEmpty()

    private val _uiState = MutableStateFlow(FolderDetailUiState())
    val uiState: StateFlow<FolderDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val folder = folderRepository.getFolder(folderId)
            _uiState.update {
                it.copy(
                    title = folder?.label ?: folderId,
                    lastUpdatedAt = folder?.lastUpdatedAt ?: 0L,
                )
            }
        }
        viewModelScope.launch {
            getFolderDocuments(folderId).fold(
                onSuccess = { documents ->
                    val lastDoc = documents.maxOfOrNull { it.createdAt } ?: 0L
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            documents = uiMapper.mapAll(documents),
                            error = null,
                            lastUpdatedAt = if (lastDoc > 0L) lastDoc else it.lastUpdatedAt,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = UiText.Literal(
                                error.message ?: "Could not open this folder",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun deleteDocument(documentId: Long) = viewModelScope.launch {
        documentRepository.deleteDocument(documentId)
        // Reload
        getFolderDocuments(folderId).fold(
            onSuccess = { documents ->
                val lastDoc = documents.maxOfOrNull { it.createdAt } ?: 0L
                _uiState.update {
                    it.copy(
                        documents = uiMapper.mapAll(documents),
                        lastUpdatedAt = if (lastDoc > 0L) lastDoc else it.lastUpdatedAt,
                    )
                }
            },
            onFailure = {},
        )
    }

    companion object {
        const val ARG_FOLDER_ID = "folderId"
    }
}
