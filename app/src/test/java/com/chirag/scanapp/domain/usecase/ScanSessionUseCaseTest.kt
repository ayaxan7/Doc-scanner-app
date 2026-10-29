package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.testing.FakeScanSessionRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanSessionUseCaseTest {

    private val session = FakeScanSessionRepository()
    private val useCase = ScanSessionUseCase(session)

    @Test
    fun `new capture file comes from the repository`() {
        assertEquals("/tmp/capture-0.jpg", useCase.newCaptureFile())
        assertEquals("/tmp/capture-1.jpg", useCase.newCaptureFile())
    }

    @Test
    fun `first page file is numbered one`() {
        assertEquals("/tmp/page-1.jpg", useCase.newPageFile())
    }

    @Test
    fun `page files advance with the recorded pages`() {
        useCase.addPage("/tmp/page-1.jpg")

        assertEquals("/tmp/page-2.jpg", useCase.newPageFile())
    }

    @Test
    fun `addPage records the path and returns the session pages`() {
        val pages = useCase.addPage("/tmp/page-1.jpg")

        assertEquals(listOf("/tmp/page-1.jpg"), pages)
        assertEquals(listOf("/tmp/page-1.jpg"), useCase.pages())
    }

    @Test
    fun `hasPages reflects the recorded pages`() {
        assertFalse(useCase.hasPages())

        useCase.addPage("/tmp/page-1.jpg")

        assertTrue(useCase.hasPages())
    }

    @Test
    fun `discard suspends and clears the session`() = runTest {
        useCase.addPage("/tmp/page-1.jpg")

        useCase.discard()

        assertEquals(1, session.discardedCount)
        assertEquals(emptyList<String>(), useCase.pages())
        assertFalse(useCase.hasPages())
    }

    @Test
    fun `capture file naming does not disturb page numbering`() {
        useCase.newCaptureFile()
        useCase.newCaptureFile()

        assertEquals("/tmp/page-1.jpg", useCase.newPageFile())
    }

    @Test
    fun `repeated discards are allowed`() = runTest {
        useCase.discard()
        useCase.discard()

        assertEquals(2, session.discardedCount)
    }
}
