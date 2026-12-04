package com.kagzio.doc.data.worker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.kagzio.doc.R
import com.kagzio.doc.data.sync.CloudSyncRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CloudSyncWorkerEntryPoint {
    fun cloudSyncRepository(): CloudSyncRepository
}

class CloudSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        createChannel()
        try {
            setForeground(foreground("Syncing your documents", 0))
            val repository = EntryPointAccessors.fromApplication(applicationContext, CloudSyncWorkerEntryPoint::class.java).cloudSyncRepository()
            repository.sync { progress ->
                setProgress(androidx.work.workDataOf("progress" to progress))
                setForeground(foreground("Syncing your documents", progress))
            }
            manager.notify(NOTIFICATION_ID, notification("Your documents are synced", null, true))
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun foreground(message: String, progress: Int) = ForegroundInfo(
        NOTIFICATION_ID,
        notification(message, progress, false),
        if (Build.VERSION.SDK_INT >= 29) android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
    )

    private fun notification(message: String, progress: Int?, completed: Boolean): Notification {
        val builder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.app_logo)
            .setContentTitle("Kagzio Cloud Sync")
            .setContentText(message)
            .setOngoing(!completed)
            .setOnlyAlertOnce(true)
        if (!completed) builder.setProgress(100, progress ?: 0, progress == null)
        return builder.build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Cloud Sync", NotificationManager.IMPORTANCE_LOW),
        )
    }

    companion object {
        const val NOTIFICATION_ID = 7312
        const val CHANNEL_ID = "cloud_sync"
    }
}
