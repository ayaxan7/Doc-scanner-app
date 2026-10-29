package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.result.errorOrNull
import com.chirag.scanapp.core.result.getOrNull
import com.chirag.scanapp.core.util.DocumentFormatters
import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.testing.FakeDocumentRepository
import com.chirag.scanapp.testing.TestDispatchers
import java.util.GregorianCalendar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GetFolderDocumentsUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDocumentRepository()
    private val useCase = GetFolderDocumentsUseCase(repository, TestDispatchers(dispatcher))

    private val october = GregorianCalendar(2026, 9, 12).timeInMillis
    private val september = GregorianCalendar(2026, 8, 3).timeInMillis

    @Test
    fun `keeps only the documents of the requested month`() = runTest(dispatcher) {
        repository.allDocuments = listOf(
            Document(1, "Oct A", october, 1, 10L),
            Document(2, "Sep A", september, 1, 10L),
            Document(3, "Oct B", october, 1, 10L),
        )

        val outcome = useCase(DocumentFormatters.folderIdFor(october))

        assertEquals(listOf("Oct A", "Oct B"), outcome.getOrNull()?.map { it.title })
    }

    @Test
    fun `folder id for the month is stable`() = runTest(dispatcher) {
        repository.allDocuments = listOf(Document(1, "Sep A", september, 1, 10L))

        val outcome = useCase("2026-09")

        assertEquals(1, outcome.getOrNull()?.size)
        assertEquals("2026-09", DocumentFormatters.folderIdFor(september))
    }

    @Test
    fun `returns an empty list when the folder has no documents`() = runTest(dispatcher) {
        repository.allDocuments = listOf(Document(1, "Oct A", october, 1, 10L))

        val outcome = useCase("2025-01")

        assertEquals(emptyList<Document>(), outcome.getOrNull())
    }

    @Test
    fun `repository failure surfaces as a failure`() = runTest(dispatcher) {
        repository.failGetAll = AppError.Database

        val outcome = useCase("2026-10")

        assertSame(AppError.Database, outcome.errorOrNull())
    }

    @Test
    fun `all documents are read even when none match`() = runTest(dispatcher) {
        repository.allDocuments = listOf(Document(1, "Sep A", september, 1, 10L))

        val outcome = useCase("2026-10")

        assertTrue(outcome.getOrNull()!!.isEmpty())
    }

    @Test
    fun `an empty repository yields an empty folder`() = runTest(dispatcher) {
        repository.allDocuments = emptyList()

        val outcome = useCase("2026-10")

        assertEquals(emptyList<Document>(), outcome.getOrNull())
    }
}
