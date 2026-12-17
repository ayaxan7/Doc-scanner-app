package com.kagzio.doc.presentation.document

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import app.cash.turbine.test
import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.data.file.DocumentCsvExporter
import com.kagzio.doc.domain.model.DocumentDetail
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.model.ExportTarget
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DocumentViewModelCsvTest {

    private val dispatcher = StandardTestDispatcher()
    private val dispatchers = TestDispatchers(dispatcher)

    private val repository = FakeDocumentRepository()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val exporter = FakeDocumentCsvExporter(context, dispatchers)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sourceFile(name: String, content: String): File =
        File(context.cacheDir, name).apply { writeText(content) }

    private fun createViewModel(stored: DocumentDetail?): DocumentViewModel {
        repository.details = stored?.let { mapOf(1L to it) } ?: emptyMap()
        return DocumentViewModel(
            savedStateHandle = androidx.lifecycle.SavedStateHandle(
                mapOf(ARG_DOCUMENT_ID to 1L),
            ),
            getDocumentDetail = GetDocumentDetailUseCase(repository),
            analyseDocument = AnalyseDocumentUseCase(
                FakeOcrEngine("unused"),
                FakeDocumentAnalyzer(),
                dispatchers,
            ),
            saveDocumentAnalysis = SaveDocumentAnalysisUseCase(repository),
            exportDocumentPdf = ExportDocumentPdfUseCase(FakeDocumentExporter()),
            applyFilterUseCase = ApplyFilterUseCase(FakePageImageProcessor(), dispatchers),
            documentRepository = repository,
            documentCsvExporter = exporter,
            context = ApplicationProvider.getApplicationContext(),
            docxPageRenderer = DocxPageRenderer(),
        )
    }

    private fun csvDetail(sourcePath: String): DocumentDetail = DocumentDetail(
        id = 1L,
        title = "Invoice",
        createdAt = 1_760_000_000_000L,
        pagePaths = emptyList(),
        analysis = null,
        documentType = DocumentType.CSV,
        sourcePath = sourcePath,
    )

    @Test
    fun `csv document loads the source file as editable text without analysing`() =
        runTest(dispatcher) {
            val source = sourceFile("invoice.csv", "Name,Amount\nAlice,100\nBob,200")
            val viewModel = createViewModel(csvDetail(source.absolutePath))
            kotlinx.coroutines.withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.uiState.first { !it.isPreparing } } }
        advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(DocumentType.CSV, state.documentType)
            assertEquals(source.absolutePath, state.sourcePath)
            assertEquals(false, state.isAnalysing)
            assertNotNull(state.csvText)
            assertEquals("Name,Amount\nAlice,100\nBob,200", state.csvText)
            assertTrue(repository.analysisUpdates.isEmpty())
        }

    @Test
    fun `updating csv text marks the document dirty`() = runTest(dispatcher) {
        val source = sourceFile("invoice.csv", "Name,Amount\nAlice,100")
        val viewModel = createViewModel(csvDetail(source.absolutePath))
        kotlinx.coroutines.withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.uiState.first { !it.isPreparing } } }
        advanceUntilIdle()

        viewModel.updateCsvText("Name,Amount\nAlice,999")
        kotlinx.coroutines.withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.uiState.first { !it.isPreparing } } }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.csvDirty)
        assertEquals("Name,Amount\nAlice,999", state.csvText)
    }

    @Test
    fun `csv download persists to the source path and exports to downloads`() = runTest(dispatcher) {
        val source = sourceFile("invoice.csv", "Name,Amount\nAlice,100")
        val viewModel = createViewModel(csvDetail(source.absolutePath))
        kotlinx.coroutines.withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.uiState.first { !it.isPreparing } } }
        advanceUntilIdle()
        exporter.exported = ExportedFile("Invoice.csv", "content://downloads/1")

        viewModel.events.test {
            viewModel.download()
            kotlinx.coroutines.withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.uiState.first { !it.isPreparing } } }
        advanceUntilIdle()
            assertEquals(
                DocumentEvent.Downloaded("Invoice.csv", "content://downloads/1", "text/csv"),
                awaitItem(),
            )
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(listOf(ExportTarget.Downloads), exporter.calls)
        // The edited CSV is written back to the stored source path (raw text preserved as-is).
        assertEquals("Name,Amount\nAlice,100", source.readText())
        assertFalse(viewModel.uiState.value.csvDirty)
    }

    @Test
    fun `csv share exports without mutating the source path`() = runTest(dispatcher) {
        val source = sourceFile("invoice.csv", "Name,Amount\nAlice,100")
        val viewModel = createViewModel(csvDetail(source.absolutePath))
        kotlinx.coroutines.withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.uiState.first { !it.isPreparing } } }
        advanceUntilIdle()
        exporter.exported = ExportedFile("Invoice.csv", "content://exports/1")

        viewModel.events.test {
            viewModel.share()
            kotlinx.coroutines.withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.uiState.first { !it.isPreparing } } }
        advanceUntilIdle()
            val event = awaitItem()
            assertTrue(event is DocumentEvent.ShareReady)
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(listOf(ExportTarget.Share), exporter.calls)
        // The stored source path is not mutated by sharing.
        assertEquals("Name,Amount\nAlice,100", source.readText())
    }

    /** Records export calls instead of writing to Downloads / the share sheet. */
    private class FakeDocumentCsvExporter(
        context: Context,
        dispatchers: AppDispatchers,
    ) : DocumentCsvExporter(context, dispatchers) {

        val calls = mutableListOf<ExportTarget>()
        val titles = mutableListOf<String>()
        val texts = mutableListOf<String>()
        var exported = ExportedFile("doc.csv", "content://exports/doc.csv")

        override suspend fun exportCsv(
            title: String,
            csvText: String,
            target: ExportTarget,
        ): ExportedFile {
            calls += target
            titles += title
            texts += csvText
            return exported
        }
    }
}
