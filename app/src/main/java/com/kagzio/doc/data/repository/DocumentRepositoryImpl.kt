package com.kagzio.doc.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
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
import com.kagzio.doc.data.local.SettingsPreferences
import com.kagzio.doc.data.local.SyncTombstoneDao
import com.kagzio.doc.data.local.SyncTombstoneEntity
import com.kagzio.doc.data.auth.AuthUserStore
import com.kagzio.doc.data.mapper.toTrashEntity
import com.kagzio.doc.domain.model.SeedFolders
import com.kagzio.doc.domain.time.CloudTimeProvider
import com.kagzio.doc.data.worker.CloudSyncScheduler
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

@Singleton
class DocumentRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settingsPreferences: SettingsPreferences,
    private val syncTombstones: SyncTombstoneDao,
    private val documentDao: DocumentDao,
    private val folderDao: FolderDao,
    private val trashDao: TrashDao,
    private val cloudTimeProvider: CloudTimeProvider,
    private val pageSizeProvider: PageSizeProvider,
    private val dispatchers: AppDispatchers,
    private val authUserStore: AuthUserStore,
    private val driveAccountDao: com.kagzio.doc.data.local.DriveAccountDao? = null,
) : DocumentRepository {

    private val owner: String get() = authUserStore.user.value?.id.orEmpty()
    private val versions by lazy { com.kagzio.doc.data.file.DocumentVersionStore(java.io.File(context.filesDir, "document_versions")) }

    override suspend fun getVersions(documentId: Long) = withContext(dispatchers.io) {
        val entity = documentDao.getById(documentId)?.takeIf { it.ownerUserId == owner }
        if (entity == null) emptyList() else versions.list(entity)
    }

    override suspend fun checkpointVersions(documentId: Long) = withContext(dispatchers.io) {
        val entity = documentDao.getById(documentId)?.takeIf { it.ownerUserId == owner }
        if (entity == null) emptyList() else versions.checkpoint(entity)
    }

    override suspend fun restoreVersion(documentId: Long, versionId: String) = withContext(dispatchers.io) {
        val entity = documentDao.getById(documentId)?.takeIf { it.ownerUserId == owner } ?: return@withContext
        val restored = versions.restore(entity, versionId, java.io.File(context.filesDir, "restored_documents"))
        documentDao.upsert(restored)
        versions.checkpoint(restored)
        scheduleSync()
    }

    private fun isEmptyDocument(entity: DocumentEntity): Boolean {
        val type = com.kagzio.doc.domain.model.DocumentType.fromStoredValue(entity.documentType)
        if (type == com.kagzio.doc.domain.model.DocumentType.SCANNED) {
            return entity.pagePaths.isEmpty() && entity.pageCount <= 0 && entity.sourcePath.isNullOrBlank()
        }
        return entity.sourcePath.isNullOrBlank() && entity.pagePaths.isEmpty()
    }

    override fun observeDocuments(): Flow<List<Document>> =
        combine(documentDao.observeDocuments(), authUserStore.user) { entities, user ->
            val owned = entities.filter { it.ownerUserId == user?.id.orEmpty() }
            val (emptyDocs, validDocs) = owned.partition { isEmptyDocument(it) }
            if (emptyDocs.isNotEmpty()) {
                emptyDocs.forEach { documentDao.deleteDocumentById(it.id) }
            }
            validDocs.map { it.toDomain(pageSizeProvider) }
        }

    override suspend fun getAllDocuments(): List<Document> =
        withContext(dispatchers.io) {
            val owned = documentDao.getAllDocuments().filter { it.ownerUserId == owner }
            val (emptyDocs, validDocs) = owned.partition { isEmptyDocument(it) }
            emptyDocs.forEach { documentDao.deleteDocumentById(it.id) }
            validDocs.map { it.toDomain(pageSizeProvider) }
        }

    override suspend fun searchDocuments(query: String): List<Document> =
        withContext(dispatchers.io) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                emptyList()
            } else {
                documentDao.searchDocuments(trimmed)
                    .filter { it.ownerUserId == owner && !isEmptyDocument(it) }
                    .map { it.toDomain(pageSizeProvider) }
            }
        }

    override suspend fun getDocumentStats(): DocumentStats =
        withContext(dispatchers.io) {
            val documents = documentDao.getAllDocuments()
                .filter { it.ownerUserId == owner && !isEmptyDocument(it) }
                .map { it.toDomain(pageSizeProvider) }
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
        val id = documentDao.insert(
            DocumentEntity(
                title = title,
                createdAt = createdAt,
                pageCount = pagePaths.size,
                pagePaths = pagePaths,
                documentType = documentType,
                sourcePath = sourcePath,
                thumbnailPath = thumbnailPath,
                originalFileName = sourcePath?.let { java.io.File(it).name } ?: "${title.ifBlank { "document" }}.pdf",
                ownerUserId = owner,
            ),
        )
        scheduleSync()
        id
    }

    override suspend fun getDocumentDetail(documentId: Long): DocumentDetail? =
        withContext(dispatchers.io) {
            documentDao.getById(documentId)?.takeIf { it.ownerUserId == owner }?.also {
                if (versions.list(it).isEmpty()) versions.checkpoint(it)
            }?.toDetail()
        }

    override suspend fun updateAnalysis(
        documentId: Long,
        analysis: DocumentAnalysis?,
    ): Unit = withContext(dispatchers.io) {
        val existing = documentDao.getById(documentId)?.takeIf { it.ownerUserId == owner } ?: return@withContext
        val analysisTitle = analysis?.title?.takeIf { it.isNotBlank() && !DocumentAnalysis.isGenericTitle(it) }
        documentDao.updateAnalysis(
            documentId = documentId,
            title = analysisTitle ?: existing.title,
            summary = analysis?.summary,
            keyPoints = analysis?.keyPoints,
            hashtags = analysis?.hashtags,
        )
        scheduleSync()
    }

    override suspend fun updateDocument(
        documentId: Long,
        title: String,
        pageCount: Int,
        pagePaths: List<String>,
        documentType: Int,
        sourcePath: String?,
    ): Int = withContext(dispatchers.io) {
        val existing = documentDao.getById(documentId)?.takeIf { it.ownerUserId == owner } ?: return@withContext 0
        val finalTitle = if (DocumentAnalysis.isGenericTitle(title) && !DocumentAnalysis.isGenericTitle(existing.title)) {
            existing.title
        } else {
            title
        }
        val currentSource = if (documentType == com.kagzio.doc.domain.model.DocumentType.SCANNED.storedValue &&
            sourcePath?.endsWith(".pdf", ignoreCase = true) == true &&
            (existing.pagePaths != pagePaths || existing.sourcePath == null)) null else sourcePath
        documentDao.updateDocument(documentId, finalTitle, pageCount, pagePaths, documentType, currentSource).also { if (it > 0) scheduleSync() }
    }

    override suspend fun updateDocumentPdf(documentId: Long, pdfPath: String): Int =
        withContext(dispatchers.io) {
            if (documentDao.getById(documentId)?.ownerUserId != owner) return@withContext 0
            documentDao.updateDocumentPdf(documentId, pdfPath).also { if (it > 0) scheduleSync() }
        }

    override suspend fun updateDocumentThumbnail(documentId: Long, thumbnailPath: String?): Int =
        withContext(dispatchers.io) {
            if (documentDao.getById(documentId)?.ownerUserId != owner) return@withContext 0
            documentDao.updateDocumentThumbnail(documentId, thumbnailPath).also { if (it > 0) scheduleSync() }
        }

    override suspend fun updateFolderId(documentId: Long, folderId: String?): Int =
        withContext(dispatchers.io) {
            if (documentDao.getById(documentId)?.ownerUserId != owner) return@withContext 0
            if (folderId != null && folderDao.getFolder(folderId)?.ownerUserId != owner) return@withContext 0
            documentDao.updateFolderId(documentId, folderId).also { if (it > 0) scheduleSync() }
        }

    override suspend fun deleteDocument(documentId: Long) = withContext(dispatchers.io) {
        val entity = documentDao.getById(documentId)?.takeIf { it.ownerUserId == owner } ?: return@withContext
        if (owner.isNotEmpty() && settingsPreferences.cloudSyncEnabled.value) {
            syncTombstones.insert(SyncTombstoneEntity(kind = "document", syncId = entity.syncId, ownerUserId = requireNotNull(owner)))
        }
        val folderId = entity.folderId
        val deletedAt = cloudTimeProvider.nowMillis()
        // Move to Trash table without deleting physical files so it can be restored within 30 days.
        trashDao.insert(entity.toTrashEntity(deletedAt))
        documentDao.deleteDocumentById(documentId)
        scheduleSync()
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
                        ownerUserId = requireNotNull(owner),
                    ),
                )
            }
        }
    }

    override suspend fun setFavourite(documentId: Long, isFavourite: Boolean): Unit =
        withContext(dispatchers.io) {
        if (documentDao.getById(documentId)?.ownerUserId == owner) documentDao.setFavourite(documentId, isFavourite).also { if (it > 0) scheduleSync() }
        }

    override fun observeFavouriteDocuments(): Flow<List<Document>> =
        combine(documentDao.observeFavourites(), authUserStore.user) { entities, user ->
            entities.filter { it.ownerUserId == user?.id.orEmpty() }.map { it.toDomain(pageSizeProvider) }
        }

    private suspend fun scheduleSync() {
        com.kagzio.doc.data.worker.CategorizationScheduler.enqueue(context)
        if (owner.isNotEmpty() && settingsPreferences.cloudSyncEnabled.value) {
            val googleId = driveAccountDao?.getAccount(owner)?.googleAccountId
            if (!googleId.isNullOrBlank()) CloudSyncScheduler.enqueueNow(context, owner, googleId)
        }
    }
}
