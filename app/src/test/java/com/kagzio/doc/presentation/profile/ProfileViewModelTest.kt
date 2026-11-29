package com.kagzio.doc.presentation.profile

import com.kagzio.doc.core.error.AppError
import com.kagzio.doc.domain.model.DocumentStats
import com.kagzio.doc.domain.usecase.GetDocumentStatsUseCase
import com.kagzio.doc.testing.FakeDocumentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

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

    private fun createViewModel(): ProfileViewModel =
        ProfileViewModel(GetDocumentStatsUseCase(repository))

    @Test
    fun `starts loading and then shows the stats`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        assertEquals(true, viewModel.uiState.value.isLoading)

        repository.stats = DocumentStats(documentCount = 8, pageCount = 24, totalSizeBytes = 5_120L)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertEquals(8, state.documentCount)
        assertEquals(24, state.pageCount)
        assertEquals(5_120L, state.storageBytes)
    }

    @Test
    fun `exposes the build version`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(com.kagzio.doc.BuildConfig.VERSION_NAME, viewModel.uiState.value.appVersion)
    }

    @Test
    fun `zero stats are still a successful load`() = runTest(dispatcher) {
        repository.stats = DocumentStats(0, 0, 0)
        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertEquals(0, state.documentCount)
        assertEquals(0L, state.storageBytes)
    }

    @Test
    fun `a failure stops the loading state without crashing`() = runTest(dispatcher) {
        repository.failStats = AppError.Database
        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isLoading)
        assertEquals(0, state.documentCount)
        assertTrue(state.pageCount == 0)
        assertFalse(state.isLoading)
    }
}
