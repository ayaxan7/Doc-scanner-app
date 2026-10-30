package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.result.errorOrNull
import com.chirag.scanapp.core.result.getOrNull
import com.chirag.scanapp.domain.model.AnalysisInput
import com.chirag.scanapp.domain.model.DocumentAnalysis
import com.chirag.scanapp.testing.FakeDocumentAnalyzer
import com.chirag.scanapp.testing.FakeOcrEngine
import com.chirag.scanapp.testing.TestDispatchers
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyseDocumentUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val dispatchers = TestDispatchers(dispatcher)

    private val pages = listOf("/tmp/page-1.jpg", "/tmp/page-2.jpg")

    private val longOcrText = "Invoice number 4471 dated 14 October 2026 for " +
        "Acme Corp. Total amount due one hundred and twenty pounds."

    private fun useCase(
        ocr: FakeOcrEngine = FakeOcrEngine(longOcrText),
        analyzer: FakeDocumentAnalyzer = FakeDocumentAnalyzer(),
    ) = AnalyseDocumentUseCase(ocr, analyzer, dispatchers)

    @Test
    fun `sends the ocr text to the ai when it is long enough`() = runTest(dispatcher) {
        val analyzer = FakeDocumentAnalyzer()
        useCase(analyzer = analyzer).invoke(pages)

        assertEquals(1, analyzer.inputs.size)
        val input = analyzer.inputs.single() as AnalysisInput.Text
        // Two pages, each returning the same canned text, joined by a blank line.
        assertEquals("$longOcrText\n\n$longOcrText", input.text)
    }

    @Test
    fun `runs ocr once per page and joins with a blank line`() = runTest(dispatcher) {
        val ocr = FakeOcrEngine("page text")
        useCase(ocr = ocr).invoke(pages)

        assertEquals(2, ocr.calls)
        assertEquals(pages, ocr.paths)
    }

    @Test
    fun `falls back to the images when ocr returns almost nothing`() = runTest(dispatcher) {
        val analyzer = FakeDocumentAnalyzer()
        useCase(ocr = FakeOcrEngine("hi"), analyzer = analyzer).invoke(pages)

        assertEquals(listOf(AnalysisInput.Images(pages)), analyzer.inputs)
    }

    @Test
    fun `falls back to the images when ocr returns whitespace only`() = runTest(dispatcher) {
        val analyzer = FakeDocumentAnalyzer()
        useCase(ocr = FakeOcrEngine("   \n\t "), analyzer = analyzer).invoke(pages)

        assertEquals(listOf(AnalysisInput.Images(pages)), analyzer.inputs)
    }

    @Test
    fun `falls back to the images when ocr throws`() = runTest(dispatcher) {
        val analyzer = FakeDocumentAnalyzer()
        useCase(
            ocr = FakeOcrEngine(failure = IOException("model missing")),
            analyzer = analyzer,
        ).invoke(pages)

        assertEquals(listOf(AnalysisInput.Images(pages)), analyzer.inputs)
    }

    @Test
    fun `caps the vision fallback at three pages`() = runTest(dispatcher) {
        val manyPages = listOf("a", "b", "c", "d", "e")
        val analyzer = FakeDocumentAnalyzer()
        useCase(ocr = FakeOcrEngine(""), analyzer = analyzer).invoke(manyPages)

        assertEquals(listOf(AnalysisInput.Images(listOf("a", "b", "c"))), analyzer.inputs)
    }

    @Test
    fun `returns the analysis on success`() = runTest(dispatcher) {
        val analysis = DocumentAnalysis.create("Title", "Summary", listOf("a"), listOf("t"))
        val result = useCase(analyzer = FakeDocumentAnalyzer(analysis)).invoke(pages)

        assertEquals(analysis, result.getOrNull())
    }

    @Test
    fun `an empty page list is a failure`() = runTest(dispatcher) {
        val result = useCase().invoke(emptyList())

        assertTrue(result.errorOrNull() != null)
    }

    @Test
    fun `an analyzer failure surfaces as a failure`() = runTest(dispatcher) {
        val result = useCase(
            analyzer = FakeDocumentAnalyzer(failure = AppError.Network),
        ).invoke(pages)

        assertSame(AppError.Network, result.errorOrNull())
    }

    @Test
    fun `ocr is never called when there are no pages`() = runTest(dispatcher) {
        val ocr = FakeOcrEngine(longOcrText)
        useCase(ocr = ocr).invoke(emptyList())

        assertEquals(0, ocr.calls)
    }
}
