package com.chirag.scanapp.domain.usecase

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.resultOf
import com.chirag.scanapp.domain.model.DocumentAnalysis
import com.chirag.scanapp.domain.model.DocumentDetail
import com.chirag.scanapp.domain.model.ExportedFile
import com.chirag.scanapp.domain.repository.DocumentRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

/**
 * Renders the current document (its pages, optionally cropped) to a PDF stored in the app's
 * internal file directory, then persists the PDF path to Room so it survives in app storage.
 */
@Singleton
class SaveDocumentPdfUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: AppDispatchers,
    private val documentRepository: DocumentRepository,
) {

    suspend operator fun invoke(document: DocumentDetail): AppResult<ExportedFile> = withContext(dispatchers.io) {
        resultOf {
            val fileName = "${sanitizeFileName(document.title.ifBlank { "Scan" })}_${System.currentTimeMillis()}.pdf"
            val outDir = File(context.filesDir, "pdfs").apply { mkdirs() }
            val target = File(outDir, fileName)

            val pdf = PdfDocument()
            try {
                // Page 1 onward: the actual scanned document pages.
                document.pagePaths.forEachIndexed { index, path ->
                    val bitmap = BitmapFactory.decodeFile(path) ?: return@forEachIndexed
                    val imgPage = pdf.startPage(PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, index + 1).create())
                    imgPage.canvas.drawBitmap(bitmap, 0f, 0f, null)
                    pdf.finishPage(imgPage)
                    bitmap.recycle()
                }

                // Summary page comes after the scanned document pages.
                val summaryPage = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, document.pagePaths.size + 1).create())
                val canvas = summaryPage.canvas
                canvas.drawText(document.title.ifBlank { "Scanned document" }, 40f, 100f, titlePaint())
                canvas.drawText(
                    android.text.format.DateFormat.format("dd MMM yyyy", document.createdAt).toString(),
                    40f, 132f, metaPaint(),
                )
                pdf.finishPage(summaryPage)

                pdf.writeTo(target.outputStream())
            } catch (io: java.io.IOException) {
                throw AppError.Storage
            } finally {
                pdf.close()
            }

            documentRepository.updateDocumentPdf(document.id, target.absolutePath)

            ExportedFile(fileName, Uri.fromFile(target).toString())
        }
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

    private fun metaPaint(): Paint = Paint().apply {
        color = Color.rgb(107, 114, 128)
        textSize = 11f
    }
}
