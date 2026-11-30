package com.kagzio.doc.core.update

import android.app.Activity
import android.content.Context
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.InstallState
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.Result
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Hilt singleton wrapping Google Play's official [AppUpdateManager] for the Flexible update flow.
 *
 * Owns all Play Core interaction (Application context, no leaks) and exposes update state as a
 * [StateFlow] so Compose collects it lifecycle-aware. Only one update flow is started at a time.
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
    }

    /**
     * One-time check at app launch. Queries Play Store for update availability and, when a flexible
     * update is allowed, exposes [AppUpdateInfo] so the Activity can start the download flow.
     */
    suspend fun checkAvailability(): AppUpdateInfo? {
        _uiState.value = AppUpdateUiState.Checking
        return kotlinx.coroutines.suspendCancellableCoroutine<AppUpdateInfo?> { cont ->
            val task = appUpdateManager.appUpdateInfo
            task.addOnSuccessListener { info ->
                val isUpdateAvailable =
                    info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                val flexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
                if (isUpdateAvailable && flexibleAllowed) {
                    _uiState.value = AppUpdateUiState.UpdateAvailable
                } else {
                    _uiState.value = AppUpdateUiState.NoUpdate
                }
                cont.resumeWith(Result.success(info))
            }
            task.addOnFailureListener { e ->
                _uiState.value = AppUpdateUiState.Error(e.message ?: "update_check_failed")
                cont.resumeWith(Result.success(null))
            }
        }
    }

    /**
     * Starts the flexible update flow and installs the progress listener. Uses Play Core's
     * [AppUpdateManager.startUpdateFlowForResult] Activity Result API so the download is launched
     * through the given [activity]. Safe to call multiple times; only the first call begins a new
     * download. Subsequent calls reconcile with any in-progress download already reported by the
     * listener.
     */
    fun startFlexibleUpdate(appUpdateInfo: AppUpdateInfo, activity: Activity) {
        if (isFlowStarted) {
            return
        }
        isFlowStarted = true
        registerListener()
        appUpdateManager.startUpdateFlowForResult(
            appUpdateInfo,
            AppUpdateType.FLEXIBLE,
            activity,
            UPDATE_FLOW_REQUEST_CODE,
        )
    }

    /**
     * Completes the downloaded update. Invoked by the user tapping "Restart now" on the ready
     * banner. Triggers Play Store's install + app restart flow.
     */
    fun completeUpdate() {
        appUpdateManager.completeUpdate()
    }

    /**
     * Registers the [InstallStateUpdatedListener] to monitor real download/install progress. Safe to
     * call multiple times; only registers once. Used to reconcile state after foreground return or
     * Activity recreation without restarting the download.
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
                    InstallStatus.DOWNLOADING -> {
                        isFlowStarted = true
                        val progress = computeProgress(state)
                        _uiState.value = AppUpdateUiState.Downloading(progress)
                    }
                    InstallStatus.DOWNLOADED -> {
                        isFlowStarted = true
                        _uiState.value = AppUpdateUiState.Downloaded
                    }
                    InstallStatus.INSTALLED -> {
                        _uiState.value = AppUpdateUiState.Idle
                        isFlowStarted = false
                    }
                    InstallStatus.CANCELED, InstallStatus.FAILED -> {
                        _uiState.value = AppUpdateUiState.Error("update_failed")
                        isFlowStarted = false
                    }
                    else -> { /* no UI change */ }
                }
            }
        }
        appUpdateManager.registerListener(listener!!)
    }

    fun unregisterListener() {
        listener?.let {
            appUpdateManager.unregisterListener(it)
        }
        listener = null
    }

    private fun computeProgress(state: InstallState): Float {
        val total = state.totalBytesToDownload()
        val downloaded = state.bytesDownloaded()
        return if (total <= 0L) {
            0f
        } else {
            (downloaded.toDouble() / total * 100.0).coerceIn(0.0, 100.0).toFloat()
        }
    }
}
