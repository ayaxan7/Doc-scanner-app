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
import com.chirag.scanapp.presentation.scanner.PendingScanPagesHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.*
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
            val pagePaths = convertUrisToPages(uris)
            if (pagePaths.isEmpty()) {
                _events.send(ImportEvent.Failed("Could not create any pages from the selected file(s)."))
                return@launch
            }
            pendingScanPages.set(pagePaths, null)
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

    /** Converts each picked URI into one or more page image files in the app cache dir. */
    private suspend fun convertUrisToPages(uris: List<Uri>): List<String> = withContext(
        kotlinx.coroutines.Dispatchers.IO
    ) {
        val pagePaths = mutableListOf<String>()
        for (uri in uris) {
            val mime = context.contentResolver.getType(uri) ?: ""
            when {
                mime.startsWith("image/") || isImageExtension(uri) -> {
                    copyContentUriToFile(uri)?.let { pagePaths.add(it) }
                }
                mime == "application/pdf" -> {
                    pagePaths.addAll(renderPdfPages(uri))
                }
                else -> {
                    // Office formats (DOC, DOCX, XLS, XLSX, PPT, ...) cannot be rendered to
                    // page images with the Android framework alone; they need a document
                    // rendering library. They are still selectable in the picker but are not
                    // converted here.
                }
            }
        }
        pagePaths
    }

    private fun isImageExtension(uri: Uri): Boolean =
        listOf("jpg", "jpeg", "png", "webp", "bmp", "gif").any { ext ->
            uri.lastPathSegment?.endsWith(ext, ignoreCase = true) == true
        }

    /** Copies a content URI into a file in the app cache dir and returns its absolute path. */
    private suspend fun copyContentUriToFile(uri: Uri): String? = withContext(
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
        val dest = File(context.cacheDir, "import_${System.currentTimeMillis()}.$ext")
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
}

/** MIME types the system file picker should offer: PDFs, office documents and images. */
val ImportDocumentMimeTypes: Array<String> = arrayOf(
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
