package com.kagzio.doc.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.data.local.DocumentDao
import com.kagzio.doc.data.local.FolderDao
import com.kagzio.doc.data.local.FolderEntity
import com.kagzio.doc.data.mapper.toDomain
import com.kagzio.doc.data.mapper.toFolderEntity
import com.kagzio.doc.domain.model.Document
import com.kagzio.doc.domain.model.Folder
import com.kagzio.doc.domain.model.SeedFolders
import com.kagzio.doc.domain.repository.FolderRepository
import com.kagzio.doc.data.local.SettingsPreferences
import com.kagzio.doc.data.local.SyncTombstoneDao
import com.kagzio.doc.data.local.SyncTombstoneEntity
import com.kagzio.doc.data.auth.AuthUserStore
import com.kagzio.doc.data.worker.CloudSyncScheduler
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

@Singleton
class FolderRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settingsPreferences: SettingsPreferences,
    private val syncTombstones: SyncTombstoneDao,
    private val folderDao: FolderDao,
    private val documentDao: DocumentDao,
    private val pageSizeProvider: com.kagzio.doc.domain.repository.PageSizeProvider,
    private val dispatchers: AppDispatchers,
    private val authUserStore: AuthUserStore,
    private val driveAccountDao: com.kagzio.doc.data.local.DriveAccountDao? = null,
) : FolderRepository {
    private val owner: String get() = authUserStore.user.value?.id.orEmpty()

    override fun observeFolders(): Flow<List<Folder>> =
        combine(folderDao.observeFolders(), documentDao.observeDocuments(), authUserStore.user) { folderEntities, docs, user ->
            val currentOwner = user?.id.orEmpty()
            val grouped = docs.filter { it.ownerUserId == currentOwner }.groupBy { it.folderId }
            folderEntities.filter { it.ownerUserId == currentOwner }.map { entity ->
                val folder = entity.toDomain()
                val docsInFolder = grouped[folder.id].orEmpty()
                val lastDocAt = docsInFolder.maxOfOrNull { it.createdAt } ?: 0L
                val lastUpdated = maxOf(entity.lastUpdatedAt, lastDocAt)
                folder.copy(
                    documentCount = docsInFolder.size,
                    lastUpdatedAt = if (lastUpdated > 0L) lastUpdated else entity.createdAt,
                )
            }
        }.flowOn(dispatchers.io)

    override suspend fun getAllFolders(): List<Folder> =
        withContext(dispatchers.io) {
            folderDao.getAllFolders().filter { it.ownerUserId == owner }.map { it.toDomain() }
        }

    override suspend fun getFolder(id: String): Folder? =
        withContext(dispatchers.io) {
            val entity = folderDao.getFolder(id)?.takeIf { it.ownerUserId == owner }
            if (entity != null) {
                val docs = documentDao.getAllDocuments().filter { it.ownerUserId == owner && it.folderId == id }
                val lastDocAt = docs.maxOfOrNull { it.createdAt } ?: 0L
                val lastUpdated = maxOf(entity.lastUpdatedAt, lastDocAt)
                entity.toDomain().copy(
                    documentCount = docs.size,
                    lastUpdatedAt = if (lastUpdated > 0L) lastUpdated else entity.createdAt,
                )
            } else {
                val seed = SeedFolders.categories.find { it.id == id }
                if (seed != null) {
                    val docs = documentDao.getAllDocuments().filter { it.ownerUserId == owner && it.folderId == id }
                    val lastDocAt = docs.maxOfOrNull { it.createdAt } ?: 0L
                    Folder(
                        id = seed.id,
                        label = seed.label,
                        documentCount = docs.size,
                        description = seed.description,
                        color = seed.color,
                        isSeed = true,
                        lastUpdatedAt = lastDocAt,
                    )
                } else null
            }
        }

    override suspend fun saveFolder(folder: Folder): String =
        withContext(dispatchers.io) {
            val existing = folderDao.getFolder(folder.id)
            require(folderDao.getAllFolders().none {
                it.ownerUserId == owner && com.kagzio.doc.core.util.FolderName.key(it.label) ==
                    com.kagzio.doc.core.util.FolderName.key(folder.label)
            }) { "A folder with this name already exists." }
            val id = if (existing != null && existing.ownerUserId != owner) java.util.UUID.randomUUID().toString() else folder.id
            folderDao.insert(folder.copy(id = id).toFolderEntity().copy(ownerUserId = owner))
            scheduleSync()
            id
        }

    override suspend fun deleteFolder(id: String) =
        withContext(dispatchers.io) {
            if (folderDao.getFolder(id)?.ownerUserId != owner) return@withContext 0
            if (owner.isNotEmpty() && settingsPreferences.cloudSyncEnabled.value) {
                folderDao.getFolder(id)?.let {
                    syncTombstones.insert(SyncTombstoneEntity(kind = "folder", syncId = it.syncId, ownerUserId = requireNotNull(owner)))
                }
            }
            // Null-out folder_id on all documents that belong to this folder first (orphan them)
            folderDao.orphanDocumentsInFolder(id)
            val removed = folderDao.delete(id)
            scheduleSync()
            removed
        }

    override suspend fun assignDocumentToFolder(documentId: Long, folderId: String?): Int =
        withContext(dispatchers.io) {
            if (documentDao.getById(documentId)?.ownerUserId != owner) return@withContext 0
            if (folderId != null && folderDao.getFolder(folderId)?.ownerUserId != owner) return@withContext 0
            documentDao.updateFolderId(documentId, folderId).also { if (it > 0) scheduleSync() }
        }

    override suspend fun getDocumentsInFolder(folderId: String): List<Document> =
        withContext(dispatchers.io) {
            documentDao.getAllDocuments()
                .filter { it.ownerUserId == owner && it.folderId == folderId }
                .map { it.toDomain(pageSizeProvider) }
        }

    override suspend fun ensureSeedFoldersExist() =
        withContext(dispatchers.io) {
            val existing = folderDao.getAllFolders().filter { it.ownerUserId == owner }.map { it.id }.toSet()
            SeedFolders.categories.forEach { category ->
                if (category.id !in existing && folderDao.getAllFolders().none {
                    it.ownerUserId == owner && com.kagzio.doc.core.util.FolderName.key(it.label) ==
                        com.kagzio.doc.core.util.FolderName.key(category.label)
                }) {
                    folderDao.insert(
                        FolderEntity(
                            id = if (folderDao.getFolder(category.id) == null) category.id else java.util.UUID.randomUUID().toString(),
                            label = category.label,
                            description = category.description,
                            color = category.color,
                            isSeed = true,
                            createdAt = System.currentTimeMillis(),
                            ownerUserId = requireNotNull(owner) { "Authentication required" },
                        ),
                    )
                }
            }
        }

    override suspend fun touchFolderTimestamp(folderId: String, timestamp: Long) =
        withContext(dispatchers.io) {
            val existing = folderDao.getFolder(folderId)
            if (existing != null && existing.ownerUserId != owner) return@withContext
            val affected = folderDao.updateLastUpdatedAt(folderId, timestamp)
            if (affected > 0) scheduleSync()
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
                        createdAt = timestamp,
                        lastUpdatedAt = timestamp,
                            ownerUserId = requireNotNull(owner),
                    ),
                )
                scheduleSync()
            }
        }

    override suspend fun deleteEmptySeedFolders() =
        withContext(dispatchers.io) {
            folderDao.deleteEmptySeedFolders(owner)
            Unit
        }

    private suspend fun scheduleSync() {
        if (owner.isNotEmpty() && settingsPreferences.cloudSyncEnabled.value) {
            val googleId = driveAccountDao?.getAccount(owner)?.googleAccountId
            if (!googleId.isNullOrBlank()) CloudSyncScheduler.enqueueNow(context, owner, googleId)
        }
    }
}
