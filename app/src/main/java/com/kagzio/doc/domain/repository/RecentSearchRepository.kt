package com.kagzio.doc.domain.repository

import kotlinx.coroutines.flow.Flow

data class RecentSearch(
    val documentId: Long,
    val title: String,
    val openedAt: Long,
)

interface RecentSearchRepository {
    fun observeRecentSearches(): Flow<List<RecentSearch>>
    suspend fun recordSearchOpen(documentId: Long, title: String)
    suspend fun removeRecentSearch(documentId: Long)
    suspend fun clearAll()
}
