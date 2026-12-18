package com.kagzio.doc.data.worker

import android.content.Context
import androidx.room.withTransaction
import androidx.work.*
import com.kagzio.doc.core.util.FolderSlug
import com.kagzio.doc.data.local.*
import com.kagzio.doc.data.mapper.toDomain
import com.kagzio.doc.domain.model.CategorizeInput
import com.kagzio.doc.domain.repository.FolderCategorizer
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CategorizationEntryPoint {
    fun database(): ScanDatabase
    fun categorizer(): FolderCategorizer
    fun settings(): SettingsPreferences
    fun users(): com.kagzio.doc.data.auth.AuthUserStore
}

/** Room is the durable queue: unfinished documents remain eligible after process death. */
class CategorizationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val deps = EntryPointAccessors.fromApplication(applicationContext, CategorizationEntryPoint::class.java)
        val db = deps.database()
        var retry = false
        for (doc in db.documentDao().getAllDocuments()) {
            if (isStopped) return@withContext Result.retry()
            val folder = doc.folderId?.let { db.folderDao().getFolder(it) }
            if (folder != null && folder.ownerUserId == doc.ownerUserId) continue
            try {
                val folders = db.folderDao().getAllFolders().filter { it.ownerUserId == doc.ownerUserId }.map { it.toDomain() }
                val text = listOfNotNull(doc.title, doc.summary, doc.keyPoints?.joinToString("\n"), doc.hashtags?.joinToString(" ")).joinToString("\n")
                val paths = doc.pagePaths.filter { java.io.File(it).isFile }
                // Prefer saved analysis. Scans can be categorized even if their preview was closed immediately.
                val input = if (doc.summary.isNullOrBlank() && paths.isNotEmpty()) CategorizeInput.Images(paths, folders)
                    else CategorizeInput.Text(text, folders)
                val category = deps.categorizer().categorize(input)
                check(category.folderLabel.isNotBlank()) { "Empty category" }
                db.withTransaction {
                    val current = db.documentDao().getById(doc.id) ?: return@withTransaction
                    // Login may adopt a guest document while the AI call is in flight.
                    if (current.ownerUserId != doc.ownerUserId) { retry = true; return@withTransaction }
                    val existing = current.folderId?.let { db.folderDao().getFolder(it) }
                    if (existing != null && existing.ownerUserId == current.ownerUserId) return@withTransaction
                    val owned = db.folderDao().getAllFolders().filter { it.ownerUserId == current.ownerUserId }
                    val match = FolderSlug.findBestMatch(category.folderLabel, owned.map { it.toDomain() })
                    val id = match?.id ?: UUID.randomUUID().toString().also {
                        db.folderDao().insert(FolderEntity(id = it, label = category.folderLabel.trim(),
                            description = category.reason, isSeed = false,
                            createdAt = System.currentTimeMillis(), ownerUserId = current.ownerUserId))
                    }
                    db.documentDao().updateFolderId(current.id, id)
                    db.folderDao().updateLastUpdatedAt(id, System.currentTimeMillis())
                }
                if (doc.ownerUserId.isNotEmpty() && deps.users().user.value?.id == doc.ownerUserId && deps.settings().cloudSyncEnabled.value) {
                    val googleId = db.driveAccountDao().getAccount(doc.ownerUserId)?.googleAccountId
                    if (!googleId.isNullOrBlank()) {
                        CloudSyncScheduler.enqueueNow(applicationContext, doc.ownerUserId, googleId)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("CategorizationWorker", "Folder assignment pending for document ${doc.id}", e)
                retry = true
            }
        }
        if (retry) Result.retry() else Result.success()
    }
}

object CategorizationScheduler {
    fun enqueue(context: Context) {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "document_categorization", ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<CategorizationWorker>().setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build())
    }
}
