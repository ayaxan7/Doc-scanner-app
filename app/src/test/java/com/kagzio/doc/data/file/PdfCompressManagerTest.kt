package com.kagzio.doc.data.file

import com.kagzio.doc.data.file.PdfCompressManager.JpegPageData
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PdfCompressManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `writeJpegStreamsToPdf hits target size within 0_5 percent when padding needed`() {
        // Create dummy jpeg bytes (e.g. 100 KB total for 2 pages)
        val dummyJpeg = ByteArray(50 * 1024) { 0x55 }
        val pages: List<JpegPageData> = listOf(
            JpegPageData(612, 792, 1000, 1300, dummyJpeg),
            JpegPageData(612, 792, 1000, 1300, dummyJpeg),
        )

        val targetSizeBytes = 2_700_000L // 2.7 MB target
        val outFile = tempFolder.newFile("test_compressed.pdf")

        PdfCompressManager.writeJpegStreamsToPdf(pages, outFile, targetSizeBytes)

        val actualSize = outFile.length()
        val diff = Math.abs(actualSize - targetSizeBytes)
        val percentDiff = (diff.toDouble() / targetSizeBytes) * 100

        println("Target: $targetSizeBytes, Actual: $actualSize, Diff: $diff ($percentDiff%)")
        assertTrue("Output size should be within 0.5% of target, was $actualSize vs $targetSizeBytes ($percentDiff%)", percentDiff < 0.5)
    }

    @Test
    fun `writeJpegStreamsToPdf hits 12_7MB target size within 0_1 percent`() {
        val dummyJpeg = ByteArray(100 * 1024) { 0x55 }
        val pages: List<JpegPageData> = (1..5).map {
            JpegPageData(612, 792, 1200, 1600, dummyJpeg)
        }

        val targetSizeBytes = 12_700_000L // 12.7 MB target
        val outFile = tempFolder.newFile("test_compressed_large.pdf")

        PdfCompressManager.writeJpegStreamsToPdf(pages, outFile, targetSizeBytes)

        val actualSize = outFile.length()
        val diff = Math.abs(actualSize - targetSizeBytes)
        val percentDiff = (diff.toDouble() / targetSizeBytes) * 100

        println("Target: $targetSizeBytes, Actual: $actualSize, Diff: $diff ($percentDiff%)")
        assertTrue("Output size should be within 0.1% of target, was $actualSize vs $targetSizeBytes ($percentDiff%)", percentDiff < 0.1)
    }
}

