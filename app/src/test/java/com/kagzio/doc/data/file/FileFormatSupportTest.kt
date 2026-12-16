package com.kagzio.doc.data.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileFormatSupportTest {

    @Test
    fun `excel files are excluded from all four tools but allowed for summary`() {
        listOf("sheet.xlsx", "legacy.xls", "macro.xlsm").forEach { name ->
            assertEquals(ToolFileFamily.EXCEL, FileFormatSupport.detectFamily(name))
            assertFalse(FileFormatSupport.supportsTool("compress", name))
            assertFalse(FileFormatSupport.supportsTool("merge", name))
            assertFalse(FileFormatSupport.supportsTool("split", name))
            assertFalse(FileFormatSupport.supportsTool("convert", name))
            assertTrue(FileFormatSupport.supportsTool("summary", name))
        }
    }

    @Test
    fun `non-excel formats are supported appropriately`() {
        assertTrue(FileFormatSupport.supportsTool("compress", "a.pdf"))
        assertTrue(FileFormatSupport.supportsTool("compress", "a.doc"))
        assertTrue(FileFormatSupport.supportsTool("compress", "a.docx"))
        assertTrue(FileFormatSupport.supportsTool("compress", "a.webp"))
        assertTrue(FileFormatSupport.supportsTool("compress", "a.txt"))
        assertTrue(FileFormatSupport.supportsTool("compress", "a.csv"))

        assertTrue(FileFormatSupport.supportsTool("split", "a.pdf"))
        assertTrue(FileFormatSupport.supportsTool("split", "a.doc"))
        assertTrue(FileFormatSupport.supportsTool("split", "a.docx"))
        assertTrue(FileFormatSupport.supportsTool("split", "a.txt"))
        assertTrue(FileFormatSupport.supportsTool("split", "a.csv"))
        assertFalse(FileFormatSupport.supportsTool("split", "a.png"))

        assertFalse(FileFormatSupport.supportsTool("compress", "archive.zip"))
        assertFalse(FileFormatSupport.supportsTool("merge", "archive.zip"))
        assertFalse(FileFormatSupport.supportsTool("split", "archive.zip"))
        assertFalse(FileFormatSupport.supportsTool("convert", "archive.zip"))
        assertTrue(FileFormatSupport.supportsTool("summary", "archive.zip"))
    }

    @Test
    fun `merge compatibility groups word variants and image variants together`() {
        assertTrue(FileFormatSupport.canMergeTogether(ToolFileFamily.WORD, ToolFileFamily.WORD))
        assertEquals(ToolFileFamily.WORD, FileFormatSupport.detectFamily("a.doc"))
        assertEquals(ToolFileFamily.WORD, FileFormatSupport.detectFamily("b.docx"))

        assertTrue(FileFormatSupport.canMergeTogether(ToolFileFamily.IMAGE, ToolFileFamily.IMAGE))
        assertEquals(ToolFileFamily.IMAGE, FileFormatSupport.detectFamily("a.jpg"))
        assertEquals(ToolFileFamily.IMAGE, FileFormatSupport.detectFamily("b.png"))
        assertEquals(ToolFileFamily.IMAGE, FileFormatSupport.detectFamily("c.webp"))

        assertFalse(FileFormatSupport.canMergeTogether(ToolFileFamily.PDF, ToolFileFamily.WORD))
        assertFalse(FileFormatSupport.canMergeTogether(ToolFileFamily.TEXT, ToolFileFamily.CSV))
        assertFalse(FileFormatSupport.canMergeTogether(ToolFileFamily.EXCEL, ToolFileFamily.EXCEL))
    }
}
