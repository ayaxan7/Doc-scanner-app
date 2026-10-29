package com.chirag.scanapp.presentation.folders

import androidx.lifecycle.SavedStateHandle
import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.domain.repository.DocumentRepository
import com.chirag.scanapp.domain.usecase.GetFolderDocumentsUseCase
import com.chirag.scanapp.presentation.home.HomeUiMapper
import com.chirag.scanapp.testing.FakeDocumentRepository
import com.chirag.scanapp.testing.TestDispatchers
import java.util.GregorianCalendar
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
    private val repository = FakeDocumentRepository()

    private val october = GregorianCalendar(2026, 9, 12).timeInMillis
    private val september = GregorianCalendar(2026, 8, 3).timeInMillis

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
                repository,
                TestDispatchers(dispatcher),
            ),
            uiMapper = HomeUiMapper(),
        )

    @Test
    fun `derives the title from the folder id`() = runTest(dispatcher) {
        val viewModel = createViewModel("2026-10")
        advanceUntilIdle()

        assertEquals("October 2026", viewModel.uiState.value.title)
    }

    @Test
    fun `loads only the documents of that folder`() = runTest(dispatcher) {
        repository.allDocuments = listOf(
            Document(1, "Oct doc", october, 1, 10L),
            Document(2, "Sep doc", september, 1, 10L),
        )
        val viewModel = createViewModel("2026-10")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertEquals(listOf("Oct doc"), state.documents.map { it.title })
        assertNull(state.error)
    }

    @Test
    fun `an unknown folder id yields an empty folder`() = runTest(dispatcher) {
        repository.allDocuments = listOf(Document(1, "Oct doc", october, 1, 10L))
        val viewModel = createViewModel("2020-01")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("January 2020", state.title)
        assertTrue(state.documents.isEmpty())
        assertEquals(false, state.isLoading)
    }

    @Test
    fun `a missing folder id keeps the raw id as the title`() = runTest(dispatcher) {
        val viewModel = createViewModel("")
        advanceUntilIdle()

        assertEquals("", viewModel.uiState.value.title)
    }

    @Test
    fun `repository failure is surfaced as an error`() = runTest(dispatcher) {
        repository.failGetAll = com.chirag.scanapp.core.error.AppError.Database
        val viewModel = createViewModel("2026-10")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertNotNull(state.error)
        assertEquals("A database error occurred", state.error?.literalOrNull())
        assertTrue(state.documents.isEmpty())
    }
}
