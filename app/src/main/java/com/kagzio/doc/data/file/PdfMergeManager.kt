package com.kagzio.doc.data.file

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.core.error.AppError
import com.kagzio.doc.core.notification.NotificationHelper
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.model.MergePdfFile
import com.kagzio.doc.domain.model.MergePdfPage
import com.kagzio.doc.domain.repository.DocumentRepository
import com.kagzio.doc.domain.repository.FolderRepository
import com.kagzio.doc.domain.usecase.AnalyseDocumentUseCase
import com.kagzio.doc.domain.usecase.CategorizeDocumentUseCase
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

@Singleton
class PdfMergeManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: AppDispatchers,
    private val documentRepository: DocumentRepository,
    private val folderRepository: FolderRepository,
    private val analyseDocumentUseCase: AnalyseDocumentUseCase,
    private val categorizeDocumentUseCase: CategorizeDocumentUseCase,
    private val notificationHelper: NotificationHelper,
) {

    /**
     * Reads a PDF from a content Uri, copies it to local cache,
     * and extracts page count and metadata.
     */
    suspend fun preparePdfFile(uri: Uri): MergePdfFile = withContext(dispatchers.io) {
        val fileName = queryDisplayName(uri) ?: "document_${System.currentTimeMillis()}.pdf"
        val tempDir = File(context.cacheDir, "merge_inputs").apply { mkdirs() }
        val id = UUID.randomUUID().toString()
        val tempFile = File(tempDir, "${id}_$fileName")

        context.contentResolver.openInputStream(uri)?.use { input ->
            tempFile.outputStream().use { output -> input.copyTo(output) }
        } ?: throw AppError.Storage

        val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            ?: throw AppError.Storage

        val pageCount = try {
            val renderer = PdfRenderer(pfd)
            val count = renderer.pageCount
            renderer.close()
            count
        } finally {
            pfd.close()
        }

        MergePdfFile(
            id = id,
            uri = uri,
            fileName = fileName,
            fileSizeBytes = tempFile.length(),
            pageCount = pageCount,
            cachedFilePath = tempFile.absolutePath,
        )
    }

    /**
     * Renders thumbnail images for all pages of [file] and stores them in cache.
     */
    suspend fun renderPageThumbnails(file: MergePdfFile): List<MergePdfPage> = withContext(dispatchers.io) {
        val pdfFile = File(file.cachedFilePath)
        val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            ?: return@withContext emptyList()

        val thumbsDir = File(context.cacheDir, "merge_thumbs").apply { mkdirs() }
        val pages = mutableListOf<MergePdfPage>()

        try {
            val renderer = PdfRenderer(pfd)
            for (pageIndex in 0 until file.pageCount) {
                val page = renderer.openPage(pageIndex)
                val targetWidth = 320
                val aspectRatio = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                val targetHeight = (targetWidth * aspectRatio).toInt().coerceAtLeast(1)

                val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()

                val thumbFile = File(thumbsDir, "thumb_${file.id}_$pageIndex.jpg")
                FileOutputStream(thumbFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                bitmap.recycle()

                pages.add(
                    MergePdfPage(
                        id = "${file.id}_$pageIndex",
                        fileId = file.id,
                        sourceFileName = file.fileName,
                        pageIndex = pageIndex,
                        displayNumber = pageIndex + 1,
                        thumbnailPath = thumbFile.absolutePath,
                    ),
                )
            }
            renderer.close()
        } finally {
            pfd.close()
        }

        pages
    }

    /**
     * Renders a large, high-quality preview bitmap for a single page (for dialog zoom).
     */
    suspend fun renderLargePreview(page: MergePdfPage, file: MergePdfFile): Bitmap? = withContext(dispatchers.io) {
        val pdfFile = File(file.cachedFilePath)
        if (!pdfFile.exists()) return@withContext null
        val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY) ?: return@withContext null
        try {
            val renderer = PdfRenderer(pfd)
            val pdfPage = renderer.openPage(page.pageIndex)
            val targetWidth = 900
            val aspectRatio = pdfPage.height.toFloat() / pdfPage.width.toFloat().coerceAtLeast(1f)
            val targetHeight = (targetWidth * aspectRatio).toInt().coerceAtLeast(1)

            val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            pdfPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            pdfPage.close()
            renderer.close()
            bitmap
        } catch (e: Exception) {
            null
        } finally {
            pfd.close()
        }
    }

    /**
     * Merges the specified [pages] in their given order into [outputFile].
     */
    suspend fun mergePdfPages(
        pages: List<MergePdfPage>,
        filesById: Map<String, MergePdfFile>,
        outputFile: File,
        quality: com.kagzio.doc.domain.model.MergeOutputQuality = com.kagzio.doc.domain.model.MergeOutputQuality.MEDIUM,
    ): Unit = withContext(dispatchers.io) {
        val pdfDocument = PdfDocument()
        try {
            pages.forEachIndexed { index, pageItem ->
                val mergeFile = filesById[pageItem.fileId] ?: return@forEachIndexed
                val pdfFile = File(mergeFile.cachedFilePath)
                if (!pdfFile.exists()) return@forEachIndexed

                val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY) ?: return@forEachIndexed
                try {
                    val renderer = PdfRenderer(pfd)
                    val page = renderer.openPage(pageItem.pageIndex)

                    val pageWidth = page.width
                    val pageHeight = page.height
                    val scale = minOf(quality.scale, quality.maxEdge.toFloat() / maxOf(pageWidth, pageHeight))
                    val targetWidth = (pageWidth * scale).toInt().coerceAtLeast(1)
                    val targetHeight = (pageHeight * scale).toInt().coerceAtLeast(1)

                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    renderer.close()

                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
                    val pdfPage = pdfDocument.startPage(pageInfo)
                    pdfPage.canvas.drawBitmap(bitmap, null, android.graphics.Rect(0, 0, pageWidth, pageHeight), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
                    pdfDocument.finishPage(pdfPage)
                    bitmap.recycle()
                } finally {
                    pfd.close()
                }
            }
            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { pdfDocument.writeTo(it) }
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Saves the merged document into the app's internal Room database,
     * triggers AI analysis to generate a title/summary, and categorizes it into a folder.
     */
    suspend fun saveMergedDocumentToApp(
        mergedPdfFile: File,
        pages: List<MergePdfPage>,
        initialTitle: String = "KAGZIO merged",
    ): Long = withContext(dispatchers.io) {
        val appDocDir = File(context.filesDir, "documents/doc_${System.currentTimeMillis()}").apply { mkdirs() }
        val savedPagePaths = mutableListOf<String>()

        // Save page images to app storage for viewing/thumbnails
        pages.forEachIndexed { idx, page ->
            val src = File(page.thumbnailPath)
            if (src.exists()) {
                val dst = File(appDocDir, "page_${idx + 1}.jpg")
                src.copyTo(dst, overwrite = true)
                savedPagePaths.add(dst.absolutePath)
            }
        }

        val thumbnailPath = savedPagePaths.firstOrNull()

        val docId = documentRepository.saveDocument(
            title = initialTitle,
            createdAt = System.currentTimeMillis(),
            pagePaths = savedPagePaths,
            documentType = DocumentType.SCANNED.storedValue,
            sourcePath = mergedPdfFile.absolutePath,
            thumbnailPath = thumbnailPath,
        )

        // Run background AI analysis & folder categorization
        if (savedPagePaths.isNotEmpty()) {
            try {
                when (val analysisResult = analyseDocumentUseCase(savedPagePaths)) {
                    is com.kagzio.doc.core.result.AppResult.Success -> {
                        val analysis = analysisResult.value
                        documentRepository.updateAnalysis(docId, analysis)
                        if (analysis.title.isNotBlank()) {
                            documentRepository.updateDocument(
                                documentId = docId,
                                title = analysis.title,
                                pageCount = savedPagePaths.size,
                                pagePaths = savedPagePaths,
                                documentType = DocumentType.SCANNED.storedValue,
                                sourcePath = mergedPdfFile.absolutePath,
                            )
                        }

                        // Categorize into proper folder
                        when (val folderResult = categorizeDocumentUseCase(analysis.summary, savedPagePaths)) {
                            is com.kagzio.doc.core.result.AppResult.Success -> {
                                val folder = folderResult.value
                                folderRepository.assignDocumentToFolder(docId, folder.id)
                                folderRepository.touchFolderTimestamp(folder.id, System.currentTimeMillis())
                            }
                            else -> Unit
                        }
                    }
                    else -> Unit
                }
            } catch (e: Exception) {
                // Best-effort: document is already saved with initial title
            }
        }

        docId
    }

    /**
     * Publishes the merged PDF to device Downloads as "KAGZIO merged.pdf"
     * and shows a system notification that opens the file on tap.
     */
    suspend fun downloadMergedPdf(mergedPdfFile: File): ExportedFile = withContext(dispatchers.io) {
        val fileName = com.kagzio.doc.core.util.appendKagzioToFileName("merged", "pdf")
        val exportedFile = publishToDownloads(mergedPdfFile, fileName)

        // Show download notification
        notificationHelper.showDownloadNotification(
            fileName = fileName,
            uri = exportedFile.uri,
            mimeType = "application/pdf",
        )

        exportedFile
    }

    private fun publishToDownloads(sourceFile: File, fileName: String): ExportedFile {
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
                resolver.openOutputStream(uri)?.use { stream ->
                    sourceFile.inputStream().use { input -> input.copyTo(stream) }
                } ?: throw AppError.Storage
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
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
        sourceFile.copyTo(target, overwrite = true)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target).toString()
        return ExportedFile(fileName, uri)
    }

    private fun queryDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        return cursor?.use {
            if (it.moveToFirst()) {
                val idx = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) it.getString(idx) else null
            } else null
        }
    }
}
