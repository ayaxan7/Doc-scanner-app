package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.result.resultOf
import com.kagzio.doc.domain.model.DocumentStats
import com.kagzio.doc.domain.repository.DocumentRepository
import javax.inject.Inject

class GetDocumentStatsUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {
    suspend operator fun invoke(): AppResult<DocumentStats> = resultOf {
        documentRepository.getDocumentStats()
    }
}
