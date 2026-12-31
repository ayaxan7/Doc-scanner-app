package com.kagzio.doc.presentation.document

import app.cash.turbine.test
import androidx.test.core.app.ApplicationProvider
import com.kagzio.doc.core.error.AppError
import com.kagzio.doc.domain.model.DocumentAnalysis
import com.kagzio.doc.domain.model.DocumentDetail
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.domain.model.PageFilter
import com.kagzio.doc.domain.usecase.AnalyseDocumentUseCase
import com.kagzio.doc.domain.usecase.ApplyFilterUseCase
import com.kagzio.doc.domain.usecase.ExportDocumentPdfUseCase
import com.kagzio.doc.domain.usecase.GetDocumentDetailUseCase
import com.kagzio.doc.domain.usecase.SaveDocumentAnalysisUseCase
import com.kagzio.doc.testing.FakeDocumentAnalyzer
import com.kagzio.doc.testing.FakeDocumentExporter
import com.kagzio.doc.testing.FakeDocumentRepository
import com.kagzio.doc.testing.FakeOcrEngine
import com.kagzio.doc.testing.FakePageImageProcessor
import com.kagzio.doc.testing.TestDispatchers
import com.kagzio.doc.core.docx.DocxPageRenderer
import com.kagzio.doc.presentation.navigation.ARG_DOCUMENT_ID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DocumentViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var pageFile: java.io.File
    private val dispatchers = TestDispatchers(dispatcher)

    private val repository = FakeDocumentRepository()
    private val analyzer = FakeDocumentAnalyzer()
    private val ocr = FakeOcrEngine("Invoice total is 120 and it is due on the 31st of October.")
    private val exporter = FakeDocumentExporter()
    private val imageProcessor = FakePageImageProcessor()
    private val applyFilterUseCase = ApplyFilterUseCase(imageProcessor, dispatchers)

    private val analysis = DocumentAnalysis.create(
        title = "October Invoice",
        summary = "An invoice from Acme.",
        keyPoints = listOf("Total 120", "Due 31 Oct"),
        hashtags = listOf("invoice", "billing"),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        pageFile = java.io.File.createTempFile("editor-test-", ".jpg").apply { writeText("test image") }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        pageFile.delete()
    }

    private fun detail(id: Long = 1L, analysed: DocumentAnalysis? = null) = DocumentDetail(
        id = id,
        title = analysed?.title ?: "Document · 14 Oct 2026",
        createdAt = 1_760_000_000_000L,
        pagePaths = listOf(pageFile.absolutePath),
        analysis = analysed,
        folderId = "folder-1", // Already categorized; these tests isolate analysis/export behavior.
    )

    private fun createViewModel(
        documentId: Long = 1L,
        stored: DocumentDetail? = detail(documentId),
    ): DocumentViewModel {
        repository.details = stored?.let { mapOf(documentId to it) } ?: emptyMap()
        return DocumentViewModel(
            savedStateHandle = androidx.lifecycle.SavedStateHandle(
                mapOf(ARG_DOCUMENT_ID to documentId),
            ),
            getDocumentDetail = GetDocumentDetailUseCase(repository),
            analyseDocument = AnalyseDocumentUseCase(ocr, analyzer, dispatchers),
            saveDocumentAnalysis = SaveDocumentAnalysisUseCase(repository),
            exportDocumentPdf = ExportDocumentPdfUseCase(exporter),
            applyFilterUseCase = applyFilterUseCase,
            documentRepository = repository,
            context = ApplicationProvider.getApplicationContext(),
            docxPageRenderer = DocxPageRenderer(),
        )
    }

    @Test
    fun `loads the document and analyses only when requested`() = runTest(dispatcher) {
        analyzer.result = analysis
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertTrue(analyzer.inputs.isEmpty())
        assertTrue(repository.analysisUpdates.isEmpty())
        assertEquals("", viewModel.uiState.value.summary)
        viewModel.requestSummary()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isAnalysing)
        assertEquals("October Invoice", state.title)
        assertEquals("An invoice from Acme.", state.summary)
        assertEquals(listOf("Total 120", "Due 31 Oct"), state.keyPoints)
        assertEquals(listOf("invoice", "billing"), state.hashtags)
        assertEquals(listOf(pageFile.absolutePath), state.pagePaths)
    }

    @Test
    fun `the analysis is persisted`() = runTest(dispatcher) {
        analyzer.result = analysis
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.requestSummary()
        advanceUntilIdle()

        assertEquals(listOf(1L to analysis), repository.analysisUpdates)
    }

    @Test
    fun `an already analysed document is not re-analysed`() = runTest(dispatcher) {
        val viewModel = createViewModel(stored = detail(analysed = analysis))
        advanceUntilIdle()

        assertEquals(0, analyzer.inputs.size)
        assertEquals(0, repository.analysisUpdates.size)
        assertEquals("October Invoice", viewModel.uiState.value.title)
    }

    @Test
    fun `a generic ai title keeps the stored name`() = runTest(dispatcher) {
        analyzer.result = DocumentAnalysis.create(
            title = "Scanned Document",
            summary = "An invoice.",
            keyPoints = emptyList(),
            hashtags = emptyList(),
        )
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.requestSummary()
        advanceUntilIdle()

        assertEquals("Document · 14 Oct 2026", viewModel.uiState.value.title)
    }

    @Test
    fun `an export uses the ai title`() = runTest(dispatcher) {
        analyzer.result = analysis
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.requestSummary()
        advanceUntilIdle()
        exporter.exported = ExportedFile("October_Invoice.pdf", "content://downloads/1")

        viewModel.download()
        advanceUntilIdle()

        assertEquals(listOf("October Invoice"), exporter.titles)
    }

    @Test
    fun `an analysis failure keeps the pages and surfaces an error`() = runTest(dispatcher) {
        analyzer.failure = AppError.Network
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.requestSummary()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isAnalysing)
        assertNotNull(state.analysisError)
        assertEquals(listOf(pageFile.absolutePath), state.pagePaths)
        assertEquals(0, repository.analysisUpdates.size)
    }

    @Test
    fun `retry re-runs the analysis`() = runTest(dispatcher) {
        analyzer.failure = AppError.Network
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.requestSummary()
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.analysisError)

        analyzer.failure = null
        analyzer.result = analysis
        viewModel.requestSummary()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.analysisError)
        assertEquals("October Invoice", viewModel.uiState.value.title)
        assertEquals(1, repository.analysisUpdates.size)
    }

    @Test
    fun `download exports a pdf to downloads`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        exporter.exported = ExportedFile("October_Invoice.pdf", "content://downloads/1")

        viewModel.events.test {
            viewModel.download()
            advanceUntilIdle()

            assertEquals(DocumentEvent.Downloaded("October_Invoice.pdf", "content://downloads/1"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(ExportTarget.Downloads), exporter.calls)
    }

    @Test
    fun `share exports a pdf for the share sheet`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        exporter.exported = ExportedFile("October_Invoice.pdf", "content://exports/1")

        viewModel.events.test {
            viewModel.share()
            advanceUntilIdle()

            assertEquals(
                DocumentEvent.ShareReady("content://exports/1", "October_Invoice.pdf"),
                awaitItem(),
            )
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(ExportTarget.Share), exporter.calls)
    }

    @Test
    fun `an export failure is surfaced`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        exporter.failure = AppError.Storage

        viewModel.events.test {
            viewModel.download()
            advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is DocumentEvent.Failed)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(false, viewModel.uiState.value.isExporting)
    }

    @Test
    fun `exporting after a failed load does nothing`() = runTest(dispatcher) {
        // No stored document, so the initial load fails and `document` stays null.
        val viewModel = createViewModel(stored = null)
        advanceUntilIdle()

        viewModel.events.test {
            // The failed load already reported itself; consume it first.
            val loadEvent = awaitItem()
            assertTrue(loadEvent is DocumentEvent.Failed)

            viewModel.download()
            advanceUntilIdle()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(emptyList<ExportTarget>(), exporter.calls)
    }

    @Test
    fun `a missing document surfaces an error`() = runTest(dispatcher) {
        val viewModel = createViewModel(documentId = 99L, stored = null)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(false, state.isAnalysing)
        assertNotNull(state.analysisError)
        assertTrue(state.analysisError!!.literalOrNull()!!.contains("99"))
    }

    @Test
    fun `burnAllTextSignatures with empty list completes immediately`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        var completed = false
        viewModel.burnAllTextSignatures(emptyList()) {
            completed = true
        }
        advanceUntilIdle()
        assertTrue(completed)
    }

    @Test
    fun `applyFilter applies filter to current page and preserves original`() = runTest(dispatcher) {
        val viewModel = createViewModel(
            stored = DocumentDetail(
                id = 1L,
                title = "Test Doc",
                createdAt = 1000L,
                pagePaths = listOf("/tmp/original-page-0.jpg"),
            )
        )
        advanceUntilIdle()

        var done = false
        viewModel.applyFilter(0, PageFilter.VIBRANT) { done = true }
        advanceUntilIdle()

        assertTrue(done)
        assertEquals(1, imageProcessor.filteredPaths.size)
        val filteredPath = viewModel.uiState.value.pagePaths[0]
        assertTrue(filteredPath.contains("filter-vibrant"))
        assertEquals("/tmp/original-page-0.jpg", viewModel.getPreFilterPath(0))

        // Reverting to ORIGINAL restores pre-filter path
        var originalDone = false
        viewModel.applyFilter(0, PageFilter.ORIGINAL) { originalDone = true }
        advanceUntilIdle()

        assertTrue(originalDone)
        assertEquals("/tmp/original-page-0.jpg", viewModel.uiState.value.pagePaths[0])
    }

    @Test
    fun `applyFilterToAllPages applies filter to all pages in document`() = runTest(dispatcher) {
        val viewModel = createViewModel(
            stored = DocumentDetail(
                id = 1L,
                title = "Multi-page Doc",
                createdAt = 1000L,
                pagePaths = listOf("/tmp/p1.jpg", "/tmp/p2.jpg"),
            )
        )
        advanceUntilIdle()

        var done = false
        viewModel.applyFilterToAllPages(PageFilter.SHARP) { done = true }
        advanceUntilIdle()

        assertTrue(done)
        assertEquals(2, imageProcessor.filteredPaths.size)
        val paths = viewModel.uiState.value.pagePaths
        assertTrue(paths[0].contains("filter-sharp"))
        assertTrue(paths[1].contains("filter-sharp"))
    }

    @Test
    fun `getAppliedFilter defaults to ORIGINAL for untouched pages`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(PageFilter.ORIGINAL, viewModel.getAppliedFilter(0))
        assertEquals(PageFilter.ORIGINAL, viewModel.getAppliedFilter(5))
    }

    @Test
    fun `getAppliedFilter reports filter applied to a single page`() = runTest(dispatcher) {
        val viewModel = createViewModel(
            stored = DocumentDetail(
                id = 1L,
                title = "Multi-page Doc",
                createdAt = 1000L,
                pagePaths = listOf("/tmp/p1.jpg", "/tmp/p2.jpg"),
            )
        )
        advanceUntilIdle()

        viewModel.applyFilter(0, PageFilter.VIBRANT) { }
        advanceUntilIdle()

        assertEquals(PageFilter.VIBRANT, viewModel.getAppliedFilter(0))
        assertEquals(PageFilter.ORIGINAL, viewModel.getAppliedFilter(1))
    }

    @Test
    fun `getAppliedFilter reverts to ORIGINAL when filter reset`() = runTest(dispatcher) {
        val viewModel = createViewModel(
            stored = DocumentDetail(
                id = 1L,
                title = "Doc",
                createdAt = 1000L,
                pagePaths = listOf("/tmp/original-page-0.jpg"),
            )
        )
        advanceUntilIdle()

        viewModel.applyFilter(0, PageFilter.VIBRANT) { }
        advanceUntilIdle()
        assertEquals(PageFilter.VIBRANT, viewModel.getAppliedFilter(0))

        viewModel.applyFilter(0, PageFilter.ORIGINAL) { }
        advanceUntilIdle()
        assertEquals(PageFilter.ORIGINAL, viewModel.getAppliedFilter(0))
    }

    @Test
    fun `getAppliedFilter reports filter applied to all pages`() = runTest(dispatcher) {
        val viewModel = createViewModel(
            stored = DocumentDetail(
                id = 1L,
                title = "Multi-page Doc",
                createdAt = 1000L,
                pagePaths = listOf("/tmp/p1.jpg", "/tmp/p2.jpg"),
            )
        )
        advanceUntilIdle()

        viewModel.applyFilterToAllPages(PageFilter.SHARP) { }
        advanceUntilIdle()

        assertEquals(PageFilter.SHARP, viewModel.getAppliedFilter(0))
        assertEquals(PageFilter.SHARP, viewModel.getAppliedFilter(1))

        viewModel.applyFilterToAllPages(PageFilter.ORIGINAL) { }
        advanceUntilIdle()

        assertEquals(PageFilter.ORIGINAL, viewModel.getAppliedFilter(0))
        assertEquals(PageFilter.ORIGINAL, viewModel.getAppliedFilter(1))
    }

    @Test
    fun `applying filter does not revert analysis title to generic title`() = runTest(dispatcher) {
        val viewModel = createViewModel(
            stored = DocumentDetail(
                id = 1L,
                title = "Starbucks Receipt",
                createdAt = 1000L,
                pagePaths = listOf("/tmp/p1.jpg"),
                analysis = DocumentAnalysis("Starbucks Receipt", "Coffee receipt", emptyList(), emptyList()),
            )
        )
        advanceUntilIdle()

        viewModel.applyFilter(0, PageFilter.VIBRANT) { }
        advanceUntilIdle()

        assertEquals("Starbucks Receipt", repository.updatedTitle)
    }
}
