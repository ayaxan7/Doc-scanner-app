package com.kagzio.doc.presentation.home.model

import androidx.compose.ui.graphics.Color
import com.kagzio.doc.domain.model.DocumentType

data class DocumentUiModel(
    val id: String,
    val title: String,
    val date: String,
    val size: String,
    val tag: String,
    val tagColor: Color,
    val tagBg: Color,
    val thumbnailPath: String? = null,
    val documentType: DocumentType = DocumentType.SCANNED,
    val createdAt: Long = 0L,
    val isFavourite: Boolean = false,
)
