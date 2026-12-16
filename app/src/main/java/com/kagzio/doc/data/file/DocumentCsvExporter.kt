package com.kagzio.doc.data.file

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.core.error.AppError
import com.kagzio.doc.core.util.appendKagzioToFileName
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.model.ExportTarget
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

/**
 * Writes a CSV text to the app cache, then either publishes it to Downloads or parks it behind
 * the FileProvider for sharing. MIME type is text/csv.
 */
@Singleton
open class DocumentCsvExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: AppDispatchers,
) {

    open suspend fun exportCsv(title: String, csvText: String, target: ExportTarget): ExportedFile =
        exportPlainText(title, csvText, target, ".csv", "text/csv")

    open suspend fun exportTxt(title: String, txtText: String, target: ExportTarget): ExportedFile =
        exportPlainText(title, txtText, target, ".txt", "text/plain")

    private suspend fun exportPlainText(
        title: String,
        content: String,
        target: ExportTarget,
        extension: String,
        mimeType: String,
    ): ExportedFile = withContext(dispatchers.io) {
        val fileName = appendKagzioToFileName(sanitizeFileName(title.ifBlank { "Scan" }), extension)
        val draft = File(context.cacheDir, "exports/$fileName").apply { parentFile?.mkdirs() }
        draft.outputStream().use { out -> out.write(content.toByteArray(Charsets.UTF_8)) }
        when (target) {
            ExportTarget.Downloads -> publishToDownloads(draft, fileName, mimeType)
            ExportTarget.Share -> shareUri(draft, fileName)
        }
    }

    private fun publishToDownloads(draft: File, fileName: String, mimeType: String = "text/csv"): ExportedFile {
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

    private fun shareUri(file: File, fileName: String): ExportedFile = ExportedFile(
        fileName = fileName,
        uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file).toString(),
    )

    private fun sanitizeFileName(name: String): String = name
        .replace(Regex("[^A-Za-z0-9 _-]"), "")
        .trim()
        .replace(Regex("\\s+"), "_")
}
