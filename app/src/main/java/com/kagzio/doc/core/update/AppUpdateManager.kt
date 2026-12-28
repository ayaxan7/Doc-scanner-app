package com.kagzio.doc.core.update

import android.app.Activity
import android.content.Context
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.InstallState
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hilt singleton wrapping Google Play's official [AppUpdateManager] for the mandatory (immediate)
 * update flow.
 *
 * Owns all Play Core interaction (Application context, no leaks) and exposes update state as a
 * [StateFlow] so Compose collects it lifecycle-aware. Only one update flow is started at a time.
 *
 * Mandatory-only: when an update is available and [AppUpdateType.IMMEDIATE] is allowed, Google Play
 * renders its own blocking immediate-update UI and restarts the app on completion. There is no
 * custom Compose banner or "not now" option by design.
 */
@Singleton
class AppUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val appUpdateManager = AppUpdateManagerFactory.create(context)

    private val _uiState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    private var listener: InstallStateUpdatedListener? = null
    private var isFlowStarted = false

    companion object {
        const val UPDATE_FLOW_REQUEST_CODE = 10_001
        const val UPDATE_IMMEDIATE_REQUEST_CODE = 10_002
    }

    /**
     * One-time check at app launch. Queries Play Store for update availability and, when an
     * immediate (mandatory) update is allowed, exposes [AppUpdateInfo] so the Activity can start
     * the mandatory update flow via Google Play's default UI.
     */
    suspend fun checkAvailability(): AppUpdateInfo? {
        _uiState.value = AppUpdateUiState.Checking
        return kotlinx.coroutines.suspendCancellableCoroutine<AppUpdateInfo?> { cont ->
            val task = appUpdateManager.appUpdateInfo
            task.addOnSuccessListener { info ->
                if (!cont.isActive) return@addOnSuccessListener
                if (com.kagzio.doc.BuildConfig.DEBUG) android.util.Log.d(
                    "KagzioUpdate",
                    "availability=${info.updateAvailability()} version=${info.availableVersionCode()} immediate=${
                        info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                    }"
                )
                val isUpdateAvailable =
                    info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE ||
                            info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                val immediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                if (isUpdateAvailable && immediateAllowed) {
                    _uiState.value = AppUpdateUiState.UpdateAvailable
                } else {
                    _uiState.value = AppUpdateUiState.NoUpdate
                }
                cont.resumeWith(Result.success(info))
            }
            task.addOnFailureListener { e ->
                if (!cont.isActive) return@addOnFailureListener
                if (com.kagzio.doc.BuildConfig.DEBUG) android.util.Log.e(
                    "KagzioUpdate",
                    "Update check failed",
                    e
                )
                _uiState.value = AppUpdateUiState.Error(e.message ?: "update_check_failed")
                cont.resumeWith(Result.success(null))
            }
        }
    }

    /**
     * Starts the immediate (mandatory) update flow. Hands UI over to Google Play's default
     * immediate-update dialog/bottom sheet through [startUpdateFlowForResult] so the user cannot
     * continue using the old version until they update.
     *
     * Safe to call multiple times; only the first call begins a new flow.
     */
    fun startImmediateUpdate(appUpdateInfo: AppUpdateInfo, activity: Activity) {
        if (isFlowStarted) {
            return
        }
        isFlowStarted = true
        registerListener()
        try {
            isFlowStarted = appUpdateManager.startUpdateFlowForResult(
                appUpdateInfo,
                AppUpdateType.IMMEDIATE,
                activity,
                UPDATE_IMMEDIATE_REQUEST_CODE,
            )
            if (!isFlowStarted) _uiState.value = AppUpdateUiState.Error("update_launch_failed")
        } catch (e: Exception) {
            isFlowStarted = false
            _uiState.value = AppUpdateUiState.Error("update_launch_failed")
            if (com.kagzio.doc.BuildConfig.DEBUG) android.util.Log.e(
                "KagzioUpdate",
                "Update launch failed",
                e
            )
        }
    }

    fun onFlowResult() {
        isFlowStarted = false
    }

    fun resumeUpdate(activity: Activity) {
        appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
            if (!activity.isFinishing && !activity.isDestroyed &&
                info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
            ) {
                isFlowStarted = false
                startImmediateUpdate(info, activity)
            }
        }.addOnFailureListener { e ->
            if (com.kagzio.doc.BuildConfig.DEBUG) android.util.Log.e(
                "KagzioUpdate",
                "Resume check failed",
                e
            )
        }
    }

    /**
     * Completes the downloaded update. Kept as a safety net; for immediate updates Play Store
     * triggers installation + app restart automatically.
     */
    fun completeUpdate() {
        appUpdateManager.completeUpdate()
    }

    /**
     * Registers the [InstallStateUpdatedListener] to monitor real download/install progress.
     * Safe to call multiple times; only registers once. Used to reconcile state after foreground
     * return or Activity recreation without restarting the download.
     */
    fun ensureListenerRegistered() {
        registerListener()
    }

    private fun registerListener() {
        if (listener != null) {
            return
        }
        listener = object : InstallStateUpdatedListener {
            override fun onStateUpdate(state: InstallState) {
                when (state.installStatus()) {
                    InstallStatus.INSTALLED -> {
                        _uiState.value = AppUpdateUiState.Idle
                        isFlowStarted = false
                    }

                    InstallStatus.CANCELED, InstallStatus.FAILED -> {
                        _uiState.value = AppUpdateUiState.Error("update_failed")
                        isFlowStarted = false
                    }

                    else -> { /* no UI change */
                    }
                }
            }
        }
        appUpdateManager.registerListener(listener!!)
    }

    fun unregisterListener() {
        isFlowStarted = false
        listener?.let {
            appUpdateManager.unregisterListener(it)
        }
        listener = null
    }
}
