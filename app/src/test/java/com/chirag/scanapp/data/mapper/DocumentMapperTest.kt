package com.chirag.scanapp.data.mapper

import com.chirag.scanapp.data.local.DocumentEntity
import com.chirag.scanapp.domain.repository.PageSizeProvider
import com.chirag.scanapp.testing.storageFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentMapperTest {

    private val sizes = mapOf(
        "/pages/a.jpg" to 1_024L,
        "/pages/b.jpg" to 2_048L,
        "/pages/c.jpg" to 4_096L,
    )

    private val provider = PageSizeProvider { path -> sizes[path] ?: 0L }

    @Test
    fun `maps identity fields unchanged`() {
        val entity = DocumentEntity(
            id = 42,
            title = "Invoice",
            createdAt = 1_760_000_000_000L,
            pageCount = 3,
            pagePaths = listOf("/pages/a.jpg"),
        )

        val document = entity.toDomain(provider)

        assertEquals(42L, document.id)
        assertEquals("Invoice", document.title)
        assertEquals(1_760_000_000_000L, document.createdAt)
        assertEquals(3, document.pageCount)
    }

    @Test
    fun `total size sums every page`() {
        val entity = DocumentEntity(
            id = 1,
            title = "Bundle",
            createdAt = 0L,
            pageCount = 3,
            pagePaths = listOf("/pages/a.jpg", "/pages/b.jpg", "/pages/c.jpg"),
        )

        assertEquals(7_168L, entity.toDomain(provider).totalSizeBytes)
    }

    @Test
    fun `total size is zero when pages are unknown to the provider`() {
        val entity = DocumentEntity(
            id = 1,
            title = "Empty",
            createdAt = 0L,
            pageCount = 0,
            pagePaths = emptyList(),
        )

        assertEquals(0L, entity.toDomain(provider).totalSizeBytes)
    }

    @Test
    fun `unknown page path counts as zero bytes`() {
        val entity = DocumentEntity(
            id = 1,
            title = "Partial",
            createdAt = 0L,
            pageCount = 1,
            pagePaths = listOf("/pages/missing.jpg"),
        )

        assertEquals(0L, entity.toDomain(provider).totalSizeBytes)
    }

    @Test
    fun `empty path list maps to zero total size`() {
        val entity = DocumentEntity(
            id = 1,
            title = "No pages",
            createdAt = 0L,
            pageCount = 0,
            pagePaths = emptyList(),
        )

        assertTrue(entity.toDomain(provider).totalSizeBytes == 0L)
    }

    @Test
    fun `large page set sums without overflow`() {
        val big = PageSizeProvider { 1_000_000_000L }
        val entity = DocumentEntity(
            id = 1,
            title = "Huge",
            createdAt = 0L,
            pageCount = 5,
            pagePaths = List(5) { "/pages/$it.jpg" },
        )

        assertEquals(5_000_000_000L, entity.toDomain(big).totalSizeBytes)
    }

    @Test
    fun `mapping never invokes the provider for an empty list`() {
        var calls = 0
        val counting = PageSizeProvider { calls++ ; 10L }
        val entity = DocumentEntity(
            id = 1,
            title = "None",
            createdAt = 0L,
            pageCount = 0,
            pagePaths = emptyList(),
        )

        entity.toDomain(counting)
        assertEquals(0, calls)
    }

    @Test
    fun `mapping is repeatable for the same entity`() {
        val entity = DocumentEntity(
            id = 9,
            title = "Repeat",
            createdAt = 123L,
            pageCount = 1,
            pagePaths = listOf("/pages/a.jpg"),
        )

        assertEquals(entity.toDomain(provider), entity.toDomain(provider))
    }

    @Test
    fun `mapper tolerates provider failures only when they are not thrown`() {
        val failing = PageSizeProvider { throw storageFailure() }
        val entity = DocumentEntity(
            id = 1,
            title = "Boom",
            createdAt = 0L,
            pageCount = 1,
            pagePaths = listOf("/pages/a.jpg"),
        )

        try {
            entity.toDomain(failing)
            throw AssertionError("expected the provider failure to propagate")
        } catch (error: com.chirag.scanapp.core.error.AppError) {
            assertEquals(com.chirag.scanapp.core.error.AppError.Storage, error)
        }
    }
}
