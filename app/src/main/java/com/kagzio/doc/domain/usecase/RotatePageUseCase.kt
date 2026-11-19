package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.result.resultOf
import com.kagzio.doc.domain.repository.PageImageProcessor
import javax.inject.Inject
import kotlinx.coroutines.withContext

/** Rotates a page image by [degrees] clockwise and writes it to [outputPath]. */
class RotatePageUseCase @Inject constructor(
    private val imageProcessor: PageImageProcessor,
    private val dispatchers: AppDispatchers,
) {
    suspend operator fun invoke(
        sourcePath: String,
        degrees: Int,
        outputPath: String,
    ): AppResult<String> = withContext(dispatchers.default) {
        resultOf {
            imageProcessor.rotate(sourcePath, degrees, outputPath)
            outputPath
        }
    }
}
