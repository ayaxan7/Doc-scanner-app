package com.chirag.scanapp.domain.usecase

import app.cash.turbine.test
import com.chirag.scanapp.domain.model.Folder
import com.chirag.scanapp.testing.FakeFolderRepository
import com.chirag.scanapp.testing.TestDispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveFoldersUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeFolderRepository()
    private val useCase = ObserveFoldersUseCase(repository, TestDispatchers(dispatcher))

    @Test
    fun `observes folders from the repository`() = runTest(dispatcher) {
        repository.emitFolders(
            listOf(
                Folder(id = "bills", label = "Bills", documentCount = 3),
                Folder(id = "invoices", label = "Invoices", documentCount = 1),
            ),
        )

        useCase().test {
            val folders = awaitItem()
            assertEquals(listOf("bills", "invoices"), folders.map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an empty repository yields no folders`() = runTest(dispatcher) {
        repository.emitFolders(emptyList())

        useCase().test {
            assertEquals(emptyList<Folder>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `emits again when the repository changes`() = runTest(dispatcher) {
        repository.emitFolders(listOf(Folder(id = "bills", label = "Bills", documentCount = 1)))

        useCase().test {
            assertEquals(1, awaitItem().size)
            repository.emitFolders(emptyList())
            assertTrue(awaitItem().isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
