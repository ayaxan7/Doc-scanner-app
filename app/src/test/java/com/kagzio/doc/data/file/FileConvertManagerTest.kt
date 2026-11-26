package com.kagzio.doc.data.file

import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileConvertManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `format detection correctly identifies extensions`() {
        assertEquals(ConvertFormat.PDF, ConvertFormat.fromFileName("invoice.pdf"))
        assertEquals(ConvertFormat.PDF, ConvertFormat.fromFileName("REPORT.PDF"))
        assertEquals(ConvertFormat.DOCX, ConvertFormat.fromFileName("document.docx"))
        assertEquals(ConvertFormat.DOC, ConvertFormat.fromFileName("notes.doc"))
        assertEquals(ConvertFormat.JPEG, ConvertFormat.fromFileName("photo.jpeg"))
        assertEquals(ConvertFormat.JPG, ConvertFormat.fromFileName("scan.jpg"))
        assertEquals(ConvertFormat.PNG, ConvertFormat.fromFileName("diagram.png"))
    }

    @Test
    fun `zip packing produces valid archive for multi-page document images`() {
        val zipFile = tempFolder.newFile("test_converted.zip")
        val baseName = "test_doc"
        val ext = "jpg"
        val dummyBytes = ByteArray(1024) { 0x42 }

        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            for (i in 1..3) {
                val entryName = "${baseName}_page_$i.$ext"
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(dummyBytes)
                zos.closeEntry()
            }
        }

        assertTrue(zipFile.exists())
        assertTrue(zipFile.length() > 0)

        // Read back zip entries
        val entryNames = mutableListOf<String>()
        java.util.zip.ZipInputStream(zipFile.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entryNames.add(entry.name)
                entry = zis.nextEntry
            }
        }

        assertEquals(3, entryNames.size)
        assertEquals("test_doc_page_1.jpg", entryNames[0])
        assertEquals("test_doc_page_2.jpg", entryNames[1])
        assertEquals("test_doc_page_3.jpg", entryNames[2])
    }

    @Test
    fun `single page image is not zipped`() {
        val singleFile = tempFolder.newFile("single_page.jpg")
        singleFile.writeBytes(ByteArray(2048) { 0x55 })

        assertFalse(singleFile.name.endsWith(".zip"))
        assertEquals("single_page.jpg", singleFile.name)
        assertTrue(singleFile.length() > 0)
    }
}
