package com.chirag.kagzio.domain.usecase

import com.chirag.kagzio.core.result.AppResult
import com.chirag.kagzio.core.result.resultOf
import com.chirag.kagzio.domain.model.DocumentStats
import com.chirag.kagzio.domain.repository.DocumentRepository
import javax.inject.Inject

class GetDocumentStatsUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {
    suspend operator fun invoke(): AppResult<DocumentStats> = resultOf {
        documentRepository.getDocumentStats()
    }
}
