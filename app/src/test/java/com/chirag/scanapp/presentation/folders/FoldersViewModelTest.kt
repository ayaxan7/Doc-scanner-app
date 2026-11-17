package com.chirag.scanapp.presentation.folders

import com.chirag.scanapp.domain.model.Folder
import com.chirag.scanapp.domain.repository.FolderRepository
import com.chirag.scanapp.domain.usecase.ObserveFoldersUseCase
import com.chirag.scanapp.testing.FakeFolderRepository
import com.chirag.scanapp.testing.TestDispatchers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
    private val repository = FakeFolderRepository()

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
        folderRepository = repository,
    )

    @Test
    fun `starts loading and lists folders from the repository`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        assertEquals(true, viewModel.uiState.value.isLoading)

        repository.emitFolders(
            listOf(
                Folder(id = "bills", label = "Bills", documentCount = 3),
                Folder(id = "invoices", label = "Invoices", documentCount = 1),
            ),
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertEquals(listOf("bills", "invoices"), state.folders.map { it.id })
        assertNull(state.error)
    }

    @Test
    fun `an empty repository shows no folders`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(emptyList<Folder>(), viewModel.uiState.value.folders)
        assertEquals(false, viewModel.uiState.value.isLoading)
    }

    @Test
    fun `a broken stream is reported as an error`() = runTest(dispatcher) {
        val broken: FolderRepository = object : FolderRepository {
            override fun observeFolders(): Flow<List<Folder>> = flow {
                throw IllegalStateException("no database")
            }
            override suspend fun getAllFolders(): List<Folder> = emptyList()
            override suspend fun getFolder(id: String): Folder? = null
            override suspend fun saveFolder(folder: Folder): String = ""
            override suspend fun deleteFolder(id: String): Int = 0
            override suspend fun assignDocumentToFolder(documentId: Long, folderId: String?): Int = 0
            override suspend fun getDocumentsInFolder(folderId: String): List<com.chirag.scanapp.domain.model.Document> = emptyList()
            override suspend fun ensureSeedFoldersExist() {}
        }

        val viewModel = FoldersViewModel(
            observeFolders = ObserveFoldersUseCase(broken, TestDispatchers(dispatcher)),
            folderRepository = repository,
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertNotNull(state.error)
        assertEquals("no database", state.error?.literalOrNull())
        assertTrue(state.folders.isEmpty())
    }
}
