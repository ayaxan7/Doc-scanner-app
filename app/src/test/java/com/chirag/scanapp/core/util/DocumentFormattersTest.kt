package com.chirag.scanapp.core.util

import java.util.GregorianCalendar
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentFormattersTest {

    @Test
    fun `size below one kilobyte keeps byte unit`() {
        assertEquals("0 B", DocumentFormatters.formatSize(0))
        assertEquals("512 B", DocumentFormatters.formatSize(512))
        assertEquals("1023 B", DocumentFormatters.formatSize(1023))
    }

    @Test
    fun `size in kilobytes rounds to whole number`() {
        assertEquals("1 KB", DocumentFormatters.formatSize(1024))
        assertEquals("2 KB", DocumentFormatters.formatSize(2048))
        assertEquals("5 KB", DocumentFormatters.formatSize(5 * 1024))
    }

    @Test
    fun `size in megabytes keeps one decimal`() {
        assertEquals("1.0 MB", DocumentFormatters.formatSize(1_048_576))
        assertEquals("2.5 MB", DocumentFormatters.formatSize(2_621_440))
        assertEquals("12.0 MB", DocumentFormatters.formatSize(12 * 1_048_576))
    }

    @Test
    fun `date uses day-month-year and 12 hour clock`() {
        val millis = GregorianCalendar(2026, 0, 15, 14, 5, 0).timeInMillis
        assertEquals(
            "15 Jan 2026, 2:05 PM",
            DocumentFormatters.formatDate(millis, Locale.US),
        )
    }

    @Test
    fun `date uses single digit day without padding`() {
        val millis = GregorianCalendar(2026, 5, 3, 9, 7, 0).timeInMillis
        assertEquals(
            "3 Jun 2026, 9:07 AM",
            DocumentFormatters.formatDate(millis, Locale.US),
        )
    }

    @Test
    fun `document title is prefixed with document dot`() {
        val millis = GregorianCalendar(2026, 0, 15, 14, 5, 0).timeInMillis
        assertEquals(
            "Document · 15 Jan 2026, 2:05 PM",
            DocumentFormatters.documentTitleFor(millis, Locale.US),
        )
    }

    @Test
    fun `folder id is a locale independent year month key`() {
        assertEquals(
            "2026-10",
            DocumentFormatters.folderIdFor(GregorianCalendar(2026, 9, 29, 23, 59, 0).timeInMillis),
        )
        assertEquals(
            "2027-01",
            DocumentFormatters.folderIdFor(GregorianCalendar(2027, 0, 1, 0, 0, 0).timeInMillis),
        )
    }

    @Test
    fun `folder label spells out month and year`() {
        val millis = GregorianCalendar(2026, 9, 1).timeInMillis
        assertEquals("October 2026", DocumentFormatters.folderLabelFor(millis, Locale.US))
    }

    @Test
    fun `folder label crosses the year boundary`() {
        val millis = GregorianCalendar(2026, 11, 31).timeInMillis
        assertEquals("December 2026", DocumentFormatters.folderLabelFor(millis, Locale.US))
    }
}
