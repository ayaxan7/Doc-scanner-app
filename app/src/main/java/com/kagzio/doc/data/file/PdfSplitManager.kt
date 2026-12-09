package com.kagzio.doc.data.file

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.core.docx.DocxPageRenderer
import com.kagzio.doc.core.error.AppError
import com.kagzio.doc.core.notification.NotificationHelper
import com.kagzio.doc.core.util.appendKagzioToFileName
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.repository.DocumentRepository
import com.kagzio.doc.domain.repository.FolderRepository
import com.kagzio.doc.domain.usecase.AnalyseDocumentUseCase
import com.kagzio.doc.domain.usecase.CategorizeDocumentUseCase
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

data class SplitPageItem(
    val id: String = UUID.randomUUID().toString(),
    val originalPageIndex: Int, // 0-based index from the original file
    val displayPageNumber: Int, // 1-based initial label
    val thumbnailPath: String,
)

data class SplitFileRange(
    val fileIndex: Int, // 1, 2, ...
    val fromPage: Int?, // 1-based
    val toPage: Int?,   // 1-based
    val selectedPages: Set<Int> = emptySet(),
)

data class SplitSourceFile(
    val id: String,
    val uri: Uri,
    val fileName: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val cachedFilePath: String,
    val isPdf: Boolean,
    val pages: List<SplitPageItem>,
)

data class SplitOutputItem(
    val file: File,
    val fileName: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val previewThumbnailPath: String?,
)

@Singleton
class PdfSplitManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: AppDispatchers,
    private val docxPageRenderer: DocxPageRenderer,
    private val documentRepository: DocumentRepository,
    private val folderRepository: FolderRepository,
    private val analyseDocumentUseCase: AnalyseDocumentUseCase,
    private val categorizeDocumentUseCase: CategorizeDocumentUseCase,
    private val notificationHelper: NotificationHelper,
) {

    /**
     * Reads a picked PDF or DOCX file, caches it, extracts page count,
     * and generates thumbnail previews for all pages.
     */
    suspend fun prepareSourceFile(uri: Uri): SplitSourceFile = withContext(dispatchers.io) {
        val fileName = queryDisplayName(uri) ?: "document_${System.currentTimeMillis()}.pdf"
        val tempDir = File(context.cacheDir, "split_inputs").apply { mkdirs() }
        val id = UUID.randomUUID().toString()
        val tempFile = File(tempDir, "${id}_$fileName")

        context.contentResolver.openInputStream(uri)?.use { input ->
            tempFile.outputStream().use { output -> input.copyTo(output) }
        } ?: throw AppError.Storage

        val isWord = fileName.endsWith(".docx", ignoreCase = true) || fileName.endsWith(".doc", ignoreCase = true)
        val thumbsDir = File(context.cacheDir, "split_thumbs/$id").apply { mkdirs() }
        val pages = mutableListOf<SplitPageItem>()

        if (!isWord) {
            // PDF handling
            val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
                ?: throw AppError.Storage

            val pageCount: Int
            try {
                val renderer = PdfRenderer(pfd)
                pageCount = renderer.pageCount
                for (i in 0 until pageCount) {
                    val page = renderer.openPage(i)
                    val w = 240
                    val h = (w * page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)).toInt().coerceAtLeast(1)
                    val bmp = createBitmap(w, h)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()

                    val thumbFile = File(thumbsDir, "thumb_$i.jpg")
                    FileOutputStream(thumbFile).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
                    }
                    bmp.recycle()

                    pages.add(
                        SplitPageItem(
                            originalPageIndex = i,
                            displayPageNumber = i + 1,
                            thumbnailPath = thumbFile.absolutePath,
                        ),
                    )
                }
                renderer.close()
            } finally {
                pfd.close()
            }

            SplitSourceFile(
                id = id,
                uri = uri,
                fileName = fileName,
                fileSizeBytes = tempFile.length(),
                pageCount = pageCount,
                cachedFilePath = tempFile.absolutePath,
                isPdf = true,
                pages = pages,
            )
        } else {
            // Word document handling
            val bytes = tempFile.readBytes()
            val pagePaths = docxPageRenderer.renderPages(bytes, thumbsDir, "thumb")
            val count = pagePaths.size.coerceAtLeast(1)
            for (i in 0 until count) {
                val path = pagePaths.getOrNull(i) ?: ""
                pages.add(
                    SplitPageItem(
                        originalPageIndex = i,
                        displayPageNumber = i + 1,
                        thumbnailPath = path,
                    ),
                )
            }

            SplitSourceFile(
                id = id,
                uri = uri,
                fileName = fileName,
                fileSizeBytes = tempFile.length(),
                pageCount = count,
                cachedFilePath = tempFile.absolutePath,
                isPdf = false,
                pages = pages,
            )
        }
    }

    /**
     * Splits the document by page ranges (e.g. File 1: 1-3, File 2: 4-5).
     * Order of pages follows the current [rearrangedPages] order.
     */
    suspend fun splitByRanges(
        source: SplitSourceFile,
        ranges: List<SplitFileRange>,
        rearrangedPages: List<SplitPageItem>,
    ): List<SplitOutputItem> = withContext(dispatchers.io) {
        val baseName = source.fileName.removeSuffix(".pdf").removeSuffix(".PDF")
            .removeSuffix(".docx").removeSuffix(".DOCX").removeSuffix(".doc")
        val outputDir = File(context.cacheDir, "split_outputs_${System.currentTimeMillis()}").apply { mkdirs() }
        val outputList = mutableListOf<SplitOutputItem>()

        for ((idx, range) in ranges.withIndex()) {
            val selectedSlice = if (range.selectedPages.isNotEmpty()) {
                range.selectedPages.sorted().mapNotNull { pageNum ->
                    rearrangedPages.getOrNull(pageNum - 1)
                }
            } else {
                val from = (range.fromPage ?: 1).coerceIn(1, rearrangedPages.size)
                val to = (range.toPage ?: from).coerceIn(from, rearrangedPages.size)
                rearrangedPages.subList(from - 1, to)
            }
            if (selectedSlice.isEmpty()) continue

            val outFileName = "${baseName}_part_${idx + 1}.pdf"
            val outFile = File(outputDir, outFileName)

            val pageDataList = renderPagesToJpegData(source, selectedSlice)
            PdfCompressManager.writeJpegStreamsToPdf(pageDataList, outFile, 0L)

            outputList.add(
                SplitOutputItem(
                    file = outFile,
                    fileName = outFileName,
                    fileSizeBytes = outFile.length(),
                    pageCount = selectedSlice.size,
                    previewThumbnailPath = selectedSlice.firstOrNull()?.thumbnailPath,
                ),
            )
        }

        outputList
    }

    /**
     * Splits into a single file from custom selected pages in their rearranged order.
     */
    suspend fun splitBySelectedPages(
        source: SplitSourceFile,
        selectedPages: List<SplitPageItem>,
    ): List<SplitOutputItem> = withContext(dispatchers.io) {
        if (selectedPages.isEmpty()) return@withContext emptyList()

        val baseName = source.fileName.removeSuffix(".pdf").removeSuffix(".PDF")
            .removeSuffix(".docx").removeSuffix(".DOCX").removeSuffix(".doc")
        val outputDir = File(context.cacheDir, "split_outputs_${System.currentTimeMillis()}").apply { mkdirs() }

        val outFileName = "${baseName}_custom_split.pdf"
        val outFile = File(outputDir, outFileName)

        val pageDataList = renderPagesToJpegData(source, selectedPages)
        PdfCompressManager.writeJpegStreamsToPdf(pageDataList, outFile, 0L)

        listOf(
            SplitOutputItem(
                file = outFile,
                fileName = outFileName,
                fileSizeBytes = outFile.length(),
                pageCount = selectedPages.size,
                previewThumbnailPath = selectedPages.firstOrNull()?.thumbnailPath,
            ),
        )
    }

    private fun renderPagesToJpegData(
        source: SplitSourceFile,
        itemsToRender: List<SplitPageItem>,
    ): List<PdfCompressManager.JpegPageData> {
        val result = mutableListOf<PdfCompressManager.JpegPageData>()
        val srcFile = File(source.cachedFilePath)

        if (source.isPdf) {
            val pfd = ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY) ?: return emptyList()
            try {
                val renderer = PdfRenderer(pfd)
                for (item in itemsToRender) {
                    val pageIndex = item.originalPageIndex.coerceIn(0, renderer.pageCount - 1)
                    val page = renderer.openPage(pageIndex)
                    val widthPt = page.width
                    val heightPt = page.height

                    val scale = 2.0f
                    val w = (widthPt * scale).toInt().coerceIn(400, 2400)
                    val h = (heightPt * scale).toInt().coerceIn(600, 3200)

                    val bmp = createBitmap(w, h)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()

                    val baos = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                    val jpegBytes = baos.toByteArray()
                    bmp.recycle()

                    result.add(
                        PdfCompressManager.JpegPageData(
                            widthPt = widthPt,
                            heightPt = heightPt,
                            imgWidth = w,
                            imgHeight = h,
                            jpegBytes = jpegBytes,
                        ),
                    )
                }
                renderer.close()
            } finally {
                pfd.close()
            }
        } else {
            // For word document pages
            for (item in itemsToRender) {
                val thumb = BitmapFactory.decodeFile(item.thumbnailPath) ?: createBitmap(600, 800).apply {
                    eraseColor(android.graphics.Color.WHITE)
                }
                val baos = ByteArrayOutputStream()
                thumb.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                val jpegBytes = baos.toByteArray()

                result.add(
                    PdfCompressManager.JpegPageData(
                        widthPt = 612,
                        heightPt = (612 * (thumb.height.toFloat() / thumb.width.toFloat().coerceAtLeast(1f))).toInt(),
                        imgWidth = thumb.width,
                        imgHeight = thumb.height,
                        jpegBytes = jpegBytes,
                    ),
                )
                thumb.recycle()
            }
        }

        return result
    }

    /**
     * Publishes a single split output file to device Downloads
     * as "<OriginalName> split part <partIndex> kagzio.pdf".
     */
    suspend fun downloadSplitFile(
        item: SplitOutputItem,
        originalFileName: String,
        partIndex: Int,
    ): ExportedFile = withContext(dispatchers.io) {
        val baseName = originalFileName.removeSuffix(".pdf").removeSuffix(".PDF")
            .removeSuffix(".docx").removeSuffix(".DOCX").removeSuffix(".doc")
        val downloadName = appendKagzioToFileName("$baseName split part $partIndex", "pdf")

        val exported = publishToDownloads(item.file, downloadName)

        notificationHelper.showDownloadNotification(
            fileName = downloadName,
            uri = exported.uri,
            mimeType = "application/pdf",
        )

        exported
    }

    /**
     * Downloads all split files individually to Downloads folder.
     */
    suspend fun downloadAllSplitFiles(
        items: List<SplitOutputItem>,
        originalFileName: String,
    ): List<ExportedFile> = withContext(dispatchers.io) {
        items.mapIndexed { index, item ->
            downloadSplitFile(item, originalFileName, index + 1)
        }
    }

    /**
     * Packages all split PDFs into a single ZIP file and publishes it to Downloads.
     */
    suspend fun downloadAllAsZip(
        items: List<SplitOutputItem>,
        originalFileName: String,
    ): ExportedFile = withContext(dispatchers.io) {
        val baseName = originalFileName.removeSuffix(".pdf").removeSuffix(".PDF")
            .removeSuffix(".docx").removeSuffix(".DOCX").removeSuffix(".doc")
        val zipFile = File(context.cacheDir, "${baseName}_split_${System.currentTimeMillis()}.zip")
        java.util.zip.ZipOutputStream(FileOutputStream(zipFile).buffered()).use { zos ->
            items.forEachIndexed { index, item ->
                val entryName = appendKagzioToFileName("$baseName split part ${index + 1}", "pdf")
                zos.putNextEntry(java.util.zip.ZipEntry(entryName))
                item.file.inputStream().use { input -> input.copyTo(zos) }
                zos.closeEntry()
            }
        }
        val downloadName = appendKagzioToFileName("$baseName split", "zip")
        val exported = publishToDownloads(zipFile, downloadName, "application/zip")
        notificationHelper.showDownloadNotification(
            fileName = downloadName,
            uri = exported.uri,
            mimeType = "application/zip",
        )
        exported
    }

    /**
     * Saves a split document into the app's Room DB with AI categorization.
     */
    suspend fun saveSplitDocumentToApp(
        item: SplitOutputItem,
        originalFileName: String,
        partIndex: Int,
    ): Long = withContext(dispatchers.io) {
        val baseName = originalFileName.removeSuffix(".pdf").removeSuffix(".PDF")
            .removeSuffix(".docx").removeSuffix(".DOCX").removeSuffix(".doc")
        val initialTitle = "$baseName split part $partIndex"

        val appDocDir = File(context.filesDir, "documents/split_${System.currentTimeMillis()}_$partIndex").apply { mkdirs() }
        val savedPagePaths = mutableListOf<String>()

        item.previewThumbnailPath?.let { thumbPath ->
            val src = File(thumbPath)
            if (src.exists()) {
                val dest = File(appDocDir, "thumb.jpg")
                src.copyTo(dest, overwrite = true)
                savedPagePaths.add(dest.absolutePath)
            }
        }

        val docId = documentRepository.saveDocument(
            title = initialTitle,
            createdAt = System.currentTimeMillis(),
            pagePaths = savedPagePaths,
            documentType = DocumentType.SCANNED.storedValue,
            sourcePath = item.file.absolutePath,
            thumbnailPath = savedPagePaths.firstOrNull(),
        )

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
                                sourcePath = item.file.absolutePath,
                            )
                        }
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
            } catch (_: Exception) {}
        }

        docId
    }

    private fun publishToDownloads(sourceFile: File, fileName: String, mimeType: String = "application/pdf"): ExportedFile {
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
