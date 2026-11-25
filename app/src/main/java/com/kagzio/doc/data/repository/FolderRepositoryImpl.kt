package com.kagzio.doc.data.repository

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
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

@Singleton
class FolderRepositoryImpl @Inject constructor(
    private val folderDao: FolderDao,
    private val documentDao: DocumentDao,
    private val pageSizeProvider: com.kagzio.doc.domain.repository.PageSizeProvider,
    private val dispatchers: AppDispatchers,
) : FolderRepository {

    override fun observeFolders(): Flow<List<Folder>> =
        combine(folderDao.observeFolders(), documentDao.observeDocuments()) { folderEntities, docs ->
            val grouped = docs.groupBy { it.folderId }
            folderEntities.map { entity ->
                val folder = entity.toDomain()
                val docsInFolder = grouped[folder.id].orEmpty()
                val lastUpdated = docsInFolder.maxOfOrNull { it.createdAt } ?: entity.createdAt
                folder.copy(
                    documentCount = docsInFolder.size,
                    lastUpdatedAt = lastUpdated,
                )
            }
        }.flowOn(dispatchers.io)

    override suspend fun getAllFolders(): List<Folder> =
        withContext(dispatchers.io) {
            folderDao.getAllFolders().map { it.toDomain() }
        }

    override suspend fun getFolder(id: String): Folder? =
        withContext(dispatchers.io) {
            folderDao.getFolder(id)?.toDomain()
        }

    override suspend fun saveFolder(folder: Folder): String =
        withContext(dispatchers.io) {
            folderDao.insert(folder.toFolderEntity())
            folder.id
        }

    override suspend fun deleteFolder(id: String) =
        withContext(dispatchers.io) {
            folderDao.delete(id)
        }

    override suspend fun assignDocumentToFolder(documentId: Long, folderId: String?): Int =
        withContext(dispatchers.io) {
            documentDao.updateFolderId(documentId, folderId)
        }

    override suspend fun getDocumentsInFolder(folderId: String): List<Document> =
        withContext(dispatchers.io) {
            documentDao.getAllDocuments()
                .filter { it.folderId == folderId }
                .map { it.toDomain(pageSizeProvider) }
        }

    override suspend fun ensureSeedFoldersExist() =
        withContext(dispatchers.io) {
            val existing = folderDao.getAllFolders().map { it.id }.toSet()
            SeedFolders.categories.forEach { category ->
                if (category.id !in existing) {
                    folderDao.insert(
                        FolderEntity(
                            id = category.id,
                            label = category.label,
                            description = category.description,
                            color = category.color,
                            isSeed = true,
                            createdAt = System.currentTimeMillis(),
                        ),
                    )
                }
            }
        }
}
