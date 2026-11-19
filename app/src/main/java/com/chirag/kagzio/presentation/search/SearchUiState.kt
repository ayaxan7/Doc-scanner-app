package com.chirag.kagzio.presentation.search

import com.chirag.kagzio.core.ui.UiText
import com.chirag.kagzio.presentation.home.model.DocumentUiModel

data class SearchUiState(
    val query: String = "",
    val results: List<DocumentUiModel> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val error: UiText? = null,
)
