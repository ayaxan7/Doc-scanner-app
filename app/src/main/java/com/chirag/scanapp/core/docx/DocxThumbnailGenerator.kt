package com.chirag.scanapp.core.docx

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.toColorInt
import javax.inject.Inject
import org.apache.poi.xwpf.usermodel.XWPFDocument
import java.io.ByteArrayInputStream

/**
 * Generates a thumbnail preview image for DOCX documents.
 *
 * Extracts paragraph text from the DOCX using Apache POI and renders the first page worth
 * of paragraphs into a Bitmap suitable for display as a document card thumbnail on the home
 * screen.
 */
class DocxThumbnailGenerator @Inject constructor() {

    private val textPaint = Paint().apply {
        color = Color.BLACK
        textSize = 14f
        isAntiAlias = true
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.NORMAL)
    }

    private val titlePaint = Paint().apply {
        color = "#1A73E8".toColorInt()
        textSize = 16f
        isAntiAlias = true
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    }

    private val backgroundPaint = Paint().apply {
        color = Color.WHITE
    }

    private val dividerPaint = Paint().apply {
        color = "#CCCCCC".toColorInt()
        strokeWidth = 1f
        style = Paint.Style.STROKE
    }

    /** Maximum number of paragraphs to render in the thumbnail. */
    private val MAX_PARAGRAPHS = 12

    /** Maximum characters per line before wrapping. */
    private val MAX_CHARS_PER_LINE = 55

    /**
     * Generates a thumbnail bitmap from a DOCX file.
     *
     * @param docxBytes The raw DOCX file bytes.
     * @param width The desired thumbnail width in pixels.
     * @param height The desired thumbnail height in pixels.
     * @return A Bitmap representing the document preview.
     * @throws IllegalArgumentException if the bytes are not a valid DOCX file.
     */
    fun generateThumbnail(docxBytes: ByteArray, width: Int = 400, height: Int = 300): Bitmap {
        return createBitmap(width, height).also { bitmap ->
            val canvas = Canvas(bitmap)

            // Draw background
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)

            // Extract paragraphs from DOCX
            val paragraphs = extractParagraphs(docxBytes)

            val padding = 16f
            val availableWidth = width - 2 * padding
            val availableHeight = height - 2 * padding

            var y = padding
            val lineHeight = textPaint.textSize * 1.3f

            // Render up to MAX_PARAGRAPHS paragraphs
            val paragraphsToRender = paragraphs.take(MAX_PARAGRAPHS)
            for ((index, paragraph) in paragraphsToRender.withIndex()) {
                if (y + lineHeight > padding + availableHeight) break

                val wrappedLines = wrapText(paragraph, textPaint, availableWidth, MAX_CHARS_PER_LINE)
                for (line in wrappedLines) {
                    if (y + lineHeight > padding + availableHeight) break
                    canvas.drawText(line, padding, y, textPaint)
                    y += lineHeight
                }

                // Small gap between paragraphs
                y += 6f

                if (index == 0) {
                    // Draw a divider under the first paragraph (title-like)
                    canvas.drawLine(padding, y, width - padding, y, dividerPaint)
                    y += 8f
                }
            }

            // If no content, show placeholder text
            if (paragraphs.isEmpty()) {
                canvas.drawText(
                    "DOCX Document",
                    padding,
                    height / 2f,
                    titlePaint
                )
            }
        }
    }

    /** Extracts paragraph text from DOCX bytes using Apache POI. */
    private fun extractParagraphs(docxBytes: ByteArray): List<String> {
        return XWPFDocument(ByteArrayInputStream(docxBytes)).use { document ->
            document.paragraphs.mapNotNull { it.text }
                .filter { it.isNotBlank() }
        }
    }

    /** Wraps [text] to fit within [maxWidth] using [paint], optionally capped at [maxCharsPerLine]. */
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

    private fun createBitmap(width: Int, height: Int): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
}
