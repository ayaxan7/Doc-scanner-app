package com.chirag.scanapp.core.xlsx

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import javax.inject.Inject
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.graphics.toColorInt
import androidx.core.graphics.createBitmap

/**
 * Generates a thumbnail preview image for CSV/XLSX documents.
 * Renders the first sheet's grid (headers + first few data rows) into a Bitmap
 * suitable for display as a document card thumbnail on the home screen.
 */
class DocumentThumbnailGenerator @Inject constructor() {

    private val headerPaint = Paint().apply {
        color = "#1A73E8".toColorInt()
        textSize = 14f
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    }

    private val cellPaint = Paint().apply {
        color = Color.BLACK
        textSize = 12f
        isAntiAlias = true
    }

    private val gridLinePaint = Paint().apply {
        color = "#CCCCCC".toColorInt()
        strokeWidth = 1f
        style = Paint.Style.STROKE
    }

    private val backgroundPaint = Paint().apply {
        color = Color.WHITE
    }

    private val headerBgPaint = Paint().apply {
        color = "#E8F0FE".toColorInt()
    }

    /** Maximum number of data rows to show in the thumbnail. */
    private val MAX_DATA_ROWS = 6

    /** Maximum number of columns to show. */
    private val MAX_COLUMNS = 5

    /**
     * Generates a thumbnail bitmap from CSV/XLSX document data.
     *
     * @param headers The column headers from the first row.
     * @param rows The data rows from the sheet.
     * @param width The desired thumbnail width in pixels.
     * @param height The desired thumbnail height in pixels.
     * @return A Bitmap representing the document preview.
     */
    fun generateThumbnail(
        headers: List<String>,
        rows: List<List<String>>,
        width: Int = 400,
        height: Int = 300
    ): Bitmap {
        return createBitmap(width, height).also { bitmap ->
            val canvas = Canvas(bitmap)

            // Draw background
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)

            // Calculate layout
            val padding = 16f
            val availableWidth = width - 2 * padding
            val availableHeight = height - 2 * padding

            val visibleColumns = headers.size.coerceAtMost(MAX_COLUMNS)
            val visibleRows = (rows.size + 1).coerceAtMost(MAX_DATA_ROWS + 1) // +1 for header row

            val cellWidth = availableWidth / visibleColumns
            val cellHeight = availableHeight / visibleRows

            // Draw grid lines and cells
            for (rowIndex in 0 until visibleRows) {
                for (colIndex in 0 until visibleColumns) {
                    val left = padding + colIndex * cellWidth
                    val top = padding + rowIndex * cellHeight
                    val right = left + cellWidth
                    val bottom = top + cellHeight

                    // Draw cell background
                    val cellRect = RectF(left, top, right, bottom)
                    if (rowIndex == 0) {
                        canvas.drawRect(cellRect, headerBgPaint)
                    } else {
                        canvas.drawRect(cellRect, backgroundPaint)
                    }

                    // Draw cell border
                    canvas.drawRect(cellRect, gridLinePaint)

                    // Draw cell text
                    val text: String
                    if (rowIndex == 0) {
                        text = headers.getOrElse(colIndex) { "" }
                    } else {
                        val rowData = rows.getOrElse(rowIndex - 1) { emptyList() }
                        text = rowData.getOrElse(colIndex) { "" }
                    }

                    if (text.isNotEmpty()) {
                        val paint = if (rowIndex == 0) headerPaint else cellPaint
                        val textWidth = paint.measureText(text)
                        val textHeight = -paint.ascent() + paint.descent()
                        val textX = left + (cellWidth - textWidth) / 2
                        val textY = top + (cellHeight + textHeight) / 2 - paint.descent()
                        canvas.drawText(text, textX, textY, paint)
                    }
                }
            }
        }
    }
}
