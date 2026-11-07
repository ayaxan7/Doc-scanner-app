package com.chirag.scanapp.presentation.document

import java.util.UUID

data class TextSignState(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int = 0,
    val text: String? = null,
    val imagePath: String? = null,
    val normX: Float = 0.5f,
    val normY: Float = 0.5f,
    val scale: Float = 1f,
    val degrees: Float = 0f,
)
