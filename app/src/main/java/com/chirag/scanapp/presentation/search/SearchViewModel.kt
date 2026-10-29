package com.chirag.scanapp.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chirag.scanapp.core.result.fold
import com.chirag.scanapp.core.ui.UiText
import com.chirag.scanapp.domain.usecase.SearchDocumentsUseCase
import com.chirag.scanapp.presentation.home.HomeUiMapper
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
    private val uiMapper: HomeUiMapper,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val query = MutableStateFlow("")

    init {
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

    private companion object {
        const val SEARCH_DEBOUNCE_MILLIS = 300L
    }
}
