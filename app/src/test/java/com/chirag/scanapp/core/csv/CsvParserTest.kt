package com.chirag.scanapp.core.csv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CsvParserTest {

    @Test
    fun `parses a simple comma separated document`() {
        val doc = CsvParser.parse("Name,Age,City\nAlice,30,London\nBob,25,Paris")

        assertEquals(listOf("Name", "Age", "City"), doc.headers)
        assertEquals(
            listOf(listOf("Alice", "30", "London"), listOf("Bob", "25", "Paris")),
            doc.rows,
        )
    }

    @Test
    fun `serializing then parsing round trips`() {
        val original = CsvDocument(listOf("A", "B"), listOf(listOf("1", "2"), listOf("3", "4")))
        val text = CsvSerializer().serialize(original)

        assertEquals(original, CsvParser.parse(text))
    }

    @Test
    fun `quotes fields containing the delimiter`() {
        val doc = CsvParser.parse("Name,Note\nAlice,\"said, hi\"\nBob,ok")

        assertEquals(listOf("Alice", "said, hi"), doc.rows.first())
        assertEquals(listOf("Bob", "ok"), doc.rows.last())
    }

    @Test
    fun `doubled quotes inside a quoted field are unescaped`() {
        val doc = CsvParser.parse("Name\n\"He said \"\"hi\"\" there\"")

        assertEquals(listOf("He said \"hi\" there"), doc.rows.first())
    }

    @Test
    fun `quoted fields may contain line breaks`() {
        val doc = CsvParser.parse("Name,Note\nAlice,\"line1\nline2\"\nBob,ok")

        assertEquals(listOf("Alice", "line1\nline2"), doc.rows.first())
    }

    @Test
    fun `strips the UTF-8 BOM`() {
        val doc = CsvParser.parse("\uFEFFName,Age\nAlice,30")

        assertEquals(listOf("Name", "Age"), doc.headers)
        assertEquals(listOf("Alice", "30"), doc.rows.first())
    }

    @Test
    fun `sniffs the semicolon delimiter`() {
        val doc = CsvParser.parse("Name;Age;City\nAlice;30;London")

        assertEquals(listOf("Alice", "30", "London"), doc.rows.first())
    }

    @Test
    fun `sniffs the tab delimiter`() {
        val doc = CsvParser.parse("Name\tAge\tCity\nAlice\t30\tLondon")

        assertEquals(listOf("Alice", "30", "London"), doc.rows.first())
    }

    @Test
    fun `pads ragged rows to the same width`() {
        val doc = CsvParser.parse("A,B,C\n1,2\n3,4,5,6")

        assertEquals(listOf("A", "B", "C", ""), doc.headers)
        assertEquals(listOf("1", "2", "", ""), doc.rows.first())
        assertEquals(listOf("3", "4", "5", "6"), doc.rows.last())
    }

    @Test
    fun `parses empty text as an empty document`() {
        val doc = CsvParser.parse("")

        assertEquals(emptyList<String>(), doc.headers)
        assertEquals(emptyList<List<String>>(), doc.rows)
    }

    @Test
    fun `drops a single trailing blank record from a final newline`() {
        val doc = CsvParser.parse("Name,Age\nAlice,30\n")

        assertEquals(1, doc.rows.size)
        assertEquals(listOf("Alice", "30"), doc.rows.first())
    }

    @Test
    fun `serializer quotes fields that need it`() {
        val text = CsvSerializer().serialize(
            CsvDocument(listOf("Name", "Note"), listOf(listOf("Alice", "said, hi"))),
        )

        assertEquals("Name,Note\nAlice,\"said, hi\"\n", text)
    }
}
