package com.kagzio.doc.data.repository

import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.data.local.DocumentDao
import com.kagzio.doc.data.local.DocumentEntity
import com.kagzio.doc.data.mapper.toDetail
import com.kagzio.doc.data.mapper.toDomain
import com.kagzio.doc.domain.model.Document
import com.kagzio.doc.domain.model.DocumentAnalysis
import com.kagzio.doc.domain.model.DocumentDetail
import com.kagzio.doc.domain.model.DocumentStats
import com.kagzio.doc.domain.repository.DocumentRepository
import com.kagzio.doc.domain.repository.PageSizeProvider
import com.kagzio.doc.data.local.FolderDao
import com.kagzio.doc.data.local.FolderEntity
import com.kagzio.doc.data.local.TrashDao
import com.kagzio.doc.data.mapper.toTrashEntity
import com.kagzio.doc.domain.model.SeedFolders
import com.kagzio.doc.domain.time.CloudTimeProvider
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class DocumentRepositoryImpl @Inject constructor(
    private val documentDao: DocumentDao,
    private val folderDao: FolderDao,
    private val trashDao: TrashDao,
    private val cloudTimeProvider: CloudTimeProvider,
    private val pageSizeProvider: PageSizeProvider,
    private val dispatchers: AppDispatchers,
) : DocumentRepository {

    override fun observeDocuments(): Flow<List<Document>> =
        documentDao.observeDocuments().map { entities ->
            entities.map { it.toDomain(pageSizeProvider) }
        }

    override suspend fun getAllDocuments(): List<Document> =
        withContext(dispatchers.io) {
            documentDao.getAllDocuments().map { it.toDomain(pageSizeProvider) }
        }

    override suspend fun searchDocuments(query: String): List<Document> =
        withContext(dispatchers.io) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                emptyList()
            } else {
                documentDao.searchDocuments(trimmed).map { it.toDomain(pageSizeProvider) }
            }
        }

    override suspend fun getDocumentStats(): DocumentStats =
        withContext(dispatchers.io) {
            val documents = documentDao.getAllDocuments().map { it.toDomain(pageSizeProvider) }
            DocumentStats(
                documentCount = documents.size,
                pageCount = documents.sumOf { it.pageCount },
                totalSizeBytes = documents.sumOf { it.totalSizeBytes },
            )
        }

    override suspend fun saveDocument(
        title: String,
        createdAt: Long,
        pagePaths: List<String>,
        documentType: Int,
        sourcePath: String?,
        thumbnailPath: String?,
    ): Long = withContext(dispatchers.io) {
        documentDao.insert(
            DocumentEntity(
                title = title,
                createdAt = createdAt,
                pageCount = pagePaths.size,
                pagePaths = pagePaths,
                documentType = documentType,
                sourcePath = sourcePath,
                thumbnailPath = thumbnailPath,
            ),
        )
    }

    override suspend fun getDocumentDetail(documentId: Long): DocumentDetail? =
        withContext(dispatchers.io) {
            documentDao.getById(documentId)?.toDetail()
        }

    override suspend fun updateAnalysis(
        documentId: Long,
        analysis: DocumentAnalysis?,
    ): Unit = withContext(dispatchers.io) {
        val existing = documentDao.getById(documentId) ?: return@withContext
        val analysisTitle = analysis?.title?.takeIf { it.isNotBlank() && !DocumentAnalysis.isGenericTitle(it) }
        documentDao.updateAnalysis(
            documentId = documentId,
            title = analysisTitle ?: existing.title,
            summary = analysis?.summary,
            keyPoints = analysis?.keyPoints,
            hashtags = analysis?.hashtags,
        )
    }

    override suspend fun updateDocument(
        documentId: Long,
        title: String,
        pageCount: Int,
        pagePaths: List<String>,
        documentType: Int,
        sourcePath: String?,
    ): Int = withContext(dispatchers.io) {
        val existing = documentDao.getById(documentId)
        val finalTitle = if (existing != null && DocumentAnalysis.isGenericTitle(title) && !DocumentAnalysis.isGenericTitle(existing.title)) {
            existing.title
        } else {
            title
        }
        documentDao.updateDocument(documentId, finalTitle, pageCount, pagePaths, documentType, sourcePath)
    }

    override suspend fun updateDocumentPdf(documentId: Long, pdfPath: String): Int =
        withContext(dispatchers.io) {
            documentDao.updateDocumentPdf(documentId, pdfPath)
        }

    override suspend fun updateDocumentThumbnail(documentId: Long, thumbnailPath: String?): Int =
        withContext(dispatchers.io) {
            documentDao.updateDocumentThumbnail(documentId, thumbnailPath)
        }

    override suspend fun updateFolderId(documentId: Long, folderId: String?): Int =
        withContext(dispatchers.io) {
            documentDao.updateFolderId(documentId, folderId)
        }

    override suspend fun deleteDocument(documentId: Long) = withContext(dispatchers.io) {
        val entity = documentDao.getById(documentId) ?: return@withContext
        val folderId = entity.folderId
        val deletedAt = cloudTimeProvider.nowMillis()
        // Move to Trash table without deleting physical files so it can be restored within 30 days.
        trashDao.insert(entity.toTrashEntity(deletedAt))
        documentDao.deleteDocumentById(documentId)
        if (!folderId.isNullOrBlank()) {
            val now = System.currentTimeMillis()
            val affected = folderDao.updateLastUpdatedAt(folderId, now)
            if (affected == 0) {
                val seed = SeedFolders.categories.find { it.id == folderId }
                val label = seed?.label ?: folderId.replaceFirstChar { it.uppercase() }
                val color = seed?.color ?: 0xFF1E40AF
                folderDao.insert(
                    FolderEntity(
                        id = folderId,
                        label = label,
                        description = seed?.description ?: "",
                        color = color,
                        isSeed = seed != null,
                        createdAt = now,
                        lastUpdatedAt = now,
                    ),
                )
            }
        }
    }

    override suspend fun setFavourite(documentId: Long, isFavourite: Boolean): Unit =
        withContext(dispatchers.io) {
            documentDao.setFavourite(documentId, isFavourite)
        }

    override fun observeFavouriteDocuments(): Flow<List<Document>> =
        documentDao.observeFavourites().map { entities ->
            entities.map { it.toDomain(pageSizeProvider) }
        }
}
