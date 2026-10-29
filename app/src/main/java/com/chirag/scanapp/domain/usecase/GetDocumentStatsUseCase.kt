package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.resultOf
import com.chirag.scanapp.domain.model.DocumentStats
import com.chirag.scanapp.domain.repository.DocumentRepository
import javax.inject.Inject

class GetDocumentStatsUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {
    suspend operator fun invoke(): AppResult<DocumentStats> = resultOf {
        documentRepository.getDocumentStats()
    }
}
