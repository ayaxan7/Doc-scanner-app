package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.domain.repository.ScanSessionRepository
import javax.inject.Inject

/** File lifecycle of one scan session, from first capture to discard. */
class ScanSessionUseCase @Inject constructor(
    private val scanSessionRepository: ScanSessionRepository,
) {

    /** Destination file for the next raw camera capture. */
    fun newCaptureFile(): String = scanSessionRepository.newCaptureFile()

    /** Destination file for the next finished page, named by its 1-based index. */
    fun newPageFile(): String =
        scanSessionRepository.newWarpedPageFile(scanSessionRepository.pages().size + 1)

    /** Records a finished page and returns the updated session pages. */
    fun addPage(path: String): List<String> {
        scanSessionRepository.addPage(path)
        return scanSessionRepository.pages()
    }

    fun pages(): List<String> = scanSessionRepository.pages()

    fun hasPages(): Boolean = scanSessionRepository.pages().isNotEmpty()

    /** Deletes every file of the session. */
    suspend fun discard() = scanSessionRepository.discardSession()

    /** Commits the session: cleans up raw capture files and ends the session. */
    suspend fun commitSession() = scanSessionRepository.commitSession()
}
