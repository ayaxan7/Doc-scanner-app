package com.kagzio.doc.data.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object TrashCleanupScheduler {

    const val WORK_NAME = "trash_clean up_midnight_ist"

    /**
     * Schedules a periodic daily cleanup worker targeted at 12:00 AM IST (Asia/Kolkata).
     */
    fun scheduleDailyMidnightIst(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        runCatching {
            val initialDelay = calculateInitialDelayToMidnightIst(nowMillis)

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val workRequest = PeriodicWorkRequestBuilder<TrashCleanupWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                workRequest,
            )
        }
    }

    fun calculateInitialDelayToMidnightIst(nowMillis: Long): Long {
        val istTimeZone = TimeZone.getTimeZone("Asia/Kolkata")
        val calendar = Calendar.getInstance(istTimeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (calendar.timeInMillis - nowMillis).coerceAtLeast(0L)
    }
}
