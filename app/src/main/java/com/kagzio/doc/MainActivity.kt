package com.kagzio.doc

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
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
import com.kagzio.doc.data.local.SettingsPreferences
import com.kagzio.doc.presentation.navigation.AppNavGraph
import com.kagzio.doc.presentation.scanner.ExternalOpenIntentHolder
import com.kagzio.doc.presentation.scanner.PendingScanPagesHolder
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.ScanAppTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var pendingScanPages: PendingScanPagesHolder
    @Inject lateinit var externalOpenIntentHolder: ExternalOpenIntentHolder
    @Inject lateinit var settingsPreferences: SettingsPreferences

    private var isUnlocked by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Capture an external "open with" (PDF/CSV) intent before composing so AppNavGraph can
        // import and open it exactly once, even on a warm start (onNewIntent).
        externalOpenIntentHolder.submit(intent?.takeIf { isExternalOpenIntent(it) })
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(
                PrimaryBlue.toArgb()
            )
        )
        setContent {
            ScanAppTheme(darkTheme = false) {
                val appLockEnabled by settingsPreferences.appLockEnabled.collectAsStateWithLifecycle()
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
        }
    }

    override fun onStop() {
        super.onStop()
        if (settingsPreferences.appLockEnabled.value) {
            isUnlocked = false
        }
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
            .setTitle("Unlock Cogzio")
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
            text = "Cogzio is Locked",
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
