package com.chirag.scanapp.core.docx

import javax.inject.Inject
import java.io.File
import java.io.FileInputStream
import org.apache.poi.xwpf.extractor.XWPFWordExtractor
import org.apache.poi.xwpf.usermodel.XWPFDocument

/**
 * Dependency-based DOCX text parser using Apache POI.
 *
 * Extracts all paragraph text from a `.docx` file for use in AI analysis and page preview
 * rendering. Only text content is extracted; images, tables, and formatting are ignored
 * in this iteration.
 */
class DocxParser @Inject constructor() {

    /**
     * Parses a DOCX file and returns the full text content.
     *
     * @param bytes the raw DOCX file bytes
     * @return the extracted text with paragraphs separated by newlines
     * @throws IllegalArgumentException if the bytes are not a valid DOCX file
     */
    fun parseText(bytes: ByteArray): String {
        val tmp = File.createTempFile("docx_", null)
        tmp.outputStream().use { it.write(bytes) }
        return try {
            XWPFDocument(FileInputStream(tmp)).use { doc ->
                val extractor = XWPFWordExtractor(doc)
                extractor.text
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("Failed to parse DOCX file: ${e.message}", e)
        } finally {
            tmp.delete()
        }
    }
}
