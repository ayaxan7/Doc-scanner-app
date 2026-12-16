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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

enum class ConvertFormat(
    val displayName: String,
    val extension: String,
    val mimeType: String,
    val badgeText: String,
) {
    PDF("PDF", "pdf", "application/pdf", "PDF"),
    WORD("word", "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "WORD"),
    DOC("doc", "doc", "application/msword", "DOC"),
    DOCX("docx", "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "DOCX"),
    JPEG("jpeg", "jpeg", "image/jpeg", "JPEG"),
    JPG("jpg", "jpg", "image/jpeg", "JPG"),
    PNG("png", "png", "image/png", "PNG"),
    WEBP("webp", "webp", "image/webp", "WEBP"),
    TXT("txt", "txt", "text/plain", "TXT"),
    CSV("csv", "csv", "text/csv", "CSV");

    val isImage: Boolean
        get() = this == JPEG || this == JPG || this == PNG || this == WEBP

    val isWord: Boolean
        get() = this == WORD || this == DOC || this == DOCX

    companion object {
        fun fromFileName(fileName: String): ConvertFormat {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "pdf" -> PDF
                "docx" -> DOCX
                "doc", "rtf", "odt" -> DOC
                "jpeg" -> JPEG
                "jpg" -> JPG
                "png" -> PNG
                "webp", "bmp", "gif", "heic", "heif" -> WEBP
                "txt" -> TXT
                "csv" -> CSV
                else -> PDF
            }
        }
    }
}

enum class ConvertQuality(val label: String, val jpegQuality: Int, val scale: Float) {
    LOW("Low", 65, 1.2f),
    BALANCE("Balance", 85, 1.8f),
    HIGH("High", 95, 2.5f),
}

data class ConvertSourceFile(
    val id: String,
    val uri: Uri,
    val fileName: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val cachedFilePath: String,
    val detectedFormat: ConvertFormat,
)

data class ConvertedFileResult(
    val file: File,
    val fileName: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val targetFormat: ConvertFormat,
    val isZip: Boolean,
    val previewThumbnailPath: String?,
)

@Singleton
class FileConvertManager @Inject constructor(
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
     * Reads a picked URI into local cache and inspects format and page count.
     */
    suspend fun prepareSourceFile(uri: Uri): ConvertSourceFile = withContext(dispatchers.io) {
        val mime = context.contentResolver.getType(uri)
        val fileName = FileFormatSupport.normalizeFileName(
            queryDisplayName(uri) ?: "document_${System.currentTimeMillis()}",
            mime,
        )
        val family = FileFormatSupport.detectFamily(fileName, mime)
        if (family == ToolFileFamily.EXCEL) {
            throw IllegalArgumentException("Excel files are not supported by Convert.")
        }
        if (!FileFormatSupport.supportsTool("convert", fileName, mime)) {
            throw IllegalArgumentException("Unsupported file format for Convert.")
        }

        val tempDir = File(context.cacheDir, "convert_inputs").apply { mkdirs() }
        val id = UUID.randomUUID().toString()
        val tempFile = File(tempDir, "${id}_$fileName")

        if (!FileFormatSupport.copyUriToFile(context, uri, tempFile)) {
            throw AppError.Storage
        }

        val detectedFormat = ConvertFormat.fromFileName(fileName)

        val pageCount = when (family) {
            ToolFileFamily.PDF -> {
                val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
                if (pfd != null) {
                    try {
                        val renderer = PdfRenderer(pfd)
                        val count = renderer.pageCount
                        renderer.close()
                        count
                    } finally {
                        pfd.close()
                    }
                } else 1
            }
            ToolFileFamily.WORD -> FileFormatSupport.extractWordPages(tempFile).size.coerceAtLeast(1)
            ToolFileFamily.TEXT, ToolFileFamily.CSV -> {
                val lines = runCatching { tempFile.readLines().size }.getOrDefault(1)
                (lines / 40).coerceAtLeast(1)
            }
            else -> 1
        }

        ConvertSourceFile(
            id = id,
            uri = uri,
            fileName = fileName,
            fileSizeBytes = tempFile.length(),
            pageCount = pageCount,
            cachedFilePath = tempFile.absolutePath,
            detectedFormat = detectedFormat,
        )
    }

    /**
     * Converts the source file into the requested target format with selected quality.
     */
    suspend fun convertFile(
        source: ConvertSourceFile,
        targetFormat: ConvertFormat,
        quality: ConvertQuality,
    ): ConvertedFileResult = withContext(dispatchers.io) {
        val baseName = cleanBaseName(source.fileName)
        val outId = System.currentTimeMillis()
        val outputDir = File(context.cacheDir, "convert_outputs/$outId").apply { mkdirs() }

        when {
            // Target is an image format (JPEG, JPG, PNG)
            targetFormat.isImage -> {
                convertDocumentToImages(source, targetFormat, quality, baseName, outputDir, outId)
            }
            // Target is Word (DOCX or DOC)
            targetFormat.isWord -> {
                convertDocumentToWord(source, targetFormat, quality, baseName, outputDir, outId)
            }
            // Target is PDF
            targetFormat == ConvertFormat.PDF -> {
                convertDocumentToPdf(source, quality, baseName, outputDir, outId)
            }
            // Target is TXT or CSV
            targetFormat == ConvertFormat.TXT || targetFormat == ConvertFormat.CSV -> {
                convertDocumentToPlainText(source, targetFormat, baseName, outputDir, outId)
            }
            else -> {
                // Fallback direct copy
                val outFile = File(outputDir, "${baseName}_$outId.${targetFormat.extension}")
                File(source.cachedFilePath).copyTo(outFile, overwrite = true)
                ConvertedFileResult(
                    file = outFile,
                    fileName = outFile.name,
                    fileSizeBytes = outFile.length(),
                    pageCount = source.pageCount,
                    targetFormat = targetFormat,
                    isZip = false,
                    previewThumbnailPath = null,
                )
            }
        }
    }

    private fun convertDocumentToImages(
        source: ConvertSourceFile,
        targetFormat: ConvertFormat,
        quality: ConvertQuality,
        baseName: String,
        outputDir: File,
        outId: Long,
    ): ConvertedFileResult {
        val renderedBitmaps = extractPagesAsBitmaps(source, quality.scale)
        val isPng = targetFormat == ConvertFormat.PNG
        val compressFormat = if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val ext = targetFormat.extension

        // First page thumbnail
        val thumbFile = File(outputDir, "thumb_${outId}.jpg")
        if (renderedBitmaps.isNotEmpty()) {
            FileOutputStream(thumbFile).use { out ->
                renderedBitmaps.first().compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
        }

        if (renderedBitmaps.size <= 1) {
            // Single page: direct image file
            val outFile = File(outputDir, "${baseName}_converted.$ext")
            FileOutputStream(outFile).use { fos ->
                val bmp = renderedBitmaps.firstOrNull() ?: Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
                bmp.compress(compressFormat, quality.jpegQuality, fos)
            }
            renderedBitmaps.forEach { it.recycle() }
            return ConvertedFileResult(
                file = outFile,
                fileName = outFile.name,
                fileSizeBytes = outFile.length(),
                pageCount = 1,
                targetFormat = targetFormat,
                isZip = false,
                previewThumbnailPath = thumbFile.absolutePath,
            )
        } else {
            // Multi-page: zip archive of all images
            val zipFile = File(outputDir, "${baseName}_converted.zip")
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                for ((index, bmp) in renderedBitmaps.withIndex()) {
                    val entryName = "${baseName}_page_${index + 1}.$ext"
                    zos.putNextEntry(ZipEntry(entryName))
                    val baos = ByteArrayOutputStream()
                    bmp.compress(compressFormat, quality.jpegQuality, baos)
                    zos.write(baos.toByteArray())
                    zos.closeEntry()
                    bmp.recycle()
                }
            }
            return ConvertedFileResult(
                file = zipFile,
                fileName = zipFile.name,
                fileSizeBytes = zipFile.length(),
                pageCount = renderedBitmaps.size,
                targetFormat = targetFormat,
                isZip = true,
                previewThumbnailPath = thumbFile.absolutePath,
            )
        }
    }

    private fun convertDocumentToWord(
        source: ConvertSourceFile,
        targetFormat: ConvertFormat,
        quality: ConvertQuality,
        baseName: String,
        outputDir: File,
        outId: Long,
    ): ConvertedFileResult {
        val outFile = File(outputDir, "${baseName}_converted.docx")
        val renderedBitmaps = extractPagesAsBitmaps(source, quality.scale)
        val thumbFile = File(outputDir, "thumb_${outId}.jpg")

        val bodyXml = StringBuilder()
        val relsXml = StringBuilder()
        relsXml.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        relsXml.append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")

        ZipOutputStream(FileOutputStream(outFile).buffered()).use { zos ->
            renderedBitmaps.forEachIndexed { index, bmp ->
                val pageNum = index + 1
                val relId = "rId$pageNum"
                val mediaPath = "media/image$pageNum.jpg"

                if (index == 0) {
                    FileOutputStream(thumbFile).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    }
                }

                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, quality.jpegQuality, baos)
                val imgBytes = baos.toByteArray()

                val widthEmu = 500L * 12700L
                val heightEmu = (widthEmu * bmp.height.toLong() / bmp.width.coerceAtLeast(1).toLong()).coerceAtLeast(12700L)
                bmp.recycle()

                zos.putNextEntry(ZipEntry("word/$mediaPath"))
                zos.write(imgBytes)
                zos.closeEntry()

                relsXml.append(
                    """<Relationship Id="$relId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="$mediaPath"/>""",
                )

                bodyXml.append("<w:p><w:r><w:drawing>")
                bodyXml.append("""<wp:inline distT="0" distB="0" distL="0" distR="0" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing">""")
                bodyXml.append("""<wp:extent cx="$widthEmu" cy="$heightEmu"/>""")
                bodyXml.append("""<wp:docPr id="$pageNum" name="Page $pageNum"/>""")
                bodyXml.append("""<a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">""")
                bodyXml.append("""<a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">""")
                bodyXml.append("""<pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">""")
                bodyXml.append("""<pic:nvPicPr><pic:cNvPr id="$pageNum" name="image$pageNum.jpg"/><pic:cNvPicPr/></pic:nvPicPr>""")
                bodyXml.append("""<pic:blipFill><a:blip r:embed="$relId" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>""")
                bodyXml.append("""<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$widthEmu" cy="$heightEmu"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr>""")
                bodyXml.append("""</pic:pic></a:graphicData></a:graphic></wp:inline>""")
                bodyXml.append("</w:drawing>")
                if (index < renderedBitmaps.size - 1) {
                    bodyXml.append("""<w:br w:type="page"/>""")
                }
                bodyXml.append("</w:r></w:p>")
            }

            relsXml.append("</Relationships>")

            val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
                """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
                """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
                """<Default Extension="xml" ContentType="application/xml"/>""" +
                """<Default Extension="jpg" ContentType="image/jpeg"/>""" +
                """<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""" +
                """</Types>"""
            writeZipEntry(zos, "[Content_Types].xml", contentTypes)

            val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
                """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
                """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>""" +
                """</Relationships>"""
            writeZipEntry(zos, "_rels/.rels", rootRels)
            writeZipEntry(zos, "word/_rels/document.xml.rels", relsXml.toString())

            val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
                """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">""" +
                """<w:body>$bodyXml<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="720" w:right="720" w:bottom="720" w:left="720"/></w:sectPr></w:body></w:document>"""
            writeZipEntry(zos, "word/document.xml", documentXml)
        }

        return ConvertedFileResult(
            file = outFile,
            fileName = outFile.name,
            fileSizeBytes = outFile.length(),
            pageCount = renderedBitmaps.size.coerceAtLeast(1),
            targetFormat = targetFormat,
            isZip = false,
            previewThumbnailPath = thumbFile.absolutePath,
        )
    }

    private fun writeZipEntry(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun convertDocumentToPdf(
        source: ConvertSourceFile,
        quality: ConvertQuality,
        baseName: String,
        outputDir: File,
        outId: Long,
    ): ConvertedFileResult {
        val outFile = File(outputDir, "${baseName}_converted_$outId.pdf")
        val renderedBitmaps = extractPagesAsBitmaps(source, quality.scale)

        val pagesData = mutableListOf<PdfCompressManager.JpegPageData>()
        for (bmp in renderedBitmaps) {
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, quality.jpegQuality, baos)
            val jpegBytes = baos.toByteArray()

            pagesData.add(
                PdfCompressManager.JpegPageData(
                    widthPt = 612,
                    heightPt = (612 * (bmp.height.toFloat() / bmp.width.toFloat().coerceAtLeast(1f))).toInt(),
                    imgWidth = bmp.width,
                    imgHeight = bmp.height,
                    jpegBytes = jpegBytes,
                ),
            )
        }

        PdfCompressManager.writeJpegStreamsToPdf(pagesData, outFile, 0L)

        val thumbFile = File(outputDir, "thumb_${outId}.jpg")
        if (renderedBitmaps.isNotEmpty()) {
            FileOutputStream(thumbFile).use { out ->
                renderedBitmaps.first().compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
        }
        renderedBitmaps.forEach { it.recycle() }

        return ConvertedFileResult(
            file = outFile,
            fileName = outFile.name,
            fileSizeBytes = outFile.length(),
            pageCount = pagesData.size.coerceAtLeast(1),
            targetFormat = ConvertFormat.PDF,
            isZip = false,
            previewThumbnailPath = thumbFile.absolutePath,
        )
    }

    private fun convertDocumentToPlainText(
        source: ConvertSourceFile,
        targetFormat: ConvertFormat,
        baseName: String,
        outputDir: File,
        outId: Long,
    ): ConvertedFileResult {
        val srcFile = File(source.cachedFilePath)
        val lines = when (FileFormatSupport.detectFamily(source.fileName)) {
            ToolFileFamily.WORD -> FileFormatSupport.readWordTextLines(srcFile)
            ToolFileFamily.TEXT, ToolFileFamily.CSV -> runCatching { srcFile.readLines() }.getOrDefault(listOf(""))
            else -> listOf("Converted from ${source.fileName}")
        }
        val outFile = File(outputDir, "${baseName}_converted.${targetFormat.extension}")
        outFile.writeText(lines.joinToString("\n"))
        return ConvertedFileResult(
            file = outFile,
            fileName = outFile.name,
            fileSizeBytes = outFile.length(),
            pageCount = (lines.size / 40).coerceAtLeast(1),
            targetFormat = targetFormat,
            isZip = false,
            previewThumbnailPath = null,
        )
    }

    private fun extractPagesAsBitmaps(source: ConvertSourceFile, scale: Float): List<Bitmap> {
        val srcFile = File(source.cachedFilePath)
        val bitmaps = mutableListOf<Bitmap>()

        when (FileFormatSupport.detectFamily(source.fileName)) {
            ToolFileFamily.PDF -> {
                val pfd = ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY)
                if (pfd != null) {
                    try {
                        val renderer = PdfRenderer(pfd)
                        for (i in 0 until renderer.pageCount) {
                            val page = renderer.openPage(i)
                            val w = (page.width * scale).toInt().coerceIn(360, 2400)
                            val h = (page.height * scale).toInt().coerceIn(480, 3200)
                            val bmp = createBitmap(w, h)
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            page.close()
                            bitmaps.add(bmp)
                        }
                        renderer.close()
                    } finally {
                        pfd.close()
                    }
                }
            }
            ToolFileFamily.WORD -> {
                val wordPages = FileFormatSupport.extractWordPages(srcFile)
                wordPages.forEach { wordPage ->
                    bitmaps.add(FileFormatSupport.renderWordPageThumbnail(wordPage, 1240, 1754))
                }
            }
            ToolFileFamily.TEXT, ToolFileFamily.CSV -> {
                val lines = runCatching { srcFile.readLines() }.getOrDefault(listOf(""))
                bitmaps.addAll(renderLinesToBitmaps(lines))
            }
            ToolFileFamily.IMAGE -> {
                val bmp = BitmapFactory.decodeFile(srcFile.absolutePath)
                if (bmp != null) bitmaps.add(bmp)
            }
            else -> {
                val bmp = BitmapFactory.decodeFile(srcFile.absolutePath)
                if (bmp != null) bitmaps.add(bmp)
            }
        }

        if (bitmaps.isEmpty()) {
            val fallback = createBitmap(600, 800)
            fallback.eraseColor(android.graphics.Color.WHITE)
            bitmaps.add(fallback)
        }
        return bitmaps
    }

    private fun cleanBaseName(fileName: String): String {
        return fileName
            .substringBeforeLast('.', fileName)
            .replace(Regex("_\\d{10,14}$"), "")
            .ifBlank { "document" }
    }

    private fun renderLinesToBitmaps(lines: List<String>): List<Bitmap> {
        val chunks = lines.chunked(40).ifEmpty { listOf(listOf("")) }
        return chunks.map { chunk ->
            val bmp = createBitmap(800, 1100)
            bmp.eraseColor(android.graphics.Color.WHITE)
            val canvas = android.graphics.Canvas(bmp)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.BLACK
                textSize = 20f
            }
            var y = 48f
            for (line in chunk) {
                if (y > 1060f) break
                canvas.drawText(line.take(72), 40f, y, paint)
                y += 24f
            }
            bmp
        }
    }

    /**
     * Saves converted file to app Room DB with AI analysis and folder categorization.
     */
    suspend fun saveConvertedDocumentToApp(
        result: ConvertedFileResult,
        originalFileName: String,
    ): Long = withContext(dispatchers.io) {
        val appDocDir = File(context.filesDir, "documents/converted_${System.currentTimeMillis()}").apply { mkdirs() }
        val savedPagePaths = mutableListOf<String>()

        result.previewThumbnailPath?.let { thumbPath ->
            val src = File(thumbPath)
            if (src.exists()) {
                val dest = File(appDocDir, "thumb.jpg")
                src.copyTo(dest, overwrite = true)
                savedPagePaths.add(dest.absolutePath)
            }
        }

        val baseName = originalFileName.substringBeforeLast('.')
        val initialTitle = "$baseName converted"

        val docId = documentRepository.saveDocument(
            title = initialTitle,
            createdAt = System.currentTimeMillis(),
            pagePaths = savedPagePaths,
            documentType = DocumentType.SCANNED.storedValue,
            sourcePath = result.file.absolutePath,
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
                                sourcePath = result.file.absolutePath,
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

    /**
     * Publishes converted file to device Downloads as "<BaseName> converted kagzio.<ext>"
     * and shows a system notification on tap.
     */
    suspend fun downloadConvertedFile(
        result: ConvertedFileResult,
        originalFileName: String,
    ): ExportedFile = withContext(dispatchers.io) {
        val baseName = originalFileName.substringBeforeLast('.')
        val ext = if (result.isZip) "zip" else result.targetFormat.extension
        val downloadName = appendKagzioToFileName(baseName, ext)
        val mimeType = if (result.isZip) "application/zip" else result.targetFormat.mimeType

        val exportedFile = publishToDownloads(result.file, downloadName, mimeType)

        notificationHelper.showDownloadNotification(
            fileName = downloadName,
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
