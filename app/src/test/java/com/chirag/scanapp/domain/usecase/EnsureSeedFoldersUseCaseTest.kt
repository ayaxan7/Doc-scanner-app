package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.domain.model.Folder
import com.chirag.scanapp.domain.model.FolderCategory
import com.chirag.scanapp.domain.model.SeedFolders
import com.chirag.scanapp.domain.repository.FolderRepository
import com.chirag.scanapp.testing.FakeFolderRepository
import com.chirag.scanapp.testing.TestDispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EnsureSeedFoldersUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeFolderRepository()
    private val useCase = EnsureSeedFoldersUseCase(repository)

    @Before
    fun setUp() {
        repository.emitFolders(emptyList())
        repository.savedFolders.clear()
    }

    @Test
    fun `inserts all seed folders when repository is empty`() = runTest(dispatcher) {
        useCase()

        assertEquals(SeedFolders.categories.size, repository.savedFolders.size)
        SeedFolders.categories.forEach { category ->
            assertTrue(repository.savedFolders.any { it.id == category.id && it.label == category.label })
        }
    }

    @Test
    fun `does not reinsert existing seed folders`() = runTest(dispatcher) {
        repository.emitFolders(
            listOf(Folder(id = "bills", label = "Bills", documentCount = 0)),
        )
        useCase()

        // Only non-existing seed folders should be saved (bills already exists)
        val nonBills = SeedFolders.categories.filter { it.id != "bills" }
        assertEquals(nonBills.size, repository.savedFolders.size)
        assertFalse(repository.savedFolders.any { it.id == "bills" })
    }
}
