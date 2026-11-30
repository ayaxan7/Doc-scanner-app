package com.kagzio.doc.core.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import com.kagzio.doc.domain.model.ExportedFile

private const val RATE_APP_URL = "https://play.google.com/store/apps/details?id=com.kagzio.doc&hl=en"

private val SHARE_MESSAGE =
    "Hi, this is an app I found for scanning documents and stuff. " +
        "Check it out here: $RATE_APP_URL"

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

/**
 * Opens the system share picker so the user can share the app as a link with a message.
 */
fun launchShareAppSheet(context: Context) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, SHARE_MESSAGE)
        putExtra(Intent.EXTRA_SUBJECT, "Check out this document scanner app")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val chooser = Intent.createChooser(shareIntent, "Share app")
    context.startActivity(chooser)
}

/**
 * Opens the app's Play Store page so the user can rate the app. Falls back to the browser
 * if the Play Store app is not available.
 */
fun openRateAppLink(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        data = Uri.parse(RATE_APP_URL)
        setPackage("com.android.vending")
    }
    if (intent.resolveActivity(context.packageManager) == null) {
        intent.setPackage(null)
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
