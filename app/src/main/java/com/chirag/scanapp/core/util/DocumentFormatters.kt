package com.chirag.scanapp.core.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DocumentFormatters {

    const val DATE_PATTERN = "d MMM yyyy, h:mm a"
    const val DATE_ONLY_PATTERN = "d MMM yyyy"

    fun formatDate(epochMillis: Long, locale: Locale = Locale.getDefault()): String =
        SimpleDateFormat(DATE_PATTERN, locale).format(Date(epochMillis))

    fun formatDateOnly(epochMillis: Long, locale: Locale = Locale.getDefault()): String =
        SimpleDateFormat(DATE_ONLY_PATTERN, locale).format(Date(epochMillis))

    fun formatSize(bytes: Long): String = when {
        bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
        bytes >= 1024 -> "%.0f KB".format(bytes / 1024.0)
        else -> "$bytes B"
    }

    fun documentTitleFor(epochMillis: Long, locale: Locale = Locale.getDefault()): String =
        "Document · ${formatDate(epochMillis, locale)}"

    /** Locale-independent grouping key, e.g. "2026-10". */
    fun folderIdFor(epochMillis: Long): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date(epochMillis))

    fun folderLabelFor(epochMillis: Long, locale: Locale = Locale.getDefault()): String =
        SimpleDateFormat("MMMM yyyy", locale).format(Date(epochMillis))

    /** Turns a "yyyy-MM" folder id back into a human label. */
    fun folderLabelForId(folderId: String, locale: Locale = Locale.getDefault()): String =
        runCatching { SimpleDateFormat("yyyy-MM", Locale.US).parse(folderId) }
            .getOrNull()
            ?.let { SimpleDateFormat("MMMM yyyy", locale).format(it) }
            ?: folderId
}
