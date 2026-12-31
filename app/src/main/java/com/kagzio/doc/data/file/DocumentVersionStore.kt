package com.kagzio.doc.data.file

import com.google.gson.Gson
import com.kagzio.doc.data.local.DocumentEntity
import java.io.File
import java.security.MessageDigest
import java.util.UUID

data class DocumentVersion(val id: String, val timestamp: Long, val fingerprint: String, val document: DocumentEntity)

/** Immutable local snapshots. Published by directory rename before any older snapshot is pruned. */
class DocumentVersionStore(private val root: File) {
    private val gson = Gson()

    private fun directory(document: DocumentEntity): File = File(root, document.syncId)

    @Synchronized
    fun list(document: DocumentEntity): List<DocumentVersion> = directory(document).listFiles().orEmpty()
        .filter { it.isDirectory && !it.name.startsWith("pending-") }
        .mapNotNull { folder -> runCatching {
            gson.fromJson(File(folder, "version.json").readText(), DocumentVersion::class.java)
        }.getOrNull() }
        .filter { it.document.ownerUserId == document.ownerUserId }
        .sortedByDescending { it.timestamp }

    @Synchronized
    fun checkpoint(document: DocumentEntity): List<DocumentVersion> {
        val existing = list(document)
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("${document.title}\u0000${document.documentType}\u0000".toByteArray())
        val paths = document.pagePaths + listOfNotNull(document.sourcePath)
        if (paths.isEmpty()) return existing
        paths.forEach { path ->
            val file = File(path)
            check(file.isFile) { "A document file is missing; its previous versions have been kept." }
            digest.update(file.length().toString().toByteArray())
            file.inputStream().use { input ->
                val bytes = ByteArray(8192)
                while (true) { val count = input.read(bytes); if (count < 0) break; digest.update(bytes, 0, count) }
            }
        }
        val fingerprint = digest.digest().joinToString("") { "%02x".format(it) }
        if (existing.firstOrNull()?.fingerprint == fingerprint) return existing
        val parent = directory(document).apply { mkdirs() }
        val id = UUID.randomUUID().toString()
        val staging = File(parent, "pending-$id").apply { mkdirs() }
        val destination = File(parent, id)
        fun copy(path: String, name: String): String {
            val original = File(path)
            val filename = "$name.${original.extension}"
            original.copyTo(File(staging, filename))
            return File(destination, filename).absolutePath
        }
        try {
            val snapshot = document.copy(
                pagePaths = document.pagePaths.mapIndexed { index, path -> copy(path, "page-$index") },
                sourcePath = document.sourcePath?.let { copy(it, "source") },
                thumbnailPath = document.thumbnailPath?.takeIf { File(it).isFile }?.let { copy(it, "thumbnail") },
                pdfPath = null,
            )
            val version = DocumentVersion(id, maxOf(System.currentTimeMillis(), (existing.firstOrNull()?.timestamp ?: 0) + 1), fingerprint, snapshot)
            File(staging, "version.json").writeText(gson.toJson(version))
            check(staging.renameTo(destination)) { "Could not save document history." }
            val versions = list(document)
            versions.drop(10).forEach { File(parent, it.id).deleteRecursively() }
            return versions.take(10)
        } finally { staging.deleteRecursively() }
    }

    @Synchronized
    fun restore(current: DocumentEntity, versionId: String, workingRoot: File): DocumentEntity {
        val version = list(current).firstOrNull { it.id == versionId } ?: error("This version is no longer available.")
        val working = File(workingRoot, UUID.randomUUID().toString()).apply { mkdirs() }
        fun copy(path: String): String = File(path).copyTo(File(working, File(path).name)).absolutePath
        val restored = current.copy(title = version.document.title,
            pagePaths = version.document.pagePaths.map(::copy), pageCount = version.document.pageCount,
            sourcePath = version.document.sourcePath?.let(::copy),
            thumbnailPath = version.document.thumbnailPath?.let(::copy), pdfPath = null,
            documentType = version.document.documentType, summary = version.document.summary,
            keyPoints = version.document.keyPoints, hashtags = version.document.hashtags,
            updatedAt = System.currentTimeMillis())
        // Copy first: checkpointing may prune the selected oldest version at the ten-version limit.
        checkpoint(current)
        return restored
    }
}
