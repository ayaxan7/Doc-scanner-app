package com.kagzio.doc.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.core.result.fold
import com.kagzio.doc.core.ui.UiText
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.repository.DocumentRepository
import com.kagzio.doc.domain.repository.RecentSearchRepository
import com.kagzio.doc.domain.usecase.SearchDocumentsUseCase
import com.kagzio.doc.domain.usecase.ShareDocumentUseCase
import com.kagzio.doc.presentation.home.HomeUiMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchDocuments: SearchDocumentsUseCase,
    private val documentRepository: DocumentRepository,
    private val recentSearchRepository: RecentSearchRepository,
    private val shareDocumentUseCase: ShareDocumentUseCase,
    private val uiMapper: HomeUiMapper,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val query = MutableStateFlow("")

    init {
        viewModelScope.launch {
            recentSearchRepository.observeRecentSearches()
                .collect { recents ->
                    _uiState.update { it.copy(recentSearches = recents) }
                }
        }

        viewModelScope.launch {
            query
                .debounce(SEARCH_DEBOUNCE_MILLIS)
                .distinctUntilChanged()
                .collectLatest { value ->
                    if (value.isBlank()) {
                        _uiState.update {
                            it.copy(
                                query = value,
                                results = emptyList(),
                                isSearching = false,
                                hasSearched = false,
                                error = null,
                            )
                        }
                    } else {
                        _uiState.update { it.copy(query = value, isSearching = true) }
                        searchDocuments(value).fold(
                            onSuccess = { documents ->
                                _uiState.update {
                                    it.copy(
                                        results = uiMapper.mapAll(documents),
                                        isSearching = false,
                                        hasSearched = true,
                                        error = null,
                                    )
                                }
                            },
                            onFailure = { error ->
                                _uiState.update {
                                    it.copy(
                                        results = emptyList(),
                                        isSearching = false,
                                        hasSearched = true,
                                        error = UiText.Literal(
                                            error.message ?: "Search failed",
                                        ),
                                    )
                                }
                            },
                        )
                    }
                }
        }
    }

    fun onQueryChange(value: String) {
        query.value = value
        _uiState.update { it.copy(query = value) }
    }

    fun recordSearchOpen(documentId: Long, title: String) {
        viewModelScope.launch {
            recentSearchRepository.recordSearchOpen(documentId, title)
        }
    }

    fun removeRecentSearch(documentId: Long) {
        viewModelScope.launch {
            recentSearchRepository.removeRecentSearch(documentId)
        }
    }

    fun clearAllRecentSearches() {
        viewModelScope.launch {
            recentSearchRepository.clearAll()
        }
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

    fun deleteDocument(documentId: Long) = viewModelScope.launch {
        documentRepository.deleteDocument(documentId)
        val currentQuery = query.value
        if (currentQuery.isNotBlank()) {
            searchDocuments(currentQuery).fold(
                onSuccess = { documents ->
                    _uiState.update { it.copy(results = uiMapper.mapAll(documents)) }
                },
                onFailure = {},
            )
        }
    }

    fun toggleFavourite(documentId: Long, isFavourite: Boolean) = viewModelScope.launch {
        documentRepository.setFavourite(documentId, isFavourite)
        _uiState.update { state ->
            state.copy(
                results = state.results.map { doc ->
                    if (doc.id == documentId.toString()) doc.copy(isFavourite = isFavourite) else doc
                }
            )
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MILLIS = 300L
    }
}
