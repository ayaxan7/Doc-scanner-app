package com.kagzio.doc.core.util

/**
 * Appends "kagzio" to the end of any file name when exported for downloading or sharing,
 * leaving the title in the Room DB untouched.
 *
 * Example: "Invoice-scan.pdf" -> "Invoice-scan kagzio.pdf"
 */
fun appendKagzioToFileName(title: String, extension: String): String {
    val clean = title.trim().ifBlank { "document" }
    val ext = if (extension.startsWith(".")) extension else ".$extension"
    val base = if (clean.endsWith(ext, ignoreCase = true)) {
        clean.substring(0, clean.length - ext.length).trim()
    } else {
        clean
    }
    val withKagzio = if (base.endsWith("kagzio", ignoreCase = true)) {
        base
    } else {
        "$base kagzio"
    }
    return "$withKagzio$ext"
}
