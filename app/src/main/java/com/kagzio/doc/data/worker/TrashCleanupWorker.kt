package com.kagzio.doc.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.kagzio.doc.domain.repository.TrashRepository
import com.kagzio.doc.domain.time.CloudTimeProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * EntryPoint to inject repositories into WorkManager worker.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface TrashWorkerEntryPoint {
    fun trashRepository(): TrashRepository
    fun cloudTimeProvider(): CloudTimeProvider
}

/**
 * WorkManager worker executing daily at 12:00 AM IST to purge documents
 * that have been in the Trash bin for 30 or more days using cloud time.
 */
class TrashCleanupWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                TrashWorkerEntryPoint::class.java,
            )
            val nowMillis = entryPoint.cloudTimeProvider().nowMillis()
            entryPoint.trashRepository().purgeExpiredDocuments(nowMillis)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
