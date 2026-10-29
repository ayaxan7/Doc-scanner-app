package com.chirag.scanapp.presentation.home

import com.chirag.scanapp.core.ui.UiText
import com.chirag.scanapp.presentation.home.model.DocumentUiModel

data class HomeUiState(
    val isLoading: Boolean = true,
    val documents: List<DocumentUiModel> = emptyList(),
    val error: UiText? = null,
)
