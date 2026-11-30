package com.kagzio.doc.presentation.home

import com.kagzio.doc.core.ui.UiText
import com.kagzio.doc.domain.model.Document
import com.kagzio.doc.domain.repository.DocumentRepository
import com.kagzio.doc.domain.usecase.ExportDocumentPdfUseCase
import com.kagzio.doc.domain.usecase.GetDocumentDetailUseCase
import com.kagzio.doc.domain.usecase.ObserveDocumentsUseCase
import com.kagzio.doc.testing.FakeDocumentExporter
import com.kagzio.doc.testing.FakeDocumentRepository
import com.kagzio.doc.testing.TestDispatchers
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import androidx.test.core.app.ApplicationProvider

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(repository: FakeDocumentRepository): HomeViewModel =
        HomeViewModel(
            observeDocuments = ObserveDocumentsUseCase(
                repository,
                TestDispatchers(dispatcher),
            ),
            uiMapper = HomeUiMapper(),
            documentRepository = repository,
            exportDocumentPdf = ExportDocumentPdfUseCase(
                documentExporter = FakeDocumentExporter(),
            ),
            getDocumentDetail = GetDocumentDetailUseCase(repository),
            settingsPreferences = com.kagzio.doc.data.local.SettingsPreferences(ApplicationProvider.getApplicationContext()),
            context = ApplicationProvider.getApplicationContext(),
        )

    @Test
    fun `starts loading and stops once documents arrive`() = runTest(dispatcher) {
        val repository = FakeDocumentRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        repository.emitDocuments(listOf(Document(1, "Invoice", 1_760_000_000_000L, 3, 2_048L)))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertEquals(1, state.documents.size)
        assertNull(state.error)
    }

    @Test
    fun `maps documents into display models`() = runTest(dispatcher) {
        val repository = FakeDocumentRepository()
        val viewModel = createViewModel(repository)
        repository.emitDocuments(
            listOf(Document(5, "Receipt", 1_760_000_000_000L, 2, 4_096L, hashtags = listOf("receipt", "expense"))),
        )
        advanceUntilIdle()

        val document = viewModel.uiState.value.documents.single()
        assertEquals("5", document.id)
        assertEquals("Receipt", document.title)
        assertEquals("Receipt", document.tag)
        assertEquals("4 KB", document.size)
    }

    @Test
    fun `an empty repository yields an empty list`() = runTest(dispatcher) {
        val repository = FakeDocumentRepository()
        val viewModel = createViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertEquals(
            emptyList<com.kagzio.doc.presentation.home.model.DocumentUiModel>(),
            state.documents,
        )
        assertNull(state.error)
    }

    @Test
    fun `stream failure is surfaced as a message`() = runTest(dispatcher) {
        val broken = object : DocumentRepository {
            override fun observeDocuments(): Flow<List<Document>> = flow {
                throw IllegalStateException("disk offline")
            }

            override suspend fun getAllDocuments(): List<Document> = emptyList()
            override suspend fun searchDocuments(query: String): List<Document> = emptyList()
            override suspend fun getDocumentStats() =
                com.kagzio.doc.domain.model.DocumentStats(0, 0, 0)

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
                analysis: com.kagzio.doc.domain.model.DocumentAnalysis?,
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

            override suspend fun deleteDocument(documentId: Long) {}
        }

        val viewModel = HomeViewModel(
            observeDocuments = ObserveDocumentsUseCase(broken, TestDispatchers(dispatcher)),
            uiMapper = HomeUiMapper(),
            documentRepository = broken,
            exportDocumentPdf = ExportDocumentPdfUseCase(
                documentExporter = FakeDocumentExporter(),
            ),
            getDocumentDetail = GetDocumentDetailUseCase(broken),
            settingsPreferences = com.kagzio.doc.data.local.SettingsPreferences(ApplicationProvider.getApplicationContext()),
            context = ApplicationProvider.getApplicationContext(),
        )
        advanceUntilIdle()

        val error = viewModel.uiState.value.error
        assertNotNull(error)
        assertTrue(error is UiText.Literal)
        assertEquals("disk offline", (error as UiText.Literal).value)
        assertEquals(false, viewModel.uiState.value.isLoading)
    }

    @Test
    fun `documents are replaced when the repository emits again`() = runTest(dispatcher) {
        val repository = FakeDocumentRepository()
        val viewModel = createViewModel(repository)
        repository.emitDocuments(listOf(Document(1, "First", 100L, 1, 10L)))
        advanceUntilIdle()

        repository.emitDocuments(
            listOf(
                Document(2, "Second", 200L, 1, 10L),
                Document(3, "Third", 150L, 1, 10L),
            ),
        )
        advanceUntilIdle()

        val titles = viewModel.uiState.value.documents.map { it.title }
        assertEquals(listOf("Second", "Third"), titles)
    }
}
