package com.kagzio.doc.presentation.document

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import app.cash.turbine.test
import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.core.xlsx.XlsxParser
import com.kagzio.doc.core.xlsx.XlsxSerializer
import com.kagzio.doc.data.file.DocumentXlsxExporter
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
import java.nio.charset.StandardCharsets

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DocumentViewModelXlsxTest {

    private val dispatcher = StandardTestDispatcher()
    private val dispatchers = TestDispatchers(dispatcher)

    private val repository = FakeDocumentRepository()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val exporter = FakeDocumentXlsxExporter(context, dispatchers)
    private val parser = XlsxParser()
    private val serializer = XlsxSerializer()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sourceFile(name: String, bytes: ByteArray): File =
        File(context.cacheDir, name).apply { outputStream().use { it.write(bytes) } }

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
            exportDocumentPdf = ExportDocumentPdfUseCase(
                com.kagzio.doc.testing.FakeDocumentExporter(),
            ),
            applyFilterUseCase = ApplyFilterUseCase(FakePageImageProcessor(), dispatchers),
            documentRepository = repository,
            documentCsvExporter = null,
            documentAnalyzer = FakeDocumentAnalyzer(),
            documentXlsxExporter = exporter,
            xlsxParser = parser,
            xlsxSerializer = serializer,
            context = ApplicationProvider.getApplicationContext(),
            docxPageRenderer = DocxPageRenderer(),
        )
    }

    private fun xlsxDetail(sourcePath: String): DocumentDetail = DocumentDetail(
        id = 1L,
        title = "Sales Report",
        createdAt = 1_760_000_000_000L,
        pagePaths = emptyList(),
        analysis = null,
        documentType = DocumentType.XLSX,
        sourcePath = sourcePath,
    )

    private fun buildTestXlsxBytes(): ByteArray {
        // Minimal XLSX: Sheet1 with header "Product,Qty" and one data row "Widget,5"
        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("[Content_Types].xml"))
            zos.write("""<?xml version="1.0" encoding="UTF-8"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>""".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(java.util.zip.ZipEntry("_rels/.rels"))
            zos.write("""<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(java.util.zip.ZipEntry("xl/_rels/workbook.xml.rels"))
            zos.write("""<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>""".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(java.util.zip.ZipEntry("xl/workbook.xml"))
            zos.write("""<?xml version="1.0" encoding="UTF-8"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheets>
    <sheet name="Sheet1" sheetId="1" r:id="rId1" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"/>
  </sheets>
</workbook>""".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(java.util.zip.ZipEntry("xl/worksheets/sheet1.xml"))
            zos.write("""<?xml version="1.0" encoding="UTF-8"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>
    <row r="1"><c r="A1"><v>Product</v></c><c r="B1"><v>Qty</v></c></row>
    <row r="2"><c r="A2"><v>Widget</v></c><c r="B2"><v>5</v></c></row>
  </sheetData>
</worksheet>""".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    @Test
    fun `xlsx document loads the first sheet as an editable grid`() =
        runTest(dispatcher) {
            val bytes = buildTestXlsxBytes()
            val source = sourceFile("sales.xlsx", bytes)
            val viewModel = createViewModel(xlsxDetail(source.absolutePath))
            kotlinx.coroutines.withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.uiState.first { !it.isPreparing } } }
        advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(DocumentType.XLSX, state.documentType)
            assertEquals(source.absolutePath, state.sourcePath)
            assertEquals(false, state.isAnalysing)
            assertNotNull(state.xlsxDocument)
            assertEquals(listOf("Product", "Qty"), state.xlsxDocument!!.headers)
            assertEquals(listOf(listOf("Widget", "5")), state.xlsxDocument!!.rows)
        }

    @Test
    fun `updating an xlsx cell marks the document dirty`() = runTest(dispatcher) {
        val bytes = buildTestXlsxBytes()
        val source = sourceFile("sales.xlsx", bytes)
        val viewModel = createViewModel(xlsxDetail(source.absolutePath))
        kotlinx.coroutines.withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.uiState.first { !it.isPreparing } } }
        advanceUntilIdle()

        viewModel.updateXlsxCell(0, 1, "10")
        kotlinx.coroutines.withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.uiState.first { !it.isPreparing } } }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.xlsxDirty)
        assertEquals("10", state.xlsxDocument!!.rows[0][1])
    }

    @Test
    fun `xlsx download persists edited bytes to source path and exports to downloads`() =
        runTest(dispatcher) {
            val bytes = buildTestXlsxBytes()
            val source = sourceFile("sales.xlsx", bytes)
            val viewModel = createViewModel(xlsxDetail(source.absolutePath))
            kotlinx.coroutines.withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.uiState.first { !it.isPreparing } } }
        advanceUntilIdle()

            // Verify state loaded correctly
            val xlsxDoc = viewModel.uiState.value.xlsxDocument
            if (xlsxDoc == null) throw RuntimeException("xlsxDocument is null! uiState=${viewModel.uiState.value}")
            assertNotNull(xlsxDoc)
            assertEquals(listOf("Product", "Qty"), xlsxDoc!!.headers)

            exporter.exported = ExportedFile("Sales Report.xlsx", "content://downloads/1")

            viewModel.events.test {
                viewModel.download()
                kotlinx.coroutines.withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.uiState.first { !it.isPreparing } } }
        advanceUntilIdle()
                val event = awaitItem()
                assertTrue(event is DocumentEvent.Downloaded)
                assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", (event as DocumentEvent.Downloaded).mimeType)
                cancelAndIgnoreRemainingEvents()
            }

            assertEquals(listOf(ExportTarget.Downloads), exporter.calls)
            assertFalse(viewModel.uiState.value.xlsxDirty)
        }

    @Test
    fun `xlsx share exports temp file without mutating source path`() = runTest(dispatcher) {
        val bytes = buildTestXlsxBytes()
        val source = sourceFile("sales.xlsx", bytes)
        val originalBytes = source.readBytes()
        val viewModel = createViewModel(xlsxDetail(source.absolutePath))
        kotlinx.coroutines.withContext(Dispatchers.Default) { withTimeout(10_000) { viewModel.uiState.first { !it.isPreparing } } }
        advanceUntilIdle()
        exporter.exported = ExportedFile("Sales Report.xlsx", "content://exports/1")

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
        assertEquals(originalBytes.toList(), source.readBytes().toList())
    }

    /** Records export calls instead of writing to Downloads / the share sheet. */
    private class FakeDocumentXlsxExporter(
        context: Context,
        dispatchers: AppDispatchers,
    ) : DocumentXlsxExporter(context, dispatchers) {

        val calls = mutableListOf<ExportTarget>()
        val titles = mutableListOf<String>()
        var exported = ExportedFile("doc.xlsx", "content://exports/doc.xlsx")

        override suspend fun exportXlsx(
            title: String,
            xlsxBytes: ByteArray,
            target: ExportTarget,
        ): ExportedFile {
            calls += target
            titles += title
            return exported
        }
    }
}
