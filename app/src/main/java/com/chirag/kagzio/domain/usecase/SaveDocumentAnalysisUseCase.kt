package com.chirag.kagzio.domain.usecase

import com.chirag.kagzio.core.result.AppResult
import com.chirag.kagzio.core.result.resultOf
import com.chirag.kagzio.domain.model.DocumentAnalysis
import com.chirag.kagzio.domain.repository.DocumentRepository
import javax.inject.Inject

/** Persists (or clears) the AI results for a document. */
class SaveDocumentAnalysisUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {

    suspend operator fun invoke(
        documentId: Long,
        analysis: DocumentAnalysis?,
    ): AppResult<Unit> = resultOf {
        documentRepository.updateAnalysis(documentId, analysis)
    }
}
