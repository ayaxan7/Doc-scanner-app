package com.kagzio.doc.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.data.local.DocumentDao
import com.kagzio.doc.data.local.FolderDao
import com.kagzio.doc.data.local.TrashDao
import com.kagzio.doc.data.local.TrashDocumentEntity
import com.kagzio.doc.data.local.SettingsPreferences
import com.kagzio.doc.data.mapper.toDocumentEntity
import com.kagzio.doc.data.mapper.toDomain
import com.kagzio.doc.domain.model.TrashDocument
import com.kagzio.doc.domain.repository.PageSizeProvider
import com.kagzio.doc.domain.repository.TrashRepository
import com.kagzio.doc.data.worker.CloudSyncScheduler
import com.kagzio.doc.data.auth.AuthUserStore
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

@Singleton
class TrashRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settingsPreferences: SettingsPreferences,
    private val trashDao: TrashDao,
    private val documentDao: DocumentDao,
    private val folderDao: FolderDao,
    private val pageSizeProvider: PageSizeProvider,
    private val dispatchers: AppDispatchers,
    private val authUserStore: AuthUserStore,
    private val driveAccountDao: com.kagzio.doc.data.local.DriveAccountDao? = null,
    private val driveSyncRepository: com.kagzio.doc.data.drive.DriveSyncRepository? = null,
) : TrashRepository {
    private val owner: String get() = authUserStore.user.value?.id.orEmpty()

    override fun observeTrashedDocuments(): Flow<List<TrashDocument>> =
        combine(trashDao.observeAll(), authUserStore.user) { entities, user ->
            entities.filter { it.ownerUserId == user?.id.orEmpty() }.map { it.toDomain(pageSizeProvider) }
        }

    override suspend fun restoreDocument(trashId: Long) {
        withContext(dispatchers.io) {
            val entity = trashDao.getById(trashId)?.takeIf { it.ownerUserId == owner } ?: return@withContext
            val originalFolderId = entity.folderId
            // Restore to original folder if it still exists; otherwise restore as unfiled.
            val restoredFolderId = if (!originalFolderId.isNullOrBlank()) {
                val folderExists = folderDao.getFolder(originalFolderId) != null
                if (folderExists) originalFolderId else null
            } else {
                null
            }
            documentDao.insert(entity.toDocumentEntity(restoredFolderId))
            trashDao.deleteById(trashId)
            if (owner.isNotEmpty() && settingsPreferences.cloudSyncEnabled.value) {
                val googleId = driveAccountDao?.getAccount(owner)?.googleAccountId
                if (!googleId.isNullOrBlank()) CloudSyncScheduler.enqueueNow(context, owner, googleId)
            }
            if (!restoredFolderId.isNullOrBlank()) {
                folderDao.updateLastUpdatedAt(restoredFolderId, System.currentTimeMillis())
            }
        }
    }

    override suspend fun permanentlyDeleteDocument(trashId: Long) {
        withContext(dispatchers.io) {
            val entity = trashDao.getById(trashId)?.takeIf { it.ownerUserId == owner } ?: return@withContext
            driveSyncRepository?.enqueuePermanentDelete(entity)
            deletePhysicalFiles(entity)
            trashDao.deleteById(trashId)
            val googleId = if (owner.isNotEmpty()) driveAccountDao?.getAccount(owner)?.googleAccountId else null
            if (!googleId.isNullOrBlank()) CloudSyncScheduler.enqueueNow(context, owner, googleId)
        }
    }

    override suspend fun purgeExpiredDocuments(nowMillis: Long): Int = withContext(dispatchers.io) {
        val cutoffMillis = nowMillis - RETENTION_MILLIS
        val expired = trashDao.getExpired(cutoffMillis)
        if (expired.isEmpty()) return@withContext 0
        expired.forEach { entity ->
            driveSyncRepository?.enqueuePermanentDelete(entity)
            deletePhysicalFiles(entity)
        }
        val deletedCount = trashDao.deleteExpired(cutoffMillis)
        expired.map { it.ownerUserId }.filter { it.isNotBlank() }.distinct().forEach { uid ->
            val googleId = driveAccountDao?.getAccount(uid)?.googleAccountId
            if (!googleId.isNullOrBlank()) CloudSyncScheduler.enqueueNow(context, uid, googleId)
        }
        deletedCount
    }

    private fun deletePhysicalFiles(entity: TrashDocumentEntity) {
        entity.pagePaths.forEach { path -> File(path).delete() }
        entity.sourcePath?.let { File(it).delete() }
        entity.pdfPath?.let { File(it).delete() }
        entity.thumbnailPath?.let { File(it).delete() }
    }

    companion object {
        const val RETENTION_DAYS = 30L
        const val RETENTION_MILLIS = RETENTION_DAYS * 24L * 60L * 60L * 1000L
    }
}
