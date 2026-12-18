package com.kagzio.doc.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "drive_pending_ops")
data class DrivePendingOpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "owner_user_id") val ownerUserId: String,
    @ColumnInfo(name = "google_account_id") val googleAccountId: String,
    @ColumnInfo(name = "op_type") val opType: String,
    @ColumnInfo(name = "entity_kind") val entityKind: String,
    @ColumnInfo(name = "local_key") val localKey: String,
    @ColumnInfo(name = "drive_file_id") val driveFileId: String? = null,
    @ColumnInfo(name = "payload_json") val payloadJson: String? = null,
    @ColumnInfo(name = "retry_count", defaultValue = "0") val retryCount: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface DrivePendingOpDao {
    @Query(
        "SELECT * FROM drive_pending_ops WHERE owner_user_id = :owner AND google_account_id = :googleId ORDER BY created_at ASC, id ASC",
    )
    suspend fun getPending(owner: String, googleId: String): List<DrivePendingOpEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(op: DrivePendingOpEntity): Long

    @Query("DELETE FROM drive_pending_ops WHERE id = :id")
    suspend fun remove(id: Long)

    @Query("UPDATE drive_pending_ops SET retry_count = retry_count + 1 WHERE id = :id")
    suspend fun incrementRetry(id: Long)

    @Query("UPDATE drive_pending_ops SET owner_user_id = :userId WHERE owner_user_id = ''")
    suspend fun adoptLegacy(userId: String)
}
