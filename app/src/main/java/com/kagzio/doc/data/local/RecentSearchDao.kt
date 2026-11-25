package com.kagzio.doc.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentSearchDao {

    @Query("SELECT * FROM recent_searches ORDER BY opened_at DESC LIMIT 20")
    fun observeRecentSearches(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(recentSearch: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE document_id = :documentId")
    suspend fun delete(documentId: Long)

    @Query("DELETE FROM recent_searches")
    suspend fun clearAll()
}
