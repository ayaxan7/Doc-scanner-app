package com.chirag.kagzio.data.mapper

import com.chirag.kagzio.data.local.DocumentEntity
import com.chirag.kagzio.domain.model.Document
import com.chirag.kagzio.domain.model.DocumentAnalysis
import com.chirag.kagzio.domain.model.DocumentDetail
import com.chirag.kagzio.domain.model.DocumentType
import com.chirag.kagzio.domain.repository.PageSizeProvider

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
