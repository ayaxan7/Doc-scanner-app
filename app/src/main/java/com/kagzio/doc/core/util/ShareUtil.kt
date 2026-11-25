package com.kagzio.doc.core.util

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.kagzio.doc.domain.model.ExportedFile

/**
 * Launches the Android system share picker for [exported].
 */
fun launchSystemShareSheet(context: Context, exported: ExportedFile) {
    val mime = when {
        exported.fileName.endsWith(".csv", ignoreCase = true) -> "text/csv"
        exported.fileName.endsWith(".xlsx", ignoreCase = true) -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        exported.fileName.endsWith(".docx", ignoreCase = true) -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        exported.fileName.endsWith(".doc", ignoreCase = true) -> "application/msword"
        exported.fileName.endsWith(".xls", ignoreCase = true) -> "application/vnd.ms-excel"
        else -> "application/pdf"
    }
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, exported.uri.toUri())
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, exported.fileName))
}
