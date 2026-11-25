package com.kagzio.doc.domain.model

data class Folder(
    val id: String,
    val label: String,
    val documentCount: Int,
    val description: String = "",
    val color: Long = 0xFF1E40AF,
    val isSeed: Boolean = true,
    val lastUpdatedAt: Long = 0L,
)
