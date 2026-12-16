package com.kagzio.doc.core.docx

import android.content.Context
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.poi.xwpf.usermodel.*
import org.apache.poi.hwpf.HWPFDocument

/** Local, read-only Office rendering. Only generated markup is sent to the viewer. */
class WordHtmlRenderer @Inject constructor(@ApplicationContext private val context: Context) {
    private fun escape(value: String) = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
    private fun color(value: String?): String? = value?.takeIf { it.matches(Regex("[0-9a-fA-F]{6}")) }
    private fun elements(items: List<IBodyElement>): String = buildString {
        items.forEach { element ->
            when (element) {
                is XWPFParagraph -> {
                    val align = when(element.alignment) { ParagraphAlignment.CENTER -> "center"; ParagraphAlignment.RIGHT -> "right"; ParagraphAlignment.BOTH -> "justify"; else -> "left" }
                    append("<p style=\"text-align:$align;white-space:pre-wrap\">")
                    if (element.numID != null) append("&#8226; ")
                    element.runs.forEach { run ->
                        val css = buildString {
                            if (run.isBold) append("font-weight:bold;")
                            if (run.isItalic) append("font-style:italic;")
                            if (run.isStrikeThrough) append("text-decoration:line-through;")
                            else if (run.underline != UnderlinePatterns.NONE) append("text-decoration:underline;")
                            color(run.color)?.let { append("color:#$it;") }
                            val size = run.fontSizeAsDouble
                            if (size != null && size > 0 && size < 200) append("font-size:${size}pt;")
                        }
                        append("<span style=\"$css\">${escape(run.text()).replace("\n", "<br>")}</span>")
                        run.embeddedPictures.forEach { picture ->
                            val data = picture.pictureData
                            if (data != null && data.data.size <= 8 * 1024 * 1024 && data.pictureType in listOf(5, 6, 7)) {
                                val mime = when(data.pictureType) { 5 -> "image/jpeg"; 6 -> "image/png"; else -> "image/gif" }
                                append("<img alt=\"Document image\" src=\"data:$mime;base64,${Base64.encodeToString(data.data, Base64.NO_WRAP)}\">")
                            }
                        }
                    }
                    append("</p>")
                }
                is XWPFTable -> {
                    append("<table>")
                    element.rows.forEach { row ->
                        append("<tr>")
                        row.tableCells.forEach { cell ->
                            val bg = color(cell.color)?.let { "background:#$it;" }.orEmpty()
                            append("<td style=\"$bg\">${elements(cell.bodyElements)}</td>")
                        }
                        append("</tr>")
                    }
                    append("</table>")
                }
            }
        }
    }
    suspend fun render(source: File): String = withContext(Dispatchers.IO) {
        require(source.isFile) { "Original Word file is missing. Please import it again." }
        require(source.length() <= 50L * 1024 * 1024) { "This Word file is too large to preview." }
        val body = source.inputStream().use { input ->
            if (source.extension.equals("doc", true)) HWPFDocument(input).use { document ->
                buildString {
                    val range = document.range
                    for (i in 0 until range.numParagraphs()) {
                        val paragraph = range.getParagraph(i)
                        append("<p>")
                        for (j in 0 until paragraph.numCharacterRuns()) {
                            val run = paragraph.getCharacterRun(j)
                            append("<span style=\"${if(run.isBold) "font-weight:bold;" else ""}${if(run.isItalic) "font-style:italic;" else ""}\">${escape(run.text()).replace("\r", "<br>")}</span>")
                        }
                        append("</p>")
                    }
                }
            } else XWPFDocument(input).use { document ->
                document.headerList.joinToString("") { elements(it.bodyElements) } + elements(document.bodyElements) + document.footerList.joinToString("") { elements(it.bodyElements) }
            }
        }
        require(body.length <= 24 * 1024 * 1024) { "This document is too complex to preview." }
        val html = """<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; style-src 'unsafe-inline'"><style>body{background:#fff;color:#222;font-family:serif;padding:20px;overflow-wrap:break-word}p{min-height:1em}table{border-collapse:collapse;max-width:100%}td{border:1px solid #bbb;padding:6px;vertical-align:top}img{max-width:100%;height:auto}</style></head><body dir="auto">${body.ifBlank { "<p>This document is empty.</p>" }}</body></html>"""
        File.createTempFile("word_html_", ".html", context.cacheDir).also { it.writeText(html) }.absolutePath
    }
}
