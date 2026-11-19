package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.result.resultOf
import com.kagzio.doc.domain.model.Quad
import com.kagzio.doc.domain.repository.PageImageProcessor
import javax.inject.Inject
import kotlinx.coroutines.withContext

/** Perspective-warps the chosen quad of a capture into a new page image. */
class ProcessCaptureUseCase @Inject constructor(
    private val imageProcessor: PageImageProcessor,
    private val dispatchers: AppDispatchers,
) {
    suspend operator fun invoke(
        sourcePath: String,
        quad: Quad,
        outputPath: String,
    ): AppResult<String> = withContext(dispatchers.default) {
        resultOf {
            imageProcessor.warp(sourcePath, quad, outputPath)
            outputPath
        }
    }
}
