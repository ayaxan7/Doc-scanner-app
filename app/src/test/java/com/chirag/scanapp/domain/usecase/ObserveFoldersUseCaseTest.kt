package com.chirag.scanapp.domain.usecase

import app.cash.turbine.test
import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.domain.model.Folder
import com.chirag.scanapp.testing.FakeDocumentRepository
import com.chirag.scanapp.testing.TestDispatchers
import java.util.GregorianCalendar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveFoldersUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDocumentRepository()
    private val useCase = ObserveFoldersUseCase(repository, TestDispatchers(dispatcher))

    private val october2026 = GregorianCalendar(2026, 9, 12).timeInMillis
    private val october2026Later = GregorianCalendar(2026, 9, 28).timeInMillis
    private val september2026 = GregorianCalendar(2026, 8, 3).timeInMillis
    private val november2025 = GregorianCalendar(2025, 10, 5).timeInMillis

    @Test
    fun `groups documents by month`() = runTest(dispatcher) {
        repository.emitDocuments(
            listOf(
                Document(1, "A", october2026, 1, 10L),
                Document(2, "B", september2026, 1, 10L),
            ),
        )

        useCase().test {
            val folders = awaitItem()
            assertEquals(listOf("2026-10", "2026-09"), folders.map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `counts the documents inside each folder`() = runTest(dispatcher) {
        repository.emitDocuments(
            listOf(
                Document(1, "A", october2026, 1, 10L),
                Document(2, "B", october2026Later, 1, 10L),
                Document(3, "C", september2026, 1, 10L),
            ),
        )

        useCase().test {
            val folders = awaitItem()
            assertEquals(2, folders.first { it.id == "2026-10" }.documentCount)
            assertEquals(1, folders.first { it.id == "2026-09" }.documentCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `newest month comes first`() = runTest(dispatcher) {
        repository.emitDocuments(
            listOf(
                Document(1, "Old", november2025, 1, 10L),
                Document(2, "New", october2026, 1, 10L),
            ),
        )

        useCase().test {
            assertEquals(listOf("2026-10", "2025-11"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `labels the folder after its month`() = runTest(dispatcher) {
        repository.emitDocuments(listOf(Document(1, "A", october2026, 1, 10L)))

        useCase().test {
            val folder = awaitItem().single()
            assertEquals("October 2026", folder.label)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an empty repository yields no folders`() = runTest(dispatcher) {
        repository.emitDocuments(emptyList())

        useCase().test {
            assertEquals(emptyList<Folder>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `emits again when the repository changes`() = runTest(dispatcher) {
        repository.emitDocuments(listOf(Document(1, "A", october2026, 1, 10L)))

        useCase().test {
            assertEquals(1, awaitItem().size)
            repository.emitDocuments(emptyList())
            assertTrue(awaitItem().isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
