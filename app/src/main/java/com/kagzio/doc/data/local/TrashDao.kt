package com.kagzio.doc.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrashDao {
    @Query("UPDATE trash_documents SET owner_user_id = :userId WHERE owner_user_id = ''")
    suspend fun adoptLegacyTrash(userId: String)

    @Query("SELECT * FROM trash_documents ORDER BY deleted_at DESC")
    fun observeAll(): Flow<List<TrashDocumentEntity>>

    @Query("SELECT * FROM trash_documents ORDER BY deleted_at DESC")
    suspend fun getAll(): List<TrashDocumentEntity>

    @Query("SELECT * FROM trash_documents WHERE id = :trashId")
    suspend fun getById(trashId: Long): TrashDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TrashDocumentEntity): Long

    @Query("DELETE FROM trash_documents WHERE id = :trashId")
    suspend fun deleteById(trashId: Long): Int

    @Query("SELECT * FROM trash_documents WHERE deleted_at <= :cutoffMillis")
    suspend fun getExpired(cutoffMillis: Long): List<TrashDocumentEntity>

    @Query("DELETE FROM trash_documents WHERE deleted_at <= :cutoffMillis")
    suspend fun deleteExpired(cutoffMillis: Long): Int
}
