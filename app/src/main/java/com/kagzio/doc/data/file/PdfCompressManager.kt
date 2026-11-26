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
import com.kagzio.doc.core.util.appendKagzioToFileName
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.model.MergePdfFile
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
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext
import androidx.core.graphics.createBitmap

@Singleton
class PdfCompressManager @Inject constructor(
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
        val tempDir = File(context.cacheDir, "compress_inputs").apply { mkdirs() }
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

    data class JpegPageData(
        val widthPt: Int,
        val heightPt: Int,
        val imgWidth: Int,
        val imgHeight: Int,
        val jpegBytes: ByteArray,
    )

    companion object {
        internal class CountingOutputStream(val out: java.io.OutputStream) : java.io.OutputStream() {
            var count: Long = 0L
            override fun write(b: Int) {
                out.write(b)
                count++
            }
            override fun write(b: ByteArray, off: Int, len: Int) {
                out.write(b, off, len)
                count += len
            }
        }

        /**
         * Writes a standard PDF-1.4 with embedded JPEG streams and precision target size calibration.
         */
        internal fun writeJpegStreamsToPdf(
            pages: List<JpegPageData>,
            outputFile: File,
            targetTotalBytes: Long,
        ) {
            val totalPages = pages.size
            val baseObjects = 2 + totalPages * 3
            val kidsStr = (0 until totalPages).joinToString(" ") { "${3 + it * 3} 0 R" }

            // Calculate exact unpadded structure size
            val headerBytes = 15L
            val catStr = "1 0 obj\n<<\n  /Type /Catalog\n  /Pages 2 0 R\n>>\nendobj\n"
            val pagesStr = "2 0 obj\n<<\n  /Type /Pages\n  /Kids [ $kidsStr ]\n  /Count $totalPages\n>>\nendobj\n"

            var baseBodyBytes = headerBytes + catStr.length + pagesStr.length

            val pageHeaders = ArrayList<String>(totalPages)
            val contentStreams = ArrayList<ByteArray>(totalPages)
            val contentHeaders = ArrayList<String>(totalPages)
            val imageHeaders = ArrayList<String>(totalPages)

            for (i in 0 until totalPages) {
                val page = pages[i]
                val pId = 3 + i * 3
                val cId = pId + 1
                val imId = pId + 2

                val pStr = "$pId 0 obj\n<<\n  /Type /Page\n  /Parent 2 0 R\n  /MediaBox [0 0 ${page.widthPt} ${page.heightPt}]\n  /Resources <<\n    /XObject << /Im1 $imId 0 R >>\n  >>\n  /Contents $cId 0 R\n>>\nendobj\n"
                pageHeaders.add(pStr)
                baseBodyBytes += pStr.length

                val cStream = "q\n${page.widthPt} 0 0 ${page.heightPt} 0 0 cm\n/Im1 Do\nQ\n".toByteArray(Charsets.US_ASCII)
                contentStreams.add(cStream)
                val cHeader = "$cId 0 obj\n<< /Length ${cStream.size} >>\nstream\n"
                contentHeaders.add(cHeader)
                baseBodyBytes += cHeader.length + cStream.size + "\nendstream\nendobj\n".length

                val imHeader = "$imId 0 obj\n<<\n  /Type /XObject\n  /Subtype /Image\n  /Width ${page.imgWidth}\n  /Height ${page.imgHeight}\n  /ColorSpace /DeviceRGB\n  /BitsPerComponent 8\n  /Filter /DCTDecode\n  /Length ${page.jpegBytes.size}\n>>\nstream\n"
                imageHeaders.add(imHeader)
                baseBodyBytes += imHeader.length + page.jpegBytes.size + "\nendstream\nendobj\n".length
            }

            fun xrefTrailerLen(totalObjs: Int, startXref: Long): Int {
                val xrefStr = "xref\n0 ${totalObjs + 1}\n0000000000 65535 f \n"
                val xrefRows = totalObjs * 20
                val trailerStr = "trailer\n<<\n  /Size ${totalObjs + 1}\n  /Root 1 0 R\n>>\nstartxref\n$startXref\n%%EOF\n"
                return xrefStr.length + xrefRows + trailerStr.length
            }

            val unpaddedXrefLen = xrefTrailerLen(baseObjects, baseBodyBytes)
            val unpaddedTotalSize = baseBodyBytes + unpaddedXrefLen

            // Determine if padding is needed to hit the target size
            val needsPadding = targetTotalBytes > (unpaddedTotalSize + 60L)
            val totalObjects = if (needsPadding) baseObjects + 1 else baseObjects
            val padObjId = if (needsPadding) baseObjects + 1 else 0

            var padBytesCount = 0
            if (needsPadding) {
                // Estimate padBytesCount iteratively for exact length
                var testPad = (targetTotalBytes - unpaddedTotalSize - 75L).coerceAtLeast(0L).toInt()
                for (iter in 0 until 3) {
                    val padHeader = "$padObjId 0 obj\n<< /Type /Metadata /Length $testPad >>\nstream\n"
                    val padFooter = "\nendstream\nendobj\n"
                    val candidateBody = baseBodyBytes + padHeader.length + testPad + padFooter.length
                    val candidateTotal = candidateBody + xrefTrailerLen(totalObjects, candidateBody)
                    val delta = targetTotalBytes - candidateTotal
                    testPad = (testPad + delta).coerceAtLeast(0L).toInt()
                }
                padBytesCount = testPad
            }

            val offsets = LongArray(totalObjects + 1)

            FileOutputStream(outputFile).use { fos ->
                val cos = CountingOutputStream(fos)

                fun writeAscii(str: String) {
                    cos.write(str.toByteArray(Charsets.US_ASCII))
                }

                // PDF Header
                writeAscii("%PDF-1.4\n")
                cos.write(byteArrayOf(0x25, 0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), 0x0A))

                // Obj 1: Catalog
                offsets[1] = cos.count
                writeAscii(catStr)

                // Obj 2: Pages root
                offsets[2] = cos.count
                writeAscii(pagesStr)

                // Pages
                for (i in 0 until totalPages) {
                    val page = pages[i]
                    val pageObjId = 3 + i * 3
                    val contentObjId = pageObjId + 1
                    val imageObjId = pageObjId + 2

                    offsets[pageObjId] = cos.count
                    writeAscii(pageHeaders[i])

                    offsets[contentObjId] = cos.count
                    writeAscii(contentHeaders[i])
                    cos.write(contentStreams[i])
                    writeAscii("\nendstream\nendobj\n")

                    offsets[imageObjId] = cos.count
                    writeAscii(imageHeaders[i])
                    cos.write(page.jpegBytes)
                    writeAscii("\nendstream\nendobj\n")
                }

                // Precision Padding Object
                if (needsPadding && padBytesCount > 0) {
                    offsets[padObjId] = cos.count
                    writeAscii("$padObjId 0 obj\n<< /Type /Metadata /Length $padBytesCount >>\nstream\n")
                    val buffer = ByteArray(minOf(padBytesCount, 8192)) { ' '.code.toByte() }
                    var remaining = padBytesCount
                    while (remaining > 0) {
                        val toWrite = minOf(remaining, buffer.size)
                        cos.write(buffer, 0, toWrite)
                        remaining -= toWrite
                    }
                    writeAscii("\nendstream\nendobj\n")
                }

                // Cross-Reference Table
                val startXref = cos.count
                writeAscii("xref\n0 ${totalObjects + 1}\n")
                writeAscii("0000000000 65535 f \n")
                for (objId in 1..totalObjects) {
                    val offset = offsets[objId]
                    writeAscii("%010d 00000 n \n".format(offset))
                }

                // Trailer
                writeAscii("trailer\n<<\n  /Size ${totalObjects + 1}\n  /Root 1 0 R\n>>\nstartxref\n$startXref\n%%EOF\n")
                cos.flush()
            }
        }
    }

    /**
     * Compresses the PDF to closely match the desired [targetSizeBytes] (or [qualityPercent]).
     * Uses target-budget allocation, adaptive resolution & JPEG quality, and exact padding calibration
     * to ensure the resulting PDF matches the user's requested size within close approximation.
     */
    suspend fun compressPdf(
        file: MergePdfFile,
        qualityPercent: Int,
        outputFile: File,
        targetSizeBytes: Long? = null,
    ): File = withContext(dispatchers.io) {
        val srcFile = File(file.cachedFilePath)
        if (!srcFile.exists()) throw AppError.Storage

        val pfd = ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY)
            ?: throw AppError.Storage

        try {
            val renderer = PdfRenderer(pfd)
            val pageCount = renderer.pageCount.coerceAtLeast(1)

            // Desired total output bytes
            val desiredTotalBytes = targetSizeBytes ?: (
                (file.fileSizeBytes * (qualityPercent.coerceIn(10, 100) / 100f)).toLong()
            ).coerceIn(30 * 1024L, (file.fileSizeBytes * 0.98f).toLong())

            val pdfOverhead = 1500L + pageCount * 350L
            val targetImageBudget = (desiredTotalBytes - pdfOverhead).coerceAtLeast(pageCount * 12 * 1024L)
            val targetPerPage = (targetImageBudget / pageCount).coerceAtLeast(10 * 1024L)

            // Select ideal resolution scale: area scales with byte budget
            val idealScale = kotlin.math.sqrt(targetPerPage / 35000.0).toFloat().coerceIn(1.0f, 4.0f)

            val pagesData = mutableListOf<JpegPageData>()

            for (pageIndex in 0 until pageCount) {
                val page = renderer.openPage(pageIndex)
                val widthPt = page.width
                val heightPt = page.height

                var currentScale = idealScale

                fun renderBitmap(scale: Float): Bitmap {
                    val targetWidth = (widthPt * scale).toInt().coerceIn(360, 3200)
                    val targetHeight = (heightPt * scale).toInt().coerceIn(480, 4400)
                    val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return bmp
                }

                fun testJpeg(bmp: Bitmap, q: Int): ByteArray {
                    val baos = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, q, baos)
                    return baos.toByteArray()
                }

                var currentBitmap = renderBitmap(currentScale)

                // Binary search for optimal JPEG quality (18..96)
                fun findBestBytes(bmp: Bitmap): Pair<ByteArray, Long> {
                    var lowQ = 18
                    var highQ = 96
                    var bestBytes: ByteArray = testJpeg(bmp, 60)
                    var bestDiff = Math.abs(bestBytes.size - targetPerPage)

                    for (iter in 0 until 5) {
                        val midQ = (lowQ + highQ) / 2
                        val bytes = testJpeg(bmp, midQ)
                        val diff = Math.abs(bytes.size - targetPerPage)
                        if (diff < bestDiff) {
                            bestDiff = diff
                            bestBytes = bytes
                        }
                        if (bytes.size > targetPerPage) {
                            highQ = midQ - 1
                        } else {
                            lowQ = midQ + 1
                        }
                        if (lowQ > highQ) break
                    }
                    return Pair(bestBytes, bestDiff)
                }

                var (bestBytes, bestDiff) = findBestBytes(currentBitmap)

                // If result is way under budget and we have room to increase resolution for sharper quality:
                if (bestBytes.size < targetPerPage * 0.75 && currentScale < 3.5f) {
                    currentBitmap.recycle()
                    currentScale = (currentScale * 1.35f).coerceAtMost(4.0f)
                    currentBitmap = renderBitmap(currentScale)
                    val candidate = findBestBytes(currentBitmap)
                    if (candidate.second < bestDiff || candidate.first.size in (bestBytes.size..targetPerPage)) {
                        bestBytes = candidate.first
                    }
                } else if (bestBytes.size > targetPerPage * 1.25 && currentScale > 0.75f) {
                    currentBitmap.recycle()
                    currentScale = (currentScale * 0.75f).coerceAtLeast(0.60f)
                    currentBitmap = renderBitmap(currentScale)
                    val candidate = findBestBytes(currentBitmap)
                    bestBytes = candidate.first
                }

                page.close()

                pagesData.add(
                    JpegPageData(
                        widthPt = widthPt,
                        heightPt = heightPt,
                        imgWidth = currentBitmap.width,
                        imgHeight = currentBitmap.height,
                        jpegBytes = bestBytes,
                    ),
                )
                currentBitmap.recycle()
            }

            renderer.close()

            // Write direct standard PDF with DCTDecode and precision target size calibration
            outputFile.parentFile?.mkdirs()
            writeJpegStreamsToPdf(pagesData, outputFile, desiredTotalBytes)

            // Safety guarantee: If compressed file is somehow larger than the original,
            // never give the user a bloated file.
            if (outputFile.length() >= srcFile.length()) {
                srcFile.copyTo(outputFile, overwrite = true)
            }
        } finally {
            pfd.close()
        }

        outputFile
    }

    /**
     * Saves the compressed document into the app's internal Room database,
     * triggers AI analysis to generate a title/summary, and categorizes it into a folder.
     */
    suspend fun saveCompressedDocumentToApp(
        compressedPdfFile: File,
        originalFileName: String,
    ): Long = withContext(dispatchers.io) {
        val appDocDir = File(context.filesDir, "documents/compressed_${System.currentTimeMillis()}").apply { mkdirs() }
        val savedPagePaths = mutableListOf<String>()

        // Render first page as thumbnail
        val pfd = ParcelFileDescriptor.open(compressedPdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        if (pfd != null) {
            try {
                val renderer = PdfRenderer(pfd)
                if (renderer.pageCount > 0) {
                    val page = renderer.openPage(0)
                    val w = 360
                    val h = (w * page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)).toInt().coerceAtLeast(1)
                    val bitmap = createBitmap(w, h)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()

                    val thumbFile = File(appDocDir, "thumb.jpg")
                    FileOutputStream(thumbFile).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    }
                    savedPagePaths.add(thumbFile.absolutePath)
                    bitmap.recycle()
                }
                renderer.close()
            } catch (_: Exception) {}
            finally {
                pfd.close()
            }
        }

        val baseName = originalFileName.removeSuffix(".pdf").removeSuffix(".PDF")
        val initialTitle = "$baseName compressed"

        val docId = documentRepository.saveDocument(
            title = initialTitle,
            createdAt = System.currentTimeMillis(),
            pagePaths = savedPagePaths,
            documentType = DocumentType.SCANNED.storedValue,
            sourcePath = compressedPdfFile.absolutePath,
            thumbnailPath = savedPagePaths.firstOrNull(),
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
                                sourcePath = compressedPdfFile.absolutePath,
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
            } catch (_: Exception) {
                // Best-effort
            }
        }

        docId
    }

    /**
     * Publishes the compressed PDF to device Downloads as "<OriginalFileName> compressed kagzio.pdf"
     * and shows a system notification that opens the file on tap.
     */
    suspend fun downloadCompressedPdf(
        compressedPdfFile: File,
        originalFileName: String,
    ): ExportedFile = withContext(dispatchers.io) {
        val baseName = originalFileName.removeSuffix(".pdf").removeSuffix(".PDF")
        val fileName = appendKagzioToFileName("$baseName compressed", "pdf")
        val exportedFile = publishToDownloads(compressedPdfFile, fileName)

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
