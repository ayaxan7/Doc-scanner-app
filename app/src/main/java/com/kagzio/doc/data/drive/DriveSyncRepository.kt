package com.kagzio.doc.data.drive

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.kagzio.doc.data.auth.AuthUserStore
import com.kagzio.doc.data.local.DocumentDao
import com.kagzio.doc.data.local.DocumentEntity
import com.kagzio.doc.data.local.DriveAccountDao
import com.kagzio.doc.data.local.DriveAccountEntity
import com.kagzio.doc.data.local.DriveAssetMappingDao
import com.kagzio.doc.data.local.DriveAssetMappingEntity
import com.kagzio.doc.data.local.DrivePendingOpDao
import com.kagzio.doc.data.local.DrivePendingOpEntity
import com.kagzio.doc.data.local.FolderDao
import com.kagzio.doc.data.local.FolderEntity
import com.kagzio.doc.data.local.SyncTombstoneDao
import com.kagzio.doc.data.local.TrashDao
import com.kagzio.doc.data.local.TrashDocumentEntity
import com.kagzio.doc.domain.time.CloudTimeProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DriveSyncRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val authUserStore: AuthUserStore,
    private val driveAuthManager: GoogleDriveAuthManager,
    private val driveClient: GoogleDriveRestClient,
    private val driveAccountDao: DriveAccountDao,
    private val mappingDao: DriveAssetMappingDao,
    private val pendingOpDao: DrivePendingOpDao,
    private val documents: DocumentDao,
    private val folders: FolderDao,
    private val trashDao: TrashDao,
    private val cloudTimeProvider: CloudTimeProvider,
    private val gson: Gson,
    private val syncTombstones: SyncTombstoneDao? = null,
) {
    private val locks = ConcurrentHashMap<String, Mutex>()

    private fun accountLock(kagzioUserId: String, googleAccountId: String): Mutex =
        locks.computeIfAbsent("$kagzioUserId:$googleAccountId") { Mutex() }

    /**
     * Enqueues a durable permanent-delete operation when a document is permanently purged
     * from Trash (manually or after 30 days). Safe to call offline.
     */
    suspend fun enqueuePermanentDelete(entity: TrashDocumentEntity) = withContext(Dispatchers.IO) {
        val userId = entity.ownerUserId.ifBlank { authUserStore.user.value?.id.orEmpty() }
        if (userId.isBlank() || entity.syncId.isBlank()) return@withContext
        val account = driveAccountDao.getAccount(userId) ?: return@withContext
        val assetMappings = mappingDao.getAllForAccount(userId, account.googleAccountId)
            .filter { it.localKey.startsWith("${entity.syncId}:") || it.localKey == entity.syncId }
        val driveIds = buildList {
            entity.driveFileId?.takeIf { it.isNotBlank() }?.let(::add)
            assetMappings.forEach { if (it.driveFileId.isNotBlank()) add(it.driveFileId) }
        }.distinct()

        pendingOpDao.enqueue(
            DrivePendingOpEntity(
                ownerUserId = userId,
                googleAccountId = account.googleAccountId,
                opType = OP_DELETE_PERMANENT,
                entityKind = KIND_DOCUMENT,
                localKey = entity.syncId,
                driveFileId = entity.driveFileId,
                payloadJson = gson.toJson(driveIds),
            ),
        )
    }

    suspend fun sync(onProgress: suspend (Int) -> Unit = {}) = withContext(Dispatchers.IO) {
        val userId = authUserStore.user.value?.id ?: return@withContext
        val account = driveAccountDao.getAccount(userId) ?: return@withContext
        val lock = accountLock(userId, account.googleAccountId)

        lock.withLock {
            try {
                runSyncInternal(userId, account, onProgress)
                driveAccountDao.markSynced(userId, cloudTimeProvider.nowMillis())
            } catch (e: DriveAuthRevokedException) {
                android.util.Log.w("KagzioDrive", "Drive sync auth revoked", e)
                driveAccountDao.updateSyncError(userId, friendlySyncError(e))
                throw e
            } catch (e: DriveUnauthorizedException) {
                android.util.Log.w("KagzioDrive", "Drive sync unauthorized", e)
                driveAuthManager.invalidateToken(userId)
                val msg = "Google Drive authorization expired or was revoked. Please reconnect your Google account."
                driveAccountDao.updateSyncError(userId, msg)
                throw DriveAuthRevokedException(msg)
            } catch (e: Exception) {
                android.util.Log.w("KagzioDrive", "Drive sync failed", e)
                driveAccountDao.updateSyncError(userId, friendlySyncError(e))
                throw e
            }
        }
    }

    private fun friendlySyncError(error: Throwable): String {
        val raw = error.message.orEmpty()
        return when {
            error is DriveAuthRevokedException || error is DriveUnauthorizedException ->
                "Google Drive authorization expired or was revoked. Please reconnect your Google account."
            error is DriveNotFoundException || raw.contains("404") || raw.contains("File not found", ignoreCase = true) ->
                "A synced file or folder could not be found in Google Drive. Try reconnecting your Google account."
            error is DrivePermissionException ->
                raw.ifBlank { "Google Drive needs permission to sync. Try reconnecting your Google account." }
            error is DriveStorageLimitException ->
                "Your Google Drive storage is full. Free up space in Drive and try again."
            error is DriveRateLimitException ->
                "Google Drive is temporarily busy. Sync will retry automatically."
            raw.startsWith("Google Drive API error", ignoreCase = true) || raw.trimStart().startsWith("{") ->
                "Google Drive sync failed. Try reconnecting your Google account."
            error is java.io.IOException ->
                "Couldn't reach Google Drive. Check your internet connection or try reconnecting your Google account."
            else ->
                raw.takeIf { it.isNotBlank() && it.length <= 160 && !it.contains("{") }
                    ?: "Google Drive sync failed. Try reconnecting your Google account."
        }
    }

    private suspend fun runSyncInternal(
        userId: String,
        initialAccount: DriveAccountEntity,
        onProgress: suspend (Int) -> Unit,
    ) {
        val googleId = initialAccount.googleAccountId
        requireActiveBinding(userId, googleId)
        val token = driveAuthManager.getValidAccessToken(userId)

        // 1. Ensure only the visible "Kagzio" root folder exists. Document
        // assets are placed directly in their app folder (or in Kagzio when
        // the document has no folder).
        val rootFolderId = ensureRootFolder(token, userId, initialAccount.rootFolderId)
        // Existing legacy uploads are left for the user to manage manually.

        // 2. Load the private remote index from Drive app data. It must never
        // appear as a visible JSON file in the user's Kagzio folder.
        val indexFileDto = driveClient.listFiles(
            accessToken = token,
            query = "name = '$INDEX_FILE_NAME' and trashed = false",
            space = GoogleDriveRestClient.APP_DATA_SPACE,
        ).firstOrNull()

        val remoteIndex: KagzioDriveIndexV1 = if (indexFileDto != null) {
            val raw = driveClient.downloadText(token, indexFileDto.id)
            runCatching { gson.fromJson(raw, KagzioDriveIndexV1::class.java) }
                .getOrNull()
                ?.takeIf { it.kagzioUserId == userId && it.googleAccountId == googleId }
                ?: KagzioDriveIndexV1(kagzioUserId = userId, googleAccountId = googleId)
        } else {
            KagzioDriveIndexV1(kagzioUserId = userId, googleAccountId = googleId)
        }

        val remoteFoldersBySyncId = remoteIndex.folders.associateBy { it.syncId }.toMutableMap()
        val remoteDocsBySyncId = remoteIndex.documents.associateBy { it.syncId }.toMutableMap()

        // 3. Process durable pending operations (permanent deletes, etc.)
        val pendingOps = pendingOpDao.getPending(userId, googleId)
        for (op in pendingOps) {
            requireActiveBinding(userId, googleId)
            try {
                if (op.opType == OP_DELETE_PERMANENT) {
                    val ids: List<String> = op.payloadJson?.let {
                        runCatching {
                            gson.fromJson<List<String>>(it, object : TypeToken<List<String>>() {}.type)
                        }.getOrNull()
                    }.orEmpty()
                    ids.forEach { fileId -> driveClient.deleteFile(token, fileId) }
                    op.driveFileId?.takeIf { it.isNotBlank() }?.let { driveClient.deleteFile(token, it) }
                    remoteDocsBySyncId.remove(op.localKey)
                    mappingDao.deleteByPrefix(userId, googleId, "${op.localKey}:")
                    mappingDao.deleteMapping(userId, googleId, KIND_DOCUMENT, op.localKey)
                }
                pendingOpDao.remove(op.id)
            } catch (e: Exception) {
                pendingOpDao.incrementRetry(op.id)
                throw e
            }
        }

        // 4. Sync Folders (local <-> remote newest-wins)
        val pendingFolderTombstones = syncTombstones?.pending().orEmpty()
            .filter { it.ownerUserId == userId && it.kind == "folder" }
        val deletedFolderSyncIds = pendingFolderTombstones.map { it.syncId }.toSet()
        val localFolders = folders.getAllFolders().filter { it.ownerUserId == userId }
        val localFoldersBySyncId = localFolders.associateBy { it.syncId }
        val trashedSyncIds = trashDao.getAll()
            .filter { it.ownerUserId == userId && it.syncId.isNotBlank() }
            .map { it.syncId }
            .toSet()

        val mergedFolders = linkedMapOf<String, DriveFolderRecordV1>()
        val allFolderSyncIds = (localFoldersBySyncId.keys + remoteFoldersBySyncId.keys).distinct()

        for (syncId in allFolderSyncIds) {
            requireActiveBinding(userId, googleId)
            val local = localFoldersBySyncId[syncId]
            val remote = remoteFoldersBySyncId[syncId]
            when {
                local == null && syncId in deletedFolderSyncIds -> {
                    if (remote != null) {
                        val deletedAt = cloudTimeProvider.nowMillis()
                        remote.driveFolderId?.takeIf { it.isNotBlank() }?.let { driveFolderId ->
                            runCatching { driveClient.deleteFile(token, driveFolderId) }
                        }
                        mergedFolders[syncId] = remote.copy(deletedAt = deletedAt, updatedAt = deletedAt)
                    }
                }
                local != null && (remote == null || local.lastUpdatedAt > remote.updatedAt) -> {
                    val driveFolder = ensureDriveFolderForLocal(token, rootFolderId, local, remote?.driveFolderId)
                    folders.updateDriveFileId(local.id, driveFolder.id)
                    mergedFolders[syncId] = DriveFolderRecordV1(
                        schemaVersion = KAGZIO_DRIVE_SCHEMA_VERSION,
                        syncId = syncId,
                        localFolderId = local.id,
                        driveFolderId = driveFolder.id,
                        label = local.label,
                        description = local.description,
                        color = local.color,
                        isSeed = local.isSeed,
                        createdAt = local.createdAt,
                        updatedAt = local.lastUpdatedAt,
                    )
                }
                remote != null && (local == null || remote.updatedAt > local.lastUpdatedAt) -> {
                    if (remote.deletedAt == null) {
                        val targetId = local?.id ?: remote.localFolderId.ifBlank { UUID.randomUUID().toString() }
                        folders.upsert(
                            FolderEntity(
                                id = targetId,
                                label = remote.label,
                                description = remote.description,
                                color = remote.color,
                                isSeed = remote.isSeed,
                                createdAt = remote.createdAt,
                                lastUpdatedAt = remote.updatedAt,
                                syncId = remote.syncId,
                                syncRevision = 1,
                                syncFingerprint = null,
                                ownerUserId = userId,
                                driveFileId = remote.driveFolderId,
                                driveMetadataVersion = remote.schemaVersion,
                            ),
                        )
                        mergedFolders[syncId] = remote.copy(localFolderId = targetId)
                    }
                }
                local != null && remote != null -> {
                    // Equal timestamps: keep consistent deterministic mapping
                    mergedFolders[syncId] = remote.copy(
                        localFolderId = local.id,
                        driveFolderId = local.driveFileId ?: remote.driveFolderId,
                    )
                }
            }
        }

        // Refresh folder map after merges
        val currentFoldersById = folders.getAllFolders().filter { it.ownerUserId == userId }.associateBy { it.id }
        val currentFoldersBySyncId = currentFoldersById.values.associateBy { it.syncId }

        // 5. Sync Documents (local <-> remote newest-wins)
        val localDocs = documents.getAllDocuments().filter { it.ownerUserId == userId }
        val localDocsBySyncId = localDocs.associateBy { it.syncId }
        val allDocSyncIds = (localDocsBySyncId.keys + remoteDocsBySyncId.keys).distinct()
        val total = allDocSyncIds.size.coerceAtLeast(1)
        var completed = 0
        val mergedDocs = linkedMapOf<String, DriveDocumentRecordV1>()

        for (syncId in allDocSyncIds) {
            requireActiveBinding(userId, googleId)
            val local = localDocsBySyncId[syncId]
            val remote = remoteDocsBySyncId[syncId]

            if (local == null && syncId in trashedSyncIds) {
                // Document is currently in local Trash (retained 30 days). Keep remote copy until permanent purge.
                if (remote != null) mergedDocs[syncId] = remote
                completed++
                onProgress(completed * 100 / total)
                continue
            }

            val localUpdated = local?.let { effectiveUpdatedAt(it) } ?: -1L
            val remoteUpdated = remote?.updatedAt ?: -1L

            val winnerIsLocal = when {
                local != null && remote == null -> true
                local == null && remote != null -> false
                local != null && remote != null -> {
                    when {
                        localUpdated > remoteUpdated -> true
                        remoteUpdated > localUpdated -> false
                        else -> local.syncRevision == 0L // deterministic equal-timestamp tie-break
                    }
                }
                else -> false
            }

            if (winnerIsLocal && local != null) {
                val folderSyncId = local.folderId?.let { currentFoldersById[it]?.syncId }
                val targetParentId = folderSyncId?.let { mergedFolders[it]?.driveFolderId } ?: rootFolderId
                val uploadedRecord = uploadLocalDocument(
                    token = token,
                    userId = userId,
                    googleId = googleId,
                    document = local,
                    folderSyncId = folderSyncId,
                    assetsParentId = targetParentId,
                    existingRemote = remote,
                )
                mergedDocs[syncId] = uploadedRecord
            } else if (remote != null && remote.deletedAt == null) {
                downloadRemoteDocument(
                    token = token,
                    userId = userId,
                    googleId = googleId,
                    remote = remote,
                    local = local,
                    foldersBySyncId = currentFoldersBySyncId,
                )
                mergedDocs[syncId] = remote
            }

            completed++
            onProgress(completed * 100 / total)
        }

        // 6. Write the versioned metadata index to hidden Drive app data.
        requireActiveBinding(userId, googleId)
        val updatedIndex = KagzioDriveIndexV1(
            schemaVersion = KAGZIO_DRIVE_SCHEMA_VERSION,
            kagzioUserId = userId,
            googleAccountId = googleId,
            updatedAt = cloudTimeProvider.nowMillis(),
            folders = mergedFolders.values.toList(),
            documents = mergedDocs.values.toList(),
        )
        driveClient.uploadJson(
            accessToken = token,
            existingFileId = indexFileDto?.id,
            name = INDEX_FILE_NAME,
            parentId = GoogleDriveRestClient.APP_DATA_FOLDER_ID,
            jsonBody = gson.toJson(updatedIndex),
            appProperties = mapOf("kagzioRole" to "index", "kagzioSchemaVersion" to "$KAGZIO_DRIVE_SCHEMA_VERSION"),
            space = GoogleDriveRestClient.APP_DATA_SPACE,
        )
        pendingFolderTombstones.forEach { tombstone ->
            syncTombstones?.remove(tombstone.id)
        }
        onProgress(100)
    }

    private suspend fun ensureRootFolder(
        token: String,
        userId: String,
        cachedRootId: String?,
    ): String {
        if (!cachedRootId.isNullOrBlank()) {
            val meta = driveClient.getFileMetadata(token, cachedRootId)
            if (meta != null && !meta.trashed) return meta.id
        }
        val folder = driveClient.findOrCreateFolder(
            accessToken = token,
            name = ROOT_FOLDER_NAME,
            parentId = null,
            appProperties = mapOf("kagzioRoot" to "true", "kagzioUserId" to userId),
        )
        driveAccountDao.updateRootFolderId(userId, folder.id)
        return folder.id
    }

    private fun removeLegacyVisibleSyncArtifacts(token: String, rootFolderId: String) {
        val legacyFiles = driveClient.listFiles(
            accessToken = token,
            query = "'$rootFolderId' in parents and trashed = false",
        ).filter { file ->
            file.appProperties?.get("kagzioUserId") == null ||
                file.appProperties?.get("kagzioUserId") == authUserStore.user.value?.id
        }.filter { file ->
            (file.name == "assets" && file.appProperties?.get("kagzioRole") == "assets") ||
                (file.name == INDEX_FILE_NAME && file.appProperties?.get("kagzioRole") == "index")
        }
        legacyFiles.forEach { legacy ->
            if (legacy.name == "assets") {
                driveClient.listFiles(
                    accessToken = token,
                    query = "'${legacy.id}' in parents and trashed = false",
                ).forEach { child -> driveClient.deleteFile(token, child.id) }
            }
            driveClient.deleteFile(token, legacy.id)
        }
    }

    private fun ensureDriveFolderForLocal(
        token: String,
        rootFolderId: String,
        folder: FolderEntity,
        existingDriveId: String?,
    ): DriveFileDto {
        val targetId = folder.driveFileId ?: existingDriveId
        if (!targetId.isNullOrBlank()) {
            val meta = driveClient.getFileMetadata(token, targetId)
            if (meta != null && !meta.trashed) {
                return if (meta.name != GoogleDriveRestClient.sanitizeFileName(folder.label)) {
                    driveClient.updateMetadata(token, meta.id, newName = folder.label)
                } else meta
            }
        }
        return driveClient.createFolder(
            accessToken = token,
            name = folder.label,
            parentId = rootFolderId,
            appProperties = mapOf("kagzioFolderSyncId" to folder.syncId),
        )
    }

    private suspend fun uploadLocalDocument(
        token: String,
        userId: String,
        googleId: String,
        document: DocumentEntity,
        folderSyncId: String?,
        assetsParentId: String,
        existingRemote: DriveDocumentRecordV1?,
    ): DriveDocumentRecordV1 {
        val assetSpecs = collectRequiredAssets(document)
        val existingAssetsByKey = existingRemote?.assets.orEmpty().associateBy { "${it.role}:${it.orderIndex}" }
        val uploadedAssets = mutableListOf<DriveAssetRefV1>()

        for ((role, orderIndex, file) in assetSpecs) {
            if (!file.isFile) {
                throw IllegalStateException("Missing document asset for '${document.title}': ${file.absolutePath}")
            }
            val sha = GoogleDriveRestClient.sha256(file)
            val mappingKey = "${document.syncId}:$role:$orderIndex"
            val existingMapping = mappingDao.getMapping(userId, googleId, KIND_ASSET, mappingKey)
            val remoteAsset = existingAssetsByKey["$role:$orderIndex"]

            val existingDriveId = existingMapping?.driveFileId ?: remoteAsset?.driveFileId
                ?: existingRemote?.assets?.firstOrNull {
                    (it.role == "source" || it.role == "pdf") &&
                        it.fileName.substringAfterLast('.', "").equals(file.extension, true)
                }?.driveFileId
            val mime = guessMimeType(file.name)
            val remoteName = buildAssetDriveName(document, role, orderIndex, file)

            val driveFileDto = if (existingDriveId != null && existingMapping?.sha256 == sha) {
                val meta = driveClient.getFileMetadata(token, existingDriveId)
                if (meta != null && !meta.trashed) {
                    val currentParent = meta.parents?.firstOrNull()
                    if (meta.name != remoteName || (currentParent != null && currentParent != assetsParentId)) {
                        driveClient.updateMetadata(
                            accessToken = token,
                            fileId = meta.id,
                            newName = remoteName,
                            addParentId = assetsParentId,
                            removeParentId = currentParent,
                        )
                    } else meta
                } else {
                    driveClient.uploadFile(
                        accessToken = token,
                        existingFileId = null,
                        name = remoteName,
                        parentId = assetsParentId,
                        mimeType = mime,
                        file = file,
                        appProperties = mapOf("kagzioDocSyncId" to document.syncId, "kagzioRole" to role),
                    )
                }
            } else {
                driveClient.uploadFile(
                    accessToken = token,
                    existingFileId = existingDriveId,
                    name = remoteName,
                    parentId = assetsParentId,
                    mimeType = mime,
                    file = file,
                    appProperties = mapOf("kagzioDocSyncId" to document.syncId, "kagzioRole" to role),
                )
            }

            mappingDao.upsert(
                DriveAssetMappingEntity(
                    id = existingMapping?.id ?: 0,
                    ownerUserId = userId,
                    googleAccountId = googleId,
                    entityKind = KIND_ASSET,
                    localKey = mappingKey,
                    driveFileId = driveFileDto.id,
                    sha256 = sha,
                    metadataVersion = KAGZIO_DRIVE_SCHEMA_VERSION,
                    updatedAt = effectiveUpdatedAt(document),
                ),
            )

            uploadedAssets.add(
                DriveAssetRefV1(
                    role = role,
                    orderIndex = orderIndex,
                    fileName = file.name,
                    mimeType = mime,
                    driveFileId = driveFileDto.id,
                    sha256 = sha,
                    sizeBytes = file.length(),
                ),
            )
        }

        val primaryDriveId = uploadedAssets.firstOrNull { it.role == "source" || it.role == "pdf" }?.driveFileId
            ?: uploadedAssets.firstOrNull()?.driveFileId
        if (primaryDriveId != null) {
            documents.updateDriveFileId(document.id, primaryDriveId)
        }
        documents.acknowledgeSync(document.syncId, document.syncRevision + 1, uploadedAssets.firstOrNull()?.sha256 ?: "")

        return DriveDocumentRecordV1(
            schemaVersion = KAGZIO_DRIVE_SCHEMA_VERSION,
            syncId = document.syncId,
            localDocumentId = document.id,
            kagzioUserId = userId,
            googleAccountId = googleId,
            title = document.title,
            originalFileName = document.originalFileName,
            documentType = document.documentType,
            pageCount = document.pageCount,
            folderSyncId = folderSyncId,
            folderId = document.folderId,
            isFavourite = document.isFavourite,
            createdAt = document.createdAt,
            updatedAt = effectiveUpdatedAt(document),
            summary = document.summary,
            keyPoints = document.keyPoints,
            hashtags = document.hashtags,
            assets = uploadedAssets,
        )
    }

    private suspend fun downloadRemoteDocument(
        token: String,
        userId: String,
        googleId: String,
        remote: DriveDocumentRecordV1,
        local: DocumentEntity?,
        foldersBySyncId: Map<String, FolderEntity>,
    ) {
        val docDir = File(context.filesDir, "drive_sync/${userId}/${remote.syncId}").apply { mkdirs() }
        val pagePaths = mutableListOf<String>()
        var pdfPath: String? = null
        var sourcePath: String? = null
        var thumbPath: String? = null

        val sortedAssets = remote.assets.sortedWith(compareBy({ it.role }, { it.orderIndex }))
        for (asset in sortedAssets) {
            val safeName = GoogleDriveRestClient.sanitizeFileName(asset.fileName)
            val dest = File(docDir, "${asset.role}_${asset.orderIndex}_$safeName")
            val needsDownload = !dest.isFile || GoogleDriveRestClient.sha256(dest) != asset.sha256
            if (needsDownload) {
                driveClient.downloadFileAtomic(
                    accessToken = token,
                    fileId = asset.driveFileId,
                    destFile = dest,
                    expectedSha256 = asset.sha256,
                )
            }
            val mappingKey = "${remote.syncId}:${asset.role}:${asset.orderIndex}"
            val existingMapping = mappingDao.getMapping(userId, googleId, KIND_ASSET, mappingKey)
            mappingDao.upsert(
                DriveAssetMappingEntity(
                    id = existingMapping?.id ?: 0,
                    ownerUserId = userId,
                    googleAccountId = googleId,
                    entityKind = KIND_ASSET,
                    localKey = mappingKey,
                    driveFileId = asset.driveFileId,
                    sha256 = asset.sha256,
                    metadataVersion = remote.schemaVersion,
                    updatedAt = remote.updatedAt,
                ),
            )
            when (asset.role) {
                "page" -> pagePaths.add(dest.absolutePath)
                "pdf" -> pdfPath = dest.absolutePath
                "source" -> sourcePath = dest.absolutePath
                "thumbnail" -> thumbPath = dest.absolutePath
            }
        }

        if (pagePaths.isEmpty() && remote.documentType == com.kagzio.doc.domain.model.DocumentType.SCANNED.storedValue) {
            val restoredPdf = pdfPath ?: sourcePath?.takeIf { it.endsWith(".pdf", ignoreCase = true) }
            if (restoredPdf != null) {
                pagePaths.addAll(DriveDocumentFile.restorePages(File(restoredPdf), File(docDir, "previews")))
                pdfPath = restoredPdf
                sourcePath = restoredPdf // Preserve the original PDF until the user edits pages.
            } else {
                sourcePath?.let { path ->
                    if (android.graphics.BitmapFactory.decodeFile(path)?.let { it.recycle(); true } == true) pagePaths.add(path)
                }
            }
            thumbPath = pagePaths.firstOrNull()
        }

        val resolvedFolderId = remote.folderSyncId?.let { foldersBySyncId[it]?.id } ?: local?.folderId
        val primaryDriveId = sortedAssets.firstOrNull { it.role == "source" || it.role == "pdf" }?.driveFileId
            ?: sortedAssets.firstOrNull()?.driveFileId

        documents.upsert(
            DocumentEntity(
                id = local?.id ?: 0L,
                title = remote.title,
                createdAt = remote.createdAt,
                pageCount = remote.pageCount.coerceAtLeast(pagePaths.size),
                pagePaths = pagePaths,
                pdfPath = pdfPath,
                summary = remote.summary,
                keyPoints = remote.keyPoints,
                hashtags = remote.hashtags,
                documentType = remote.documentType,
                sourcePath = sourcePath,
                thumbnailPath = thumbPath,
                folderId = resolvedFolderId,
                isFavourite = remote.isFavourite,
                syncId = remote.syncId,
                syncRevision = (local?.syncRevision ?: 0L) + 1L,
                syncFingerprint = sortedAssets.firstOrNull()?.sha256,
                originalFileName = remote.originalFileName,
                ownerUserId = userId,
                updatedAt = remote.updatedAt,
                driveFileId = primaryDriveId,
                driveMetadataVersion = remote.schemaVersion,
            ),
        )
    }

    private fun collectRequiredAssets(document: DocumentEntity): List<Triple<String, Int, File>> {
        val (role, file) = DriveDocumentFile.prepare(document,
            File(context.cacheDir, "drive_upload/${document.ownerUserId}/${document.syncId}"))
        return listOf(Triple(role, 0, file))
    }

    private fun buildAssetDriveName(document: DocumentEntity, role: String, orderIndex: Int, file: File): String {
        val titleBase = GoogleDriveRestClient.sanitizeFileName(document.title.ifBlank { "document" }).take(48)
        val ext = file.extension.takeIf { it.isNotBlank() }?.let { ".$it" }.orEmpty()
        return if (role == "source" || role == "pdf") {
            "${titleBase}_${role}_${document.syncId.take(8)}$ext"
        } else {
            "${titleBase}_${role}_${orderIndex}_${document.syncId.take(8)}$ext"
        }
    }

    private fun effectiveUpdatedAt(document: DocumentEntity): Long =
        if (document.updatedAt > 0L) document.updatedAt else document.createdAt

    private suspend fun requireActiveBinding(expectedUserId: String, expectedGoogleId: String) {
        val currentUser = authUserStore.user.value?.id
        if (currentUser != expectedUserId) {
            throw IllegalStateException("Active Kagzio account changed during sync.")
        }
        val currentAccount = driveAccountDao.getAccount(expectedUserId)
        if (currentAccount == null || currentAccount.googleAccountId != expectedGoogleId) {
            throw DriveAuthRevokedException("Linked Google Drive account is no longer active.")
        }
    }

    private fun guessMimeType(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
        "pdf" -> "application/pdf"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        "heic" -> "image/heic"
        "heif" -> "image/heif"
        "tif", "tiff" -> "image/tiff"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "doc" -> "application/msword"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "xls" -> "application/vnd.ms-excel"
        "csv" -> "text/csv"
        "txt" -> "text/plain"
        "json" -> "application/json"
        else -> "application/octet-stream"
    }

    companion object {
        const val ROOT_FOLDER_NAME = "Kagzio"
        const val INDEX_FILE_NAME = "kagzio_metadata_v1.json"
        const val KIND_ASSET = "asset"
        const val KIND_DOCUMENT = "document"
        const val OP_DELETE_PERMANENT = "DELETE_PERMANENT"
    }
}
