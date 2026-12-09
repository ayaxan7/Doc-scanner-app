package com.kagzio.doc.presentation.settings

import androidx.lifecycle.ViewModel
import com.kagzio.doc.data.local.SettingsPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsPreferences: SettingsPreferences,
    private val userStore: com.kagzio.doc.data.auth.AuthUserStore,
) : ViewModel() {
    val isAuthenticated: Boolean get() = userStore.user.value != null

    val appLockEnabled: StateFlow<Boolean> = settingsPreferences.appLockEnabled
    val notificationsEnabled: StateFlow<Boolean> = settingsPreferences.notificationsEnabled
    val favouriteDocumentsEnabled: StateFlow<Boolean> = settingsPreferences.favouriteDocumentsEnabled
    val cloudSyncEnabled: StateFlow<Boolean> = settingsPreferences.cloudSyncEnabled

    fun setAppLockEnabled(enabled: Boolean) {
        settingsPreferences.setAppLockEnabled(enabled)
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        settingsPreferences.setNotificationsEnabled(enabled)
    }

    fun setFavouriteDocumentsEnabled(enabled: Boolean) {
        settingsPreferences.setFavouriteDocumentsEnabled(enabled)
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        settingsPreferences.setCloudSyncEnabled(enabled)
    }
}
