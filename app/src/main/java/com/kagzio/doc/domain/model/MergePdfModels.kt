package com.kagzio.doc.domain.model

import android.net.Uri

/**
 * An uploaded PDF file in the Merge PDF workflow.
 */
data class MergePdfFile(
    val id: String,
    val uri: Uri,
    val fileName: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val cachedFilePath: String,
)

/**
 * A single page from an uploaded PDF, which can be repositioned/swapped in the final merge order.
 */
data class MergePdfPage(
    val id: String,
    val fileId: String,
    val sourceFileName: String,
    val pageIndex: Int, // 0-based in original PDF
    val displayNumber: Int, // 1-based order in merged document
    val thumbnailPath: String,
)
