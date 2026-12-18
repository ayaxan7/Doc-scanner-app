package com.kagzio.doc.data.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

object CloudSyncScheduler {
    const val KEY_USER_ID = "kagzio_user_id"
    const val KEY_GOOGLE_ID = "google_account_id"
    const val WORK_TAG = "kagzio_drive_sync"

    fun uniqueOnceName(userId: String, googleAccountId: String): String =
        "drive_sync_once_${userId}_${googleAccountId}"

    fun uniquePeriodicName(userId: String, googleAccountId: String): String =
        "drive_sync_periodic_${userId}_${googleAccountId}"

    fun enable(context: Context, userId: String = "", googleAccountId: String = "") {
        if (userId.isBlank() || googleAccountId.isBlank()) return
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val data = inputData(userId, googleAccountId)
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueOnceName(userId, googleAccountId),
            ExistingWorkPolicy.KEEP,
            syncRequest(constraints, data).build(),
        )
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            uniquePeriodicName(userId, googleAccountId),
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<CloudSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setInputData(data)
                .addTag(WORK_TAG)
                .build(),
        )
    }

    fun enqueueNow(context: Context, userId: String = "", googleAccountId: String = "") {
        if (userId.isBlank() || googleAccountId.isBlank()) return
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueOnceName(userId, googleAccountId),
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            syncRequest(constraints, inputData(userId, googleAccountId)).build(),
        )
    }

    fun disable(context: Context, userId: String? = null, googleAccountId: String? = null) {
        val wm = WorkManager.getInstance(context)
        if (!userId.isNullOrBlank() && !googleAccountId.isNullOrBlank()) {
            wm.cancelUniqueWork(uniqueOnceName(userId, googleAccountId))
            wm.cancelUniqueWork(uniquePeriodicName(userId, googleAccountId))
        } else {
            wm.cancelAllWorkByTag(WORK_TAG)
        }
    }

    private fun inputData(userId: String, googleAccountId: String): Data =
        workDataOf(KEY_USER_ID to userId, KEY_GOOGLE_ID to googleAccountId)

    private fun syncRequest(constraints: Constraints, inputData: Data): OneTimeWorkRequest.Builder =
        OneTimeWorkRequestBuilder<CloudSyncWorker>()
            .setConstraints(constraints)
            .setInputData(inputData)
            .addTag(WORK_TAG)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
}
