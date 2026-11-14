package com.chirag.scanapp.core.legacy

/**
 * An in-memory XLS document: one worksheet's header row plus zero or more data rows.
 * Rows are normalized to a fixed width so the editor grid never has to deal with jagged data.
 */
data class XlsDocument(
    val sheetName: String,
    val headers: List<String>,
    val rows: List<List<String>>,
) {
    val columnCount: Int get() = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)
}
