package com.chirag.scanapp.data.mapper

import com.chirag.scanapp.data.local.FolderEntity
import com.chirag.scanapp.domain.model.Folder

fun FolderEntity.toDomain(): Folder = Folder(
    id = id,
    label = label,
    documentCount = 0,
    description = description,
    color = color,
    isSeed = isSeed,
)

fun Folder.toFolderEntity(): FolderEntity = FolderEntity(
    id = id,
    label = label,
    description = description,
    color = color,
    isSeed = isSeed,
    createdAt = System.currentTimeMillis(),
)
