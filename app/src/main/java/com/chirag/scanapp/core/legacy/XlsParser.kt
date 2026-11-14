package com.chirag.scanapp.core.legacy

import javax.inject.Inject
import java.io.File
import java.io.FileInputStream
import org.apache.poi.hssf.usermodel.HSSFWorkbook
import org.apache.poi.ss.usermodel.CellType

/**
 * Dependency-based XLS first-sheet parser using Apache POI HSSF.
 *
 * Reads an `.xls` binary workbook and extracts the first worksheet's header row and data
 * rows as strings. Only text content is extracted; images, charts, and formatting are ignored
 * in this iteration.
 */
class XlsParser @Inject constructor() {

    /**
     * Parses an XLS file and returns the first-sheet document.
     *
     * @param bytes the raw XLS file bytes
     * @return the parsed first-sheet document
     * @throws IllegalArgumentException if the bytes are not a valid XLS file
     */
    fun parse(bytes: ByteArray): XlsDocument {
        val tmp = File.createTempFile("xls_", null)
        tmp.outputStream().use { it.write(bytes) }
        return try {
            HSSFWorkbook(FileInputStream(tmp)).use { workbook ->
                val sheet = workbook.getSheetAt(0)
                val sheetName = workbook.getSheetName(0)
                val headers = mutableListOf<String>()
                val rows = mutableListOf<MutableList<String>>()

                val rowIter = sheet.rowIterator()
                if (rowIter.hasNext()) {
                    val headerRow = rowIter.next()
                    for (cell in headerRow) {
                        headers.add(cellToString(cell))
                    }
                }
                while (rowIter.hasNext()) {
                    val row = rowIter.next()
                    val current = mutableListOf<String>()
                    for (cell in row) {
                        current.add(cellToString(cell))
                    }
                    rows.add(current)
                }
                XlsDocument(sheetName = sheetName, headers = headers, rows = rows)
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("Failed to parse XLS file: ${e.message}", e)
        } finally {
            tmp.delete()
        }
    }

    private fun cellToString(cell: org.apache.poi.ss.usermodel.Cell): String {
        return when (cell.cellType) {
            CellType.STRING -> cell.stringCellValue
            CellType.NUMERIC -> cell.numericCellValue.toString()
            CellType.BOOLEAN -> cell.booleanCellValue.toString()
            CellType.FORMULA -> cell.cellFormula
            else -> ""
        }
    }
}
