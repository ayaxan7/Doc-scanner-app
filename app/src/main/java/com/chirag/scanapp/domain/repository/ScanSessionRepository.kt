package com.chirag.scanapp.domain.repository

/**
 * Owns the on-disk lifecycle of a single scan session: capture files, warped
 * page files and their clean-up. Pure file bookkeeping — no UI state.
 */
interface ScanSessionRepository {

    /** Absolute path of a fresh file for the raw camera capture. */
    fun newCaptureFile(): String

    /** Absolute path of a fresh file for a warped page, named by [pageIndex] (1-based). */
    fun newWarpedPageFile(pageIndex: Int): String

    /** Records a finished page so it survives session commits. */
    fun addPage(path: String)

    /** Page paths recorded so far, in capture order. */
    fun pages(): List<String>

    /** Keeps the pages, deletes raw capture files and ends the session. */
    suspend fun commitSession()

    /** Deletes every file of the current session and ends it. */
    suspend fun discardSession()
}
