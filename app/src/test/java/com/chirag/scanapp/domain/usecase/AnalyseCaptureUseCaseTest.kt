package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.result.errorOrNull
import com.chirag.scanapp.core.result.getOrNull
import com.chirag.scanapp.domain.model.AnalysedCapture
import com.chirag.scanapp.domain.model.ImageSize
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
class AnalyseCaptureUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val processor = FakePageImageProcessor()
    private val useCase = AnalyseCaptureUseCase(processor, TestDispatchers(dispatcher))

    @Test
    fun `returns the analysis produced by the processor`() = runTest(dispatcher) {
        val quad = Quad.fullFrame(1f, 1f)
        processor.analyseResult = AnalysedCapture(ImageSize(640, 480), quad)

        val outcome = useCase("/tmp/capture.jpg")

        val analysed = outcome.getOrNull()
        assertEquals(ImageSize(640, 480), analysed?.imageSize)
        assertEquals(quad, analysed?.quad)
    }

    @Test
    fun `forwards the source path`() = runTest(dispatcher) {
        useCase("/tmp/capture-7.jpg")

        assertEquals(listOf("/tmp/capture-7.jpg"), processor.analysedPaths)
    }

    @Test
    fun `null analysis becomes an image processing failure`() = runTest(dispatcher) {
        processor.analyseResult = null

        assertSame(AppError.ImageProcessing, useCase("/tmp/missing.jpg").errorOrNull())
    }

    @Test
    fun `processor exceptions become unknown failures`() = runTest(dispatcher) {
        processor.analyseResult = null
        val exploding = object : com.chirag.scanapp.domain.repository.PageImageProcessor {
            override fun imageSize(sourcePath: String) = ImageSize(1, 1)
            override fun detectQuad(sourcePath: String): Quad? = null
            override fun analyse(sourcePath: String): AnalysedCapture? =
                throw IllegalStateException("decoder died")

            override fun warp(sourcePath: String, quad: Quad, outputPath: String) = Unit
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

        val outcome = AnalyseCaptureUseCase(exploding, TestDispatchers(dispatcher))("/x.jpg")

        val error = outcome.errorOrNull()
        assertTrue(error is AppError.Unknown)
        assertEquals("decoder died", error?.message)
    }

    @Test
    fun `a null quad is a successful analysis`() = runTest(dispatcher) {
        processor.analyseResult = AnalysedCapture(ImageSize(100, 100), null)

        val outcome = useCase("/tmp/capture.jpg")

        assertEquals(null, outcome.getOrNull()?.quad)
        assertTrue(outcome.getOrNull()?.imageSize == ImageSize(100, 100))
    }
}
