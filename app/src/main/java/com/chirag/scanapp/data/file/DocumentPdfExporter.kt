package com.chirag.scanapp.data.file

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.util.DocumentFormatters
import com.chirag.scanapp.domain.model.DocumentAnalysis
import com.chirag.scanapp.domain.model.ExportedFile
import com.chirag.scanapp.domain.model.ExportTarget
import com.chirag.scanapp.domain.repository.DocumentExporter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

/**
 * Renders the analysis plus every scanned page into an A4 PDF, then either
 * publishes it to Downloads or parks it behind the FileProvider for sharing.
 */
@Singleton
class DocumentPdfExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: AppDispatchers,
) : DocumentExporter {

    override suspend fun exportPdf(
        title: String,
        createdAt: Long,
        pagePaths: List<String>,
        analysis: DocumentAnalysis?,
        target: ExportTarget,
    ): ExportedFile = withContext(dispatchers.io) {
        val fileName = "${sanitizeFileName(title.ifBlank { "Scan" })}.pdf"
        val draft = File(context.cacheDir, "exports/$fileName").apply { parentFile?.mkdirs() }
        val document = PdfDocument()
        try {
            renderSummaryPage(document, title, createdAt, analysis)
            pagePaths.forEachIndexed { index, path -> renderImagePage(document, path, index + 2) }
            draft.outputStream().use(document::writeTo)
        } catch (io: java.io.IOException) {
            throw AppError.Storage
        } finally {
            document.close()
        }
        when (target) {
            ExportTarget.Downloads -> publishToDownloads(draft, fileName)
            ExportTarget.Share -> shareUri(draft, fileName)
        }
    }

    private fun renderSummaryPage(
        document: PdfDocument,
        title: String,
        createdAt: Long,
        analysis: DocumentAnalysis?,
    ) {
        val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas = page.canvas
        var y = MARGIN_TOP

        canvas.drawText(title.ifBlank { "Scanned document" }, MARGIN_LEFT.toFloat(), y.toFloat(), titlePaint())
        y += 28
        canvas.drawText(DocumentFormatters.formatDate(createdAt), MARGIN_LEFT.toFloat(), y.toFloat(), metaPaint())
        y += 36

        analysis?.summary?.takeIf { it.isNotBlank() }?.let { summary ->
            canvas.drawText("Summary", MARGIN_LEFT.toFloat(), y.toFloat(), headingPaint())
            y += 24
            y = drawWrapped(canvas, summary, bodyPaint(), MARGIN_LEFT, y, TEXT_WIDTH)
            y += 28
        }

        analysis?.keyPoints.orEmpty().takeIf { it.isNotEmpty() }?.let { points ->
            canvas.drawText("Key points", MARGIN_LEFT.toFloat(), y.toFloat(), headingPaint())
            y += 24
            points.forEach { point ->
                y = drawWrapped(canvas, "• $point", bodyPaint(), MARGIN_LEFT, y, TEXT_WIDTH)
                y += 8
            }
            y += 20
        }

        analysis?.hashtags.orEmpty().takeIf { it.isNotEmpty() }?.let { tags ->
            canvas.drawText(
                tags.joinToString(" ") { "#$it" },
                MARGIN_LEFT.toFloat(),
                y.toFloat(),
                metaPaint(),
            )
        }

        document.finishPage(page)
    }

    private fun renderImagePage(document: PdfDocument, path: String, pageNumber: Int) {
        val bitmap = android.graphics.BitmapFactory.decodeFile(path) ?: return
        val page = document.startPage(
            PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, pageNumber).create(),
        )
        page.canvas.drawBitmap(bitmap, 0f, 0f, null)
        document.finishPage(page)
        bitmap.recycle()
    }

    private fun sanitizeFileName(name: String): String = name
        .replace(Regex("[^A-Za-z0-9 _-]"), "")
        .trim()
        .replace(Regex("\\s+"), "_")

    private fun titlePaint(): Paint = Paint().apply {
        color = Color.rgb(31, 41, 55)
        textSize = 22f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private fun headingPaint(): Paint = Paint().apply {
        color = Color.rgb(30, 64, 175)
        textSize = 15f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private fun bodyPaint(): Paint = Paint().apply {
        color = Color.rgb(55, 65, 81)
        textSize = 12f
    }

    private fun metaPaint(): Paint = Paint().apply {
        color = Color.rgb(107, 114, 128)
        textSize = 11f
    }

    private fun drawWrapped(
        canvas: Canvas,
        text: String,
        paint: Paint,
        left: Int,
        top: Int,
        width: Int,
    ): Int {
        var y = top.toFloat()
        text.split("\n").forEach { paragraph ->
            var line = StringBuilder()
            paragraph.split(" ").forEach { word ->
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) > width && line.isNotEmpty()) {
                    canvas.drawText(line.toString(), left.toFloat(), y, paint)
                    y += paint.textSize + 4f
                    line = StringBuilder(word)
                } else {
                    line = StringBuilder(candidate)
                }
            }
            if (line.isNotEmpty()) {
                canvas.drawText(line.toString(), left.toFloat(), y, paint)
                y += paint.textSize + 4f
            }
        }
        return y.toInt()
    }

    private fun shareUri(file: File, fileName: String): ExportedFile = ExportedFile(
        fileName = fileName,
        uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file).toString(),
    )

    private fun publishToDownloads(draft: File, fileName: String): ExportedFile {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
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
            } catch (io: java.io.IOException) {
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

    private companion object {
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val MARGIN_LEFT = 40
        const val MARGIN_TOP = 48
        const val TEXT_WIDTH = PAGE_WIDTH - 2 * MARGIN_LEFT
    }
}
