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
import com.kagzio.doc.domain.usecase.ShareDocumentUseCase
import com.kagzio.doc.domain.model.ExportedFile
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
    private val shareDocumentUseCase: ShareDocumentUseCase,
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
                    lastUpdatedAt = maxOf(it.lastUpdatedAt, folder?.lastUpdatedAt ?: 0L),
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
                        // Keep whichever is more recent: a mutation timestamp already in state
                        // (e.g. from a deletion) or the latest document's createdAt.
                        lastUpdatedAt = maxOf(it.lastUpdatedAt, lastDoc),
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

    fun toggleFavourite(documentId: Long, isFavourite: Boolean) = viewModelScope.launch {
        documentRepository.setFavourite(documentId, isFavourite)
        loadDocuments()
    }

    fun deleteDocument(documentId: Long) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        // 1. Immediately update UI state so user sees "Updated just now" without delay
        _uiState.update { it.copy(lastUpdatedAt = now) }
        // 2. Persist the deletion time to Room DB for this folder
        folderRepository.touchFolderTimestamp(folderId, now)
        // 3. Delete from repository
        documentRepository.deleteDocument(documentId)
        // 4. Reload remaining documents
        loadDocuments()
        // 5. If folder has 0 documents left, delete it automatically
        val remaining = folderRepository.getDocumentsInFolder(folderId)
        if (remaining.isEmpty()) {
            folderRepository.deleteFolder(folderId)
        }
    }

    /** Deletes the folder, orphaning its documents (parent folder set to null). */
    fun deleteFolder(onSuccess: () -> Unit) = viewModelScope.launch {
        folderRepository.deleteFolder(folderId)
        onSuccess()
    }

    fun shareDocument(documentId: Long, onShareReady: (ExportedFile) -> Unit) =
        viewModelScope.launch {
            when (val result = shareDocumentUseCase(documentId)) {
                is com.kagzio.doc.core.result.AppResult.Success -> onShareReady(result.value)
                is com.kagzio.doc.core.result.AppResult.Failure -> {
                    _uiState.update { it.copy(error = UiText.Literal("Could not share document")) }
                }
            }
        }

    companion object {
        const val ARG_FOLDER_ID = "folderId"
    }
}
