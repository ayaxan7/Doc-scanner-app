package com.chirag.scanapp.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisResponseParserTest {

    private val content = """
        {"title":"October Invoice","summary":"An invoice from Acme.",
         "keyPoints":["Total 120","Due 31 Oct"],"hashtags":["invoice","billing"]}
    """.trimIndent()

    @Test
    fun `accepts fenced json`() {
        val analysis = AnalysisResponseParser.fromContent("```json\n$content\n```")

        assertEquals("October Invoice", analysis.title)
    }

    @Test
    fun `accepts json surrounded by prose`() {
        val analysis = AnalysisResponseParser.fromContent("Here you go: $content hope that helps")

        assertEquals("October Invoice", analysis.title)
    }

    @Test
    fun `missing arrays become empty lists`() {
        val analysis = AnalysisResponseParser.fromContent("""{"title":"T","summary":"S"}""")

        assertEquals(listOf<String>(), analysis.keyPoints)
        assertEquals(listOf<String>(), analysis.hashtags)
    }

    @Test
    fun `blank key points are dropped`() {
        val analysis = AnalysisResponseParser.fromContent(
            """{"title":"T","summary":"S","keyPoints":["ok"," "],"hashtags":[]}""",
        )

        assertEquals(listOf("ok"), analysis.keyPoints)
    }

    @Test
    fun `a blank title stays blank`() {
        val analysis = AnalysisResponseParser.fromContent("""{"title":"","summary":"S"}""")

        assertEquals("", analysis.title)
    }

    @Test
    fun `a generic title is dropped`() {
        val analysis = AnalysisResponseParser.fromContent(
            """{"title":"Scanned Document Analysis","summary":"S"}""",
        )

        assertEquals("", analysis.title)
    }

    @Test
    fun `an empty document is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            AnalysisResponseParser.fromContent("""{"title":"","summary":""}""")
        }
    }

    @Test
    fun `non json is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            AnalysisResponseParser.fromContent("no json here at all")
        }
    }

    @Test
    fun `an empty array is allowed`() {
        val analysis = AnalysisResponseParser.fromContent(
            """{"title":"T","summary":"S","keyPoints":[],"hashtags":[]}""",
        )

        assertTrue(analysis.keyPoints.isEmpty())
        assertTrue(analysis.hashtags.isEmpty())
    }

    @Test
    fun `the outermost braces win even with nested objects`() {
        val analysis = AnalysisResponseParser.fromContent(
            """{"title":"T","summary":"S","keyPoints":["a {nested} value"]}""",
        )

        assertEquals(listOf("a {nested} value"), analysis.keyPoints)
    }
}
