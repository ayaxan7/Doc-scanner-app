package com.kagzio.doc.data.repository

import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.data.local.RecentSearchDao
import com.kagzio.doc.data.local.RecentSearchEntity
import com.kagzio.doc.domain.repository.RecentSearch
import com.kagzio.doc.domain.repository.RecentSearchRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecentSearchRepositoryImpl @Inject constructor(
    private val recentSearchDao: RecentSearchDao,
    private val dispatchers: AppDispatchers,
) : RecentSearchRepository {

    override fun observeRecentSearches(): Flow<List<RecentSearch>> =
        recentSearchDao.observeRecentSearches()
            .map { list ->
                list.map { RecentSearch(it.documentId, it.title, it.openedAt) }
            }
            .flowOn(dispatchers.io)

    override suspend fun recordSearchOpen(documentId: Long, title: String) {
        withContext(dispatchers.io) {
            recentSearchDao.insertOrUpdate(
                RecentSearchEntity(
                    documentId = documentId,
                    title = title,
                    openedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    override suspend fun removeRecentSearch(documentId: Long) {
        withContext(dispatchers.io) {
            recentSearchDao.delete(documentId)
        }
    }

    override suspend fun clearAll() {
        withContext(dispatchers.io) {
            recentSearchDao.clearAll()
        }
    }
}
