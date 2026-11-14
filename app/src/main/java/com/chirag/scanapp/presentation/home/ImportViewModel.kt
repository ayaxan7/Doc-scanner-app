package com.chirag.scanapp.presentation.home

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.graphics.pdf.PdfRenderer.Page
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chirag.scanapp.domain.model.DocumentType
import com.chirag.scanapp.presentation.scanner.PendingScanPagesHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class ImportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pendingScanPages: PendingScanPagesHolder,
) : ViewModel() {

    sealed interface ImportEvent {
        object Ready : ImportEvent
        data class Failed(val message: String) : ImportEvent
    }

    private val _events = Channel<ImportEvent>(Channel.BUFFERED)
    val events: kotlinx.coroutines.flow.Flow<ImportEvent> = _events.receiveAsFlow()

    /** Launched by the UI when the user picks one or more files from the system file picker. */
    fun onFilesPicked(data: Intent?) {
        val uris = collectUris(data)
        viewModelScope.launch {
            if (uris.isEmpty()) {
                _events.send(ImportEvent.Failed("No file was selected."))
                return@launch
            }
            val result = convertUris(uris)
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
            _events.send(ImportEvent.Ready)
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
            when {
                mime.startsWith("image/") || isImageExtension(uri) -> {
                    copyContentUriToFile(uri, context.cacheDir)?.let { pagePaths.add(it) }
                }
                mime == "application/pdf" -> {
                    pagePaths.addAll(renderPdfPages(uri))
                }
                mime == "text/csv" || isCsvExtension(uri) -> {
                    csvCount++
                    if (csvCount > 1) {
                        return@withContext ImportResult(
                            failure = "Only one CSV can be imported at a time."
                        )
                    }
                    sourcePath = copyContentUriToFile(uri, context.filesDir)
                    documentType = DocumentType.CSV
                }
                mime == "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" ||
                    isXlsxExtension(uri) -> {
                    xlsxCount++
                    if (xlsxCount > 1) {
                        return@withContext ImportResult(
                            failure = "Only one XLSX can be imported at a time."
                        )
                    }
                    sourcePath = copyContentUriToFile(uri, context.filesDir)
                    documentType = DocumentType.XLSX
                }
                mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ||
                    isDocxExtension(uri) -> {
                    docxCount++
                    if (docxCount > 1) {
                        return@withContext ImportResult(
                            failure = "Only one DOCX can be imported at a time."
                        )
                    }
                    sourcePath = copyContentUriToFile(uri, context.filesDir)
                    documentType = DocumentType.DOCX
                }
                mime == "application/msword" || isDocExtension(uri) -> {
                    docCount++
                    if (docCount > 1) {
                        return@withContext ImportResult(
                            failure = "Only one DOC can be imported at a time."
                        )
                    }
                    sourcePath = copyContentUriToFile(uri, context.filesDir)
                    documentType = DocumentType.DOC
                }
                mime == "application/vnd.ms-excel" || isXlsExtension(uri) -> {
                    xlsCount++
                    if (xlsCount > 1) {
                        return@withContext ImportResult(
                            failure = "Only one XLS can be imported at a time."
                        )
                    }
                    sourcePath = copyContentUriToFile(uri, context.filesDir)
                    documentType = DocumentType.XLS
                }
                else -> {
                    // Unsupported file type (DOC, XLS, PPT, ...). These are selectable in the
                    // picker but cannot be rendered to page images or used as a source file.
                }
            }
        }
        val isTabularImport = sourcePath != null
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

    private fun isImageExtension(uri: Uri): Boolean =
        listOf("jpg", "jpeg", "png", "webp", "bmp", "gif").any { ext ->
            uri.lastPathSegment?.endsWith(ext, ignoreCase = true) == true
        }

    private fun isCsvExtension(uri: Uri): Boolean =
        uri.lastPathSegment?.endsWith("csv", ignoreCase = true) == true

    private fun isXlsxExtension(uri: Uri): Boolean =
        uri.lastPathSegment?.endsWith("xlsx", ignoreCase = true) == true

    private fun isDocxExtension(uri: Uri): Boolean =
        uri.lastPathSegment?.endsWith("docx", ignoreCase = true) == true

    private fun isDocExtension(uri: Uri): Boolean =
        uri.lastPathSegment?.endsWith("doc", ignoreCase = true) == true

    private fun isXlsExtension(uri: Uri): Boolean =
        uri.lastPathSegment?.endsWith("xls", ignoreCase = true) == true

    /** Copies a content URI into [dir] and returns its absolute path. */
    private suspend fun copyContentUriToFile(uri: Uri, dir: File): String? = withContext(
        kotlinx.coroutines.Dispatchers.IO
    ) {
        val input: InputStream?
        try {
            input = context.contentResolver.openInputStream(uri)
        } catch (e: Exception) {
            return@withContext null
        }
        if (input == null) return@withContext null
        val ext = uri.lastPathSegment?.substringAfterLast('.') ?: "bin"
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
        val fd: ParcelFileDescriptor?
        try {
            fd = context.contentResolver.openFileDescriptor(uri, "r")
        } catch (e: Exception) {
            return@withContext emptyList()
        }
        if (fd == null) return@withContext emptyList()
        fd.use { fileDescriptor ->
            PdfRenderer(fileDescriptor).use { renderer ->
                val pagePaths = mutableListOf<String>()
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val scale = 3.0f
                        val width = (page.width * scale).toInt()
                        val height = (page.height * scale).toInt()
                        val matrix = Matrix().apply { setScale(scale, scale) }
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        try {
                            page.render(bitmap, null, matrix, Page.RENDER_MODE_FOR_PRINT)
                            val out = File(
                                context.cacheDir,
                                "pdfpage_${System.currentTimeMillis()}_$i.png"
                            )
                            FileOutputStream(out).use { stream ->
                                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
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
