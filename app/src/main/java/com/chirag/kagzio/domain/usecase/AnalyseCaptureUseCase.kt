package com.chirag.kagzio.domain.usecase

import com.chirag.kagzio.core.dispatchers.AppDispatchers
import com.chirag.kagzio.core.error.AppError
import com.chirag.kagzio.core.result.AppResult
import com.chirag.kagzio.core.result.resultOf
import com.chirag.kagzio.domain.model.AnalysedCapture
import com.chirag.kagzio.domain.repository.PageImageProcessor
import javax.inject.Inject
import kotlinx.coroutines.withContext

/** Reads a raw capture's size and best-effort document quad off the main thread. */
class AnalyseCaptureUseCase @Inject constructor(
    private val imageProcessor: PageImageProcessor,
    private val dispatchers: AppDispatchers,
) {
    suspend operator fun invoke(sourcePath: String): AppResult<AnalysedCapture> =
        withContext(dispatchers.default) {
            resultOf {
                imageProcessor.analyse(sourcePath)
                    ?: throw AppError.ImageProcessing
            }
        }
}
