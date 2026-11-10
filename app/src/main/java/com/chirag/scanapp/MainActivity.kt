package com.chirag.scanapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import com.chirag.scanapp.presentation.navigation.AppNavGraph
import com.chirag.scanapp.presentation.home.HomeScreen
import com.chirag.scanapp.presentation.scanner.ExternalOpenIntentHolder
import com.chirag.scanapp.presentation.scanner.PendingScanPagesHolder
import com.chirag.scanapp.presentation.theme.PrimaryBlue
import com.chirag.scanapp.presentation.theme.ScanAppTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var pendingScanPages: PendingScanPagesHolder
    @Inject lateinit var externalOpenIntentHolder: ExternalOpenIntentHolder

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
                NotificationPermissionRequest()
                AppNavGraph(
                    pendingScanPages = pendingScanPages,
                    externalOpenIntentHolder = externalOpenIntentHolder,
                )
            }
        }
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

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun HomeScreenPreview() {
    ScanAppTheme(dynamicColor = false) {
                HomeScreen(onStartScan = {}, onUpload = {})
    }
}
