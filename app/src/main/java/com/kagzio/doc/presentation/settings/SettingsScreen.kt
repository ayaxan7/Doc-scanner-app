package com.kagzio.doc.presentation.settings

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kagzio.doc.BuildConfig
import com.kagzio.doc.R
import com.kagzio.doc.presentation.common.components.InviteAndShareCard
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.data.worker.CloudSyncScheduler

private fun tightStyle(
    fontSize: Int,
    fontWeight: FontWeight = FontWeight.Normal,
    color: Color = Color.Unspecified,
): TextStyle = TextStyle(
    fontSize = fontSize.sp,
    lineHeight = fontSize.sp,
    fontWeight = fontWeight,
    color = color,
)

private val TextDarkColor = Color(0xFF1E293B)
private val TextMutedColor = Color(0xFF64748B)
private val DividerColor = Color(0xFFF1F5F9)

@Composable
fun SettingsScreen(
    onSignIn: () -> Unit = {},
    onBack: () -> Unit = {},
    onShareApp: () -> Unit = {},
    settingsViewModel: SettingsViewModel = hiltViewModel(),
) {
    val appLockEnabled by settingsViewModel.appLockEnabled.collectAsStateWithLifecycle()
    val notificationsEnabled by settingsViewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val favouriteDocumentsEnabled by settingsViewModel.favouriteDocumentsEnabled.collectAsStateWithLifecycle()
    val cloudSyncEnabled by settingsViewModel.cloudSyncEnabled.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingCloudSyncEnable by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && pendingCloudSyncEnable) {
            settingsViewModel.setCloudSyncEnabled(true)
            CloudSyncScheduler.enable(context)
        } else if (pendingCloudSyncEnable) {
            Toast.makeText(
                context,
                "Allow notifications to see cloud-sync progress.",
                Toast.LENGTH_LONG,
            ).show()
        }
        pendingCloudSyncEnable = false
    }

    SettingsContent(
        versionName = BuildConfig.VERSION_NAME,
        appLockEnabled = appLockEnabled,
        notificationsEnabled = notificationsEnabled,
        favouriteDocumentsEnabled = favouriteDocumentsEnabled,
        cloudSyncEnabled = cloudSyncEnabled,
        onBack = onBack,
        onAppLockToggle = { enabled ->
            if (enabled) {
                val biometricManager = BiometricManager.from(context)
                val canAuth = biometricManager.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
                if (canAuth == BiometricManager.BIOMETRIC_SUCCESS) {
                    settingsViewModel.setAppLockEnabled(true)
                } else {
                    Toast.makeText(
                        context,
                        "Set up a device PIN, pattern, or biometric in system settings first",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            } else {
                settingsViewModel.setAppLockEnabled(false)
            }
        },
        onNotificationsToggle = settingsViewModel::setNotificationsEnabled,
        onFavouriteDocumentsToggle = settingsViewModel::setFavouriteDocumentsEnabled,
        onCloudSyncToggle = { enabled ->
            if (enabled && !settingsViewModel.isAuthenticated) {
                onSignIn()
            } else if (!enabled) {
                settingsViewModel.setCloudSyncEnabled(false)
                CloudSyncScheduler.disable(context)
            } else if (
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                pendingCloudSyncEnable = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                settingsViewModel.setCloudSyncEnabled(true)
                CloudSyncScheduler.enable(context)
            }
        },
        onShareApp = onShareApp,
    )
}

@Composable
fun SettingsContent(
    versionName: String,
    appLockEnabled: Boolean,
    notificationsEnabled: Boolean,
    favouriteDocumentsEnabled: Boolean,
    cloudSyncEnabled: Boolean = false,
    onBack: () -> Unit = {},
    onAppLockToggle: (Boolean) -> Unit = {},
    onNotificationsToggle: (Boolean) -> Unit = {},
    onFavouriteDocumentsToggle: (Boolean) -> Unit = {},
    onCloudSyncToggle: (Boolean) -> Unit = {},
    onShareApp: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            SettingsTopBar(onBack = onBack)
        },
        containerColor = Color.White,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        ) {
            // Version
            item {
                Text(
                    text = "Version $versionName",
                    style = tightStyle(16, FontWeight.SemiBold, TextDarkColor),
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = DividerColor, thickness = 1.dp)
            }

            // App Lock
            item {
                SettingsToggleRow(
                    iconRes = R.drawable.ic_profile_settings,
                    title = "App Lock",
                    subtitle = "PIN or Biometric unlock",
                    checked = appLockEnabled,
                    onCheckedChange = onAppLockToggle,
                )
                HorizontalDivider(color = DividerColor, thickness = 1.dp)
            }

            item {
                SettingsToggleRow(
                    iconRes = R.drawable.ic_google_drive_sync,
                    title = "G-Drive Sync",
                    subtitle = "Back up and sync your files with your Google account",
                    checked = cloudSyncEnabled,
                    onCheckedChange = onCloudSyncToggle,
                )
                HorizontalDivider(color = DividerColor, thickness = 1.dp)
            }

            // Notifications
            item {
                SettingsToggleRow(
                    iconRes = R.drawable.ic_notifications,
                    title = "Notifications",
                    subtitle = "Push alerts for new activity",
                    checked = notificationsEnabled,
                    onCheckedChange = onNotificationsToggle,
                )
                HorizontalDivider(color = DividerColor, thickness = 1.dp)
            }

            // Favourite Documents
            item {
                SettingsToggleRow(
                    iconRes = R.drawable.ic_profile_heart,
                    title = "Favourite Documents",
                    subtitle = "Show favourite documents on home screen",
                    checked = favouriteDocumentsEnabled,
                    onCheckedChange = onFavouriteDocumentsToggle,
                )
                HorizontalDivider(color = DividerColor, thickness = 1.dp)
            }

            // Invite & Share
            item {
                Spacer(modifier = Modifier.height(24.dp))
                InviteAndShareCard(onShareNow = onShareApp)
            }

            // Proudly Made in India
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_heart),
                        contentDescription = "Made in India",
                        tint = PrimaryBlue,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Proudly Made in India",
                        style = tightStyle(13, FontWeight.SemiBold, PrimaryBlue),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsTopBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(PrimaryBlue)
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
            )
        }
        Text(
            text = "Settings",
            style = tightStyle(20, FontWeight.Bold, Color.White),
        )
    }
}

@Composable
private fun SettingsToggleRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = title,
                    tint = TextDarkColor,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = tightStyle(16, FontWeight.SemiBold, TextDarkColor),
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = PrimaryBlue,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = Color(0xFFCBD5E1),
                    uncheckedBorderColor = Color.Transparent,
                ),
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = subtitle,
            style = tightStyle(13, FontWeight.Normal, TextMutedColor),
        )
    }
}
