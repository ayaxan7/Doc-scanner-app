package com.kagzio.doc.presentation.home

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.graphics.pdf.PdfRenderer.Page
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.presentation.scanner.PendingScanPagesHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class ImportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pendingScanPages: PendingScanPagesHolder,
) : ViewModel() {

    sealed interface ImportEvent {
        data class Ready(val previewMode: Boolean = false, val bytesProcessed: Long = 0) : ImportEvent
        data class Failed(val message: String) : ImportEvent
    }

    private val _events = Channel<ImportEvent>(Channel.BUFFERED)
    val events: kotlinx.coroutines.flow.Flow<ImportEvent> = _events.receiveAsFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    /** Launched by the UI when the user picks one or more files from the system file picker. */
    fun onFilesPicked(data: Intent?, previewMode: Boolean = false) {
        val uris = collectUris(data)
        viewModelScope.launch {
            _isImporting.value = true
            try {
                if (uris.isEmpty()) {
                    _events.send(ImportEvent.Failed("No file was selected."))
                    return@launch
                }
                val result = try {
                    convertUris(uris)
                } catch (e: Exception) {
                    ImportResult(failure = e.message ?: "Could not import the selected file(s).")
                }
                if (result.failure != null) {
                    _events.send(ImportEvent.Failed(result.failure))
                    return@launch
                }
                if (result.pagePaths.isEmpty() && result.sourcePath == null) {
                    _events.send(ImportEvent.Failed("Could not create any pages from the selected file(s)."))
                    return@launch
                }
                pendingScanPages.set(
                    paths = result.pagePaths,
                    appendToDocumentId = null,
                    documentType = result.documentType,
                    sourcePath = result.sourcePath,
                )
                val inputBytes = withContext(kotlinx.coroutines.Dispatchers.IO) {
                    uris.distinct().sumOf { uri ->
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val buffer = ByteArray(8192)
                            var total = 0L
                            var count = input.read(buffer)
                            while (count != -1) { total += count; count = input.read(buffer) }
                            total
                        } ?: 0L
                    }
                }
                _events.send(ImportEvent.Ready(previewMode = previewMode, bytesProcessed = inputBytes))
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                _events.send(ImportEvent.Failed(error.message ?: "Could not finish importing the selected file(s)."))
            } finally {
                _isImporting.value = false
            }
        }
    }

    private fun collectUris(data: Intent?): List<Uri> {
        val clip = data?.clipData
        if (clip != null) {
            val uris = mutableListOf<Uri>()
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i)?.uri?.let { uris.add(it) }
            }
            return uris
        }
        return data?.data?.let { listOf(it) }.orEmpty()
    }

    /**
     * Converts each picked URI into page image files (images/PDF) or a stored source file (CSV/XLSX).
     * A tabular document (CSV/XLSX) is imported on its own: multiple tabular files, or a tabular
     * file mixed with images/PDFs, is rejected.
     */
    private suspend fun convertUris(uris: List<Uri>): ImportResult = withContext(
        kotlinx.coroutines.Dispatchers.IO
    ) {
        val pagePaths = mutableListOf<String>()
        var sourcePath: String? = null
        var documentType: DocumentType = DocumentType.SCANNED
        var csvCount = 0
        var xlsxCount = 0
        var docxCount = 0
        var docCount = 0
        var xlsCount = 0
        for (uri in uris) {
            val mime = context.contentResolver.getType(uri) ?: ""
            val displayName = queryDisplayName(uri)
            when {
                mime.startsWith("image/") || hasExtension(displayName, "jpg", "jpeg", "png", "webp", "bmp", "gif") -> {
                    val ext = displayName?.substringAfterLast('.', "")?.lowercase()
                        ?.takeIf { it in setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif", "tif", "tiff") }
                        ?: when (mime) { "image/png" -> "png"; "image/webp" -> "webp"; "image/gif" -> "gif"; "image/bmp" -> "bmp"; "image/heic" -> "heic"; "image/heif" -> "heif"; "image/tiff" -> "tiff"; else -> "jpg" }
                    copyContentUriToFile(uri, context.filesDir, ext)?.let {
                        pagePaths.add(it)
                        if (uris.size == 1) sourcePath = it
                    }
                }
                mime == "application/pdf" || mime == "application/x-pdf" || hasExtension(displayName, "pdf") -> {
                    pagePaths.addAll(renderPdfPages(uri))
                    if (uris.size == 1) sourcePath = copyContentUriToFile(uri, context.filesDir, "pdf")
                }
                mime == "text/csv" || mime == "text/comma-separated-values" || hasExtension(displayName, "csv") -> {
                    csvCount++
                    if (csvCount > 1) {
                        return@withContext ImportResult(
                            failure = "Only one CSV can be imported at a time."
                        )
                    }
                    sourcePath = copyContentUriToFile(uri, context.filesDir, "csv")
                    documentType = DocumentType.CSV
                }
                mime == "text/plain" || hasExtension(displayName, "txt") -> {
                    csvCount++
                    if (csvCount > 1) {
                        return@withContext ImportResult(
                            failure = "Only one text file can be imported at a time."
                        )
                    }
                    sourcePath = copyContentUriToFile(uri, context.filesDir, "txt")
                    documentType = DocumentType.CSV
                }
                mime == "application/zip" || hasExtension(displayName, "zip") -> {
                    csvCount++
                    val zipPath = copyContentUriToFile(uri, context.cacheDir, "zip")
                    val summaryFile = java.io.File(context.filesDir, "zip_summary_${System.currentTimeMillis()}.txt")
                    val contents = zipPath?.let { path ->
                        runCatching {
                            java.util.zip.ZipFile(java.io.File(path)).use { zip ->
                                zip.entries().asSequence()
                                    .filter { !it.isDirectory }
                                    .joinToString("\n") { "${it.name} (${it.size} bytes)" }
                            }
                        }.getOrNull()
                    }.orEmpty().ifBlank { "ZIP archive: ${displayName ?: "archive.zip"}" }
                    summaryFile.writeText(contents)
                    sourcePath = summaryFile.absolutePath
                    documentType = DocumentType.CSV
                }
                mime == "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" ||
                    hasExtension(displayName, "xlsx") -> {
                    xlsxCount++
                    if (xlsxCount > 1) {
                        return@withContext ImportResult(
                            failure = "Only one XLSX can be imported at a time."
                        )
                    }
                    sourcePath = copyContentUriToFile(uri, context.filesDir, "xlsx")
                    documentType = DocumentType.XLSX
                }
                mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ||
                    hasExtension(displayName, "docx") -> {
                    docxCount++
                    if (docxCount > 1) {
                        return@withContext ImportResult(
                            failure = "Only one DOCX can be imported at a time."
                        )
                    }
                    sourcePath = copyContentUriToFile(uri, context.filesDir, "docx")
                    documentType = DocumentType.DOCX
                }
                mime == "application/msword" || hasExtension(displayName, "doc") -> {
                    docCount++
                    if (docCount > 1) {
                        return@withContext ImportResult(
                            failure = "Only one DOC can be imported at a time."
                        )
                    }
                    sourcePath = copyContentUriToFile(uri, context.filesDir, "doc")
                    documentType = DocumentType.DOC
                }
                mime == "application/vnd.ms-excel" || hasExtension(displayName, "xls") -> {
                    xlsCount++
                    if (xlsCount > 1) {
                        return@withContext ImportResult(
                            failure = "Only one XLS can be imported at a time."
                        )
                    }
                    sourcePath = copyContentUriToFile(uri, context.filesDir, "xls")
                    documentType = DocumentType.XLS
                }
                else -> {
                    // Unsupported file type (PPT, ...). These are selectable in the
                    // picker but cannot be rendered to page images or used as a source file.
                }
            }
        }
        val isTabularImport = documentType != DocumentType.SCANNED
        val failure = if (csvCount > 1 || xlsxCount > 1 || docxCount > 1 || docCount > 1 || xlsCount > 1) {
            "Only one tabular document can be imported at a time."
        } else if (csvCount > 0 && xlsxCount > 0) {
            "Import a CSV or XLSX on its own; they cannot be combined."
        } else if (csvCount > 0 && docxCount > 0) {
            "Import a CSV or DOCX on its own; they cannot be combined."
        } else if (csvCount > 0 && docCount > 0) {
            "Import a CSV or DOC on its own; they cannot be combined."
        } else if (csvCount > 0 && xlsCount > 0) {
            "Import a CSV or XLS on its own; they cannot be combined."
        } else if (xlsxCount > 0 && docxCount > 0) {
            "Import an XLSX or DOCX on its own; they cannot be combined."
        } else if (xlsxCount > 0 && docCount > 0) {
            "Import an XLSX or DOC on its own; they cannot be combined."
        } else if (xlsxCount > 0 && xlsCount > 0) {
            "Import an XLSX or XLS on its own; they cannot be combined."
        } else if (docxCount > 0 && docCount > 0) {
            "Import a DOCX or DOC on its own; they cannot be combined."
        } else if (docxCount > 0 && xlsCount > 0) {
            "Import a DOCX or XLS on its own; they cannot be combined."
        } else if (docCount > 0 && xlsCount > 0) {
            "Import a DOC or XLS on its own; they cannot be combined."
        } else if (isTabularImport && pagePaths.isNotEmpty()) {
            "Import a CSV, XLSX, DOCX, DOC, or XLS on its own; it cannot be combined with images or PDFs."
        } else null
        ImportResult(
            pagePaths = if (failure != null) emptyList() else pagePaths,
            sourcePath = sourcePath,
            documentType = documentType,
            failure = failure,
        )
    }

    private fun hasExtension(displayName: String?, vararg exts: String): Boolean {
        val name = displayName ?: return false
        return exts.any { ext -> name.endsWith(".$ext", ignoreCase = true) }
    }

    private fun queryDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            null
        } ?: uri.lastPathSegment
    }

    /** Copies a content URI into [dir] and returns its absolute path. */
    private suspend fun copyContentUriToFile(uri: Uri, dir: File, fallbackExt: String = "bin"): String? = withContext(
        kotlinx.coroutines.Dispatchers.IO
    ) {
        val input: InputStream?
        try {
            input = context.contentResolver.openInputStream(uri)
        } catch (e: Exception) {
            return@withContext null
        }
        if (input == null) return@withContext null
        val displayName = queryDisplayName(uri)
        val rawExt = displayName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val ext = rawExt.takeIf { it.isNotEmpty() && it.all(Char::isLetterOrDigit) } ?: fallbackExt
        val dest = File(dir, "import_${System.currentTimeMillis()}.$ext")
        input.use { inputStream ->
            FileOutputStream(dest).use { out ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = inputStream.read(buffer)
                    if (read == -1) break
                    out.write(buffer, 0, read)
                }
            }
        }
        return@withContext dest.absolutePath.takeIf { dest.length() > 0 }
    }

    /** Renders every page of a PDF content URI to PNG files in the app cache dir. */
    private suspend fun renderPdfPages(uri: Uri): List<String> = withContext(
        kotlinx.coroutines.Dispatchers.IO
    ) {
        val tempPdfPath = copyContentUriToFile(uri, context.cacheDir, "pdf") ?: return@withContext emptyList()
        val tempPdfFile = File(tempPdfPath)
        val fd = try {
            ParcelFileDescriptor.open(tempPdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        } catch (_: Exception) {
            tempPdfFile.delete()
            return@withContext emptyList()
        }
        try {
            fd.use { fileDescriptor ->
                PdfRenderer(fileDescriptor).use { renderer ->
                    val pagePaths = mutableListOf<String>()
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            val scale = (1600f / page.width.coerceAtLeast(1)).coerceAtMost(2.5f).coerceAtLeast(1.0f)
                            val width = (page.width * scale).toInt().coerceAtLeast(1)
                            val height = (page.height * scale).toInt().coerceAtLeast(1)
                            val matrix = Matrix().apply { setScale(scale, scale) }
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            try {
                                bitmap.eraseColor(android.graphics.Color.WHITE)
                                page.render(bitmap, null, matrix, Page.RENDER_MODE_FOR_PRINT)
                                val out = File(
                                    context.cacheDir,
                                    "pdfpage_${System.currentTimeMillis()}_$i.jpg"
                                )
                                FileOutputStream(out).use { stream ->
                                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, stream)
                                }
                                pagePaths.add(out.absolutePath)
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                    pagePaths
                }
            }
        } catch (_: Exception) {
            emptyList()
        } finally {
            tempPdfFile.delete()
        }
    }

    data class ImportResult(
        val pagePaths: List<String> = emptyList(),
        val sourcePath: String? = null,
        val documentType: DocumentType = DocumentType.SCANNED,
        val failure: String? = null,
    )
}

/** MIME types the system file picker should offer: PDFs, office documents, CSV and images. */
val ImportDocumentMimeTypes: Array<String> = arrayOf(
    "text/csv",
    "application/pdf",
    "application/msword",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/vnd.ms-excel",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.ms-powerpoint",
    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    "image/*",
)

/** Builds the file-picker intent that opens the full files UI (not just the gallery). */
fun buildImportFilePickerIntent(): Intent =
    Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        putExtra(Intent.EXTRA_MIME_TYPES, ImportDocumentMimeTypes)
        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        type = "*/*"
    }
