package com.kagzio.doc.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "drive_accounts")
data class DriveAccountEntity(
    @PrimaryKey
    @ColumnInfo(name = "kagzio_user_id")
    val kagzioUserId: String,
    @ColumnInfo(name = "google_account_id")
    val googleAccountId: String,
    @ColumnInfo(name = "email")
    val email: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "photo_url")
    val photoUrl: String? = null,
    @ColumnInfo(name = "root_folder_id")
    val rootFolderId: String? = null,
    @ColumnInfo(name = "linked_at")
    val linkedAt: Long = 0L,
    @ColumnInfo(name = "last_sync_at")
    val lastSyncAt: Long = 0L,
    @ColumnInfo(name = "sync_error")
    val syncError: String? = null,
)

@Dao
interface DriveAccountDao {
    @Query("SELECT * FROM drive_accounts WHERE kagzio_user_id = :kagzioUserId LIMIT 1")
    fun observeAccount(kagzioUserId: String): Flow<DriveAccountEntity?>

    @Query("SELECT * FROM drive_accounts WHERE kagzio_user_id = :kagzioUserId LIMIT 1")
    suspend fun getAccount(kagzioUserId: String): DriveAccountEntity?

    @Upsert
    suspend fun upsert(account: DriveAccountEntity)

    @Query("UPDATE drive_accounts SET root_folder_id = :rootFolderId WHERE kagzio_user_id = :kagzioUserId")
    suspend fun updateRootFolderId(kagzioUserId: String, rootFolderId: String)

    @Query("UPDATE drive_accounts SET last_sync_at = :lastSyncAt, sync_error = NULL WHERE kagzio_user_id = :kagzioUserId")
    suspend fun markSynced(kagzioUserId: String, lastSyncAt: Long)

    @Query("UPDATE drive_accounts SET sync_error = :error WHERE kagzio_user_id = :kagzioUserId")
    suspend fun updateSyncError(kagzioUserId: String, error: String?)

    @Query("DELETE FROM drive_accounts WHERE kagzio_user_id = :kagzioUserId")
    suspend fun deleteAccount(kagzioUserId: String)
}
