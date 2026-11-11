package com.chirag.scanapp.core.xlsx

/**
 * An in-memory XLSX document: one worksheet's header row plus zero or more data rows.
 * Rows are normalized to a fixed width (ragged rows are padded with empty cells)
 * so the editor grid never has to deal with jagged data.
 *
 * Only the first worksheet is parsed; other sheets in the workbook are preserved on write-back
 * but not surfaced for editing in this iteration.
 */
data class XlsxDocument(
    val sheetName: String,
    val headers: List<String>,
    val rows: List<List<String>>,
) {
    val columnCount: Int get() = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)
}
