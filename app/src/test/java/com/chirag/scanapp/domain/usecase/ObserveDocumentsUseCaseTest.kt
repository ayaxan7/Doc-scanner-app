package com.chirag.scanapp.domain.usecase

import app.cash.turbine.test
import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.testing.FakeDocumentRepository
import com.chirag.scanapp.testing.TestDispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveDocumentsUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDocumentRepository()
    private val useCase = ObserveDocumentsUseCase(repository, TestDispatchers(dispatcher))

    @Test
    fun `emits whatever the repository publishes`() = runTest(dispatcher) {
        val documents = listOf(
            Document(1, "A", 300L, 1, 10L),
            Document(2, "B", 200L, 2, 20L),
        )

        useCase().test {
            assertEquals(emptyList<Document>(), awaitItem())
            repository.emitDocuments(documents)
            assertEquals(documents, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `starts with the repository's current contents`() = runTest(dispatcher) {
        val documents = listOf(Document(1, "A", 100L, 1, 10L))
        repository.emitDocuments(documents)

        useCase().test {
            assertEquals(documents, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `always emits the current repository contents`() = runTest(dispatcher) {
        useCase().test {
            assertEquals(emptyList<Document>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `keeps an empty list as a valid emission`() = runTest(dispatcher) {
        repository.emitDocuments(listOf(Document(1, "A", 100L, 1, 10L)))

        useCase().test {
            assertEquals(1, awaitItem().size)
            repository.emitDocuments(emptyList())
            assertEquals(emptyList<Document>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `does not swallow repository failures`() = runTest(dispatcher) {
        val failure = IllegalStateException("stream broken")

        val failing = object : com.chirag.scanapp.domain.repository.DocumentRepository {
            override fun observeDocuments() = kotlinx.coroutines.flow.flow<List<Document>> {
                throw failure
            }

            override suspend fun getAllDocuments(): List<Document> = emptyList()
            override suspend fun searchDocuments(query: String): List<Document> = emptyList()
            override suspend fun getDocumentStats() =
                com.chirag.scanapp.domain.model.DocumentStats(0, 0, 0)

            override suspend fun saveDocument(
                title: String,
                createdAt: Long,
                pagePaths: List<String>,
                documentType: Int,
                sourcePath: String?,
                thumbnailPath: String?,
            ) = 0L

            override suspend fun getDocumentDetail(documentId: Long) = null
            override suspend fun updateAnalysis(
                documentId: Long,
                analysis: com.chirag.scanapp.domain.model.DocumentAnalysis?,
            ) = Unit

            override suspend fun updateDocument(
                documentId: Long,
                title: String,
                pageCount: Int,
                pagePaths: List<String>,
                documentType: Int,
                sourcePath: String?,
            ) = 1

            override suspend fun updateDocumentPdf(documentId: Long, pdfPath: String): Int = 1

            override suspend fun updateDocumentThumbnail(documentId: Long, thumbnailPath: String?): Int = 1

            override suspend fun updateFolderId(documentId: Long, folderId: String?): Int = 1
        }

        ObserveDocumentsUseCase(failing, TestDispatchers(dispatcher))().test {
            val error = awaitError()
            assertTrue(error is IllegalStateException)
            assertEquals("stream broken", error.message)
        }
    }
}
