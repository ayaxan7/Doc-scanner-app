package com.kagzio.doc.presentation.folders

import androidx.lifecycle.SavedStateHandle
import com.kagzio.doc.domain.model.Document
import com.kagzio.doc.domain.model.Folder
import com.kagzio.doc.domain.usecase.GetFolderDocumentsUseCase
import com.kagzio.doc.presentation.home.HomeUiMapper
import com.kagzio.doc.testing.FakeDocumentRepository
import com.kagzio.doc.testing.FakeFolderRepository
import com.kagzio.doc.testing.TestDispatchers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

@OptIn(ExperimentalCoroutinesApi::class)
class FolderDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val documentRepository = FakeDocumentRepository()
    private val folderRepository = FakeFolderRepository()
    private val recentSearchRepository = com.kagzio.doc.testing.FakeRecentSearchRepository()
    private val shareDocumentUseCase = com.kagzio.doc.testing.FakeShareDocumentUseCase()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(folderId: String): FolderDetailViewModel =
        FolderDetailViewModel(
            savedStateHandle = SavedStateHandle(
                mapOf(FolderDetailViewModel.ARG_FOLDER_ID to folderId),
            ),
            getFolderDocuments = GetFolderDocumentsUseCase(
                documentRepository,
                TestDispatchers(dispatcher),
            ),
            folderRepository = folderRepository,
            documentRepository = documentRepository,
            recentSearchRepository = recentSearchRepository,
            shareDocumentUseCase = shareDocumentUseCase,
            uiMapper = HomeUiMapper(),
        )

    @Test
    fun `derives the title from the folder`() = runTest(dispatcher) {
        folderRepository.emitFolders(listOf(Folder(id = "bills", label = "Bills", documentCount = 3)))
        val viewModel = createViewModel("bills")
        advanceUntilIdle()

        assertEquals("Bills", viewModel.uiState.value.title)
    }

    @Test
    fun `uses raw folder id when folder not found`() = runTest(dispatcher) {
        val viewModel = createViewModel("unknown-folder")
        advanceUntilIdle()

        assertEquals("unknown-folder", viewModel.uiState.value.title)
    }

    @Test
    fun `loads only the documents of that folder`() = runTest(dispatcher) {
        documentRepository.allDocuments = listOf(
            Document(1, "Bill doc", 1, 1, 10L, folderId = "bills"),
            Document(2, "Invoice doc", 1, 1, 10L, folderId = "invoices"),
        )
        val viewModel = createViewModel("bills")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertEquals(listOf("Bill doc"), state.documents.map { it.title })
        assertNull(state.error)
    }

    @Test
    fun `an unknown folder id yields an empty folder`() = runTest(dispatcher) {
        documentRepository.allDocuments = listOf(Document(1, "Bill doc", 1, 1, 10L, folderId = "bills"))
        val viewModel = createViewModel("invoices")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertTrue(state.documents.isEmpty())
        assertNull(state.error)
    }

    @Test
    fun `an empty folder id keeps the raw id as the title`() = runTest(dispatcher) {
        val viewModel = createViewModel("")
        advanceUntilIdle()

        assertEquals("", viewModel.uiState.value.title)
    }

    @Test
    fun `repository failure is surfaced as an error`() = runTest(dispatcher) {
        documentRepository.failGetAll = com.kagzio.doc.core.error.AppError.Database
        val viewModel = createViewModel("bills")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertNotNull(state.error)
        assertEquals("A database error occurred", state.error?.literalOrNull())
        assertTrue(state.documents.isEmpty())
    }

    @Test
    fun `sorting by alphabetical A-Z orders documents correctly`() = runTest(dispatcher) {
        documentRepository.allDocuments = listOf(
            Document(1, "Zebra doc", 1, 1, 10L, folderId = "bills"),
            Document(2, "Alpha doc", 1, 1, 20L, folderId = "bills"),
        )
        val viewModel = createViewModel("bills")
        advanceUntilIdle()

        viewModel.onSortOptionSelected(FolderSortOption.ALPHABETICAL_ASC)
        advanceUntilIdle()

        val titles = viewModel.uiState.value.documents.map { it.title }
        assertEquals(listOf("Alpha doc", "Zebra doc"), titles)
    }

    @Test
    fun `sorting by alphabetical Z-A orders documents correctly`() = runTest(dispatcher) {
        documentRepository.allDocuments = listOf(
            Document(1, "Alpha doc", 1, 1, 10L, folderId = "bills"),
            Document(2, "Zebra doc", 1, 1, 20L, folderId = "bills"),
        )
        val viewModel = createViewModel("bills")
        advanceUntilIdle()

        viewModel.onSortOptionSelected(FolderSortOption.ALPHABETICAL_DESC)
        advanceUntilIdle()

        val titles = viewModel.uiState.value.documents.map { it.title }
        assertEquals(listOf("Zebra doc", "Alpha doc"), titles)
    }
}
