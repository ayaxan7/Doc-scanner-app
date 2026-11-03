package com.chirag.scanapp.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long,
    val pageCount: Int,
    val pagePaths: List<String>,
    /** Path of a saved PDF rendition of this document, stored in app storage. */
    @ColumnInfo(name = "pdf_path") val pdfPath: String? = null,
    /** AI results; null until the document has been analysed. */
    val summary: String? = null,
    val keyPoints: List<String>? = null,
    val hashtags: List<String>? = null,
)
