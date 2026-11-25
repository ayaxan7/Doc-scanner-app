package com.kagzio.doc.presentation.search

import com.kagzio.doc.core.error.AppError
import com.kagzio.doc.domain.model.Document
import com.kagzio.doc.domain.usecase.SearchDocumentsUseCase
import com.kagzio.doc.presentation.home.HomeUiMapper
import com.kagzio.doc.testing.FakeDocumentRepository
import com.kagzio.doc.testing.TestDispatchers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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
class SearchViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDocumentRepository()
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

    private fun createViewModel(): SearchViewModel = SearchViewModel(
        searchDocuments = SearchDocumentsUseCase(repository, TestDispatchers(dispatcher)),
        documentRepository = repository,
        recentSearchRepository = recentSearchRepository,
        shareDocumentUseCase = shareDocumentUseCase,
        uiMapper = HomeUiMapper(),
    )

    private fun TestScope.runSearch(viewModel: SearchViewModel, query: String) {
        viewModel.onQueryChange(query)
        advanceTimeBy(301)
        advanceUntilIdle()
    }

    @Test
    fun `starts with a blank query and no results`() = runTest(dispatcher) {
        val state = createViewModel().uiState.value

        assertEquals("", state.query)
        assertEquals(emptyList<com.kagzio.doc.presentation.home.model.DocumentUiModel>(),
            state.results)
        assertFalse(state.hasSearched)
        assertNull(state.error)
    }

    @Test
    fun `a typed query reaches the repository after the debounce`() = runTest(dispatcher) {
        val viewModel = createViewModel()

        viewModel.onQueryChange("invoice")
        assertEquals("invoice", viewModel.uiState.value.query)
        assertNull(repository.lastSearchQuery)

        advanceTimeBy(301)
        advanceUntilIdle()

        assertEquals("invoice", repository.lastSearchQuery)
    }

    @Test
    fun `results are mapped into display models`() = runTest(dispatcher) {
        repository.searchResults =
            listOf(Document(1, "Invoice Oct", 1_760_000_000_000L, 2, 2_048L))
        val viewModel = createViewModel()

        runSearch(viewModel, "invoice")

        val state = viewModel.uiState.value
        assertEquals(1, state.results.size)
        assertEquals("Invoice Oct", state.results.single().title)
        assertEquals(false, state.isSearching)
        assertTrue(state.hasSearched)
        assertNull(state.error)
    }

    @Test
    fun `a blank query clears the previous results`() = runTest(dispatcher) {
        repository.searchResults = listOf(Document(1, "Invoice", 100L, 1, 10L))
        val viewModel = createViewModel()
        runSearch(viewModel, "invoice")
        assertEquals(1, viewModel.uiState.value.results.size)

        runSearch(viewModel, "")

        val state = viewModel.uiState.value
        assertEquals("", state.query)
        assertEquals(emptyList<com.kagzio.doc.presentation.home.model.DocumentUiModel>(),
            state.results)
        assertFalse(state.hasSearched)
        assertFalse(state.isSearching)
    }

    @Test
    fun `faster keystrokes collapse into a single search`() = runTest(dispatcher) {
        val viewModel = createViewModel()

        viewModel.onQueryChange("i")
        advanceTimeBy(100)
        viewModel.onQueryChange("in")
        advanceTimeBy(100)
        viewModel.onQueryChange("invoice")
        advanceTimeBy(301)
        advanceUntilIdle()

        assertEquals("invoice", repository.lastSearchQuery)
    }

    @Test
    fun `a repository failure is shown to the user`() = runTest(dispatcher) {
        repository.failSearch = AppError.Storage
        val viewModel = createViewModel()

        runSearch(viewModel, "invoice")

        val state = viewModel.uiState.value
        assertNotNull(state.error)
        assertEquals("A storage error occurred", state.error?.literalOrNull())
        assertEquals(false, state.isSearching)
        assertTrue(state.hasSearched)
    }

    @Test
    fun `a blank query never hits the repository`() = runTest(dispatcher) {
        val viewModel = createViewModel()

        runSearch(viewModel, "   ")

        assertNull(repository.lastSearchQuery)
        assertFalse(viewModel.uiState.value.hasSearched)
    }

    @Test
    fun `recent searches are loaded and can be cleared`() = runTest(dispatcher) {
        recentSearchRepository.emitRecents(
            listOf(com.kagzio.doc.domain.repository.RecentSearch(1L, "Electricity Bill", 1000L))
        )
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.recentSearches.size)
        assertEquals("Electricity Bill", viewModel.uiState.value.recentSearches.first().title)

        viewModel.clearAllRecentSearches()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.recentSearches.isEmpty())
    }

    @Test
    fun `recording a search open updates recent repository`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        viewModel.recordSearchOpen(2L, "Id scan")
        advanceUntilIdle()

        assertEquals(1, recentSearchRepository.recorded.size)
        assertEquals(2L to "Id scan", recentSearchRepository.recorded.first())
    }
}
