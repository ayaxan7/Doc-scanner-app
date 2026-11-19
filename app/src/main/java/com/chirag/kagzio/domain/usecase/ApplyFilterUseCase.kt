package com.chirag.kagzio.domain.usecase

import com.chirag.kagzio.core.dispatchers.AppDispatchers
import com.chirag.kagzio.core.result.AppResult
import com.chirag.kagzio.core.result.resultOf
import com.chirag.kagzio.domain.model.PageFilter
import com.chirag.kagzio.domain.repository.PageImageProcessor
import javax.inject.Inject
import kotlinx.coroutines.withContext

/** Applies an image [filter] to [sourcePath] and writes the result to [outputPath]. */
class ApplyFilterUseCase @Inject constructor(
    private val imageProcessor: PageImageProcessor,
    private val dispatchers: AppDispatchers,
) {
    suspend operator fun invoke(
        sourcePath: String,
        filter: PageFilter,
        outputPath: String,
    ): AppResult<String> = withContext(dispatchers.default) {
        resultOf {
            imageProcessor.applyFilter(sourcePath, filter, outputPath)
            outputPath
        }
    }
}

