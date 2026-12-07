package com.kagzio.doc.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface SyncTombstoneDao {
    @Query("UPDATE sync_tombstones SET ownerUserId = :userId WHERE ownerUserId = ''")
    suspend fun adoptLegacy(userId: String)
    @Query("SELECT * FROM sync_tombstones ORDER BY id")
    suspend fun pending(): List<SyncTombstoneEntity>

    @Insert
    suspend fun insert(item: SyncTombstoneEntity)

    @Query("DELETE FROM sync_tombstones WHERE id=:id")
    suspend fun remove(id: Long)
}
