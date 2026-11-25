package com.kagzio.doc.presentation.folders

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.core.result.fold
import com.kagzio.doc.core.ui.UiText
import com.kagzio.doc.domain.repository.DocumentRepository
import com.kagzio.doc.domain.repository.FolderRepository
import com.kagzio.doc.domain.repository.RecentSearchRepository
import com.kagzio.doc.domain.usecase.GetFolderDocumentsUseCase
import com.kagzio.doc.presentation.home.HomeUiMapper
import com.kagzio.doc.presentation.home.model.DocumentUiModel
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
    private val recentSearchRepository: RecentSearchRepository,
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
            loadDocuments()
        }
    }

    private suspend fun loadDocuments() {
        getFolderDocuments(folderId).fold(
            onSuccess = { documents ->
                val lastDoc = documents.maxOfOrNull { it.createdAt } ?: 0L
                val mapped = uiMapper.mapAll(documents)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        documents = sortDocuments(mapped, it.sortOption),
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

    fun onSortOptionSelected(option: FolderSortOption) {
        _uiState.update {
            it.copy(
                sortOption = option,
                documents = sortDocuments(it.documents, option),
            )
        }
    }

    private fun sortDocuments(
        docs: List<DocumentUiModel>,
        option: FolderSortOption,
    ): List<DocumentUiModel> = when (option) {
        FolderSortOption.ALPHABETICAL_ASC -> docs.sortedBy { it.title.lowercase() }
        FolderSortOption.ALPHABETICAL_DESC -> docs.sortedByDescending { it.title.lowercase() }
        FolderSortOption.NEWEST_FIRST -> docs.sortedByDescending { it.createdAt }
        FolderSortOption.OLDEST_FIRST -> docs.sortedBy { it.createdAt }
    }

    fun recordSearchOpen(documentId: Long, title: String) {
        viewModelScope.launch {
            recentSearchRepository.recordSearchOpen(documentId, title)
        }
    }

    fun deleteDocument(documentId: Long) = viewModelScope.launch {
        documentRepository.deleteDocument(documentId)
        loadDocuments()
    }

    companion object {
        const val ARG_FOLDER_ID = "folderId"
    }
}
