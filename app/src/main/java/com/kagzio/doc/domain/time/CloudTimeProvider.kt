package com.kagzio.doc.domain.time

/**
 * Authoritative cloud time source (UTC epoch millis).
 * Used for 30-day Trash retention and midnight IST cleanup scheduling.
 */
interface CloudTimeProvider {
    suspend fun nowMillis(): Long
}
