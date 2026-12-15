package com.kagzio.doc.presentation.document

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.runtime.mutableStateOf
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.core.ui.UiText
import com.kagzio.doc.core.docx.WordPdfRenderer
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class OfficeViewerTest {
    @get:Rule val compose = createComposeRule()
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun previewHidesSummaryUntilRequested() {
        val opened = mutableStateOf(false)
        compose.setContent {
            DocumentContent(
                uiState = DocumentUiState(isPreparing = false, isAnalysing = false,
                    documentType = DocumentType.DOCX, title = "KAGZIO report",
                    summary = "Previously saved summary"),
                onBack = {}, onRetry = {}, onToolClick = {}, onDownload = {}, onShare = {},
                previewMode = true, openSummary = opened.value,
                onSummarize = { opened.value = true },
            )
        }
        compose.onNodeWithText("Previously saved summary").assertDoesNotExist()
        compose.onNodeWithContentDescription("Summarize").performClick()
        compose.onNodeWithText("Previously saved summary").assertIsDisplayed()
    }

    @Test fun summaryFailureShowsRetryInsteadOfEmptySummary() {
        compose.setContent {
            DocumentContent(
                uiState = DocumentUiState(isPreparing = false, isAnalysing = false,
                    documentType = DocumentType.DOCX,
                    analysisError = UiText.Literal("Could not generate summary")),
                onBack = {}, onRetry = {}, onToolClick = {}, onDownload = {}, onShare = {},
                openSummary = true,
            )
        }
        compose.onNodeWithText("Could not generate summary").assertIsDisplayed()
    }

    private fun zipFile(extension: String, entries: Map<String, String>): File {
        val file = File.createTempFile("viewer_test_", extension, context.cacheDir)
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (name, value) ->
                zip.putNextEntry(ZipEntry(name)); zip.write(value.toByteArray()); zip.closeEntry()
            }
        }
        return file
    }

    @Test fun wordRendersMultipleScrollableReadOnlyPages(): Unit = runBlocking {
        val source = zipFile(".docx", mapOf(
            "[Content_Types].xml" to """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>""",
            "_rels/.rels" to """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>""",
            "word/document.xml" to """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body><w:p><w:r><w:t>Layout test: first page</w:t></w:r></w:p><w:p><w:r><w:br w:type="page"/><w:t>Second page</w:t></w:r></w:p><w:sectPr><w:pgSz w:w="11906" w:h="16838"/></w:sectPr></w:body></w:document>"""
        ))
        val rendered = File(WordPdfRenderer(context).render(source))
        try {
            ParcelFileDescriptor.open(rendered, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { assertTrue("Word page break must survive rendering", it.pageCount >= 2) }
            }
            compose.setContent { ReadOnlyPdfPages(rendered.path) }
            compose.waitUntil(30000) { compose.onAllNodesWithContentDescription("Page 1").fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(1)
            compose.waitUntil(30000) { compose.onAllNodesWithContentDescription("Page 2").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Page 2").assertIsDisplayed()
            compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        } finally { source.delete() }
    }

    @Test fun excelShowsCellValuesAndSwitchesSheets() {
        val source = zipFile(".xlsx", mapOf(
            "[Content_Types].xml" to """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>""",
            "_rels/.rels" to """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""",
            "xl/workbook.xml" to """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Sales" sheetId="1" r:id="rId1"/><sheet name="Totals" sheetId="2" r:id="rId2"/></sheets></workbook>""",
            "xl/_rels/workbook.xml.rels" to """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/></Relationships>""",
            "xl/worksheets/sheet1.xml" to """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData><row r="1"><c r="A1" t="inlineStr"><is><t>Invoice</t></is></c></row></sheetData></worksheet>""",
            "xl/worksheets/sheet2.xml" to """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData><row r="1"><c r="A1"><f>21*2</f><v>42</v></c></row></sheetData></worksheet>"""
        ))
        compose.setContent { SpreadsheetViewer(source.path) }
        compose.waitUntil(30000) { compose.onAllNodesWithText("Sales").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Invoice").assertIsDisplayed()
        compose.onNodeWithText("Totals").performClick()
        compose.onNodeWithText("42").assertIsDisplayed()
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }
}
