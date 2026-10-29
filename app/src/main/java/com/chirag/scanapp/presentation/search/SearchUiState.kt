package com.chirag.scanapp.presentation.search

import com.chirag.scanapp.core.ui.UiText
import com.chirag.scanapp.presentation.home.model.DocumentUiModel

data class SearchUiState(
    val query: String = "",
    val results: List<DocumentUiModel> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val error: UiText? = null,
)
