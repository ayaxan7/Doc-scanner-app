package com.kagzio.doc.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sync_tombstones")
data class SyncTombstoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val syncId: String,
    val ownerUserId: String = "",
)
