package com.kagzio.doc.data.file

import android.content.ContentValues
import android.content.Context
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.core.error.AppError
import com.kagzio.doc.core.util.appendKagzioToFileName
import com.kagzio.doc.domain.model.DocumentAnalysis
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.domain.repository.DocumentExporter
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
        val fileName = appendKagzioToFileName(sanitizeFileName(title.ifBlank { "Scan" }), ".pdf")
        val draft = File(context.cacheDir, "exports/$fileName").apply { parentFile?.mkdirs() }
        val document = PdfDocument()
        try {
            pagePaths.forEachIndexed { index, path -> renderImagePage(document, path, index + 1) }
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
}
