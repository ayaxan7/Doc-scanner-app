package com.chirag.kagzio.presentation.home

import com.chirag.kagzio.core.ui.UiText
import com.chirag.kagzio.presentation.home.model.DocumentUiModel

data class HomeUiState(
    val isLoading: Boolean = true,
    val documents: List<DocumentUiModel> = emptyList(),
    val error: UiText? = null,
)
