package com.chirag.scanapp.presentation.folders.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.chirag.scanapp.R

/**
 * Visual model for a folder card on the Folders screen.
 */
data class FolderItemUiModel(
    val id: String,
    val title: String,
    val fileCountText: String = "4 Files",
    val updatedText: String = "Update 2hrs Ago",
    val accentColor: Color,
    @get:DrawableRes val iconRes: Int = R.drawable.ic_notes_folder,
)

/**
 * Default mock folders displayed on the Folders screen.
 */
val defaultMockFolders = listOf(
    FolderItemUiModel(
        id = "notes",
        title = "Notes",
        fileCountText = "4 Files",
        updatedText = "Update 2hrs Ago",
        accentColor = Color(0xFF1E40AF),
        iconRes = R.drawable.ic_notes_folder,
    ),
    FolderItemUiModel(
        id = "bills",
        title = "Bills",
        fileCountText = "4 Files",
        updatedText = "Update 2hrs Ago",
        accentColor = Color(0xFFDC2626),
        iconRes = R.drawable.ic_notes_folder,
    ),
    FolderItemUiModel(
        id = "documents",
        title = "Documents",
        fileCountText = "4 Files",
        updatedText = "Update 2hrs Ago",
        accentColor = Color(0xFF16A34A),
        iconRes = R.drawable.ic_notes_folder,
    ),
    FolderItemUiModel(
        id = "ids",
        title = "IDs",
        fileCountText = "4 Files",
        updatedText = "Update 2hrs Ago",
        accentColor = Color(0xFF9333EA),
        iconRes = R.drawable.ic_notes_folder,
    ),
    FolderItemUiModel(
        id = "receipts",
        title = "Receipts",
        fileCountText = "4 Files",
        updatedText = "Update 2hrs Ago",
        accentColor = Color(0xFF1E40AF),
        iconRes = R.drawable.ic_notes_folder,
    ),
)
