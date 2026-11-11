package com.chirag.scanapp.core.xlsx

import javax.inject.Inject
import java.io.File
import java.util.regex.Matcher
import java.util.regex.Pattern
import java.util.zip.ZipFile

/**
 * Dependency-free XLSX first-sheet parser.
 *
 * Reads an `.xlsx` ZIP package using only the Android SDK (`java.util.zip`) plus simple
 * string scanning of the embedded XML (no `XmlPullParser`, which can be flaky on some
 * test/Robolectric environments).
 *
 *   - `xl/workbook.xml` + `xl/_rels/workbook.xml.rels` to locate the first worksheet.
   *   - `xl/sharedStrings.xml` (if present) to resolve `t="s"` shared-string cells.
   *   - The first `xl/worksheets/sheetN.xml` to read rows/cells.
 *
 * Cells are read as their string value (shared strings resolved, inline strings taken as-is,
 * numbers/booleans converted to their text form). Only the first worksheet is parsed; every
 * other sheet is preserved verbatim on write-back but not surfaced for editing.
 */
class XlsxParser @Inject constructor() {

    fun parse(bytes: ByteArray): XlsxDocument {
        val tmp = File.createTempFile("xlsx_", null)
        tmp.outputStream().use { it.write(bytes) }
        return try {
            ZipFile(tmp).use { zip ->
                val sheetEntry = resolveFirstSheet(zip)
                val sharedStrings = readSharedStrings(zip)
                val worksheetXml = zip.getInputStream(sheetEntry).bufferedReader().use { it.readText() }
                val sheetName = readSheetName(zip, sheetEntry)
                val (headers, rows) = parseSheetXml(worksheetXml, sharedStrings)
                XlsxDocument(sheetName = sheetName, headers = headers, rows = rows)
            }
        } finally {
            tmp.delete()
        }
    }

    /** Finds the first worksheet entry (xl/worksheets/sheet*.xml) in the package. */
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

    /** Reads the first sheet's name from xl/workbook.xml (falls back to file name). */
    private fun readSheetName(zip: ZipFile, sheetEntry: java.util.zip.ZipEntry): String {
        val sheetFileName = sheetEntry.name.substringAfterLast("/")
        val wbEntry = zip.getEntry("xl/workbook.xml") ?: return sheetFileName
        val wbXml = zip.getInputStream(wbEntry).bufferedReader().use { it.readText() }
        val sheetRegex = Pattern.compile("""<sheet[^>]*\sname=["']([^"']+)["']""")
        val match = sheetRegex.matcher(wbXml)
        return if (match.find()) match.group(1) else sheetFileName
    }

    /** Reads shared strings from xl/sharedStrings.xml. */
    private fun readSharedStrings(zip: ZipFile): List<String> {
        val entry = zip.getEntry("xl/sharedStrings.xml") ?: return emptyList()
        val xml = zip.getInputStream(entry).bufferedReader().use { it.readText() }
        val strings = mutableListOf<String>()
        val siRegex = Pattern.compile("""<si>[\s\S]*?</si>""")
        val siMatcher = siRegex.matcher(xml)
        while (siMatcher.find()) {
            val siBlock = siMatcher.group()
            val tRegex = Pattern.compile("""<t[^>]*>([\s\S]*?)</t>""")
            val tMatch = tRegex.matcher(siBlock)
            if (tMatch.find()) {
                strings.add(tMatch.group(1))
            }
        }
        return strings
    }

    /** Parses worksheet XML string into (headers, rows). */
    private fun parseSheetXml(xml: String, sharedStrings: List<String>): Pair<List<String>, List<List<String>>> {
        val records = mutableListOf<MutableList<String>>()

        // Extract everything between <sheetData> and </sheetData>
        val sheetDataRegex = Pattern.compile("""<sheetData>([\s\S]*?)</sheetData>""")
        val sheetDataMatch = sheetDataRegex.matcher(xml)
        val sheetData = if (sheetDataMatch.find()) sheetDataMatch.group(1) else ""

        // Find all <row ...>...</row> blocks
        val rowRegex = Pattern.compile("""<row[^>]*>([\s\S]*?)</row>""")
        val rowMatcher = rowRegex.matcher(sheetData)
        while (rowMatcher.find()) {
            val rowXml = rowMatcher.group(1)
            val current = mutableListOf<String>()
            val lastCol = IntArray(1)

            // Cells with explicit t attribute
            val cellRegex = Pattern.compile(
                """<c[^>]*r=["']([A-Z]+[0-9]+)["'][^>]*t=["']([^"']*)["'][^>]*>([\s\S]*?)</c>""")
            val cellMatcher = cellRegex.matcher(rowXml)
            while (cellMatcher.find()) {
                val ref = cellMatcher.group(1)
                val cellType = cellMatcher.group(2)
                val innerXml = cellMatcher.group(3)
                val colIdx = columnIndexFromRef(ref)
                while (current.size < colIdx) {
                    current.add("")
                }
                lastCol[0] = colIdx
                val value = extractCellValue(innerXml, cellType, sharedStrings)
                current.add(value)
            }

            // Cells without t attribute
            val noTRegex = Pattern.compile("""<c r=["']([A-Z]+[0-9]+)["'][^>]*>([\s\S]*?)</c>""")
            val noTMatcher = noTRegex.matcher(rowXml)
            while (noTMatcher.find()) {
                val ref = noTMatcher.group(1)
                val innerXml = noTMatcher.group(2)
                val colIdx = columnIndexFromRef(ref)
                if (colIdx <= lastCol[0] && current.size > colIdx && current[colIdx].isNotEmpty()) {
                    continue
                }
                while (current.size < colIdx) {
                    current.add("")
                }
                val value = extractCellValue(innerXml, "n", sharedStrings)
                while (current.size <= colIdx) {
                    current.add("")
                }
                current[colIdx] = value
            }

            records.add(current)
        }

        // Drop a single trailing blank record left by a final empty row.
        while (records.isNotEmpty() && records.last().all { it.isEmpty() }) {
            records.removeAt(records.lastIndex)
        }

        val parsed = records.map { it.toList() }
        val headerLine = parsed.firstOrNull() ?: emptyList()
        val dataLines = parsed.drop(1)
        val width = maxOf(headerLine.size, dataLines.maxOfOrNull { it.size } ?: 0)
        val headers = pad(headerLine, width)
        val rows = dataLines.map { pad(it, width) }
        return headers to rows
    }

    /** Extracts the cell value from inner XML based on cell type. */
    private fun extractCellValue(innerXml: String, cellType: String, sharedStrings: List<String>): String {
        // <v>VALUE</v>
        val vRegex = Pattern.compile("""<v>([\s\S]*?)</v>""")
        val vMatch = vRegex.matcher(innerXml)
        val raw = if (vMatch.find()) vMatch.group(1) else ""

        // <is><t>VALUE</t></is>
        val isTRegex = Pattern.compile("""<is><t>([\s\S]*?)</t></is>""")
        val isTMatch = isTRegex.matcher(innerXml)
        val inlineValue = if (isTMatch.find()) isTMatch.group(1) else null

        return when (cellType) {
            "s" -> {
                val idx = raw.toIntOrNull()
                if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
            }
            "inlineStr", "str" -> inlineValue ?: raw
            "b" -> if (raw == "1") "true" else "false"
            else -> raw // "n" (number), "e" (error), or anything else
        }
    }

    /** Convert column letter(s) to 0-based index (A->0, Z->25, AA->26). */
    private fun columnIndexFromRef(ref: String): Int {
        var result = 0
        for (c in ref) {
            if (c.isUpperCase()) {
                result = result * 26 + (c.code - 'A'.code + 1)
            }
        }
        return result.coerceAtLeast(1) - 1
    }

    private fun pad(row: List<String>, width: Int): List<String> =
        if (row.size >= width) row else row + List(width - row.size) { "" }
}
