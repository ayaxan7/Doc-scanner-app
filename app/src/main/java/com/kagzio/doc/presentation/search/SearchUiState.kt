package com.kagzio.doc.presentation.search

import com.kagzio.doc.core.ui.UiText
import com.kagzio.doc.domain.repository.RecentSearch
import com.kagzio.doc.presentation.home.model.DocumentUiModel

data class SearchUiState(
    val query: String = "",
    val results: List<DocumentUiModel> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val error: UiText? = null,
    val recentSearches: List<RecentSearch> = emptyList(),
)
