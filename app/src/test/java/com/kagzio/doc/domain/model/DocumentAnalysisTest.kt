package com.kagzio.doc.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentAnalysisTest {

    @Test
    fun `title and summary are trimmed`() {
        val analysis = DocumentAnalysis.create("  Invoice  ", "  A summary.  ", emptyList(), emptyList())

        assertEquals("Invoice", analysis.title)
        assertEquals("A summary.", analysis.summary)
    }

    @Test
    fun `blank key points are dropped and the rest are trimmed`() {
        val analysis = DocumentAnalysis.create(
            title = "T",
            summary = "S",
            keyPoints = listOf("  First  ", "", "   ", "Second"),
            hashtags = emptyList(),
        )

        assertEquals(listOf("First", "Second"), analysis.keyPoints)
    }

    @Test
    fun `key points are capped at six`() {
        val analysis = DocumentAnalysis.create(
            title = "T",
            summary = "S",
            keyPoints = (1..9).map { "Point $it" },
            hashtags = emptyList(),
        )

        assertEquals(6, analysis.keyPoints.size)
    }

    @Test
    fun `hashtags are normalised and capped at four`() {
        val analysis = DocumentAnalysis.create(
            title = "T",
            summary = "S",
            keyPoints = emptyList(),
            hashtags = listOf("#Invoice", "BILL", "invoice", "@Receipt", "  tax  ", "", "a", "b"),
        )

        assertEquals(listOf("invoice", "bill", "receipt", "tax"), analysis.hashtags)
    }

    @Test
    fun `duplicate hashtags collapse to one entry`() {
        val analysis = DocumentAnalysis.create(
            title = "T",
            summary = "S",
            keyPoints = emptyList(),
            hashtags = listOf("Invoice", "invoice", "INVOICE"),
        )

        assertEquals(listOf("invoice"), analysis.hashtags)
    }

    @Test
    fun `generic titles are dropped but real titles are kept`() {
        val generic = DocumentAnalysis.create("  Scanned Document Analysis ", "S", emptyList(), emptyList())
        val real = DocumentAnalysis.create("Acme October Invoice", "S", emptyList(), emptyList())

        assertEquals("", generic.title)
        assertEquals("Acme October Invoice", real.title)
    }

    @Test
    fun `an empty result is allowed`() {
        val analysis = DocumentAnalysis.create("", "", emptyList(), emptyList())

        assertEquals("", analysis.title)
        assertEquals("", analysis.summary)
        assertTrue(analysis.keyPoints.isEmpty())
        assertTrue(analysis.hashtags.isEmpty())
    }

    @Test
    fun `isGenericTitle detects generic placeholder names`() {
        assertTrue(DocumentAnalysis.isGenericTitle("Scanned document"))
        assertTrue(DocumentAnalysis.isGenericTitle("  scanned documents  "))
        assertTrue(DocumentAnalysis.isGenericTitle("XLSX document"))
        assertTrue(DocumentAnalysis.isGenericTitle("csv document"))
        assertTrue(DocumentAnalysis.isGenericTitle("Untitled"))
        assertTrue(DocumentAnalysis.isGenericTitle(""))
        assertTrue(DocumentAnalysis.isGenericTitle("   "))
        assertFalse(DocumentAnalysis.isGenericTitle("Starbucks Seattle"))
        assertFalse(DocumentAnalysis.isGenericTitle("Electricity Bill"))
    }
}
