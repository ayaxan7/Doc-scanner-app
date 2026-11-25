package com.kagzio.doc.data.mapper

import com.kagzio.doc.data.local.FolderEntity
import com.kagzio.doc.domain.model.Folder

fun FolderEntity.toDomain(): Folder = Folder(
    id = id,
    label = label,
    documentCount = 0,
    description = description,
    color = color,
    isSeed = isSeed,
    lastUpdatedAt = maxOf(lastUpdatedAt, createdAt),
)

fun Folder.toFolderEntity(): FolderEntity = FolderEntity(
    id = id,
    label = label,
    description = description,
    color = color,
    isSeed = isSeed,
    createdAt = System.currentTimeMillis(),
)
