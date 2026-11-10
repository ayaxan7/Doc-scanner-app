package com.chirag.scanapp.core.csv

/**
 * An in-memory CSV document: a header row plus zero or more data rows.
 * Rows are normalized to a fixed width (ragged rows are padded with empty cells)
 * so the editor grid never has to deal with jagged data.
 */
data class CsvDocument(
    val headers: List<String>,
    val rows: List<List<String>>,
) {
    val columnCount: Int get() = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)
}

/**
 * Dependency-free RFC4180-ish CSV parser.
 * - Strips a leading UTF-8 BOM.
 * - Sniffs the delimiter (`,`, `;`, `\t`) from the first non-empty line.
 * - Handles quoted fields, embedded delimiters/newlines and escaped quotes (`""`).
 */
class CsvParser private constructor(private val delimiter: Char) {

    companion object {
        fun parse(text: String): CsvDocument {
            val content = text.removePrefix("\uFEFF")
            if (content.isBlank()) return CsvDocument(emptyList(), emptyList())

            val lines = content.split(Regex("\r\n|\n|\r"))
            val firstNonEmpty = lines.indexOfFirst { it.isNotBlank() }
            val delimiter = if (firstNonEmpty >= 0) sniffDelimiter(lines[firstNonEmpty]) else ','
            val parser = CsvParser(delimiter)

            val records = mutableListOf<MutableList<String>>()
            var current = mutableListOf<String>()
            var field = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < content.length) {
                val c = content[i]
                if (inQuotes) {
                    if (c == '"') {
                        if (i + 1 < content.length && content[i + 1] == '"') {
                            field.append('"')
                            i += 2
                        } else {
                            inQuotes = false
                            i++
                        }
                    } else {
                        field.append(c)
                        i++
                    }
                } else if (c == '"') {
                    inQuotes = true
                    i++
                } else if (c == delimiter) {
                    current.add(field.toString())
                    field.setLength(0)
                    i++
                } else if (c == '\n') {
                    current.add(field.toString())
                    field.setLength(0)
                    records.add(current)
                    current = mutableListOf()
                    i++
                } else if (c == '\r') {
                    if (i + 1 < content.length && content[i + 1] == '\n') i++
                    current.add(field.toString())
                    field.setLength(0)
                    records.add(current)
                    current = mutableListOf()
                    i++
                } else {
                    field.append(c)
                    i++
                }
            }
            if (field.length > 0 || current.isNotEmpty()) {
                current.add(field.toString())
                records.add(current)
            }

            // Drop a single trailing blank record left by a final newline.
            while (records.isNotEmpty() && records.last().all { it.isEmpty() }) {
                records.removeAt(records.lastIndex)
            }

            val parsed = records.map { it.toList() }
            val headerLine = parsed.firstOrNull() ?: emptyList()
            val dataLines = parsed.drop(1)
            val width = maxOf(headerLine.size, dataLines.maxOfOrNull { it.size } ?: 0)
            val headers = pad(headerLine, width)
            val rows = dataLines.map { pad(it, width) }
            return CsvDocument(headers, rows)
        }

        private fun sniffDelimiter(line: String): Char {
            val counts = mutableMapOf(',' to 0, ';' to 0, '\t' to 0)
            for (c in line) if (c in counts) counts[c] = counts[c]!! + 1
            return counts.entries.maxByOrNull { it.value }?.key ?: ','
        }

        private fun pad(row: List<String>, width: Int): List<String> =
            if (row.size >= width) row else row + List(width - row.size) { "" }
    }
}

/**
 * Dependency-free CSV serializer, the inverse of [CsvParser.parse].
 * Quotes fields that contain the delimiter, a quote, or a line break; escapes
 * inner quotes by doubling them.
 */
class CsvSerializer(private val delimiter: Char = ',') {

    fun serialize(document: CsvDocument): String {
        val sb = StringBuilder()
        sb.append(encodeRow(document.headers))
        document.rows.forEach { sb.append(encodeRow(it)) }
        return sb.toString()
    }

    private fun encodeRow(row: List<String>): String =
        row.joinToString(delimiter.toString()) { encode(it) } + "\n"

    private fun encode(value: String): String =
        if (value.any { it == delimiter || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else value
}
