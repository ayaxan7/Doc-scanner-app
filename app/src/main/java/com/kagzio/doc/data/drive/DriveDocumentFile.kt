package com.kagzio.doc.data.drive

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.kagzio.doc.data.local.DocumentEntity
import com.kagzio.doc.domain.model.DocumentType
import java.io.File

/** Only the user-facing document is uploaded; page previews stay on the device. */
internal object DriveDocumentFile {
    fun prepare(document: DocumentEntity, directory: File): Pair<String, File> {
        directory.mkdirs()
        val source = document.sourcePath?.takeIf { it.isNotBlank() }?.let(::File)
        if (source != null) {
            check(source.isFile) { "Missing source file for '${document.title}'." }
            // Non-image source files retain their original bytes; previews are not document assets.
            if (document.documentType != DocumentType.SCANNED.storedValue ||
                source.extension.lowercase() !in setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif", "tif", "tiff")) return "source" to source
            if (document.pagePaths.size <= 1) {
                val page = document.pagePaths.firstOrNull()?.let(::File)
                if (page == null || page.absolutePath == source.absolutePath) return "source" to source
                val format = when (source.extension.lowercase()) {
                    "jpg", "jpeg" -> Bitmap.CompressFormat.JPEG
                    "png" -> Bitmap.CompressFormat.PNG
                    "webp" -> Bitmap.CompressFormat.WEBP_LOSSLESS
                    else -> error("Cannot sync edited ${source.extension} images without changing their format.")
                }
                val bitmap = BitmapFactory.decodeFile(page.absolutePath)
                    ?: error("Could not read the edited image.")
                val output = File(directory, "image.${source.extension}")
                try { output.outputStream().use { check(bitmap.compress(format, 100, it)) } }
                finally { bitmap.recycle() }
                return "source" to output
            }
        }
        if (document.pagePaths.isEmpty()) {
            val pdf = document.pdfPath?.let(::File)?.takeIf { it.isFile }
                ?: error("Document has no pages or source file to sync.")
            return "pdf" to pdf
        }
        // Always use current page order/content, never a stale download/share PDF.
        val output = File(directory, "document.pdf")
        val temporary = File(directory, "document.tmp")
        try {
            val pdf = PdfDocument()
            try {
                document.pagePaths.forEachIndexed { index, path ->
                    val bitmap = BitmapFactory.decodeFile(path)
                        ?: error("Could not read page ${index + 1} of '${document.title}'.")
                    try {
                        val page = pdf.startPage(PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, index + 1).create())
                        page.canvas.drawColor(Color.WHITE)
                        page.canvas.drawBitmap(bitmap, 0f, 0f, null)
                        pdf.finishPage(page)
                    } finally { bitmap.recycle() }
                }
                temporary.outputStream().use(pdf::writeTo)
            } finally { pdf.close() }
            check(temporary.renameTo(output)) { "Could not prepare the PDF for sync." }
        } finally { temporary.delete() }
        return "pdf" to output
    }

    fun restorePages(pdf: File, directory: File): List<String> {
        directory.mkdirs()
        return ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                (0 until renderer.pageCount).map { index ->
                    renderer.openPage(index).use { page ->
                        val scale = minOf(2f, 2000f / maxOf(page.width, page.height))
                        val bitmap = Bitmap.createBitmap((page.width * scale).toInt().coerceAtLeast(1),
                            (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        try {
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            File(directory, "page_$index.png").also { target ->
                                target.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                            }.absolutePath
                        } finally { bitmap.recycle() }
                    }
                }
            }
        }
    }
}
