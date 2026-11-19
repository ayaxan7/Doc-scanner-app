package com.chirag.kagzio.domain.usecase

import com.chirag.kagzio.core.dispatchers.AppDispatchers
import com.chirag.kagzio.core.result.AppResult
import com.chirag.kagzio.core.result.resultOf
import com.chirag.kagzio.domain.repository.PageImageProcessor
import javax.inject.Inject
import kotlinx.coroutines.withContext


/** Applies rotation by [degrees] and scaling by [zoomScale] to [sourcePath] and writes to [outputPath]. */
class TransformPageUseCase @Inject constructor(
    private val imageProcessor: PageImageProcessor,
    private val dispatchers: AppDispatchers,
) {
    suspend operator fun invoke(
        sourcePath: String,
        degrees: Float,
        zoomScale: Float,
        outputPath: String,
    ): AppResult<String> = withContext(dispatchers.default) {
        resultOf {
            imageProcessor.transform(sourcePath, degrees, zoomScale, outputPath)
            outputPath
        }
    }
}

