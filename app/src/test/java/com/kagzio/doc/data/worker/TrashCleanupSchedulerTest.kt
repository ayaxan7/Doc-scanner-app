package com.kagzio.doc.data.worker

import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class TrashCleanupSchedulerTest {

    @Test
    fun calculateInitialDelayToMidnightIst_returnsDelayToNextMidnight() {
        val istTimeZone = TimeZone.getTimeZone("Asia/Kolkata")
        val calendar = Calendar.getInstance(istTimeZone).apply {
            set(2026, Calendar.APRIL, 15, 14, 30, 0)
        }
        val nowMillis = calendar.timeInMillis

        val delay = TrashCleanupScheduler.calculateInitialDelayToMidnightIst(nowMillis)

        // 14:30 to 24:00 (next day 00:00) is 9 hours and 30 minutes
        val expectedHours = 9.5
        val expectedMillis = (expectedHours * 60 * 60 * 1000).toLong()

        assertTrue(delay > 0)
        assertTrue(kotlin.math.abs(delay - expectedMillis) < 2000L)
    }

    @Test
    fun calculateInitialDelayToMidnightIst_whenExactlyAtMidnight_delays24Hours() {
        val istTimeZone = TimeZone.getTimeZone("Asia/Kolkata")
        val calendar = Calendar.getInstance(istTimeZone).apply {
            set(2026, Calendar.APRIL, 15, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMillis = calendar.timeInMillis

        val delay = TrashCleanupScheduler.calculateInitialDelayToMidnightIst(nowMillis)

        val expected24HoursMillis = 24L * 60 * 60 * 1000
        assertTrue(kotlin.math.abs(delay - expected24HoursMillis) < 2000L)
    }
}
