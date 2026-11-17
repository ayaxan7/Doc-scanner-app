package com.chirag.scanapp.data.repository

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.data.local.DocumentDao
import com.chirag.scanapp.data.local.DocumentEntity
import com.chirag.scanapp.data.local.FolderDao
import com.chirag.scanapp.data.local.FolderEntity
import com.chirag.scanapp.data.mapper.toDomain
import com.chirag.scanapp.data.mapper.toFolderEntity
import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.domain.model.Folder
import com.chirag.scanapp.domain.model.FolderCategory
import com.chirag.scanapp.domain.model.SeedFolders
import com.chirag.scanapp.domain.repository.FolderRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class FolderRepositoryImpl @Inject constructor(
    private val folderDao: FolderDao,
    private val documentDao: DocumentDao,
    private val pageSizeProvider: com.chirag.scanapp.domain.repository.PageSizeProvider,
    private val dispatchers: AppDispatchers,
) : FolderRepository {

    override fun observeFolders(): Flow<List<Folder>> =
        combine(folderDao.observeFolders(), documentDao.observeDocuments()) { folderEntities, docs ->
            val counts = docs.groupBy { it.folderId }
            folderEntities.map { entity ->
                val folder = entity.toDomain()
                folder.copy(documentCount = counts[folder.id]?.size ?: 0)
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
