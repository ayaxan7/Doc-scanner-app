package com.kagzio.doc.data.file

import java.io.File

enum class ToolFileFamily {
    PDF,
    WORD,
    IMAGE,
    TEXT,
    CSV,
    EXCEL,
    ZIP,
    OTHER,
}

object FileFormatSupport {

    val allNonExcelMimeTypes: Array<String> = arrayOf(
        "application/pdf",
        "application/x-pdf",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.google-apps.document",
        "application/rtf",
        "text/rtf",
        "application/vnd.oasis.opendocument.text",
        "image/*",
        "text/plain",
        "text/csv",
        "text/comma-separated-values",
        "application/csv",
    )

    fun detectFamily(fileNameOrPath: String?, mimeType: String? = null): ToolFileFamily {
        val ext = fileNameOrPath
            ?.substringAfterLast('/', fileNameOrPath)
            ?.substringAfterLast('.', "")
            ?.lowercase()
            .orEmpty()

        val mime = mimeType?.lowercase().orEmpty()

        return when {
            ext in setOf("xls", "xlsx", "xlsm", "xlsb") ||
                mime.contains("spreadsheet") ||
                mime == "application/vnd.ms-excel" -> ToolFileFamily.EXCEL

            ext == "pdf" || mime == "application/pdf" || mime == "application/x-pdf" -> ToolFileFamily.PDF

            ext in setOf("doc", "docx", "rtf", "odt") ||
                mime == "application/msword" ||
                mime == "application/vnd.google-apps.document" ||
                mime.contains("wordprocessingml") ||
                mime.contains("opendocument.text") ||
                mime == "application/rtf" ||
                mime == "text/rtf" -> ToolFileFamily.WORD

            ext in setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif", "tif", "tiff") ||
                mime.startsWith("image/") -> ToolFileFamily.IMAGE

            ext == "csv" || mime == "text/csv" || mime == "text/comma-separated-values" || mime == "application/csv" ->
                ToolFileFamily.CSV

            ext == "txt" || mime == "text/plain" -> ToolFileFamily.TEXT

            ext == "zip" || mime == "application/zip" -> ToolFileFamily.ZIP

            else -> ToolFileFamily.OTHER
        }
    }

    fun isExcel(fileNameOrPath: String?, mimeType: String? = null): Boolean =
        detectFamily(fileNameOrPath, mimeType) == ToolFileFamily.EXCEL

    fun supportsTool(toolId: String, fileNameOrPath: String?, mimeType: String? = null): Boolean {
        if (toolId == "summary") return true
        val family = detectFamily(fileNameOrPath, mimeType)
        return when (toolId) {
            "compress", "merge", "convert" -> family in setOf(
                ToolFileFamily.PDF,
                ToolFileFamily.WORD,
                ToolFileFamily.IMAGE,
                ToolFileFamily.TEXT,
                ToolFileFamily.CSV,
            )
            "split" -> family in setOf(
                ToolFileFamily.PDF,
                ToolFileFamily.WORD,
                ToolFileFamily.TEXT,
                ToolFileFamily.CSV,
            )
            else -> false
        }
    }

    fun canMergeTogether(first: ToolFileFamily, second: ToolFileFamily): Boolean {
        if (first !in setOf(
                ToolFileFamily.PDF,
                ToolFileFamily.WORD,
                ToolFileFamily.IMAGE,
                ToolFileFamily.TEXT,
                ToolFileFamily.CSV,
            )
        ) return false
        return first == second
    }

    fun mimeTypesForFamily(family: ToolFileFamily?): Array<String> = when (family) {
        ToolFileFamily.PDF -> arrayOf("application/pdf", "application/x-pdf")
        ToolFileFamily.WORD -> arrayOf(
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.google-apps.document",
            "application/rtf",
            "text/rtf",
            "application/vnd.oasis.opendocument.text",
        )
        ToolFileFamily.IMAGE -> arrayOf("image/*")
        ToolFileFamily.TEXT -> arrayOf("text/plain")
        ToolFileFamily.CSV -> arrayOf("text/csv", "text/comma-separated-values", "application/csv")
        null, ToolFileFamily.EXCEL, ToolFileFamily.ZIP, ToolFileFamily.OTHER -> allNonExcelMimeTypes
    }

    fun normalizeFileName(rawName: String, mimeType: String?): String {
        if (mimeType.equals("application/vnd.google-apps.document", ignoreCase = true) &&
            !rawName.contains('.')
        ) {
            return "$rawName.docx"
        }
        return rawName
    }

    fun copyUriToFile(context: android.content.Context, uri: android.net.Uri, destFile: File): Boolean {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)
        if (mime.equals("application/vnd.google-apps.document", ignoreCase = true)) {
            val afd = runCatching {
                resolver.openTypedAssetFileDescriptor(
                    uri,
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    null,
                )
            }.getOrNull() ?: runCatching {
                resolver.openTypedAssetFileDescriptor(uri, "application/pdf", null)
            }.getOrNull()
            if (afd != null) {
                afd.use { descriptor ->
                    descriptor.createInputStream().use { input ->
                        destFile.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                return true
            }
        }
        return runCatching {
            resolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } != null
        }.getOrDefault(false)
    }

    fun familyDisplayName(family: ToolFileFamily): String = when (family) {
        ToolFileFamily.PDF -> "PDF"
        ToolFileFamily.WORD -> "Word"
        ToolFileFamily.IMAGE -> "Image"
        ToolFileFamily.TEXT -> "Text"
        ToolFileFamily.CSV -> "CSV"
        ToolFileFamily.EXCEL -> "Excel"
        ToolFileFamily.ZIP -> "ZIP"
        ToolFileFamily.OTHER -> "File"
    }

    fun readWordTextLines(file: File): List<String> {
        val ext = file.extension.lowercase()
        val rawText = runCatching {
            file.inputStream().use { input ->
                if (ext == "doc") {
                    org.apache.poi.hwpf.HWPFDocument(input).use { doc ->
                        val range = doc.range
                        buildString {
                            for (i in 0 until range.numParagraphs()) {
                                val text = range.getParagraph(i).text().replace("\r", "").trimEnd()
                                if (text.isNotEmpty()) appendLine(text)
                            }
                        }
                    }
                } else {
                    org.apache.poi.xwpf.usermodel.XWPFDocument(input).use { doc ->
                        buildString {
                            doc.paragraphs.forEach { p ->
                                if (p.text.isNotEmpty()) appendLine(p.text)
                            }
                            doc.tables.forEach { table ->
                                table.rows.forEach { row ->
                                    val rowText = row.tableCells.joinToString(" | ") { it.text.trim() }
                                    if (rowText.isNotBlank()) appendLine(rowText)
                                }
                            }
                        }
                    }
                }
            }
        }.getOrElse {
            file.readText()
        }
        return rawText.lines().ifEmpty { listOf("") }
    }

    data class WordPictureData(
        val bytes: ByteArray,
        val pictureType: Int,
        val fileName: String,
    )

    data class WordRunData(
        val text: String,
        val isBold: Boolean = false,
        val isItalic: Boolean = false,
        val colorHex: String? = null,
        val fontSizePt: Int? = null,
        val pictures: List<WordPictureData> = emptyList(),
    )

    data class WordParagraphData(
        val runs: List<WordRunData>,
        val alignment: org.apache.poi.xwpf.usermodel.ParagraphAlignment = org.apache.poi.xwpf.usermodel.ParagraphAlignment.LEFT,
    ) {
        val plainText: String get() = runs.joinToString("") { it.text }
    }

    data class WordPageContent(
        val paragraphs: List<WordParagraphData>,
    )

    fun extractWordPages(file: File): List<WordPageContent> {
        val ext = file.extension.lowercase()
        if (ext == "docx") {
            val parsed = runCatching {
                file.inputStream().use { input ->
                    org.apache.poi.xwpf.usermodel.XWPFDocument(input).use { doc ->
                        val pages = mutableListOf<MutableList<WordParagraphData>>()
                        var current = mutableListOf<WordParagraphData>()
                        var currentLineCount = 0

                        fun flushPage() {
                            if (current.isNotEmpty()) {
                                pages.add(current)
                                current = mutableListOf()
                                currentLineCount = 0
                            }
                        }

                        doc.bodyElements.forEach { element ->
                            when (element) {
                                is org.apache.poi.xwpf.usermodel.XWPFParagraph -> {
                                    if (element.isPageBreak && current.isNotEmpty()) {
                                        flushPage()
                                    }
                                    val runsData = mutableListOf<WordRunData>()
                                    var hasBreakInside = false
                                    var hasPicture = false
                                    element.runs.forEach { run ->
                                        val pics = run.embeddedPictures.mapNotNull { pic ->
                                            val data = pic.pictureData ?: return@mapNotNull null
                                            if (data.data.isEmpty()) return@mapNotNull null
                                            hasPicture = true
                                            WordPictureData(
                                                bytes = data.data,
                                                pictureType = data.pictureType,
                                                fileName = data.fileName ?: "image.png",
                                            )
                                        }
                                        val txt = run.text().orEmpty()
                                        if (txt.isNotEmpty() || pics.isNotEmpty()) {
                                            runsData.add(
                                                WordRunData(
                                                    text = txt,
                                                    isBold = run.isBold,
                                                    isItalic = run.isItalic,
                                                    colorHex = run.color,
                                                    fontSizePt = run.fontSizeAsDouble?.toInt()?.takeIf { it > 0 },
                                                    pictures = pics,
                                                ),
                                            )
                                        }
                                        val brList = run.ctr.brList
                                        if (brList.any { it.type == org.openxmlformats.schemas.wordprocessingml.x2006.main.STBrType.PAGE }) {
                                            hasBreakInside = true
                                        }
                                    }

                                    if (runsData.isNotEmpty()) {
                                        current.add(WordParagraphData(runsData, element.alignment))
                                        val textLines = (runsData.sumOf { it.text.length } / 75).coerceAtLeast(1)
                                        currentLineCount += if (hasPicture) 20 else textLines
                                    }

                                    if (hasBreakInside || (hasPicture && currentLineCount >= 20) || currentLineCount >= 38) {
                                        flushPage()
                                    }
                                }
                                is org.apache.poi.xwpf.usermodel.XWPFTable -> {
                                    element.rows.forEach { row ->
                                        val rowText = row.tableCells.joinToString(" | ") { it.text.trim() }
                                        if (rowText.isNotBlank()) {
                                            current.add(WordParagraphData(listOf(WordRunData(rowText))))
                                            currentLineCount += 1
                                            if (currentLineCount >= 38) flushPage()
                                        }
                                    }
                                }
                            }
                        }
                        flushPage()
                        pages.map { WordPageContent(it) }
                    }
                }
            }.getOrNull()
            if (!parsed.isNullOrEmpty()) return parsed
        }

        // Legacy .doc / .rtf / .odt / fallback
        val lines = readWordTextLines(file)
        return lines.chunked(38).ifEmpty { listOf(listOf("")) }.map { chunk ->
            WordPageContent(chunk.map { WordParagraphData(listOf(WordRunData(it))) })
        }
    }

    fun renderWordPageThumbnail(
        page: WordPageContent,
        width: Int = 320,
        height: Int = 440,
    ): android.graphics.Bitmap {
        val bmp = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.WHITE)
        val canvas = android.graphics.Canvas(bmp)

        val firstPic = page.paragraphs.asSequence()
            .flatMap { it.runs.asSequence() }
            .flatMap { it.pictures.asSequence() }
            .firstOrNull()

        if (firstPic != null) {
            val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(firstPic.bytes, 0, firstPic.bytes.size, opts)
            var sample = 1
            while ((opts.outWidth / sample) > width * 2 || (opts.outHeight / sample) > height * 2) {
                sample *= 2
            }
            val picBmp = android.graphics.BitmapFactory.decodeByteArray(
                firstPic.bytes,
                0,
                firstPic.bytes.size,
                android.graphics.BitmapFactory.Options().apply { inSampleSize = sample },
            )
            if (picBmp != null) {
                val scale = minOf(
                    (width - 16f) / picBmp.width.coerceAtLeast(1),
                    (height - 16f) / picBmp.height.coerceAtLeast(1),
                )
                val drawW = picBmp.width * scale
                val drawH = picBmp.height * scale
                val left = (width - drawW) / 2f
                val top = (height - drawH) / 2f
                canvas.drawBitmap(
                    picBmp,
                    null,
                    android.graphics.RectF(left, top, left + drawW, top + drawH),
                    android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG),
                )
                picBmp.recycle()
                return bmp
            }
        }

        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.DKGRAY
            textSize = (width / 32f).coerceIn(9f, 20f)
        }
        val lineStep = paint.textSize * 1.25f
        var y = lineStep + 8f
        for (p in page.paragraphs) {
            val text = p.plainText.trim()
            if (text.isEmpty()) continue
            for (line in text.chunked(48)) {
                if (y > height - 10f) break
                canvas.drawText(line, 12f, y, paint)
                y += lineStep
            }
            if (y > height - 10f) break
        }
        return bmp
    }

    fun writeWordPagesToDocx(pages: List<WordPageContent>, outputFile: File) {
        org.apache.poi.xwpf.usermodel.XWPFDocument().use { targetDoc ->
            pages.forEachIndexed { pageIdx, pageContent ->
                if (pageIdx > 0) {
                    targetDoc.createParagraph().createRun().addBreak(org.apache.poi.xwpf.usermodel.BreakType.PAGE)
                }
                pageContent.paragraphs.forEach { pData ->
                    val dstP = targetDoc.createParagraph()
                    dstP.alignment = pData.alignment
                    pData.runs.forEach { rData ->
                        val dstRun = dstP.createRun()
                        dstRun.isBold = rData.isBold
                        dstRun.isItalic = rData.isItalic
                        rData.colorHex?.let { dstRun.color = it }
                        rData.fontSizePt?.let { dstRun.fontSize = it }
                        if (rData.text.isNotEmpty()) {
                            dstRun.setText(rData.text)
                        }
                        rData.pictures.forEach { pic ->
                            runCatching {
                                val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                android.graphics.BitmapFactory.decodeByteArray(pic.bytes, 0, pic.bytes.size, opts)
                                val wPt = 480.0
                                val hPt = if (opts.outWidth > 0 && opts.outHeight > 0) {
                                    (wPt * opts.outHeight / opts.outWidth).coerceIn(60.0, 680.0)
                                } else 360.0
                                dstRun.addPicture(
                                    java.io.ByteArrayInputStream(pic.bytes),
                                    pic.pictureType,
                                    pic.fileName,
                                    org.apache.poi.util.Units.toEMU(wPt),
                                    org.apache.poi.util.Units.toEMU(hPt),
                                )
                            }
                        }
                    }
                }
            }
            java.io.FileOutputStream(outputFile).use { fos -> targetDoc.write(fos) }
        }
    }
}
