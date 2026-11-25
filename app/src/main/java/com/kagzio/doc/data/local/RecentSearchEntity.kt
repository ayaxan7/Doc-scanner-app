package com.kagzio.doc.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey
    @ColumnInfo(name = "document_id")
    val documentId: Long,
    val title: String,
    @ColumnInfo(name = "opened_at")
    val openedAt: Long,
)
