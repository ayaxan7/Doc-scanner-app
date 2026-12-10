package com.kagzio.doc.core.util

/**
 * Prefixes "kagzio" to any file name when exported for downloading or sharing,
 * leaving the title in the Room DB untouched.
 *
 * Example: "Invoice-scan.pdf" -> "kagzio Invoice-scan.pdf"
 */
fun appendKagzioToFileName(title: String, extension: String): String {
    val clean = title.trim().ifBlank { "document" }
    val ext = if (extension.startsWith(".")) extension else ".$extension"
    val base = if (clean.endsWith(ext, ignoreCase = true)) {
        clean.substring(0, clean.length - ext.length).trim()
    } else {
        clean
    }
    // Normalize previously exported names as well, without duplicating branding.
    val unbranded = base
        .replace(Regex("^(?:kagzio[ _-]+)+", RegexOption.IGNORE_CASE), "")
        .replace(Regex("(?:[ _-]+kagzio)+$", RegexOption.IGNORE_CASE), "")
        .takeUnless { it.equals("kagzio", ignoreCase = true) }
        .orEmpty().trim().ifBlank { "document" }
    return "kagzio $unbranded$ext"
}
