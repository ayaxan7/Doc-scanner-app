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
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GetFolderDocumentsUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDocumentRepository()
    private val useCase = GetFolderDocumentsUseCase(repository, TestDispatchers(dispatcher))

    @Test
    fun `keeps only the documents of the requested folder`() = runTest(dispatcher) {
        repository.allDocuments = listOf(
            Document(1, "Bill A", 1, 1, 10L, folderId = "bills"),
            Document(2, "Invoice A", 1, 1, 10L, folderId = "invoices"),
            Document(3, "Bill B", 1, 1, 10L, folderId = "bills"),
        )

        val outcome = useCase("bills")

        assertEquals(listOf("Bill A", "Bill B"), outcome.getOrNull()?.map { it.title })
    }

    @Test
    fun `returns an empty list when the folder has no documents`() = runTest(dispatcher) {
        repository.allDocuments = listOf(Document(1, "Bill A", 1, 1, 10L, folderId = "bills"))

        val outcome = useCase("invoices")

        assertEquals(emptyList<Document>(), outcome.getOrNull())
    }

    @Test
    fun `repository failure surfaces as a failure`() = runTest(dispatcher) {
        repository.failGetAll = AppError.Database

        val outcome = useCase("bills")

        assertSame(AppError.Database, outcome.errorOrNull())
    }

    @Test
    fun `all documents are read even when none match`() = runTest(dispatcher) {
        repository.allDocuments = listOf(Document(1, "Bill A", 1, 1, 10L, folderId = "bills"))

        val outcome = useCase("invoices")

        assertTrue(outcome.getOrNull()!!.isEmpty())
    }

    @Test
    fun `an empty repository yields an empty folder`() = runTest(dispatcher) {
        repository.allDocuments = emptyList()

        val outcome = useCase("bills")

        assertEquals(emptyList<Document>(), outcome.getOrNull())
    }
}
