package com.kagzio.doc.core.docx

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.toColorInt
import javax.inject.Inject
import org.apache.poi.xwpf.usermodel.XWPFDocument
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a DOCX document into page images suitable for the page-based viewer (HorizontalPager).
 *
 * Extracts paragraph text from the DOCX using Apache POI, splits it into pages (chunks of text
 * that fit on a single page), renders each page's text to a Bitmap, saves the bitmaps to the
 * app cache directory, and returns the list of image file paths.
 *
 * This allows DOCX documents to be viewed with the same HorizontalPager + toolbar UI as PDF
 * and scanned documents, while the original .docx bytes are preserved for download/share.
 */
class DocxPageRenderer @Inject constructor() {

    private val textPaint = Paint().apply {
        color = Color.BLACK
        textSize = 16f
        isAntiAlias = true
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.NORMAL)
    }

    private val titlePaint = Paint().apply {
        color = "#1A73E8".toColorInt()
        textSize = 18f
        isAntiAlias = true
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    }

    private val backgroundPaint = Paint().apply {
        color = Color.WHITE
    }

    /** Page dimensions in pixels (A4-ish ratio at 150 DPI). */
    private val PAGE_WIDTH = 1240
    private val PAGE_HEIGHT = 1754

    private val MARGIN = 80f
    private val LINE_HEIGHT = 26f
    private val PARAGRAPH_GAP = 14f

    /** Maximum characters per line before wrapping. */
    private val MAX_CHARS_PER_LINE = 90

    /**
     * Renders a DOCX document to page images.
     *
     * @param docxBytes The raw DOCX file bytes.
     * @param cacheDir Directory to save rendered page images.
     * @param prefix Filename prefix for saved page images.
     * @return List of absolute file paths to the rendered page images.
     */
    fun renderPages(docxBytes: ByteArray, cacheDir: File, prefix: String): List<String> {
        val paragraphs = extractParagraphs(docxBytes)
        if (paragraphs.isEmpty()) {
            return renderBlankPage(cacheDir, prefix)
        }

        val pagePaths = mutableListOf<String>()
        var pageIndex = 0
        var currentPageLines = mutableListOf<String>()

        for (paragraph in paragraphs) {
            val wrappedLines = wrapText(paragraph, textPaint, PAGE_WIDTH - 2 * MARGIN, MAX_CHARS_PER_LINE)
            for (line in wrappedLines) {
                if (currentPageLines.size >= maxLinesPerPage()) {
                    // Page is full, save it and start a new one
                    val path = savePageImage(currentPageLines.toList(), cacheDir, prefix, pageIndex)
                    pagePaths.add(path)
                    pageIndex++
                    currentPageLines = mutableListOf()
                }
                currentPageLines.add(line)
            }
            // Add paragraph gap
            if (currentPageLines.size < maxLinesPerPage()) {
                currentPageLines.add("") // empty line as paragraph separator
            }
        }

        // Save the last page if it has content
        if (currentPageLines.isNotEmpty()) {
            val path = savePageImage(currentPageLines.toList(), cacheDir, prefix, pageIndex)
            pagePaths.add(path)
        }

        return pagePaths
    }

    private fun maxLinesPerPage(): Int {
        val availableHeight = PAGE_HEIGHT - 2 * MARGIN - 40 // reserve space for title
        return (availableHeight / LINE_HEIGHT).toInt().coerceAtLeast(1)
    }

    private fun extractParagraphs(docxBytes: ByteArray): List<String> {
        return XWPFDocument(ByteArrayInputStream(docxBytes)).use { document ->
            buildList {
                document.paragraphs.mapNotNullTo(this) { it.text.takeIf(String::isNotBlank) }
                document.tables.forEach { table ->
                    table.rows.forEach { row ->
                        row.tableCells.forEach { cell ->
                            cell.paragraphs.mapNotNullTo(this) { it.text.takeIf(String::isNotBlank) }
                        }
                    }
                }
                document.headerList.forEach { header ->
                    header.paragraphs.mapNotNullTo(this) { it.text.takeIf(String::isNotBlank) }
                }
                document.footerList.forEach { footer ->
                    footer.paragraphs.mapNotNullTo(this) { it.text.takeIf(String::isNotBlank) }
                }
            }
        }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxCharsPerLine: Int): List<String> {
        val lines = mutableListOf<String>()
        val words = text.split(" ")
        var currentLine = ""

        for (word in words) {
            val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
            if (paint.measureText(candidate) <= maxWidth && candidate.length <= maxCharsPerLine) {
                currentLine = candidate
            } else {
                if (currentLine.isNotEmpty()) {
                    lines.add(currentLine)
                }
                currentLine = word
            }
        }
        if (currentLine.isNotEmpty()) {
            lines.add(currentLine)
        }
        return if (lines.isEmpty()) listOf(text) else lines
    }

    private fun savePageImage(lines: List<String>, cacheDir: File, prefix: String, pageIndex: Int): String {
        val bitmap = Bitmap.createBitmap(PAGE_WIDTH, PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Draw background
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), backgroundPaint)

        var y = MARGIN
        val titleLine = lines.firstOrNull() ?: ""

        // Draw title (first non-empty line) if it's short enough to be a title
        if (titleLine.isNotBlank() && titleLine.length < 60) {
            canvas.drawText(titleLine, MARGIN, y, titlePaint)
            y += (LINE_HEIGHT * 1.5f).toInt().toFloat()
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, textPaint)
            y += PARAGRAPH_GAP
        }

        // Draw body lines
        val startIndex = if (titleLine.isNotBlank() && titleLine.length < 60) 1 else 0
        for (i in startIndex until lines.size) {
            val line = lines[i]
            if (y + LINE_HEIGHT > PAGE_HEIGHT - MARGIN) break
            if (line.isBlank()) {
                y += PARAGRAPH_GAP
            } else {
                canvas.drawText(line, MARGIN, y, textPaint)
                y += LINE_HEIGHT
            }
        }

        val file = File(cacheDir, "${prefix}_page_${pageIndex}.png")
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
        }
        bitmap.recycle()

        return file.absolutePath
    }

    private fun renderBlankPage(cacheDir: File, prefix: String): List<String> {
        val bitmap = Bitmap.createBitmap(PAGE_WIDTH, PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), backgroundPaint)

        val textPaint = Paint().apply {
            color = Color.GRAY
            textSize = 20f
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Empty Document", PAGE_WIDTH / 2f, PAGE_HEIGHT / 2f, textPaint)

        val file = File(cacheDir, "${prefix}_page_0.png")
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
        }
        bitmap.recycle()

        return listOf(file.absolutePath)
    }
}
