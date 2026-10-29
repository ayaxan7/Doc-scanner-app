package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.resultOf
import com.chirag.scanapp.core.time.Clock
import com.chirag.scanapp.core.util.DocumentFormatters
import com.chirag.scanapp.domain.repository.DocumentRepository
import com.chirag.scanapp.domain.repository.ScanSessionRepository
import javax.inject.Inject

/**
 * Persists the finished pages of the current scan session as one document and
 * then commits the session (dropping raw capture files).
 */
class SaveScanSessionUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
    private val scanSessionRepository: ScanSessionRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(pagePaths: List<String>): AppResult<Long> = resultOf {
        require(pagePaths.isNotEmpty()) { "Cannot save a scan session without pages" }
        val createdAt = clock.now()
        val documentId = documentRepository.saveDocument(
            title = DocumentFormatters.documentTitleFor(createdAt),
            createdAt = createdAt,
            pagePaths = pagePaths,
        )
        scanSessionRepository.commitSession()
        documentId
    }
}
