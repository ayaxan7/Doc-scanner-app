package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.core.error.AppError
import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.result.resultOf
import com.kagzio.doc.domain.model.AnalysedCapture
import com.kagzio.doc.domain.repository.PageImageProcessor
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
