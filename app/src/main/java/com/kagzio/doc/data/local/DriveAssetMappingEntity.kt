package com.kagzio.doc.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert

@Entity(
    tableName = "drive_asset_mappings",
    indices = [
        Index(
            value = ["owner_user_id", "google_account_id", "entity_kind", "local_key"],
            unique = true,
        ),
    ],
)
data class DriveAssetMappingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "owner_user_id") val ownerUserId: String,
    @ColumnInfo(name = "google_account_id") val googleAccountId: String,
    @ColumnInfo(name = "entity_kind") val entityKind: String,
    @ColumnInfo(name = "local_key") val localKey: String,
    @ColumnInfo(name = "drive_file_id") val driveFileId: String,
    @ColumnInfo(name = "sha256") val sha256: String? = null,
    @ColumnInfo(name = "metadata_version", defaultValue = "1") val metadataVersion: Int = 1,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = 0L,
)

@Dao
interface DriveAssetMappingDao {
    @Query(
        "SELECT * FROM drive_asset_mappings WHERE owner_user_id = :owner AND google_account_id = :googleId AND entity_kind = :kind AND local_key = :localKey LIMIT 1",
    )
    suspend fun getMapping(
        owner: String,
        googleId: String,
        kind: String,
        localKey: String,
    ): DriveAssetMappingEntity?

    @Query(
        "SELECT * FROM drive_asset_mappings WHERE owner_user_id = :owner AND google_account_id = :googleId",
    )
    suspend fun getAllForAccount(owner: String, googleId: String): List<DriveAssetMappingEntity>

    @Query(
        "SELECT * FROM drive_asset_mappings WHERE owner_user_id = :owner AND google_account_id = :googleId AND entity_kind = :kind",
    )
    suspend fun getAllByKind(owner: String, googleId: String, kind: String): List<DriveAssetMappingEntity>

    @Upsert
    suspend fun upsert(mapping: DriveAssetMappingEntity)

    @Query(
        "DELETE FROM drive_asset_mappings WHERE owner_user_id = :owner AND google_account_id = :googleId AND entity_kind = :kind AND local_key = :localKey",
    )
    suspend fun deleteMapping(owner: String, googleId: String, kind: String, localKey: String)

    @Query(
        "DELETE FROM drive_asset_mappings WHERE owner_user_id = :owner AND google_account_id = :googleId AND local_key LIKE :prefix || '%'",
    )
    suspend fun deleteByPrefix(owner: String, googleId: String, prefix: String)
}
