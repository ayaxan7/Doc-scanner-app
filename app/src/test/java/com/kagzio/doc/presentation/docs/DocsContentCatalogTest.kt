package com.kagzio.doc.presentation.docs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocsContentCatalogTest {

    @Test
    fun `all expected getting started sections and tool guides exist`() {
        val sectionIds = DocsContentCatalog.gettingStartedSections.map { it.id }
        assertTrue("how_it_works" in sectionIds)
        assertTrue("files_and_limits" in sectionIds)
        assertTrue("more_tools" in sectionIds)
        assertTrue("naming_and_saving" in sectionIds)
        assertTrue("google_drive" in sectionIds)

        val toolIds = DocsContentCatalog.toolGuides.map { it.id }
        assertEquals(listOf("scan", "upload", "split", "merge", "compress", "convert", "edit", "summary", "ocr"), toolIds)
        assertEquals("Open OCR tool", DocsContentCatalog.guideFor("ocr").ctaLabel)
        assertEquals("Open Merge tool", DocsContentCatalog.guideFor("merge").ctaLabel)
        assertEquals("Open Split tool", DocsContentCatalog.guideFor("split").ctaLabel)
        assertEquals("Open Compress tool", DocsContentCatalog.guideFor("compress").ctaLabel)
        assertEquals("Open Convert tool", DocsContentCatalog.guideFor("convert").ctaLabel)
        assertEquals("Open Scan tool", DocsContentCatalog.guideFor("scan").ctaLabel)
        assertEquals("Open Upload file tool", DocsContentCatalog.guideFor("upload").ctaLabel)
    }
}
