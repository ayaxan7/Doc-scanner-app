package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.resultOf
import com.chirag.scanapp.domain.model.AnalysisInput
import com.chirag.scanapp.domain.model.DocumentAnalysis
import com.chirag.scanapp.domain.repository.DocumentAnalyzer
import com.chirag.scanapp.domain.repository.OcrEngine
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext

/**
 * Reads the scan with on-device OCR first and only falls back to sending the
 * page images to the AI when OCR produced too little text to summarise.
 */
class AnalyseDocumentUseCase @Inject constructor(
    private val ocrEngine: OcrEngine,
    private val documentAnalyzer: DocumentAnalyzer,
    private val dispatchers: AppDispatchers,
) {

    suspend operator fun invoke(pagePaths: List<String>): AppResult<DocumentAnalysis> =
        withContext(dispatchers.io) {
            resultOf {
                require(pagePaths.isNotEmpty()) { "Cannot analyse a document without pages" }
                val input = documentInput(pagePaths)
                documentAnalyzer.analyse(input)
            }
        }

    private suspend fun documentInput(pagePaths: List<String>): AnalysisInput {
        val ocrText = ocrTextOrEmpty(pagePaths)
        val usableOcr = ocrText.length >= MIN_OCR_CHARS &&
            ocrText.count { it.isWhitespace() } >= MIN_OCR_WORDS
        return if (usableOcr) {
            AnalysisInput.Text(ocrText)
        } else {
            AnalysisInput.Images(pagePaths.take(MAX_IMAGE_PAGES))
        }
    }

    /** OCR is best-effort: any failure quietly drops through to image analysis. */
    private suspend fun ocrTextOrEmpty(pagePaths: List<String>): String = try {
        val texts = mutableListOf<String>()
        for (path in pagePaths) {
            texts += ocrEngine.extractText(path)
        }
        texts.joinToString(separator = "\n\n").trim()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (@Suppress("SwallowedException") throwable: Throwable) {
        ""
    }

    private companion object {
        /** Below this the OCR result is treated as "no text found". */
        const val MIN_OCR_CHARS = 40

        /** Guards against a few stray characters counting as a document. */
        const val MIN_OCR_WORDS = 6

        /** Keeps the vision fallback payload bounded. */
        const val MAX_IMAGE_PAGES = 3
    }
}
