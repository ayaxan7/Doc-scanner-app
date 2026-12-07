package com.kagzio.doc.data.mapper

import com.kagzio.doc.data.local.FolderEntity
import com.kagzio.doc.domain.model.Folder

fun FolderEntity.toDomain(): Folder {
    val safeColor = if (color == 0L) {
        0xFF1E40AFL
    } else if ((color and 0xFF000000L) == 0L) {
        color or 0xFF000000L
    } else {
        color
    }
    return Folder(
        id = id,
        label = label,
        documentCount = 0,
        description = description,
        color = safeColor,
        isSeed = isSeed,
        lastUpdatedAt = maxOf(lastUpdatedAt, createdAt),
    )
}

fun Folder.toFolderEntity(): FolderEntity {
    val safeColor = if (color == 0L) {
        0xFF1E40AFL
    } else if ((color and 0xFF000000L) == 0L) {
        color or 0xFF000000L
    } else {
        color
    }
    return FolderEntity(
        id = id,
        label = label,
        description = description,
        color = safeColor,
        isSeed = isSeed,
        createdAt = System.currentTimeMillis(),
        ownerUserId = "",
    )
}
