package com.kagzio.doc.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val label: String,
    @ColumnInfo(name = "description", defaultValue = "''")
    val description: String = "",
    @ColumnInfo(name = "color", defaultValue = "0")
    val color: Long = 0xFF1E40AF,
    @ColumnInfo(name = "is_seed", defaultValue = "1")
    val isSeed: Boolean = true,
    @ColumnInfo(name = "created_at", defaultValue = "0")
    val createdAt: Long = 0,
    @ColumnInfo(name = "last_updated_at", defaultValue = "0")
    val lastUpdatedAt: Long = 0,
    @ColumnInfo(name = "sync_id", defaultValue = "''") val syncId: String = java.util.UUID.randomUUID().toString(),
    @ColumnInfo(name = "sync_revision", defaultValue = "0") val syncRevision: Long = 0,
    @ColumnInfo(name = "sync_fingerprint") val syncFingerprint: String? = null,
    @ColumnInfo(name = "owner_user_id", defaultValue = "") val ownerUserId: String = "",
    @ColumnInfo(name = "drive_file_id") val driveFileId: String? = null,
    @ColumnInfo(name = "drive_metadata_version", defaultValue = "1") val driveMetadataVersion: Int = 1,
)
