package com.chirag.scanapp.core.legacy

import javax.inject.Inject
import java.io.File
import java.io.FileInputStream
import org.apache.poi.hwpf.HWPFDocument
import org.apache.poi.hwpf.extractor.WordExtractor

/**
 * Dependency-based DOC text parser using Apache POI HWPF.
 *
 * Extracts all paragraph text from a `.doc` file for use in AI analysis and page preview
 * rendering. Only text content is extracted; images, tables, and formatting are ignored
 * in this iteration.
 */
class DocParser @Inject constructor() {

    /**
     * Parses a DOC file and returns the full text content.
     *
     * @param bytes the raw DOC file bytes
     * @return the extracted text with paragraphs separated by newlines
     * @throws IllegalArgumentException if the bytes are not a valid DOC file
     */
    fun parseText(bytes: ByteArray): String {
        val tmp = File.createTempFile("doc_", null)
        tmp.outputStream().use { it.write(bytes) }
        return try {
            HWPFDocument(FileInputStream(tmp)).use { doc ->
                WordExtractor(doc).text
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("Failed to parse DOC file: ${e.message}", e)
        } finally {
            tmp.delete()
        }
    }
}
