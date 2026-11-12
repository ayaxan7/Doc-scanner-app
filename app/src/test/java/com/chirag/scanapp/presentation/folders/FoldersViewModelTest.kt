package com.chirag.scanapp.presentation.folders

import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.domain.repository.DocumentRepository
import com.chirag.scanapp.domain.usecase.ObserveFoldersUseCase
import com.chirag.scanapp.testing.FakeDocumentRepository
import com.chirag.scanapp.testing.TestDispatchers
import java.util.GregorianCalendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FoldersViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDocumentRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): FoldersViewModel = FoldersViewModel(
        observeFolders = ObserveFoldersUseCase(repository, TestDispatchers(dispatcher)),
    )

    @Test
    fun `starts loading and lists folders from the repository`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        assertEquals(true, viewModel.uiState.value.isLoading)

        repository.emitDocuments(
            listOf(
                Document(1, "A", GregorianCalendar(2026, 9, 5).timeInMillis, 1, 10L),
                Document(2, "B", GregorianCalendar(2026, 8, 5).timeInMillis, 1, 10L),
            ),
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertEquals(listOf("2026-10", "2026-09"), state.folders.map { it.id })
        assertNull(state.error)
    }

    @Test
    fun `counts documents per folder`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        repository.emitDocuments(
            listOf(
                Document(1, "A", GregorianCalendar(2026, 9, 5).timeInMillis, 1, 10L),
                Document(2, "B", GregorianCalendar(2026, 9, 6).timeInMillis, 1, 10L),
            ),
        )
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.folders.single().documentCount)
    }

    @Test
    fun `an empty repository shows no folders`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(emptyList<com.chirag.scanapp.domain.model.Folder>(),
            viewModel.uiState.value.folders)
        assertEquals(false, viewModel.uiState.value.isLoading)
    }

    @Test
    fun `a broken stream is reported as an error`() = runTest(dispatcher) {
        val broken = object : DocumentRepository {
            override fun observeDocuments(): Flow<List<Document>> = flow {
                throw IllegalStateException("no database")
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
        }

        val viewModel = FoldersViewModel(
            ObserveFoldersUseCase(broken, TestDispatchers(dispatcher)),
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertNotNull(state.error)
        assertEquals("no database", state.error?.literalOrNull())
        assertTrue(state.folders.isEmpty())
        assertFalse(state.error == null)
    }
}
