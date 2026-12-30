package com.kagzio.doc.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("UPDATE folders SET owner_user_id = :userId WHERE owner_user_id = ''")
    suspend fun adoptLegacyFolders(userId: String)

    @Query("SELECT * FROM folders ORDER BY last_updated_at DESC, created_at DESC, label ASC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY last_updated_at DESC, created_at DESC, label ASC")
    suspend fun getAllFolders(): List<FolderEntity>

    @androidx.room.Upsert
    suspend fun upsertUnchecked(folder: FolderEntity)

    @androidx.room.Transaction
    suspend fun upsert(folder: FolderEntity) {
        checkUniqueName(folder)
        upsertUnchecked(folder)
    }

    suspend fun checkUniqueName(folder: FolderEntity) {
        val key = com.kagzio.doc.core.util.FolderName.key(folder.label)
        require(key.isNotEmpty()) { "Enter a folder name." }
        // Existing duplicates remain untouched; only new names/identities are checked.
        val old = getFolder(folder.id)
        if (old?.ownerUserId == folder.ownerUserId &&
            com.kagzio.doc.core.util.FolderName.key(old.label) == key) return
        require(getAllFolders().none {
            it.id != folder.id && it.ownerUserId == folder.ownerUserId &&
                com.kagzio.doc.core.util.FolderName.key(it.label) == key
        }) { "A folder with this name already exists." }
    }

    @Query("UPDATE folders SET sync_revision=:revision, sync_fingerprint=:fingerprint WHERE sync_id=:syncId")
    suspend fun acknowledgeSync(syncId: String, revision: Long, fingerprint: String)

    @Query("UPDATE folders SET sync_id=:newId, sync_revision=0, sync_fingerprint=NULL WHERE sync_id=:oldId")
    suspend fun reassignSyncId(oldId: String, newId: String)

    @Query("UPDATE folders SET drive_file_id = :driveFileId WHERE id = :folderId")
    suspend fun updateDriveFileId(folderId: String, driveFileId: String): Int

    @Query("SELECT * FROM folders WHERE id = :folderId")
    suspend fun getFolder(folderId: String): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnchecked(folder: FolderEntity): Long

    @androidx.room.Transaction
    suspend fun insert(folder: FolderEntity): Long {
        checkUniqueName(folder)
        return insertUnchecked(folder)
    }

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun delete(folderId: String): Int

    @Query("UPDATE folders SET last_updated_at = :timestamp WHERE id = :folderId")
    suspend fun updateLastUpdatedAt(folderId: String, timestamp: Long): Int

    @Query("DELETE FROM folders WHERE owner_user_id = :owner AND is_seed = 1 AND id NOT IN (SELECT DISTINCT folder_id FROM documents WHERE folder_id IS NOT NULL)")
    suspend fun deleteEmptySeedFolders(owner: String): Int

    /** Null-out the folder_id on all documents that belong to the given folder (orphan them). */
    @Query("UPDATE documents SET folder_id = NULL WHERE folder_id = :folderId")
    suspend fun orphanDocumentsInFolder(folderId: String): Int
}

