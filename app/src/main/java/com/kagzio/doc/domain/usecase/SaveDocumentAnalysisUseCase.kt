package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.result.resultOf
import com.kagzio.doc.domain.model.DocumentAnalysis
import com.kagzio.doc.domain.repository.DocumentRepository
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
