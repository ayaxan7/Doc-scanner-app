package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.resultOf
import com.chirag.scanapp.domain.model.DocumentAnalysis
import com.chirag.scanapp.domain.repository.DocumentRepository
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
