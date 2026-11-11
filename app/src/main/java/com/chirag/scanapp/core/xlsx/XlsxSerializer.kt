package com.chirag.scanapp.core.xlsx

import javax.inject.Inject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Dependency-free XLSX serializer.
 *
 * Rebuilds an `.xlsx` package by copying every entry from the original ZIP unchanged,
 * except the first worksheet entry, which is regenerated from the edited [XlsxDocument].
 * Edited cells are written as `t="inlineStr"` so `xl/sharedStrings.xml` does not need
 * mutation. All other sheets, styles, themes, and workbook metadata remain intact.
 */
class XlsxSerializer @Inject constructor() {

    fun serialize(originalBytes: ByteArray, document: XlsxDocument): ByteArray {
        val tmp = File.createTempFile("xlsx_", null)
        tmp.outputStream().use { it.write(originalBytes) }
        return try {
            ZipFile(tmp).use { zip ->
                val worksheetEntry = resolveFirstSheet(zip)
                val baos = ByteArrayOutputStream()
                ZipOutputStream(baos).use { zos ->
                    val entries = zip.entries()
                    entries.asSequence().forEach { entry ->
                        if (entry.name == worksheetEntry.name) {
                            // Regenerate the first worksheet with edited data.
                            val entryName = entry.name
                            val comment = entry.comment
                            val method = entry.method
                            val time = entry.time
                            val extra = entry.extra
                            val newEntry = ZipEntry(entryName).apply {
                                this.comment = comment
                                this.method = method
                                this.time = time
                                this.extra = extra
                            }
                            zos.putNextEntry(newEntry)
                            zos.write(buildWorksheetXml(document).toByteArray(Charsets.UTF_8))
                            zos.closeEntry()
                        } else {
                            // Copy the entry verbatim. ZipOutputStream recalculates size,
                            // compressedSize, and crc from the actual bytes written — do not
                            // copy them from the original entry or they may mismatch.
                            zip.getInputStream(entry).use { input ->
                                val newEntry = ZipEntry(entry.name).apply {
                                    this.comment = entry.comment
                                    this.method = entry.method
                                    this.time = entry.time
                                    this.extra = entry.extra
                                }
                                zos.putNextEntry(newEntry)
                                input.copyTo(zos)
                                zos.closeEntry()
                            }
                        }
                    }
                }
                baos.toByteArray()
            }
        } finally {
            tmp.delete()
        }
    }

    private fun resolveFirstSheet(zip: ZipFile): java.util.zip.ZipEntry {
        val entries = zip.entries()
        val firstSheet = entries.asSequence()
            .filter { it.name.startsWith("xl/worksheets/") && it.name.endsWith(".xml") }
            .firstOrNull()
        if (firstSheet == null) {
            throw IllegalArgumentException("No worksheets found in XLSX package")
        }
        return firstSheet
    }

    /** Builds worksheet XML for the edited grid. */
    private fun buildWorksheetXml(document: XlsxDocument): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("<sheetData>")
        val rowCount = maxOf(1, document.rows.size + 1) // header + data rows
        // Header row
        sb.append("<row r=\"1\">")
        document.headers.forEachIndexed { index, header ->
            val ref = columnRef(index + 1) + "1"
            sb.append("<c r=\"$ref\" t=\"inlineStr\"><is><t>")
            sb.append(escapeXml(header))
            sb.append("</t></is></c>")
        }
        sb.append("</row>")
        // Data rows
        document.rows.forEachIndexed { rowIndex, row ->
            val r = rowIndex + 2
            sb.append("<row r=\"$r\">")
            row.forEachIndexed { colIndex, value ->
                val ref = columnRef(colIndex + 1) + "$r"
                sb.append("<c r=\"$ref\" t=\"inlineStr\"><is><t>")
                sb.append(escapeXml(value))
                sb.append("</t></is></c>")
            }
            sb.append("</row>")
        }
        sb.append("</sheetData>")
        sb.append("</worksheet>")
        return sb.toString()
    }

    /** Convert 0-based column index to Excel column letters (0->A, 25->Z, 26->AA). */
    private fun columnRef(oneBasedCol: Int): String {
        var col = oneBasedCol
        val sb = StringBuilder()
        while (col > 0) {
            col--
            sb.insert(0, ('A'.code + col % 26).toChar())
            col /= 26
        }
        return sb.toString()
    }

    private fun escapeXml(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
