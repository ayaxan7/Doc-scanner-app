package com.kagzio.doc.core.util

import java.util.concurrent.TimeUnit

/**
 * Returns a human-readable relative-time string such as
 * "Updated just now", "Updated 2 hours ago", "Updated last week", etc.
 *
 * @param epochMillis the timestamp in milliseconds since epoch.
 * @param now the current time in milliseconds (defaults to [System.currentTimeMillis]).
 */
fun formatRelativeTime(epochMillis: Long, now: Long = System.currentTimeMillis()): String {
    if (epochMillis <= 0L) return ""

    val diff = (now - epochMillis).coerceAtLeast(0L)

    val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
    val hours = TimeUnit.MILLISECONDS.toHours(diff)
    val days = TimeUnit.MILLISECONDS.toDays(diff)
    val weeks = days / 7

    return when {
        minutes < 1 -> "Updated just now"
        minutes < 60 -> if (minutes == 1L) "Updated 1 minute ago" else "Updated $minutes minutes ago"
        hours < 24 -> if (hours == 1L) "Updated 1 hour ago" else "Updated $hours hours ago"
        days < 7 -> if (days == 1L) "Updated 1 day ago" else "Updated $days days ago"
        weeks < 4 -> if (weeks == 1L) "Updated last week" else "Updated $weeks weeks ago"
        else -> {
            val months = days / 30
            if (months < 12) {
                if (months <= 1L) "Updated last month" else "Updated $months months ago"
            } else {
                val years = days / 365
                if (years <= 1L) "Updated last year" else "Updated $years years ago"
            }
        }
    }
}
