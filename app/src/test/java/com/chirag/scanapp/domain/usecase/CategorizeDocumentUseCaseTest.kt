package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.getOrNull
import com.chirag.scanapp.domain.model.CategorizeInput
import com.chirag.scanapp.domain.model.Folder
import com.chirag.scanapp.domain.model.FolderCategoryResult
import com.chirag.scanapp.domain.repository.FolderCategorizer
import com.chirag.scanapp.domain.repository.FolderRepository
import com.chirag.scanapp.testing.FakeFolderRepository
import com.chirag.scanapp.testing.TestDispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CategorizeDocumentUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val categorizer = FakeFolderCategorizer()
    private val repository = FakeFolderRepository()
    private val useCase = CategorizeDocumentUseCase(categorizer, repository, TestDispatchers(dispatcher))

    @Before
    fun setUp() {
        categorizer.result = FolderCategoryResult(folderLabel = "Bills", reason = "Utility bill")
        repository.emitFolders(
            listOf(
                Folder(id = "bills", label = "Bills", documentCount = 0),
                Folder(id = "invoices", label = "Invoices", documentCount = 0),
            ),
        )
    }

    @Test
    fun `matches an existing folder by label`() = runTest(dispatcher) {
        categorizer.result = FolderCategoryResult(folderLabel = "Bills", reason = "Utility bill")

        val result = useCase("This is an electricity bill for October")

        assertEquals(AppResult.Success::class.java, result::class.java)
        val folder = (result as AppResult.Success<Folder>).value
        assertEquals("bills", folder.id)
        assertEquals("Bills", folder.label)
    }

    @Test
    fun `matches an existing folder by normalized id`() = runTest(dispatcher) {
        categorizer.result = FolderCategoryResult(folderLabel = "bills", reason = "Utility bill")

        val result = useCase("This is an electricity bill")

        val folder = (result as AppResult.Success<Folder>).value
        assertEquals("bills", folder.id)
    }

    @Test
    fun `creates a new folder when no match`() = runTest(dispatcher) {
        categorizer.result = FolderCategoryResult(folderLabel = "Tax Documents", reason = "Tax filing documents")

        val result = useCase("This is a tax return")

        val folder = (result as AppResult.Success<Folder>).value
        assertEquals("tax_documents", folder.id)
        assertEquals("Tax Documents", folder.label)
        assertEquals("Tax filing documents", folder.description)
        assertEquals(false, folder.isSeed)
    }

    @Test
    fun `dedupes a similar label`() = runTest(dispatcher) {
        // "Bills" already exists, so "bills" should match it
        categorizer.result = FolderCategoryResult(folderLabel = "bills", reason = "Another bill")

        val result = useCase("Another utility bill")

        val folder = (result as AppResult.Success<Folder>).value
        assertEquals("bills", folder.id)
        assertEquals("Bills", folder.label) // keeps the existing label
    }

    @Test
    fun `propagates categorizer failure`() = runTest(dispatcher) {
        categorizer.failure = Exception("AI error")

        val result = useCase("Some document")

        assertEquals(AppResult.Failure::class.java, result::class.java)
    }

    private class FakeFolderCategorizer : FolderCategorizer {
        var result: FolderCategoryResult = FolderCategoryResult(folderLabel = "Bills", reason = "Test")
        var failure: Exception? = null

        override suspend fun categorize(input: CategorizeInput): FolderCategoryResult {
            failure?.let { throw it }
            return result
        }
    }
}
