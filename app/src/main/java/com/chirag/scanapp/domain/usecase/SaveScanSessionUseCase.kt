package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.resultOf
import com.chirag.scanapp.domain.repository.DocumentRepository
import com.chirag.scanapp.domain.repository.ScanSessionRepository
import javax.inject.Inject

/**
 * Commits the finished pages of the current scan session (caching them on disk) without
 * persisting a document record to Room. The document is written to Room only when the user
 * taps Save on the document screen.
 */
class SaveScanSessionUseCase @Inject constructor(
    private val scanSessionRepository: ScanSessionRepository,
) {
    suspend operator fun invoke(): AppResult<Unit> = resultOf {
        scanSessionRepository.commitSession()
    }
}
