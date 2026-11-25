package com.kagzio.doc.core.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class RelativeTimeFormatterTest {

    private val now = 1_700_000_000_000L

    @Test
    fun `formats zero or negative as empty string`() {
        assertEquals("", formatRelativeTime(0L))
        assertEquals("", formatRelativeTime(-1L))
    }

    @Test
    fun `formats seconds as just now`() {
        assertEquals("Updated just now", formatRelativeTime(now - 30_000L, now = now))
    }

    @Test
    fun `formats minutes ago`() {
        assertEquals("Updated 1 minute ago", formatRelativeTime(now - TimeUnit.MINUTES.toMillis(1), now = now))
        assertEquals("Updated 5 minutes ago", formatRelativeTime(now - TimeUnit.MINUTES.toMillis(5), now = now))
    }

    @Test
    fun `formats hours ago`() {
        assertEquals("Updated 1 hour ago", formatRelativeTime(now - TimeUnit.HOURS.toMillis(1), now = now))
        assertEquals("Updated 2 hours ago", formatRelativeTime(now - TimeUnit.HOURS.toMillis(2), now = now))
    }

    @Test
    fun `formats days ago`() {
        assertEquals("Updated 1 day ago", formatRelativeTime(now - TimeUnit.DAYS.toMillis(1), now = now))
        assertEquals("Updated 2 days ago", formatRelativeTime(now - TimeUnit.DAYS.toMillis(2), now = now))
    }

    @Test
    fun `formats weeks ago`() {
        assertEquals("Updated last week", formatRelativeTime(now - TimeUnit.DAYS.toMillis(7), now = now))
        assertEquals("Updated 2 weeks ago", formatRelativeTime(now - TimeUnit.DAYS.toMillis(14), now = now))
    }
}
