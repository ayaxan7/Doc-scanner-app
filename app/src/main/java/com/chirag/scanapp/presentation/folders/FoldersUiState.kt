package com.chirag.scanapp.presentation.folders

import com.chirag.scanapp.core.ui.UiText
import com.chirag.scanapp.domain.model.Folder
import com.chirag.scanapp.presentation.home.model.DocumentUiModel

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
