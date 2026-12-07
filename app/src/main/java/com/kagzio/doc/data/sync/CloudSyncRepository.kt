package com.kagzio.doc.data.sync

import android.content.Context
import com.google.gson.Gson
import com.kagzio.doc.data.auth.AuthApi
import com.kagzio.doc.data.auth.CloudSyncItem
import com.kagzio.doc.data.auth.SyncItemRequest
import com.kagzio.doc.data.auth.AuthUserStore
import com.kagzio.doc.data.local.DocumentDao
import com.kagzio.doc.data.local.DocumentEntity
import com.kagzio.doc.data.local.FolderDao
import com.kagzio.doc.data.local.FolderEntity
import com.kagzio.doc.data.local.SyncTombstoneDao
import com.kagzio.doc.data.local.TrashDao
import com.kagzio.doc.data.mapper.toTrashEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody

@Singleton
class CloudSyncRepository @Inject constructor(
    private val api: AuthApi,
    private val documents: DocumentDao,
    private val folders: FolderDao,
    private val tombstones: SyncTombstoneDao,
    private val trash: TrashDao,
    private val gson: Gson,
    @param:ApplicationContext private val context: Context,
    private val authUserStore: AuthUserStore,
) {
    private val owner: String? get() = authUserStore.user.value?.id
    suspend fun sync(onProgress: suspend (Int) -> Unit) = withContext(Dispatchers.IO) {
        val userId = owner ?: return@withContext
        tombstones.pending().filter { it.ownerUserId == userId }.forEach { pending ->
            val deleted = api.deleteSyncItem(pending.kind, pending.syncId)
            check(deleted.isSuccessful) { "Unable to sync deletion (${deleted.code()})" }
            tombstones.remove(pending.id)
        }
        val remote = linkedMapOf<Pair<String, String>, CloudSyncItem>()
        var cursor: String? = null
        do {
            val response = api.syncManifest(cursor = cursor)
            check(response.isSuccessful) { "Unable to fetch cloud manifest (${response.code()})" }
            val page = requireNotNull(response.body())
            page.items.forEach { remote[it.kind to it.syncId] = it }
            cursor = page.nextCursor
        } while (cursor != null)

        val localFolders = folders.getAllFolders().filter { it.ownerUserId == userId }
        val localDocuments = documents.getAllDocuments().filter { it.ownerUserId == userId }
        val total = (localFolders.size + localDocuments.size).coerceAtLeast(1)
        var completed = 0
        for (folder in localFolders) {
            val fingerprint = fingerprint(folderPayload(folder))
            val cloud = remote["folder" to folder.syncId]
            val remoteIsOnlyChangedCopy = cloud != null && folder.syncFingerprint == fingerprint &&
                cloud.metadataFingerprint != folder.syncFingerprint
            if (!remoteIsOnlyChangedCopy && (cloud == null || cloud.metadataFingerprint != fingerprint)) {
                val conflict = cloud != null && folder.syncFingerprint != null &&
                    folder.syncFingerprint != fingerprint && cloud.metadataFingerprint != folder.syncFingerprint
                val syncId = if (conflict) UUID.randomUUID().toString().also { folders.reassignSyncId(folder.syncId, it) } else folder.syncId
                val base = if (conflict) 0 else cloud?.revision ?: 0
                val payload = folderPayload(folder)
                val ack = api.putSyncItem("folder", syncId, SyncItemRequest(syncId, payload, fingerprint, null, base))
                check(ack.isSuccessful) { "Unable to sync folder (${ack.code()})" }
                val saved = requireNotNull(ack.body())
                folders.acknowledgeSync(syncId, saved.revision, fingerprint)
            } else if (folder.syncRevision != cloud!!.revision) {
                folders.acknowledgeSync(folder.syncId, cloud.revision, fingerprint)
            }
            completed++
            onProgress(completed * 100 / total)
        }

        for (item in remote.values.filter { it.deletedAt != null }) {
            when (item.kind) {
                "document" -> {
                    val local = localDocuments.firstOrNull { it.syncId == item.syncId } ?: continue
                    val localPayload = documentPayload(local, documentAssets(local), local.folderId?.let { id -> folders.getAllFolders().firstOrNull { it.id == id }?.syncId })
                    val localFingerprint = fingerprint(localPayload)
                    if (local.syncFingerprint != null && local.syncFingerprint != localFingerprint) {
                        documents.reassignSyncId(local.syncId, UUID.randomUUID().toString())
                    } else {
                        trash.insert(local.toTrashEntity(System.currentTimeMillis()))
                        documents.deleteDocumentById(local.id)
                    }
                }
                "folder" -> {
                    val local = localFolders.firstOrNull { it.syncId == item.syncId } ?: continue
                    val localFingerprint = fingerprint(folderPayload(local))
                    if (local.syncFingerprint != null && local.syncFingerprint != localFingerprint) {
                        folders.reassignSyncId(local.syncId, UUID.randomUUID().toString())
                    } else {
                        folders.orphanDocumentsInFolder(local.id)
                        folders.delete(local.id)
                    }
                }
            }
        }

        val foldersById = localFolders.associateBy { it.id }
        val localDocs = localDocuments
        for (document in localDocs) {
            val assets = documentAssets(document)
            val payload = documentPayload(document, assets, document.folderId?.let { foldersById[it]?.syncId })
            val fingerprint = fingerprint(payload)
            val cloud = remote["document" to document.syncId]
            val remoteIsOnlyChangedCopy = cloud != null && document.syncFingerprint == fingerprint &&
                cloud.metadataFingerprint != document.syncFingerprint
            if (!remoteIsOnlyChangedCopy && (cloud == null || cloud.metadataFingerprint != fingerprint)) {
                val conflict = cloud != null && document.syncFingerprint != null &&
                    document.syncFingerprint != fingerprint && cloud.metadataFingerprint != document.syncFingerprint
                val syncId = if (conflict) UUID.randomUUID().toString().also { documents.reassignSyncId(document.syncId, it) } else document.syncId
                val base = if (conflict) 0 else cloud?.revision ?: 0
                assets.forEach { asset ->
                    val blob = api.putSyncBlob(asset.hash, File(asset.path).asRequestBody("application/octet-stream".toMediaType()))
                    check(blob.isSuccessful) { "Unable to upload document content (${blob.code()})" }
                }
                val contentHash = assets.firstOrNull()?.hash
                val ack = api.putSyncItem("document", syncId, SyncItemRequest(syncId, payload, fingerprint, contentHash, base))
                check(ack.isSuccessful) { "Unable to sync document (${ack.code()})" }
                val saved = requireNotNull(ack.body())
                documents.acknowledgeSync(syncId, saved.revision, fingerprint)
            } else if (document.syncRevision != cloud!!.revision) {
                documents.acknowledgeSync(document.syncId, cloud.revision, fingerprint)
            }
            completed++
            onProgress(completed * 100 / total)
        }

        // Restore cloud-only records and cloud-updated records whose local copy is unchanged
        // from its last acknowledged fingerprint. Trash is deliberately never scanned.
        val restoreOrder = remote.values.filter { it.kind == "folder" } + remote.values.filter { it.kind == "document" }
        for (item in restoreOrder) {
            if (item.deletedAt != null) continue
            when (item.kind) {
                "folder" -> {
                    val local = folders.getAllFolders().firstOrNull { it.syncId == item.syncId }
                    val localFingerprint = local?.let { fingerprint(folderPayload(it)) }
                    if (local == null || (local.syncFingerprint == localFingerprint && item.metadataFingerprint != localFingerprint)) {
                        val p = decode<FolderPayload>(item.payload)
                        folders.upsert(FolderEntity(
                            id = local?.id ?: UUID.randomUUID().toString(), label = p.label, description = p.description,
                            color = p.color, isSeed = p.isSeed, createdAt = p.createdAt, lastUpdatedAt = p.lastUpdatedAt,
                            syncId = item.syncId, syncRevision = item.revision, syncFingerprint = item.metadataFingerprint,
                            ownerUserId = userId,
                        ))
                    }
                }
                "document" -> {
                    val local = documents.getAllDocuments().firstOrNull { it.syncId == item.syncId }
                    val localFingerprint = local?.let { fingerprint(documentPayload(it, documentAssets(it), it.folderId?.let { id -> folders.getAllFolders().firstOrNull { folder -> folder.id == id }?.syncId })) }
                    if (local == null || (local.syncFingerprint == localFingerprint && item.metadataFingerprint != localFingerprint)) {
                        val p = decode<DocumentPayload>(item.payload)
                        val localFolderId = p.folderSyncId?.let { syncId -> folders.getAllFolders().firstOrNull { it.syncId == syncId }?.id }
                        val pathBySlot = mutableMapOf<String, MutableList<String>>()
                        p.assets.forEach { asset ->
                            val response = api.getSyncBlob(asset.hash)
                            check(response.isSuccessful) { "Unable to download document content (${response.code()})" }
                            val destination = File(context.filesDir, "cloud-sync/${item.syncId}/${asset.fileName}")
                            destination.parentFile?.mkdirs()
                            if (!destination.isFile || sha256(destination) != asset.hash) {
                                response.body()!!.byteStream().use { input ->
                                    destination.outputStream().use { output -> input.copyTo(output) }
                                }
                            }
                            val paths = pathBySlot.getOrPut(asset.slot) { mutableListOf() }
                            while (paths.size <= asset.index) paths.add("")
                            paths[asset.index] = destination.absolutePath
                        }
                        val pagePaths = pathBySlot["page"].orEmpty()
                        val restored = DocumentEntity(
                            id = local?.id ?: 0, title = p.title, createdAt = p.createdAt, pageCount = p.pageCount,
                            pagePaths = pagePaths, pdfPath = pathBySlot["pdf"]?.firstOrNull(), summary = p.summary,
                            keyPoints = p.keyPoints, hashtags = p.hashtags, documentType = p.documentType,
                            sourcePath = pathBySlot["source"]?.firstOrNull(), thumbnailPath = pathBySlot["thumbnail"]?.firstOrNull(),
                            folderId = localFolderId, isFavourite = p.isFavourite, syncId = item.syncId,
                            syncRevision = item.revision, syncFingerprint = item.metadataFingerprint,
                            originalFileName = p.originalFileName?.ifBlank { null } ?: p.assets.firstOrNull()?.fileName ?: "document.pdf",
                            ownerUserId = userId,
                        )
                        documents.upsert(restored)
                    }
                }
            }
        }
        onProgress(100)
    }

    private fun documentAssets(document: DocumentEntity): List<FileAsset> = buildList {
        document.pagePaths.forEachIndexed { index, path -> add(FileAsset("page", index, File(path))) }
        document.pdfPath?.let { add(FileAsset("pdf", 0, File(it))) }
        document.sourcePath?.let { add(FileAsset("source", 0, File(it))) }
        document.thumbnailPath?.let { add(FileAsset("thumbnail", 0, File(it))) }
    }.filter { it.file.isFile }.map { it.copy(hash = sha256(it.file)) }

    private fun documentPayload(document: DocumentEntity, assets: List<FileAsset>, folderSyncId: String?) = mapOf<String, Any?>(
        "title" to document.title, "createdAt" to document.createdAt, "pageCount" to document.pageCount,
        "originalFileName" to document.originalFileName,
        "summary" to document.summary, "keyPoints" to document.keyPoints, "hashtags" to document.hashtags,
        "documentType" to document.documentType, "folderSyncId" to folderSyncId, "isFavourite" to document.isFavourite,
        "assets" to assets.map { mapOf("slot" to it.slot, "index" to it.index, "hash" to it.hash, "fileName" to it.file.name) },
    )

    private fun folderPayload(folder: FolderEntity) = mapOf<String, Any?>(
        "label" to folder.label, "description" to folder.description, "color" to folder.color,
        "isSeed" to folder.isSeed, "createdAt" to folder.createdAt, "lastUpdatedAt" to folder.lastUpdatedAt,
    )

    private fun fingerprint(value: Any): String = sha256(gson.toJson(value).toByteArray())
    private inline fun <reified T> decode(value: Any): T = gson.fromJson(gson.toJson(value), T::class.java)
    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private data class FileAsset(val slot: String, val index: Int, val file: File, val hash: String = "") {
        val path: String get() = file.absolutePath
        val fileName: String get() = file.name
    }
    private data class FolderPayload(val label: String, val description: String, val color: Long, val isSeed: Boolean, val createdAt: Long, val lastUpdatedAt: Long)
    private data class DocumentPayload(
        val title: String, val originalFileName: String?, val createdAt: Long, val pageCount: Int, val summary: String?, val keyPoints: List<String>?,
        val hashtags: List<String>?, val documentType: Int, val folderSyncId: String?, val isFavourite: Boolean,
        val assets: List<AssetPayload>,
    )
    private data class AssetPayload(val slot: String, val index: Int, val hash: String, val fileName: String)
}
