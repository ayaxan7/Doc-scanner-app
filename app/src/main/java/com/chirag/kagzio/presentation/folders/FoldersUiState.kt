package com.chirag.kagzio.presentation.folders

import com.chirag.kagzio.core.ui.UiText
import com.chirag.kagzio.domain.model.Folder
import com.chirag.kagzio.presentation.home.model.DocumentUiModel

data class FoldersUiState(
    val isLoading: Boolean = true,
    val folders: List<Folder> = emptyList(),
    val error: UiText? = null,
)

data class FolderDetailUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val documents: List<DocumentUiModel> = emptyList(),
    val error: UiText? = null,
)
