package com.chirag.scanapp.presentation.folders

import androidx.lifecycle.SavedStateHandle
import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.domain.model.Folder
import com.chirag.scanapp.domain.repository.DocumentRepository
import com.chirag.scanapp.domain.repository.FolderRepository
import com.chirag.scanapp.domain.usecase.GetFolderDocumentsUseCase
import com.chirag.scanapp.presentation.home.HomeUiMapper
import com.chirag.scanapp.testing.FakeDocumentRepository
import com.chirag.scanapp.testing.FakeFolderRepository
import com.chirag.scanapp.testing.TestDispatchers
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

@OptIn(ExperimentalCoroutinesApi::class)
class FolderDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val documentRepository = FakeDocumentRepository()
    private val folderRepository = FakeFolderRepository()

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
        documentRepository.failGetAll = com.chirag.scanapp.core.error.AppError.Database
        val viewModel = createViewModel("bills")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertNotNull(state.error)
        assertEquals("A database error occurred", state.error?.literalOrNull())
        assertTrue(state.documents.isEmpty())
    }
}
