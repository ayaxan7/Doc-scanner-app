package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.result.errorOrNull
import com.chirag.scanapp.core.result.getOrNull
import com.chirag.scanapp.domain.model.Quad
import com.chirag.scanapp.testing.FakePageImageProcessor
import com.chirag.scanapp.testing.TestDispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProcessCaptureUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val processor = FakePageImageProcessor()
    private val useCase = ProcessCaptureUseCase(processor, TestDispatchers(dispatcher))

    private val quad = Quad(
        tl = Quad.Point(0.1f, 0.1f),
        tr = Quad.Point(0.9f, 0.1f),
        br = Quad.Point(0.9f, 0.9f),
        bl = Quad.Point(0.1f, 0.9f),
    )

    @Test
    fun `warps into the requested output path`() = runTest(dispatcher) {
        useCase("/tmp/capture.jpg", quad, "/tmp/page-1.jpg")

        assertEquals(listOf("/tmp/page-1.jpg"), processor.warpedPaths)
    }

    @Test
    fun `returns the output path on success`() = runTest(dispatcher) {
        val outcome = useCase("/tmp/capture.jpg", quad, "/tmp/page-1.jpg")

        assertEquals("/tmp/page-1.jpg", outcome.getOrNull())
    }

    @Test
    fun `passes the chosen quad through`() = runTest(dispatcher) {
        var received: Quad? = null
        val spy = object : com.chirag.scanapp.domain.repository.PageImageProcessor {
            override fun imageSize(sourcePath: String) = null
            override fun detectQuad(sourcePath: String): Quad? = null
            override fun analyse(sourcePath: String) = null
            override fun warp(sourcePath: String, quad: Quad, outputPath: String) {
                received = quad
            }
            override fun rotate(sourcePath: String, degrees: Int, outputPath: String) = Unit
            override fun flipHorizontal(sourcePath: String, outputPath: String) = Unit
            override fun transform(sourcePath: String, degrees: Float, zoomScale: Float, outputPath: String) = Unit
            override fun burnTextSignature(
                sourcePath: String,
                text: String,
                normalizedX: Float,
                normalizedY: Float,
                scale: Float,
                degrees: Float,
                outputPath: String,
            ) = Unit
        }

        ProcessCaptureUseCase(spy, TestDispatchers(dispatcher))("/src.jpg", quad, "/out.jpg")

        assertEquals(quad, received)
    }

    @Test
    fun `warp failure is reported as a failure`() = runTest(dispatcher) {
        processor.failWarp = AppError.ImageProcessing

        val outcome = useCase("/tmp/capture.jpg", quad, "/tmp/page-1.jpg")

        assertSame(AppError.ImageProcessing, outcome.errorOrNull())
        assertTrue(outcome.getOrNull() == null)
        assertEquals(emptyList<String>(), processor.warpedPaths)
    }

    @Test
    fun `unexpected warp exceptions are wrapped`() = runTest(dispatcher) {
        processor.failWarp = IllegalStateException("bad quad")

        val outcome = useCase("/tmp/capture.jpg", quad, "/tmp/page-1.jpg")

        assertTrue(outcome.errorOrNull() is AppError.Unknown)
    }
}
