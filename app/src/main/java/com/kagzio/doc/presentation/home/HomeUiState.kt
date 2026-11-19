package com.kagzio.doc.presentation.home

import com.kagzio.doc.core.ui.UiText
import com.kagzio.doc.presentation.home.model.DocumentUiModel

data class HomeUiState(
    val isLoading: Boolean = true,
    val documents: List<DocumentUiModel> = emptyList(),
    val error: UiText? = null,
)
