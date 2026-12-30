package com.kagzio.doc.presentation.scanner

import app.cash.turbine.test
import com.kagzio.doc.domain.usecase.AnalyseCaptureUseCase
import com.kagzio.doc.domain.usecase.ProcessCaptureUseCase
import com.kagzio.doc.domain.usecase.ScanSessionUseCase
import com.kagzio.doc.testing.FakeDocumentRepository
import com.kagzio.doc.testing.FakePageImageProcessor
import com.kagzio.doc.testing.FakeScanSessionRepository
import kotlinx.coroutines.flow.first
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

    private fun createViewModel(
        pendingScanPages: PendingScanPagesHolder? = null,
    ): ScanViewModel = ScanViewModel(
        scanSession = ScanSessionUseCase(session),
        analyseCaptureUseCase = AnalyseCaptureUseCase(processor, testDispatchers()),
        processCaptureUseCase = ProcessCaptureUseCase(processor, testDispatchers()),
        pendingScanPages = pendingScanPages,
    )

    private fun testDispatchers() = com.kagzio.doc.testing.TestDispatchers(dispatcher)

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

            assertEquals(
                ScannerEvent.Saved(existingDocumentId = null, pagePaths = listOf("/tmp/page-1.jpg")),
                awaitItem(),
            )
            assertEquals(emptyList<String>(), viewModel.uiState.value.pages)
            assertEquals(1, session.committedCount)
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
    fun `saveSession keeps appendToDocumentId for DocumentScreen when appending`() = runTest(dispatcher) {
        val pendingScanPages = PendingScanPagesHolder()
        pendingScanPages.appendToDocumentId.value = 42L
        val viewModel = createViewModel(pendingScanPages)
        viewModel.onPageCaptured("/tmp/page-1.jpg")
        viewModel.onPageCaptured("/tmp/page-2.jpg")

        viewModel.events.test {
            viewModel.saveSession()
            advanceUntilIdle()

            assertEquals(
                ScannerEvent.Saved(
                    existingDocumentId = 42L,
                    pagePaths = listOf("/tmp/page-1.jpg", "/tmp/page-2.jpg"),
                ),
                awaitItem(),
            )
            assertEquals(42L, pendingScanPages.appendToDocumentId.value)
            assertEquals(listOf("/tmp/page-1.jpg", "/tmp/page-2.jpg"), pendingScanPages.paths.value)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `initial state carries no pages`() {
        val state = createViewModel().uiState.value

        assertEquals(emptyList<String>(), state.pages)
        assertNotNull(state)
    }
    @Test
    fun `retaking seventh page inserts replacements and preserves later pages and crops`() = runTest(dispatcher) {
        val vm = createViewModel()
        val original = (1..10).map { "/tmp/original-$it.jpg" }
        original.forEach(vm::onPageCaptured)
        vm.openReview()
        vm.prepareCrop(original[7])
        val adjusted = com.kagzio.doc.domain.model.Quad.fullFrame(.8f, .9f)
        vm.updateCrop(original[7], adjusted)
        vm.selectReviewPage(6)
        vm.startRetake(original[6])
        val replacements = listOf("/tmp/new-a.jpg", "/tmp/new-b.jpg", "/tmp/new-c.jpg")
        replacements.forEach(vm::onPageCaptured)
        assertEquals(original, vm.uiState.value.pages)
        assertEquals(replacements, vm.uiState.value.cameraPages)
        vm.openReview()
        assertEquals(original.take(6) + replacements + original.drop(7), vm.uiState.value.pages)
        assertEquals(adjusted, vm.uiState.value.crops[original[7]]?.quad)
        assertEquals(6, vm.uiState.value.reviewIndex)
        assertTrue(vm.uiState.value.reviewing)
        assertEquals(null, vm.uiState.value.retakeTarget)
    }

    @Test
    fun `cancel retake keeps original page and crop selections`() = runTest(dispatcher) {
        val vm = createViewModel()
        vm.onPageCaptured("/tmp/original.jpg")
        vm.openReview()
        vm.prepareCrop("/tmp/original.jpg")
        val before = vm.uiState.value.crops
        vm.startRetake("/tmp/original.jpg")
        vm.onPageCaptured("/tmp/replacement.jpg")
        vm.cancelRetake()
        advanceUntilIdle()
        assertEquals(listOf("/tmp/original.jpg"), vm.uiState.value.pages)
        assertEquals(before, vm.uiState.value.crops)
        assertTrue(vm.uiState.value.reviewing)
        assertTrue(vm.uiState.value.retakePages.isEmpty())
    }

    @Test
    fun `deleting final review page returns to camera`() {
        val vm = createViewModel()
        vm.onPageCaptured("/tmp/a.jpg")
        vm.openReview()
        vm.removeCapturedPage("/tmp/a.jpg")
        assertFalse(vm.uiState.value.reviewing)
        assertTrue(vm.uiState.value.pages.isEmpty())
    }

    @Test
    fun `continue crops every page once and only publishes finished pages for append`() = runTest(dispatcher) {
        val pending = PendingScanPagesHolder().apply { appendToDocumentId.value = 42L }
        val vm = createViewModel(pending)
        vm.onPageCaptured("/tmp/a.jpg")
        vm.onPageCaptured("/tmp/b.jpg")
        vm.openReview()
        vm.prepareCrop("/tmp/a.jpg")
        val adjusted = com.kagzio.doc.domain.model.Quad.fullFrame(.7f, .8f)
        vm.updateCrop("/tmp/a.jpg", adjusted)
        vm.prepareCrop("/tmp/a.jpg")
        assertEquals(adjusted, vm.uiState.value.crops["/tmp/a.jpg"]?.quad)
        vm.events.test {
            vm.applyAllCrops()
            vm.applyAllCrops() // Repeated taps cannot submit twice.
            advanceUntilIdle()
            val event = awaitItem() as ScannerEvent.Saved
            assertEquals(42L, event.existingDocumentId)
            assertEquals(2, event.pagePaths.size)
            assertEquals(processor.warpedPaths, event.pagePaths)
            assertEquals(event.pagePaths, pending.paths.value)
            assertEquals(listOf("/tmp/a.jpg", "/tmp/b.jpg"), processor.analysedPaths)
            assertEquals(1, session.committedCount)
            expectNoEvents()
        }
    }

    @Test
    fun `crop failure preserves batch and publishes no append pages`() = runTest(dispatcher) {
        val pending = PendingScanPagesHolder().apply { appendToDocumentId.value = 42L }
        val vm = createViewModel(pending)
        vm.onPageCaptured("/tmp/a.jpg")
        vm.openReview()
        processor.failWarp = IllegalStateException("bad page")
        vm.events.test {
            vm.applyAllCrops()
            advanceUntilIdle()
            vm.uiState.first { !it.processing }
            assertEquals(listOf("/tmp/a.jpg"), vm.uiState.value.pages)
            assertFalse(vm.uiState.value.processing)
            assertNotNull(vm.uiState.value.error)
            assertTrue(pending.paths.value.isEmpty())
            assertEquals(0, session.committedCount)
            expectNoEvents()
        }
    }

    @Test
    fun `confirmed discard clears only pending batch and append destination`() = runTest(dispatcher) {
        val pending = PendingScanPagesHolder().apply { appendToDocumentId.value = 42L }
        val vm = createViewModel(pending)
        vm.onPageCaptured("/tmp/new-page.jpg")
        var exited = false
        vm.discardBatch { exited = true }
        advanceUntilIdle()
        assertTrue(exited)
        assertTrue(vm.uiState.value.pages.isEmpty())
        assertTrue(pending.paths.value.isEmpty())
        assertEquals(null, pending.appendToDocumentId.value)
        assertEquals(1, session.discardedCount)
        assertEquals(0, session.committedCount)
    }

}
