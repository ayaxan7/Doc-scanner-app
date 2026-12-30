package com.kagzio.doc.data.drive

import com.kagzio.doc.data.local.DocumentEntity
import com.kagzio.doc.domain.model.DocumentType
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DriveDocumentFileTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun `original sources are selected instead of page and thumbnail previews`() {
        val preview = temporary.newFile("preview.jpg").apply { writeText("preview") }
        val formats = mapOf("doc" to DocumentType.DOC, "docx" to DocumentType.DOCX,
            "xls" to DocumentType.XLS, "xlsx" to DocumentType.XLSX,
            "csv" to DocumentType.CSV, "txt" to DocumentType.CSV,
            "png" to DocumentType.SCANNED, "jpg" to DocumentType.SCANNED,
            "pdf" to DocumentType.SCANNED)
        formats.forEach { (extension, type) ->
            val bytes = byteArrayOf(0, 1, -1, 4)
            val source = temporary.newFile("original.$extension").apply { writeBytes(bytes) }
            val pages = if (extension in listOf("png", "jpg")) listOf(source.path) else listOf(preview.path)
            val document = DocumentEntity(title = "Original", createdAt = 1L, pageCount = 1,
                pagePaths = pages, documentType = type.storedValue, sourcePath = source.path,
                thumbnailPath = preview.path)
            val (role, result) = DriveDocumentFile.prepare(document, temporary.newFolder(extension))
            assertEquals("source", role)
            assertEquals(source, result)
            assertArrayEquals(bytes, result.readBytes())
        }
    }

    @Test
    fun `missing original fails instead of uploading its preview as the document`() {
        val preview = temporary.newFile("preview.jpg")
        val document = DocumentEntity(title = "Word", createdAt = 1L, pageCount = 1,
            pagePaths = listOf(preview.path), documentType = DocumentType.DOCX.storedValue,
            sourcePath = File(temporary.root, "missing.docx").path)
        assertThrows(IllegalStateException::class.java) {
            DriveDocumentFile.prepare(document, temporary.newFolder("output"))
        }
    }
}
