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
    val description: String = "",
    val fileCountText: String = "4 Files",
    val updatedText: String = "",
    val accentColor: Color,
    @get:DrawableRes val iconRes: Int = R.drawable.ic_notes_folder,
)
