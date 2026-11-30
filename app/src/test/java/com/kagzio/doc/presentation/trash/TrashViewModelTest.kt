package com.kagzio.doc.presentation.trash

import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.domain.model.TrashDocument
import com.kagzio.doc.domain.repository.TrashRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

private class FakeTrashRepository : TrashRepository {
    val trashed = MutableStateFlow<List<TrashDocument>>(emptyList())
    var restoredId: Long? = null
    var permanentlyDeletedId: Long? = null

    override fun observeTrashedDocuments(): Flow<List<TrashDocument>> = trashed.asStateFlow()

    override suspend fun restoreDocument(trashId: Long) {
        restoredId = trashId
        trashed.value = trashed.value.filterNot { it.id == trashId }
    }

    override suspend fun permanentlyDeleteDocument(trashId: Long) {
        permanentlyDeletedId = trashId
        trashed.value = trashed.value.filterNot { it.id == trashId }
    }

    override suspend fun purgeExpiredDocuments(nowMillis: Long): Int = 0
}

@OptIn(ExperimentalCoroutinesApi::class)
class TrashViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fakeRepo = FakeTrashRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadsTrashedDocuments() = runTest(testDispatcher) {
        val sampleDoc = TrashDocument(
            id = 1L,
            originalDocumentId = 100L,
            title = "Starbucks Seattle",
            createdAt = 1_700_000_000_000L,
            deletedAt = 1_715_500_000_000L,
            pageCount = 1,
            totalSizeBytes = 2_516_582L,
            thumbnailPath = null,
            hashtags = listOf("Bill"),
            documentType = DocumentType.SCANNED,
            folderId = "bills",
        )
        fakeRepo.trashed.value = listOf(sampleDoc)

        val viewModel = TrashViewModel(fakeRepo)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.documents.size)
        assertEquals("Starbucks Seattle", state.documents[0].title)
        assertEquals("Bill", state.documents[0].tag)
    }

    @Test
    fun confirmRestoreTriggersRepoAndClearsDialog() = runTest(testDispatcher) {
        val sampleDoc = TrashDocument(
            id = 5L,
            originalDocumentId = 105L,
            title = "Invoice Receipt",
            createdAt = 1_700_000_000_000L,
            deletedAt = 1_715_500_000_000L,
            pageCount = 1,
            totalSizeBytes = 1024L,
            thumbnailPath = null,
            hashtags = emptyList(),
            documentType = DocumentType.SCANNED,
            folderId = null,
        )
        fakeRepo.trashed.value = listOf(sampleDoc)

        val viewModel = TrashViewModel(fakeRepo)
        advanceUntilIdle()

        val item = viewModel.uiState.value.documents.first()
        viewModel.onRestoreClicked(item)
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.documentToRestore)

        viewModel.confirmRestore()
        advanceUntilIdle()

        assertEquals(5L, fakeRepo.restoredId)
        assertNull(viewModel.uiState.value.documentToRestore)
    }

    @Test
    fun confirmDeletePermanentlyTriggersRepoAndClearsDialog() = runTest(testDispatcher) {
        val sampleDoc = TrashDocument(
            id = 9L,
            originalDocumentId = 109L,
            title = "Old Draft",
            createdAt = 1_700_000_000_000L,
            deletedAt = 1_715_500_000_000L,
            pageCount = 1,
            totalSizeBytes = 2048L,
            thumbnailPath = null,
            hashtags = emptyList(),
            documentType = DocumentType.SCANNED,
            folderId = null,
        )
        fakeRepo.trashed.value = listOf(sampleDoc)

        val viewModel = TrashViewModel(fakeRepo)
        advanceUntilIdle()

        val item = viewModel.uiState.value.documents.first()
        viewModel.onDeletePermanentlyClicked(item)
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.documentToDeletePermanently)

        viewModel.confirmDeletePermanently()
        advanceUntilIdle()

        assertEquals(9L, fakeRepo.permanentlyDeletedId)
        assertNull(viewModel.uiState.value.documentToDeletePermanently)
    }
}
