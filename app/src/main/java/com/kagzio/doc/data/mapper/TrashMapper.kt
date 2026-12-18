package com.kagzio.doc.data.mapper

import com.kagzio.doc.data.local.DocumentEntity
import com.kagzio.doc.data.local.TrashDocumentEntity
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.domain.model.TrashDocument
import com.kagzio.doc.domain.repository.PageSizeProvider

fun TrashDocumentEntity.toDomain(pageSizeProvider: PageSizeProvider): TrashDocument = TrashDocument(
    id = id,
    originalDocumentId = originalDocumentId,
    title = title,
    createdAt = createdAt,
    deletedAt = deletedAt,
    pageCount = pageCount,
    totalSizeBytes = if (pagePaths.isNotEmpty()) {
        pagePaths.sumOf { path -> pageSizeProvider.sizeOf(path) }
    } else {
        sourcePath?.let { pageSizeProvider.sizeOf(it) } ?: 0L
    },
    thumbnailPath = when {
        thumbnailPath != null -> thumbnailPath
        documentType == DocumentType.CSV.storedValue -> null
        else -> pagePaths.firstOrNull()
    },
    hashtags = hashtags.orEmpty(),
    documentType = DocumentType.fromStoredValue(documentType),
    folderId = folderId,
)

fun DocumentEntity.toTrashEntity(deletedAt: Long): TrashDocumentEntity = TrashDocumentEntity(
    originalDocumentId = id,
    title = title,
    createdAt = createdAt,
    deletedAt = deletedAt,
    pageCount = pageCount,
    pagePaths = pagePaths,
    pdfPath = pdfPath,
    summary = summary,
    keyPoints = keyPoints,
    hashtags = hashtags,
    documentType = documentType,
    sourcePath = sourcePath,
    thumbnailPath = thumbnailPath,
    folderId = folderId,
    ownerUserId = ownerUserId,
    syncId = syncId,
    driveFileId = driveFileId,
)

fun TrashDocumentEntity.toDocumentEntity(restoredFolderId: String?): DocumentEntity = DocumentEntity(
    title = title,
    createdAt = createdAt,
    pageCount = pageCount,
    pagePaths = pagePaths,
    pdfPath = pdfPath,
    summary = summary,
    keyPoints = keyPoints,
    hashtags = hashtags,
    documentType = documentType,
    sourcePath = sourcePath,
    thumbnailPath = thumbnailPath,
    folderId = restoredFolderId,
    ownerUserId = ownerUserId,
    syncId = syncId.ifBlank { java.util.UUID.randomUUID().toString() },
    updatedAt = System.currentTimeMillis(),
    driveFileId = driveFileId,
)
