package com.kagzio.doc

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.kagzio.doc.core.update.AppUpdateManager
import com.kagzio.doc.core.update.AppUpdateUiState
import com.kagzio.doc.data.local.SettingsPreferences
import com.kagzio.doc.presentation.navigation.AppNavGraph
import com.kagzio.doc.presentation.scanner.ExternalOpenIntentHolder
import com.kagzio.doc.presentation.scanner.PendingScanPagesHolder
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.ScanAppTheme
import com.kagzio.doc.presentation.update.UpdateProgressBanner
import com.kagzio.doc.presentation.update.UpdateReadyBanner
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import com.razorpay.Checkout
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import com.kagzio.doc.data.auth.AuthUser
import com.kagzio.doc.data.auth.AuthUserStore
import com.kagzio.doc.data.auth.BillingOrder
import org.json.JSONObject
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
@AndroidEntryPoint
class MainActivity : FragmentActivity(), PaymentResultWithDataListener {
    @Inject lateinit var pendingScanPages: PendingScanPagesHolder
    @Inject lateinit var externalOpenIntentHolder: ExternalOpenIntentHolder
    @Inject lateinit var settingsPreferences: SettingsPreferences
    @Inject lateinit var appUpdateManager: AppUpdateManager
    @Inject lateinit var authUserStore: AuthUserStore

    private var isUnlocked by mutableStateOf(false)
    private var paymentSuccess: ((String, String, String) -> Unit)? = null
    private var paymentError: ((String) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Capture an external "open with" (PDF/CSV) intent before composing so AppNavGraph can
        // import and open it exactly once, even on a warm start (onNewIntent).
        externalOpenIntentHolder.submit(intent?.takeIf { isExternalOpenIntent(it) })

        // One-time flexible update check at launch. Runs outside composition so it executes
        // exactly once and does not retrigger on recomposition.
        lifecycleScope.launch {
            val appUpdateInfo = appUpdateManager.checkAvailability()
            if (appUpdateInfo != null &&
                appUpdateManager.uiState.value is AppUpdateUiState.UpdateAvailable
            ) {
                appUpdateManager.startFlexibleUpdate(appUpdateInfo, this@MainActivity)
            }
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(
                PrimaryBlue.toArgb()
            )
        )
        setContent {
            ScanAppTheme(darkTheme = false) {
                val appLockEnabled by settingsPreferences.appLockEnabled.collectAsStateWithLifecycle()
                val uiState by appUpdateManager.uiState.collectAsStateWithLifecycle()

                val content = @Composable {
                    if (appLockEnabled && !isUnlocked) {
                        LaunchedEffect(Unit) {
                            promptBiometricUnlock()
                        }
                        AppLockOverlay(onUnlockClick = { promptBiometricUnlock() })
                    } else {
                        NotificationPermissionRequest()
                        AppNavGraph(
                            pendingScanPages = pendingScanPages,
                            externalOpenIntentHolder = externalOpenIntentHolder,
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Subtle, non-blocking progress banner while the flexible update downloads.
                    val downloading = uiState as? AppUpdateUiState.Downloading
                    if (downloading != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 56.dp), // below the top bar
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            UpdateProgressBanner(
                                progress = downloading.progress,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            content()
                        }
                    } else {
                        content()
                    }

                    // Update-ready banner: persists until the user restarts (install + app restart
                    // is triggered by completeUpdate; we never call exitProcess()/System.exit()).
                    if (uiState is AppUpdateUiState.Downloaded) {
                        UpdateReadyBanner(onRestart = { appUpdateManager.completeUpdate() })
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (settingsPreferences.appLockEnabled.value) {
            isUnlocked = false
        }
    }

    override fun onStart() {
        super.onStart()
        // Reconcile listener after foreground return / Activity recreation without restarting
        // any in-progress download.
        appUpdateManager.ensureListenerRegistered()
    }

    override fun onDestroy() {
        super.onDestroy()
        appUpdateManager.unregisterListener()
        paymentSuccess = null
        paymentError = null
    }

    fun startRazorpayCheckout(
        order: BillingOrder,
        onSuccess: (orderId: String, paymentId: String, signature: String) -> Unit,
        onError: (String) -> Unit,
    ) {
        paymentSuccess = onSuccess
        paymentError = onError
        try {
            val options = JSONObject().apply {
                // The order and signature were created with the backend's key.
                // Use that same public key to prevent test/live key mismatches.
                put("key", order.keyId.ifBlank { BuildConfig.RAZORPAY_KEY_ID })
                put("order_id", order.orderId)
                put("amount", order.amount)
                put("currency", order.currency)
                put("description", order.description)
                put("name", "Kagzio")
                put("theme.color", "#2346B5")
                put("retry", JSONObject().apply { put("enabled", true); put("max_count", 4) })
                authUserStore.user.value?.let { user ->
                    user.phone.takeIf { it.isNotBlank() }?.let { phone ->
                        // Razorpay's Android JSONObject integration expects these flat keys.
                        put("prefill.contact", phone)
                        put("readonly.contact", true)
                    }
                    user.name.takeIf { it.isNotBlank() }?.let { name ->
                        put("prefill.name", name)
                        put("readonly.name", true)
                    }
                }
            }
            val checkout = Checkout().apply {
                setKeyID(order.keyId.ifBlank { BuildConfig.RAZORPAY_KEY_ID })
            }
            checkout.open(this, options)
        } catch (_: Exception) {
            paymentError?.invoke("We couldn't open the payment screen. Please try again.")
            paymentSuccess = null
            paymentError = null
        }
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        val orderId = paymentData?.orderId
        val signature = paymentData?.signature
        if (!razorpayPaymentId.isNullOrBlank() && !orderId.isNullOrBlank() && !signature.isNullOrBlank()) {
            paymentSuccess?.invoke(orderId, razorpayPaymentId, signature)
        } else {
            paymentError?.invoke("Payment completed, but verification details were missing.")
        }
        paymentSuccess = null
        paymentError = null
    }

    override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
        Log.e("Razorpay", "Payment failed: code=$code response=$response")
        paymentError?.invoke("Payment was not completed. Please try again.")
        paymentSuccess = null
        paymentError = null
    }

    private fun promptBiometricUnlock() {
        val biometricManager = BiometricManager.from(this)
        if (biometricManager.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL) != BiometricManager.BIOMETRIC_SUCCESS) {
            isUnlocked = true
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    isUnlocked = true
                }
            },
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Kagzio")
            .setSubtitle("Verify your identity to continue")
            .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(promptInfo)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        externalOpenIntentHolder.submit(intent.takeIf { isExternalOpenIntent(it) })
    }

    private fun isExternalOpenIntent(intent: Intent?): Boolean =
        intent?.action == Intent.ACTION_VIEW && intent.data != null
}

@Composable
fun NotificationPermissionRequest() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val hasPermission by remember {
        mutableStateOf(
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        // Permission result handled; UI can re-check via NotificationHelper if needed.
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun AppLockOverlay(onUnlockClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_profile_settings),
            contentDescription = "App Locked",
            tint = PrimaryBlue,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Kagzio is Locked",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1E293B),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Unlock with PIN or Biometrics",
            fontSize = 14.sp,
            color = Color(0xFF64748B),
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onUnlockClick,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
        ) {
            Text(text = "Unlock", color = Color.White)
        }
    }
}
