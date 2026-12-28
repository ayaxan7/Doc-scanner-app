package com.kagzio.doc.data.file

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.core.docx.DocxParser
import com.kagzio.doc.core.error.AppError
import com.kagzio.doc.core.legacy.DocParser
import com.kagzio.doc.core.legacy.XlsParser
import com.kagzio.doc.core.util.appendKagzioToFileName
import com.kagzio.doc.core.xlsx.XlsxParser
import com.kagzio.doc.domain.model.AnalysisInput
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.domain.repository.ExtractedTable
import com.kagzio.doc.domain.repository.FormField
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext
import org.apache.poi.xssf.usermodel.XSSFWorkbook

data class LoadedAiSource(
    val displayName: String,
    val bytesSize: Long,
    val input: AnalysisInput,
)

data class AiSelectedFileMeta(
    val displayName: String,
    val bytesSize: Long,
    val formatBadge: String,
)

@Singleton
class AiExtractionFileHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: AppDispatchers,
    private val docxParser: DocxParser,
    private val docParser: DocParser,
    private val xlsxParser: XlsxParser,
    private val xlsParser: XlsParser,
) {

    suspend fun inspectUri(uri: Uri): AiSelectedFileMeta = withContext(dispatchers.io) {
        val displayName = resolveDisplayName(uri)
        val ext = displayName.substringAfterLast('.', "").uppercase()
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val badge = when {
            ext.isNotBlank() -> ext.take(5)
            mime == "application/pdf" -> "PDF"
            mime.startsWith("image/") -> "IMAGE"
            else -> "FILE"
        }
        var size = 0L
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) size = cursor.getLong(idx)
                }
            }
        AiSelectedFileMeta(
            displayName = displayName,
            bytesSize = size,
            formatBadge = badge,
        )
    }

    suspend fun loadUri(uri: Uri): LoadedAiSource = withContext(dispatchers.io) {
        val displayName = resolveDisplayName(uri)
        val ext = displayName.substringAfterLast('.', "").lowercase()
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()

        val tempDir = File(context.cacheDir, "ai_extract_${System.currentTimeMillis()}").apply { mkdirs() }
        val rawFile = File(tempDir, displayName.ifBlank { "upload" })
        context.contentResolver.openInputStream(uri)?.use { input ->
            rawFile.outputStream().use { out -> input.copyTo(out) }
        } ?: throw AppError.Storage

        val bytesSize = rawFile.length()

        val analysisInput: AnalysisInput = when {
            ext == "pdf" || mime == "application/pdf" -> {
                val pageImages = renderPdfPages(rawFile, tempDir)
                if (pageImages.isEmpty()) throw AppError.Ai("Could not render pages from PDF.")
                AnalysisInput.Images(pageImages)
            }

            mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "bmp", "heic") -> {
                AnalysisInput.Images(listOf(rawFile.absolutePath))
            }

            ext == "docx" -> {
                val text = docxParser.parseText(rawFile.readBytes())
                if (text.isBlank()) throw AppError.Ai("The Word document appears to be empty.")
                AnalysisInput.Text(text)
            }

            ext == "doc" -> {
                val text = docParser.parseText(rawFile.readBytes())
                if (text.isBlank()) throw AppError.Ai("The Word document appears to be empty.")
                AnalysisInput.Text(text)
            }

            ext == "xlsx" -> {
                val doc = xlsxParser.parse(rawFile.readBytes())
                    ?: throw AppError.Ai("Could not read the Excel workbook.")
                val text = buildString {
                    append(doc.headers.joinToString("\t"))
                    doc.rows.take(250).forEach { row ->
                        append("\n")
                        append(row.joinToString("\t"))
                    }
                }
                AnalysisInput.Text(text)
            }

            ext == "xls" -> {
                val doc = xlsParser.parse(rawFile.readBytes())
                    ?: throw AppError.Ai("Could not read the Excel workbook.")
                val text = buildString {
                    append(doc.headers.joinToString("\t"))
                    doc.rows.take(250).forEach { row ->
                        append("\n")
                        append(row.joinToString("\t"))
                    }
                }
                AnalysisInput.Text(text)
            }

            else -> {
                val text = rawFile.readText(Charsets.UTF_8)
                if (text.isBlank()) throw AppError.Ai("The selected file is empty.")
                AnalysisInput.Text(text)
            }
        }

        LoadedAiSource(
            displayName = displayName,
            bytesSize = bytesSize,
            input = analysisInput,
        )
    }

    private fun renderPdfPages(pdfFile: File, outDir: File): List<String> {
        val pfd = android.os.ParcelFileDescriptor.open(
            pdfFile,
            android.os.ParcelFileDescriptor.MODE_READ_ONLY,
        )
        return pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val count = renderer.pageCount.coerceAtMost(MAX_PDF_PAGES)
                buildList {
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val scale = (1400f / page.width.coerceAtLeast(1)).coerceIn(1f, 2.5f)
                            val w = (page.width * scale).toInt().coerceAtLeast(1)
                            val h = (page.height * scale).toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val outFile = File(outDir, "page_$i.jpg")
                            outFile.outputStream().use { out ->
                                bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                            }
                            bmp.recycle()
                            add(outFile.absolutePath)
                        }
                    }
                }
            }
        }
    }

    suspend fun generateFormPdf(title: String, fields: List<FormField>): File =
        withContext(dispatchers.io) {
            val fileName = appendKagzioToFileName(sanitizeFileName("${title.substringBeforeLast('.')}_Form"), ".pdf")
            val outFile = File(context.cacheDir, "exports/$fileName").apply { parentFile?.mkdirs() }

            val pageWidth = 595
            val pageHeight = 842
            val margin = 40f
            val contentWidth = (pageWidth - margin * 2).toInt()

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E40AF")
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#374151")
                textSize = 12f
            }
            val dividerPaint = Paint().apply {
                color = Color.parseColor("#E5E7EB")
                strokeWidth = 1f
            }

            val pdf = PdfDocument()
            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas
            var y = margin + 20f

            canvas.drawText("Extracted Form Fields", margin, y, titlePaint)
            y += 28f

            fields.forEach { field ->
                val valueText = field.value.ifBlank { "—" }
                val labelLayout = StaticLayout.Builder
                    .obtain("${field.label}:", 0, field.label.length + 1, labelPaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .build()
                val valueLayout = StaticLayout.Builder
                    .obtain(valueText, 0, valueText.length, valuePaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .build()
                val blockHeight = labelLayout.height + valueLayout.height + 16f

                if (y + blockHeight > pageHeight - margin) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = margin
                }

                canvas.save()
                canvas.translate(margin, y)
                labelLayout.draw(canvas)
                canvas.translate(0f, labelLayout.height + 2f)
                valueLayout.draw(canvas)
                canvas.restore()

                y += labelLayout.height + valueLayout.height + 8f
                canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
                y += 10f
            }

            pdf.finishPage(page)
            outFile.outputStream().use { out -> pdf.writeTo(out) }
            pdf.close()
            outFile
        }

    suspend fun exportCachedFile(
        file: File,
        mimeType: String,
        target: ExportTarget,
    ): ExportedFile = withContext(dispatchers.io) {
        when (target) {
            ExportTarget.Downloads -> publishToDownloads(file, file.name, mimeType)
            ExportTarget.Share -> ExportedFile(
                fileName = file.name,
                uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file).toString(),
            )
        }
    }

    suspend fun exportZip(
        title: String,
        entries: List<Pair<String, ByteArray>>,
        target: ExportTarget,
    ): ExportedFile = withContext(dispatchers.io) {
        val fileName = appendKagzioToFileName(sanitizeFileName(title.ifBlank { "Tables" }), ".zip")
        val draft = File(context.cacheDir, "exports/$fileName").apply { parentFile?.mkdirs() }
        ZipOutputStream(draft.outputStream()).use { zos ->
            entries.forEach { (entryName, bytes) ->
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        exportCachedFile(draft, "application/zip", target)
    }

    fun tableToCsv(table: ExtractedTable): String = buildString {
        if (table.headers.isNotEmpty()) {
            appendLine(table.headers.joinToString(",") { csvEscape(it) })
        }
        table.rows.forEach { row ->
            appendLine(row.joinToString(",") { csvEscape(it) })
        }
    }.trimEnd()

    fun tablesToCombinedCsv(tables: List<ExtractedTable>): String =
        tables.joinToString("\n\n") { table ->
            buildString {
                if (tables.size > 1) appendLine(csvEscape(table.title))
                append(tableToCsv(table))
            }
        }

    fun tablesToXlsxBytes(tables: List<ExtractedTable>): ByteArray {
        val workbook = XSSFWorkbook()
        val usedNames = mutableSetOf<String>()
        val headerStyle = workbook.createCellStyle().apply {
            val font = workbook.createFont().apply { bold = true }
            setFont(font)
        }

        tables.forEachIndexed { index, table ->
            val baseName = table.title
                .replace(Regex("[\\\\/?*\\[\\]:]"), " ")
                .trim()
                .ifBlank { "Table ${index + 1}" }
                .take(28)
            var sheetName = baseName
            var suffix = 2
            while (!usedNames.add(sheetName)) {
                sheetName = "${baseName.take(24)}_$suffix"
                suffix++
            }

            val sheet = workbook.createSheet(sheetName)
            var rowIdx = 0
            if (table.headers.isNotEmpty()) {
                val row = sheet.createRow(rowIdx++)
                table.headers.forEachIndexed { colIdx, header ->
                    row.createCell(colIdx).apply {
                        setCellValue(header)
                        cellStyle = headerStyle
                    }
                }
            }
            table.rows.forEach { cells ->
                val row = sheet.createRow(rowIdx++)
                cells.forEachIndexed { colIdx, value ->
                    row.createCell(colIdx).setCellValue(value)
                }
            }
        }

        return ByteArrayOutputStream().use { baos ->
            workbook.write(baos)
            workbook.close()
            baos.toByteArray()
        }
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    private fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx).orEmpty().ifBlank { "document" }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "document" } ?: "document"
    }

    private fun publishToDownloads(draft: File, fileName: String, mimeType: String): ExportedFile {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ScanApp")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw AppError.Storage
            try {
                val output = resolver.openOutputStream(uri) ?: throw AppError.Storage
                output.use { stream ->
                    draft.inputStream().use { input -> input.copyTo(stream) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (io: IOException) {
                resolver.delete(uri, null, null)
                throw AppError.Storage
            }
            return ExportedFile(fileName, uri.toString())
        }
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "ScanApp",
        ).apply { mkdirs() }
        val target = File(dir, fileName)
        draft.inputStream().use { input -> target.outputStream().use { out -> input.copyTo(out) } }
        return ExportedFile(fileName, Uri.fromFile(target).toString())
    }

    private fun sanitizeFileName(name: String): String = name
        .replace(Regex("[^A-Za-z0-9 _-]"), "")
        .trim()
        .replace(Regex("\\s+"), "_")
        .ifBlank { "Document" }

    private companion object {
        const val MAX_PDF_PAGES = 6
    }
}
