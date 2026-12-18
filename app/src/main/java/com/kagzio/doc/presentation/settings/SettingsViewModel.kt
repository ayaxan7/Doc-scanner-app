package com.kagzio.doc.presentation.settings

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.data.drive.DriveAuthorizationStep
import com.kagzio.doc.data.drive.DriveLinkException
import com.kagzio.doc.data.drive.GoogleDriveAuthManager
import com.kagzio.doc.data.local.DriveAccountEntity
import com.kagzio.doc.data.local.SettingsPreferences
import com.kagzio.doc.data.worker.CloudSyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SettingsDriveEvent {
    data class LaunchConsent(val intentSender: android.app.PendingIntent) : SettingsDriveEvent
    data class ShowMessage(val message: String) : SettingsDriveEvent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settingsPreferences: SettingsPreferences,
    private val userStore: com.kagzio.doc.data.auth.AuthUserStore,
    private val driveAuthManager: GoogleDriveAuthManager,
) : ViewModel() {
    val isAuthenticated: Boolean get() = userStore.user.value != null

    val appLockEnabled: StateFlow<Boolean> = settingsPreferences.appLockEnabled
    val notificationsEnabled: StateFlow<Boolean> = settingsPreferences.notificationsEnabled
    val favouriteDocumentsEnabled: StateFlow<Boolean> = settingsPreferences.favouriteDocumentsEnabled
    val cloudSyncEnabled: StateFlow<Boolean> = settingsPreferences.cloudSyncEnabled

    val linkedDriveAccount: StateFlow<DriveAccountEntity?> = driveAuthManager.observeLinkedAccount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _isLinkingDrive = MutableStateFlow(false)
    val isLinkingDrive: StateFlow<Boolean> = _isLinkingDrive.asStateFlow()

    private val _driveError = MutableStateFlow<String?>(null)
    val driveError: StateFlow<String?> = _driveError.asStateFlow()

    private val _events = MutableSharedFlow<SettingsDriveEvent>()
    val events = _events.asSharedFlow()

    fun setAppLockEnabled(enabled: Boolean) {
        settingsPreferences.setAppLockEnabled(enabled)
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        settingsPreferences.setNotificationsEnabled(enabled)
    }

    fun setFavouriteDocumentsEnabled(enabled: Boolean) {
        settingsPreferences.setFavouriteDocumentsEnabled(enabled)
    }

    fun startDriveConnection() {
        viewModelScope.launch {
            _isLinkingDrive.value = true
            _driveError.value = null
            try {
                when (val step = driveAuthManager.beginAuthorization()) {
                    is DriveAuthorizationStep.NeedsConsent -> {
                        _events.emit(SettingsDriveEvent.LaunchConsent(step.intentSender))
                    }
                    is DriveAuthorizationStep.Linked -> {
                        onDriveLinked(step.account)
                    }
                }
            } catch (e: DriveLinkException) {
                _driveError.value = e.message
                _events.emit(SettingsDriveEvent.ShowMessage(e.message ?: "Unable to connect Google Drive."))
            } catch (e: Exception) {
                val msg = e.message ?: "Unable to connect Google Drive."
                _driveError.value = msg
                _events.emit(SettingsDriveEvent.ShowMessage(msg))
            } finally {
                _isLinkingDrive.value = false
            }
        }
    }

    fun onGoogleConsentResult(data: Intent?) {
        viewModelScope.launch {
            _isLinkingDrive.value = true
            _driveError.value = null
            try {
                val account = driveAuthManager.handleAuthorizationConsentResult(data)
                onDriveLinked(account)
            } catch (e: Exception) {
                val msg = e.message ?: "Google Drive authorization was not granted."
                _driveError.value = msg
                _events.emit(SettingsDriveEvent.ShowMessage(msg))
            } finally {
                _isLinkingDrive.value = false
            }
        }
    }

    fun clearDriveError() {
        _driveError.value = null
    }

    fun disableDriveSync() {
        val userId = userStore.user.value?.id ?: return
        viewModelScope.launch {
            _isLinkingDrive.value = true
            _driveError.value = null
            try {
                val googleId = driveAuthManager.disconnect(userId)
                settingsPreferences.setCloudSyncEnabled(false)
                CloudSyncScheduler.disable(context, userId, googleId)
                _events.emit(SettingsDriveEvent.ShowMessage("Google Drive disconnected."))
            } catch (e: Exception) {
                val msg = e.message ?: "Unable to disconnect Google Drive."
                _driveError.value = msg
                _events.emit(SettingsDriveEvent.ShowMessage(msg))
            } finally {
                _isLinkingDrive.value = false
            }
        }
    }

    private fun onDriveLinked(account: DriveAccountEntity) {
        settingsPreferences.setCloudSyncEnabled(true)
        CloudSyncScheduler.enable(context, account.kagzioUserId, account.googleAccountId)
    }
}
