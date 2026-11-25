package com.kagzio.doc.presentation.folders

import com.kagzio.doc.core.ui.UiText
import com.kagzio.doc.domain.model.Folder
import com.kagzio.doc.presentation.home.model.DocumentUiModel

data class FoldersUiState(
    val isLoading: Boolean = true,
    val folders: List<Folder> = emptyList(),
    val error: UiText? = null,
)

enum class FolderSortOption(val displayName: String) {
    ALPHABETICAL_ASC("Alphabetical (A to Z)"),
    ALPHABETICAL_DESC("Alphabetical (Z to A)"),
    NEWEST_FIRST("Most Recent (Newest first)"),
    OLDEST_FIRST("Oldest to Newest"),
}

data class FolderDetailUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val documents: List<DocumentUiModel> = emptyList(),
    val error: UiText? = null,
    val lastUpdatedAt: Long = 0L,
    val sortOption: FolderSortOption = FolderSortOption.NEWEST_FIRST,
)
