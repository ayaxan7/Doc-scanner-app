package com.kagzio.doc.domain.repository

import com.kagzio.doc.domain.model.TrashDocument
import kotlinx.coroutines.flow.Flow

interface TrashRepository {

    fun observeTrashedDocuments(): Flow<List<TrashDocument>>

    /** Restores a trashed document back to its original folder (or uncategorized if folder was deleted). */
    suspend fun restoreDocument(trashId: Long)

    /** Permanently deletes a trashed document and removes its files from app storage. */
    suspend fun permanentlyDeleteDocument(trashId: Long)

    /** Purges all trashed documents older than 30 days relative to [nowMillis]. Returns purged count. */
    suspend fun purgeExpiredDocuments(nowMillis: Long): Int
}
