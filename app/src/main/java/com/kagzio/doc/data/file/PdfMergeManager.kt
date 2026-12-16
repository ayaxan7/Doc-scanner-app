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

    suspend fun preparePdfFile(uri: Uri): MergePdfFile = prepareMergeFile(uri, null)

    suspend fun prepareMergeFile(
        uri: Uri,
        expectedFamily: ToolFileFamily? = null,
    ): MergePdfFile = withContext(dispatchers.io) {
        val mime = context.contentResolver.getType(uri)
        val fileName = FileFormatSupport.normalizeFileName(
            queryDisplayName(uri) ?: "document_${System.currentTimeMillis()}",
            mime,
        )
        val family = FileFormatSupport.detectFamily(fileName, mime)
        if (family == ToolFileFamily.EXCEL) {
            throw IllegalArgumentException("Excel files are not supported by Merge.")
        }
        if (!FileFormatSupport.supportsTool("merge", fileName, mime)) {
            throw IllegalArgumentException("Unsupported file format for Merge.")
        }
        if (expectedFamily != null && !FileFormatSupport.canMergeTogether(expectedFamily, family)) {
            throw IllegalArgumentException(
                "Unable to merge two different file formats (${FileFormatSupport.familyDisplayName(expectedFamily)} and ${FileFormatSupport.familyDisplayName(family)})."
            )
        }

        val tempDir = File(context.cacheDir, "merge_inputs").apply { mkdirs() }
        val id = UUID.randomUUID().toString()
        val tempFile = File(tempDir, "${id}_$fileName")

        if (!FileFormatSupport.copyUriToFile(context, uri, tempFile)) {
            throw AppError.Storage
        }

        val pageCount = when (family) {
            ToolFileFamily.PDF -> {
                val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    ?: throw AppError.Storage
                try {
                    PdfRenderer(pfd).use { it.pageCount }
                } finally {
                    pfd.close()
                }
            }
            ToolFileFamily.WORD -> {
                FileFormatSupport.extractWordPages(tempFile).size.coerceAtLeast(1)
            }
            ToolFileFamily.IMAGE -> 1
            ToolFileFamily.TEXT, ToolFileFamily.CSV -> {
                val lines = runCatching { tempFile.readLines().size }.getOrDefault(1)
                (lines / 40).coerceAtLeast(1)
            }
            else -> 1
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
        val srcFile = File(file.cachedFilePath)
        if (!srcFile.exists()) return@withContext emptyList()
        val thumbsDir = File(context.cacheDir, "merge_thumbs").apply { mkdirs() }
        val family = FileFormatSupport.detectFamily(file.fileName)

        when (family) {
            ToolFileFamily.PDF -> {
                val pfd = ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    ?: return@withContext emptyList()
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
            ToolFileFamily.IMAGE -> {
                val thumbFile = File(thumbsDir, "thumb_${file.id}_0.jpg")
                val bmp = decodeSampledBitmap(srcFile, 480, 640)
                if (bmp != null) {
                    FileOutputStream(thumbFile).use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 85, out) }
                    bmp.recycle()
                }
                listOf(
                    MergePdfPage(
                        id = "${file.id}_0",
                        fileId = file.id,
                        sourceFileName = file.fileName,
                        pageIndex = 0,
                        displayNumber = 1,
                        thumbnailPath = thumbFile.absolutePath,
                    )
                )
            }
            ToolFileFamily.WORD -> {
                val wordPages = FileFormatSupport.extractWordPages(srcFile)
                wordPages.mapIndexed { pageIndex, wordPage ->
                    val thumbFile = File(thumbsDir, "thumb_${file.id}_$pageIndex.jpg")
                    val bmp = FileFormatSupport.renderWordPageThumbnail(wordPage, 320, 440)
                    FileOutputStream(thumbFile).use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 85, out) }
                    bmp.recycle()
                    MergePdfPage(
                        id = "${file.id}_$pageIndex",
                        fileId = file.id,
                        sourceFileName = file.fileName,
                        pageIndex = pageIndex,
                        displayNumber = pageIndex + 1,
                        thumbnailPath = thumbFile.absolutePath,
                    )
                }
            }
            ToolFileFamily.TEXT, ToolFileFamily.CSV -> {
                val lines = runCatching { srcFile.readLines() }.getOrDefault(listOf(""))
                val chunked = lines.chunked(38).ifEmpty { listOf(listOf("")) }
                chunked.mapIndexed { pageIndex, pageLines ->
                    val thumbFile = File(thumbsDir, "thumb_${file.id}_$pageIndex.jpg")
                    val bmp = renderTextThumbnail(pageLines, 320, 440)
                    FileOutputStream(thumbFile).use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 85, out) }
                    bmp.recycle()
                    MergePdfPage(
                        id = "${file.id}_$pageIndex",
                        fileId = file.id,
                        sourceFileName = file.fileName,
                        pageIndex = pageIndex,
                        displayNumber = pageIndex + 1,
                        thumbnailPath = thumbFile.absolutePath,
                    )
                }
            }
            else -> emptyList()
        }
    }

    private fun decodeSampledBitmap(file: File, maxW: Int, maxH: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        var sample = 1
        while ((opts.outWidth / sample) > maxW || (opts.outHeight / sample) > maxH) sample *= 2
        return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun renderTextThumbnail(lines: List<String>, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.WHITE)
        val canvas = android.graphics.Canvas(bmp)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.DKGRAY
            textSize = 10f
        }
        var y = 20f
        for (line in lines.take(36)) {
            if (y > h - 12) break
            canvas.drawText(line.take(48), 14f, y, paint)
            y += 11f
        }
        return bmp
    }

    /**
     * Renders a large, high-quality preview bitmap for a single page (for dialog zoom).
     */
    suspend fun renderLargePreview(page: MergePdfPage, file: MergePdfFile): Bitmap? = withContext(dispatchers.io) {
        val srcFile = File(file.cachedFilePath)
        if (!srcFile.exists()) return@withContext null
        when (FileFormatSupport.detectFamily(file.fileName)) {
            ToolFileFamily.PDF -> {
                val pfd = ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY) ?: return@withContext null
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
                } catch (_: Exception) {
                    null
                } finally {
                    pfd.close()
                }
            }
            ToolFileFamily.IMAGE -> decodeSampledBitmap(srcFile, 1200, 1600)
            ToolFileFamily.WORD -> {
                val wordPage = FileFormatSupport.extractWordPages(srcFile).getOrNull(page.pageIndex)
                    ?: return@withContext null
                FileFormatSupport.renderWordPageThumbnail(wordPage, 900, 1240)
            }
            ToolFileFamily.TEXT, ToolFileFamily.CSV -> {
                val lines = runCatching { srcFile.readLines() }.getOrDefault(emptyList())
                val chunk = lines.chunked(40).getOrElse(page.pageIndex) { emptyList() }
                renderTextThumbnail(chunk, 700, 960)
            }
            else -> null
        }
    }

    /**
     * Merges files of the same format family into [outputDir] and returns the resulting file.
     * PDF + PDF -> .pdf
     * Word + Word -> .docx
     * Image + Image -> .pdf
     * Text + Text -> .txt
     * CSV + CSV -> .csv
     */
    suspend fun mergeAnyFiles(
        files: List<MergePdfFile>,
        pages: List<MergePdfPage>,
        outputDir: File,
        quality: com.kagzio.doc.domain.model.MergeOutputQuality = com.kagzio.doc.domain.model.MergeOutputQuality.MEDIUM,
    ): File = withContext(dispatchers.io) {
        if (files.size < 2) throw IllegalArgumentException("Please select at least 2 files to merge.")
        val families = files.map { FileFormatSupport.detectFamily(it.fileName) }.distinct()
        if (families.size > 1) {
            throw IllegalArgumentException("Unable to merge two different file formats.")
        }
        val family = families.first()
        outputDir.mkdirs()
        val stamp = System.currentTimeMillis()
        val filesById = files.associateBy { it.id }

        when (family) {
            ToolFileFamily.PDF -> {
                val out = File(outputDir, "KAGZIO_merged_$stamp.pdf")
                mergePdfPages(pages, filesById, out, quality)
                out
            }
            ToolFileFamily.IMAGE -> {
                val out = File(outputDir, "KAGZIO_merged_$stamp.pdf")
                mergeImagesToPdf(pages, filesById, out, quality)
                out
            }
            ToolFileFamily.WORD -> {
                val out = File(outputDir, "KAGZIO_merged_$stamp.docx")
                val pagesByFileId = files.associate { f ->
                    f.id to FileFormatSupport.extractWordPages(File(f.cachedFilePath))
                }
                val orderedWordPages = if (pages.isNotEmpty()) {
                    pages.mapNotNull { pageItem ->
                        pagesByFileId[pageItem.fileId]?.getOrNull(pageItem.pageIndex)
                    }
                } else {
                    files.flatMap { pagesByFileId[it.id].orEmpty() }
                }
                FileFormatSupport.writeWordPagesToDocx(orderedWordPages, out)
                out
            }
            ToolFileFamily.TEXT -> {
                val out = File(outputDir, "KAGZIO_merged_$stamp.txt")
                val orderedFiles = pages.mapNotNull { filesById[it.fileId] }.distinctBy { it.id }
                    .ifEmpty { files }
                val combined = orderedFiles.joinToString("\n\n") { f ->
                    runCatching { File(f.cachedFilePath).readText() }.getOrDefault("")
                }
                out.writeText(combined)
                out
            }
            ToolFileFamily.CSV -> {
                val out = File(outputDir, "KAGZIO_merged_$stamp.csv")
                val orderedFiles = pages.mapNotNull { filesById[it.fileId] }.distinctBy { it.id }
                    .ifEmpty { files }
                val sb = StringBuilder()
                var firstHeader: String? = null
                orderedFiles.forEachIndexed { idx, f ->
                    val lines = runCatching { File(f.cachedFilePath).readLines() }.getOrDefault(emptyList())
                    if (lines.isNotEmpty()) {
                        if (idx == 0) {
                            firstHeader = lines.first()
                            lines.forEach { sb.appendLine(it) }
                        } else {
                            val startIdx = if (lines.first() == firstHeader) 1 else 0
                            for (i in startIdx until lines.size) {
                                sb.appendLine(lines[i])
                            }
                        }
                    }
                }
                out.writeText(sb.toString())
                out
            }
            else -> throw IllegalArgumentException("Unsupported file format for Merge.")
        }
    }

    private fun mergeImagesToPdf(
        pages: List<MergePdfPage>,
        filesById: Map<String, MergePdfFile>,
        outputFile: File,
        quality: com.kagzio.doc.domain.model.MergeOutputQuality,
    ) {
        val pdfDocument = PdfDocument()
        try {
            pages.forEachIndexed { index, pageItem ->
                val mergeFile = filesById[pageItem.fileId] ?: return@forEachIndexed
                val imgFile = File(mergeFile.cachedFilePath)
                if (!imgFile.exists()) return@forEachIndexed
                val bmp = decodeSampledBitmap(imgFile, quality.maxEdge, quality.maxEdge) ?: return@forEachIndexed
                val pageInfo = PdfDocument.PageInfo.Builder(bmp.width.coerceAtLeast(1), bmp.height.coerceAtLeast(1), index + 1).create()
                val pdfPage = pdfDocument.startPage(pageInfo)
                pdfPage.canvas.drawBitmap(bmp, 0f, 0f, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
                pdfDocument.finishPage(pdfPage)
                bmp.recycle()
            }
            FileOutputStream(outputFile).use { pdfDocument.writeTo(it) }
        } finally {
            pdfDocument.close()
        }
    }

    private fun mergeWordFilesToDocx(files: List<MergePdfFile>, outputFile: File) {
        org.apache.poi.xwpf.usermodel.XWPFDocument().use { targetDoc ->
            files.forEachIndexed { fileIdx, mergeFile ->
                val srcFile = File(mergeFile.cachedFilePath)
                if (!srcFile.exists()) return@forEachIndexed
                if (fileIdx > 0) {
                    targetDoc.createParagraph().createRun().addBreak(org.apache.poi.xwpf.usermodel.BreakType.PAGE)
                }
                if (srcFile.extension.equals("docx", true)) {
                    runCatching {
                        srcFile.inputStream().use { input ->
                            org.apache.poi.xwpf.usermodel.XWPFDocument(input).use { srcDoc ->
                                srcDoc.paragraphs.forEach { srcP ->
                                    val dstP = targetDoc.createParagraph()
                                    dstP.alignment = srcP.alignment
                                    srcP.runs.forEach { srcRun ->
                                        val dstRun = dstP.createRun()
                                        dstRun.isBold = srcRun.isBold
                                        dstRun.isItalic = srcRun.isItalic
                                        srcRun.color?.let { dstRun.color = it }
                                        srcRun.fontSizeAsDouble?.takeIf { it > 0 }?.let { dstRun.fontSize = it.toInt() }
                                        dstRun.setText(srcRun.text())
                                        srcRun.embeddedPictures.forEach { pic ->
                                            val data = pic.pictureData
                                            if (data != null && data.data.isNotEmpty()) {
                                                runCatching {
                                                    dstRun.addPicture(
                                                        java.io.ByteArrayInputStream(data.data),
                                                        data.pictureType,
                                                        data.fileName ?: "img.png",
                                                        org.apache.poi.util.Units.toEMU(300.0),
                                                        org.apache.poi.util.Units.toEMU(200.0),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                srcDoc.tables.forEach { srcTable ->
                                    val dstTable = targetDoc.createTable()
                                    srcTable.rows.forEachIndexed { rIdx, srcRow ->
                                        val dstRow = if (rIdx == 0) dstTable.getRow(0) else dstTable.createRow()
                                        srcRow.tableCells.forEachIndexed { cIdx, srcCell ->
                                            val dstCell = if (cIdx < dstRow.tableCells.size) dstRow.getCell(cIdx) else dstRow.addNewTableCell()
                                            dstCell.text = srcCell.text
                                        }
                                    }
                                }
                            }
                        }
                    }.onFailure {
                        FileFormatSupport.readWordTextLines(srcFile).forEach { line ->
                            targetDoc.createParagraph().createRun().setText(line)
                        }
                    }
                } else {
                    FileFormatSupport.readWordTextLines(srcFile).forEach { line ->
                        targetDoc.createParagraph().createRun().setText(line)
                    }
                }
            }
            FileOutputStream(outputFile).use { fos -> targetDoc.write(fos) }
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
        val ext = mergedPdfFile.extension.lowercase().ifBlank { "pdf" }
        val mimeType = when (ext) {
            "pdf" -> "application/pdf"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "txt" -> "text/plain"
            "csv" -> "text/csv"
            else -> "application/octet-stream"
        }
        val fileName = com.kagzio.doc.core.util.appendKagzioToFileName("merged", ext)
        val exportedFile = publishToDownloads(mergedPdfFile, fileName, mimeType)

        // Show download notification
        notificationHelper.showDownloadNotification(
            fileName = fileName,
            uri = exportedFile.uri,
            mimeType = mimeType,
        )

        exportedFile
    }

    private fun publishToDownloads(sourceFile: File, fileName: String, mimeType: String): ExportedFile {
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
