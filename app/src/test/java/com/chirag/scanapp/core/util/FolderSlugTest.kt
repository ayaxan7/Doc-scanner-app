package com.chirag.scanapp.core.util

import com.chirag.scanapp.domain.model.Folder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderSlugTest {

    @Test
    fun `normalizes a simple label`() {
        assertEquals("bills", FolderSlug.normalize("Bills"))
    }

    @Test
    fun `normalizes a multi-word label`() {
        assertEquals("tax_documents_2026", FolderSlug.normalize("Tax Documents 2026"))
    }

    @Test
    fun `normalizes removes special characters`() {
        assertEquals("legal_documents", FolderSlug.normalize("Legal Documents!"))
    }

    @Test
    fun `normalizes trims underscores`() {
        assertEquals("bills", FolderSlug.normalize("  Bills  "))
    }

    @Test
    fun `normalizes falls back to folder for blank`() {
        assertEquals("folder", FolderSlug.normalize(""))
        assertEquals("folder", FolderSlug.normalize("   "))
    }

    @Test
    fun `normalizes caps at 50 characters`() {
        val longLabel = "a".repeat(60)
        val result = FolderSlug.normalize(longLabel)
        assertEquals(50, result.length)
    }

    @Test
    fun `findBestMatch returns exact id match`() {
        val folders = listOf(
            Folder(id = "bills", label = "Bills", documentCount = 0),
            Folder(id = "invoices", label = "Invoices", documentCount = 0),
        )
        val result = FolderSlug.findBestMatch("bills", folders)
        assertEquals("bills", result?.id)
    }

    @Test
    fun `findBestMatch returns exact label match case insensitive`() {
        val folders = listOf(
            Folder(id = "bills", label = "Bills", documentCount = 0),
        )
        val result = FolderSlug.findBestMatch("bills", folders)
        assertEquals("bills", result?.id)
    }

    @Test
    fun `findBestMatch returns normalized id match`() {
        val folders = listOf(
            Folder(id = "bills", label = "Bills", documentCount = 0),
        )
        val result = FolderSlug.findBestMatch("BILLS", folders)
        assertEquals("bills", result?.id)
    }

    @Test
    fun `findBestMatch returns null when no match`() {
        val folders = listOf(
            Folder(id = "bills", label = "Bills", documentCount = 0),
        )
        val result = FolderSlug.findBestMatch("invoices", folders)
        assertNull(result)
    }

    @Test
    fun `findBestMatch returns null for blank label`() {
        val folders = listOf(
            Folder(id = "bills", label = "Bills", documentCount = 0),
        )
        val result = FolderSlug.findBestMatch("", folders)
        assertNull(result)
    }
}
