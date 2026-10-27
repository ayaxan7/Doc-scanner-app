package com.chirag.scanapp.data

import androidx.compose.ui.graphics.Color

data class DocumentItem(
    val id: String,
    val title: String,
    val date: String,
    val size: String,
    val tag: String,
    val tagColor: Color,
    val tagBg: Color
)