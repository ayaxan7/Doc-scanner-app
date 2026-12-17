package com.kagzio.doc.data.file

/** User-visible names; uniqueness belongs in the containing cache directory. */
internal fun toolOutputName(title: String, extension: String): String {
    val ext = extension.trimStart('.').lowercase()
    val base = title.removeSuffix(".$ext")
        .replace(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("(?<![0-9])[0-9]{10,17}(?![0-9])"), " ")
        .replace(Regex("\\bkagzio\\b", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("[\\\\/:*?\"<>|_\\p{Cntrl}]"), " ")
        .replace(Regex("\\s+"), " ").trim(' ', '-', '.')
        .ifBlank { "Document" }.take(150).trim()
    return "Kagzio - $base.$ext"
}
