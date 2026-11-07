package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.resultOf
import com.chirag.scanapp.domain.repository.PageImageProcessor
import javax.inject.Inject
import kotlinx.coroutines.withContext

/** Burns a text signature onto [sourcePath] at normalized coordinates and writes to [outputPath]. */
class AddTextSignatureUseCase @Inject constructor(
    private val imageProcessor: PageImageProcessor,
    private val dispatchers: AppDispatchers,
) {
    suspend operator fun invoke(
        sourcePath: String,
        text: String,
        normalizedX: Float,
        normalizedY: Float,
        scale: Float,
        degrees: Float,
        outputPath: String,
    ): AppResult<String> = withContext(dispatchers.default) {
        resultOf {
            imageProcessor.burnTextSignature(
                sourcePath,
                text,
                normalizedX,
                normalizedY,
                scale,
                degrees,
                outputPath,
            )
            outputPath
        }
    }

    suspend fun burnImage(
        sourcePath: String,
        imagePath: String,
        normalizedX: Float,
        normalizedY: Float,
        scale: Float,
        degrees: Float,
        outputPath: String,
    ): AppResult<String> = withContext(dispatchers.default) {
        resultOf {
            imageProcessor.burnImageSignature(
                sourcePath,
                imagePath,
                normalizedX,
                normalizedY,
                scale,
                degrees,
                outputPath,
            )
            outputPath
        }
    }
}

