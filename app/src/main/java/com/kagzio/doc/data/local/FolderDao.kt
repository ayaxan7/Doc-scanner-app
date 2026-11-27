package com.kagzio.doc.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {

    @Query("SELECT * FROM folders ORDER BY label ASC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY label ASC")
    suspend fun getAllFolders(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :folderId")
    suspend fun getFolder(folderId: String): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: FolderEntity): Long

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun delete(folderId: String): Int

    @Query("UPDATE folders SET last_updated_at = :timestamp WHERE id = :folderId")
    suspend fun updateLastUpdatedAt(folderId: String, timestamp: Long): Int

    @Query("DELETE FROM folders WHERE is_seed = 1 AND id NOT IN (SELECT DISTINCT folder_id FROM documents WHERE folder_id IS NOT NULL)")
    suspend fun deleteEmptySeedFolders(): Int

    /** Null-out the folder_id on all documents that belong to the given folder (orphan them). */
    @Query("UPDATE documents SET folder_id = NULL WHERE folder_id = :folderId")
    suspend fun orphanDocumentsInFolder(folderId: String): Int
}

