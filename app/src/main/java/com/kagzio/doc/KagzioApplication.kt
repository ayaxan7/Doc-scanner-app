package com.kagzio.doc

import android.app.Application
import com.kagzio.doc.data.worker.TrashCleanupScheduler
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class KagzioApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        TrashCleanupScheduler.scheduleDailyMidnightIst(this)
        com.kagzio.doc.data.worker.CategorizationScheduler.enqueue(this)
    }
}
