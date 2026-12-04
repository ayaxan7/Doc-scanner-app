package com.kagzio.doc.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class SettingsPreferences @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _appLockEnabled = MutableStateFlow(prefs.getBoolean(KEY_APP_LOCK, false))
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(prefs.getBoolean(KEY_NOTIFICATIONS, true))
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _favouriteDocumentsEnabled = MutableStateFlow(prefs.getBoolean(KEY_FAVOURITES, true))
    val favouriteDocumentsEnabled: StateFlow<Boolean> = _favouriteDocumentsEnabled.asStateFlow()

    private val _cloudSyncEnabled = MutableStateFlow(prefs.getBoolean(KEY_CLOUD_SYNC, false))
    val cloudSyncEnabled: StateFlow<Boolean> = _cloudSyncEnabled.asStateFlow()

    fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK, enabled).apply()
        _appLockEnabled.value = enabled
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply()
        _notificationsEnabled.value = enabled
    }

    fun setFavouriteDocumentsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FAVOURITES, enabled).apply()
        _favouriteDocumentsEnabled.value = enabled
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CLOUD_SYNC, enabled).apply()
        _cloudSyncEnabled.value = enabled
    }

    private companion object {
        const val PREFS_NAME = "kagzio_settings"
        const val KEY_APP_LOCK = "app_lock_enabled"
        const val KEY_NOTIFICATIONS = "notifications_enabled"
        const val KEY_FAVOURITES = "favourite_documents_enabled"
        const val KEY_CLOUD_SYNC = "cloud_sync_enabled"
    }
}
