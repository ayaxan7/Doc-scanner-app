package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.result.errorOrNull
import com.chirag.scanapp.core.result.getOrNull
import com.chirag.scanapp.core.util.DocumentFormatters
import com.chirag.scanapp.testing.FakeClock
import com.chirag.scanapp.testing.FakeDocumentRepository
import com.chirag.scanapp.testing.FakeScanSessionRepository
import java.util.GregorianCalendar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SaveScanSessionUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDocumentRepository()
    private val session = FakeScanSessionRepository()
    private val clock = FakeClock(GregorianCalendar(2026, 9, 14, 10, 30).timeInMillis)

    private val useCase = SaveScanSessionUseCase(repository, session, clock)

    private val pages = listOf("/tmp/page-1.jpg", "/tmp/page-2.jpg")

    @Test
    fun `saves a document titled after the current time`() = runTest(dispatcher) {
        useCase(pages)

        assertEquals(clock.now(), repository.savedCreatedAt)
        assertEquals(
            DocumentFormatters.documentTitleFor(clock.now()),
            repository.savedTitle,
        )
    }

    @Test
    fun `forwards every page path in order`() = runTest(dispatcher) {
        useCase(pages)

        assertEquals(pages, repository.savedPagePaths)
    }

    @Test
    fun `commits the session after a successful save`() = runTest(dispatcher) {
        useCase(pages)

        assertEquals(1, session.committedCount)
        assertEquals(0, session.discardedCount)
    }

    @Test
    fun `returns the new document id`() = runTest(dispatcher) {
        repository.saveDocumentId = 99L

        assertEquals(99L, useCase(pages).getOrNull())
    }

    @Test
    fun `rejects an empty page list without touching storage`() = runTest(dispatcher) {
        val outcome = useCase(emptyList())

        assertTrue(outcome.errorOrNull() != null)
        assertEquals(null, repository.savedTitle)
        assertEquals(0, session.committedCount)
    }

    @Test
    fun `save failure skips the session commit`() = runTest(dispatcher) {
        repository.failSave = AppError.Storage

        val outcome = useCase(pages)

        assertSame(AppError.Storage, outcome.errorOrNull())
        assertEquals(0, session.committedCount)
    }

    @Test
    fun `commit failure is reported as a failure`() = runTest(dispatcher) {
        session.failCommit = AppError.Storage

        val outcome = useCase(pages)

        assertSame(AppError.Storage, outcome.errorOrNull())
    }

    @Test
    fun `the document is saved even when the commit later fails`() = runTest(dispatcher) {
        session.failCommit = AppError.Storage

        val outcome = useCase(pages)

        assertSame(AppError.Storage, outcome.errorOrNull())
        assertEquals(pages, repository.savedPagePaths)
        assertEquals(0, session.committedCount)
    }
}
