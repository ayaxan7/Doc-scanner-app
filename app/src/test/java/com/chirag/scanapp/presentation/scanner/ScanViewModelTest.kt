package com.chirag.scanapp.presentation.scanner

import app.cash.turbine.test
import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.domain.usecase.AnalyseCaptureUseCase
import com.chirag.scanapp.domain.usecase.ProcessCaptureUseCase
import com.chirag.scanapp.domain.usecase.SaveScanSessionUseCase
import com.chirag.scanapp.domain.usecase.ScanSessionUseCase
import com.chirag.scanapp.testing.FakeClock
import com.chirag.scanapp.testing.FakeDocumentRepository
import com.chirag.scanapp.testing.FakePageImageProcessor
import com.chirag.scanapp.testing.FakeScanSessionRepository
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

@OptIn(ExperimentalCoroutinesApi::class)
class ScanViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private val session = FakeScanSessionRepository()
    private val documents = FakeDocumentRepository()
    private val processor = FakePageImageProcessor()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): ScanViewModel = ScanViewModel(
        scanSession = ScanSessionUseCase(session),
        saveScanSession = SaveScanSessionUseCase(documents, session, FakeClock()),
        analyseCaptureUseCase = AnalyseCaptureUseCase(processor, testDispatchers()),
        processCaptureUseCase = ProcessCaptureUseCase(processor, testDispatchers()),
    )

    private fun testDispatchers() = com.chirag.scanapp.testing.TestDispatchers(dispatcher)

    @Test
    fun `capture file comes from the session repository`() {
        val viewModel = createViewModel()

        assertEquals("/tmp/capture-0.jpg", viewModel.newCaptureFile())
    }

    @Test
    fun `page file numbering follows the recorded pages`() {
        val viewModel = createViewModel()

        assertEquals("/tmp/page-1.jpg", viewModel.newPageFile())

        viewModel.onPageCropped("/tmp/page-1.jpg")
        assertEquals("/tmp/page-2.jpg", viewModel.newPageFile())
    }

    @Test
    fun `onPageCropped records the page in the ui state`() {
        val viewModel = createViewModel()

        viewModel.onPageCropped("/tmp/page-1.jpg")
        viewModel.onPageCropped("/tmp/page-2.jpg")

        assertEquals(
            listOf("/tmp/page-1.jpg", "/tmp/page-2.jpg"),
            viewModel.uiState.value.pages,
        )
    }

    @Test
    fun `saving without pages is a no-op`() = runTest(dispatcher) {
        val viewModel = createViewModel()

        viewModel.events.test {
            viewModel.saveSession()
            advanceUntilIdle()

            expectNoEvents()
            assertEquals(0, documents.savedPagePaths?.size ?: 0)
            assertEquals(0, session.committedCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a successful save emits Saved with the document id and resets the session`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        viewModel.onPageCropped("/tmp/page-1.jpg")

        viewModel.events.test {
            viewModel.saveSession()
            advanceUntilIdle()

            assertEquals(ScannerEvent.Saved(7L), awaitItem())
            assertEquals(emptyList<String>(), viewModel.uiState.value.pages)
            assertEquals(1, session.committedCount)
            assertEquals(listOf("/tmp/page-1.jpg"), documents.savedPagePaths)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a failed save reports the error and keeps the pages`() = runTest(dispatcher) {
        documents.failSave = AppError.Storage
        val viewModel = createViewModel()
        viewModel.onPageCropped("/tmp/page-1.jpg")

        viewModel.events.test {
            viewModel.saveSession()
            advanceUntilIdle()

            val event = awaitItem()
            assertTrue(event is ScannerEvent.Failed)
            assertEquals(
                "A storage error occurred",
                (event as ScannerEvent.Failed).message.literalOrNull(),
            )
            assertEquals(listOf("/tmp/page-1.jpg"), viewModel.uiState.value.pages)
            assertEquals(0, session.committedCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `resetSession clears the pages and discards the files`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        viewModel.onPageCropped("/tmp/page-1.jpg")

        viewModel.resetSession()
        advanceUntilIdle()

        assertEquals(emptyList<String>(), viewModel.uiState.value.pages)
        assertEquals(1, session.discardedCount)
        assertFalse(viewModel.uiState.value.isFlashOn)
    }

    @Test
    fun `flash state toggles`() {
        val viewModel = createViewModel()

        assertFalse(viewModel.uiState.value.isFlashOn)
        viewModel.toggleFlash()
        assertTrue(viewModel.uiState.value.isFlashOn)
        viewModel.toggleFlash()
        assertFalse(viewModel.uiState.value.isFlashOn)
    }

    @Test
    fun `initial state carries no pages`() {
        val state = createViewModel().uiState.value

        assertEquals(emptyList<String>(), state.pages)
        assertNotNull(state)
    }
}
