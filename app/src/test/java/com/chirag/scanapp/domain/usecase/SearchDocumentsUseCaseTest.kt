package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.result.errorOrNull
import com.chirag.scanapp.core.result.getOrNull
import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.testing.FakeDocumentRepository
import com.chirag.scanapp.testing.TestDispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchDocumentsUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDocumentRepository()
    private val useCase = SearchDocumentsUseCase(repository, TestDispatchers(dispatcher))

    @Test
    fun `passes the query through to the repository`() = runTest(dispatcher) {
        useCase("invoice")

        assertEquals("invoice", repository.lastSearchQuery)
    }

    @Test
    fun `returns the repository results on success`() = runTest(dispatcher) {
        val results = listOf(Document(1, "Invoice Oct", 100L, 2, 20L))
        repository.searchResults = results

        val outcome = useCase("invoice")

        assertEquals(results, outcome.getOrNull())
    }

    @Test
    fun `blank queries are forwarded for the repository to decide`() = runTest(dispatcher) {
        repository.searchResults = emptyList()

        val outcome = useCase("")

        assertEquals("", repository.lastSearchQuery)
        assertEquals(emptyList<Document>(), outcome.getOrNull())
    }

    @Test
    fun `repository failure becomes an app failure`() = runTest(dispatcher) {
        repository.failSearch = AppError.Database

        val outcome = useCase("invoice")

        assertSame(AppError.Database, outcome.errorOrNull())
    }

    @Test
    fun `unexpected exceptions are wrapped as unknown errors`() = runTest(dispatcher) {
        repository.failSearch = IllegalStateException("boom")

        val outcome = useCase("invoice")

        val error = outcome.errorOrNull()
        assertTrue(error is AppError.Unknown)
        assertEquals("boom", error?.message)
    }

    @Test
    fun `failure keeps the query that caused it`() = runTest(dispatcher) {
        repository.failSearch = AppError.Storage

        useCase("receipt")

        assertEquals("receipt", repository.lastSearchQuery)
        assertNull(useCase("receipt").getOrNull())
    }
}
