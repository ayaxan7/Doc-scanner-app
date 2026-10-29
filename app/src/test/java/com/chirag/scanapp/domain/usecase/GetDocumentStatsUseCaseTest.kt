package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.result.errorOrNull
import com.chirag.scanapp.core.result.getOrNull
import com.chirag.scanapp.domain.model.DocumentStats
import com.chirag.scanapp.testing.FakeDocumentRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GetDocumentStatsUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDocumentRepository()
    private val useCase = GetDocumentStatsUseCase(repository)

    @Test
    fun `returns the repository stats unchanged`() = runTest(dispatcher) {
        repository.stats = DocumentStats(documentCount = 12, pageCount = 48, totalSizeBytes = 9_999L)

        val outcome = useCase()

        assertEquals(
            DocumentStats(12, 48, 9_999L),
            outcome.getOrNull(),
        )
    }

    @Test
    fun `zero stats are a valid success`() = runTest(dispatcher) {
        repository.stats = DocumentStats(0, 0, 0)

        assertEquals(DocumentStats(0, 0, 0), useCase().getOrNull())
    }

    @Test
    fun `repository failure becomes a failure result`() = runTest(dispatcher) {
        repository.failStats = AppError.Database

        assertSame(AppError.Database, useCase().errorOrNull())
    }

    @Test
    fun `unexpected failures are wrapped`() = runTest(dispatcher) {
        repository.failStats = RuntimeException("no stats")

        val error = useCase().errorOrNull()
        assertTrue(error is AppError.Unknown)
        assertEquals("no stats", error?.message)
    }
}
