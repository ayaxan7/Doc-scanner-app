package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.result.resultOf
import com.kagzio.doc.domain.repository.ScanSessionRepository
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
