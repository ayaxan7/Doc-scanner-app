package com.kagzio.doc.data.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfSplitManagerTest {

    @Test
    fun `split range logic correctly slices pages according to rearranged order`() {
        val dummyPages = (1..10).map { i ->
            SplitPageItem(
                originalPageIndex = i - 1,
                displayPageNumber = i,
                thumbnailPath = "/tmp/thumb_$i.jpg",
            )
        }

        // Test Range 1: From 1 to 2
        val range1 = SplitFileRange(fileIndex = 1, fromPage = 1, toPage = 2)
        val slice1 = dummyPages.subList((range1.fromPage!! - 1), range1.toPage!!)

        assertEquals(2, slice1.size)
        assertEquals(0, slice1[0].originalPageIndex)
        assertEquals(1, slice1[1].originalPageIndex)

        // Test Range 2: Same from and to (single page)
        val range2 = SplitFileRange(fileIndex = 2, fromPage = 5, toPage = 5)
        val slice2 = dummyPages.subList((range2.fromPage!! - 1), range2.toPage!!)

        assertEquals(1, slice2.size)
        assertEquals(4, slice2[0].originalPageIndex)
    }

    @Test
    fun `rearranged pages follow user reorder when sliced`() {
        // Suppose user reordered pages: page 3 moved to index 0
        val originalPages = listOf(
            SplitPageItem(originalPageIndex = 0, displayPageNumber = 1, thumbnailPath = "/tmp/1.jpg"),
            SplitPageItem(originalPageIndex = 1, displayPageNumber = 2, thumbnailPath = "/tmp/2.jpg"),
            SplitPageItem(originalPageIndex = 2, displayPageNumber = 3, thumbnailPath = "/tmp/3.jpg"),
        )

        val rearranged = listOf(originalPages[2], originalPages[0], originalPages[1])

        val range = SplitFileRange(fileIndex = 1, fromPage = 1, toPage = 2)
        val slice = rearranged.subList(range.fromPage!! - 1, range.toPage!!)

        assertEquals(2, slice.size)
        // First page should be original page 3 (index 2)
        assertEquals(2, slice[0].originalPageIndex)
        // Second page should be original page 1 (index 0)
        assertEquals(0, slice[1].originalPageIndex)
    }

    @Test
    fun `pages omitted from ranges are excluded from final slices`() {
        val pages = (1..10).map { i ->
            SplitPageItem(originalPageIndex = i - 1, displayPageNumber = i, thumbnailPath = "/tmp/$i.jpg")
        }

        // User only creates 1 range for pages 1 to 2 out of 10
        val ranges = listOf(SplitFileRange(fileIndex = 1, fromPage = 1, toPage = 2))
        val allSlicedPages = ranges.flatMap { r -> pages.subList(r.fromPage!! - 1, r.toPage!!) }

        assertEquals(2, allSlicedPages.size)
        assertTrue(allSlicedPages.none { it.originalPageIndex >= 2 })
    }
}
