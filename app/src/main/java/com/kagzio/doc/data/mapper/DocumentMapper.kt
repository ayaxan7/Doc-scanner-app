package com.kagzio.doc.data.mapper

import com.kagzio.doc.data.local.DocumentEntity
import com.kagzio.doc.domain.model.Document
import com.kagzio.doc.domain.model.DocumentAnalysis
import com.kagzio.doc.domain.model.DocumentDetail
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.domain.repository.PageSizeProvider

fun DocumentEntity.toDomain(pageSizeProvider: PageSizeProvider): Document = Document(
    id = id,
    title = title,
    createdAt = createdAt,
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
    isFavourite = isFavourite,
)

fun DocumentEntity.toDetail(): DocumentDetail = DocumentDetail(
    id = id,
    title = title,
    createdAt = createdAt,
    pagePaths = pagePaths,
    analysis = summary?.let { stored ->
        DocumentAnalysis(
            title = title,
            summary = stored,
            keyPoints = keyPoints.orEmpty(),
            hashtags = hashtags.orEmpty(),
        )
    },
    documentType = DocumentType.fromStoredValue(documentType),
    sourcePath = sourcePath,
    folderId = folderId,
)
