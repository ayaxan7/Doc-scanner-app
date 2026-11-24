package com.kagzio.doc.presentation.scanner

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kagzio.doc.presentation.scanner.camera.CameraController
import com.kagzio.doc.presentation.theme.PrimaryBlue
import java.io.File
import java.net.URLEncoder

@Composable
fun CameraScreen(
    viewModel: ScanViewModel,
    onCaptured: (String) -> Unit,
    onDone: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    var hasPermission by remember {
        mutableStateOf(context.hasCameraPermission())
    }
    var permanentlyDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        permanentlyDenied = !granted && !context.shouldShowCameraRationale()
    }

    fun requestPermission() {
        permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    // Ask as soon as the screen opens.
    LaunchedEffect(Unit) {
        if (!hasPermission) requestPermission()
    }

    // If the user granted it from Settings and came back, pick it up.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !hasPermission) {
                hasPermission = context.hasCameraPermission()
                if (hasPermission) permanentlyDenied = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (hasPermission) {
            CameraContent(
                viewModel = viewModel,
                onCaptured = onCaptured,
                onDone = onDone,
                onClose = onClose
            )
        } else {
            PermissionRationale(
                permanentlyDenied = permanentlyDenied,
                onRequest = { requestPermission() },
                onOpenSettings = { context.openAppSettings() },
                onClose = onClose
            )
        }
    }
}

@Composable
private fun CameraContent(
    viewModel: ScanViewModel,
    onCaptured: (String) -> Unit,
    onDone: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val cameraController = remember { CameraController(context) }
    var isCapturing by remember { mutableStateOf(false) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val flashOn = uiState.isFlashOn

    LaunchedEffect(flashOn) {
        cameraController.setFlashMode(flashOn)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CameraPreview(
            cameraController = cameraController,
            torchOn = flashOn
        )

        // Top bar: close + flash
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close scanner",
                    tint = Color.White
                )
            }
            IconButton(onClick = { viewModel.toggleFlash() }) {
                Icon(
                    imageVector = if (flashOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                    contentDescription = if (flashOn) "Turn flash off" else "Turn flash on",
                    tint = if (flashOn) Color(0xFFFFD54F) else Color.White
                )
            }
        }

        // Bottom controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (uiState.pages.isNotEmpty()) {
                PageThumbnail(
                    pages = uiState.pages,
                    onClick = { /* preview only */ }
                )
            } else {
                Spacer(modifier = Modifier.size(72.dp))
            }

            CaptureButton(
                enabled = !isCapturing,
                onClick = {
                    if (isCapturing) return@CaptureButton
                    isCapturing = true
                    val path = viewModel.newCaptureFile()
                    cameraController.capture(File(path)) { success ->
                        isCapturing = false
                        if (success) {
                            onCaptured(URLEncoder.encode(path, "UTF-8"))
                        }
                    }
                }
            )

            if (uiState.pages.isNotEmpty()) {
                DoneButton(onClick = onDone)
            } else {
                Spacer(modifier = Modifier.size(72.dp))
            }
        }
    }
}

@Composable
private fun CameraPreview(
    cameraController: CameraController,
    torchOn: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var zoomRatio by remember { mutableFloatStateOf(0f) }

    DisposableEffect(lifecycleOwner, cameraController) {
        cameraController.bindTo(lifecycleOwner, previewView)
        onDispose { cameraController.unbind() }
    }

    LaunchedEffect(torchOn) {
        cameraController.setTorch(torchOn)
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _: androidx.compose.ui.geometry.Offset, _: androidx.compose.ui.geometry.Offset, zoomChange: Float, _: Float ->
                    val newZoom = (zoomRatio + (zoomChange - 1f) * 0.5f).coerceIn(0f, 1f)
                    zoomRatio = newZoom
                    cameraController.setLinearZoom(newZoom)
                }
            }
    )
}

@Composable
private fun PageThumbnail(
    pages: List<String>,
    onClick: () -> Unit
) {
    Box(modifier = Modifier.size(72.dp)) {
        AsyncImage(
            model = File(pages.last()),
            contentDescription = "Last scanned page",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .border(2.dp, Color.White, RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
        )
        if (pages.size > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(PrimaryBlue),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pages.size.toString(),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CaptureButton(
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(80.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (enabled) 1f else 0.5f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .border(3.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
        )
    }
}

@Composable
private fun DoneButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(PrimaryBlue)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = "Done scanning",
            tint = Color.White,
            modifier = Modifier.size(36.dp)
        )
    }
}

@Composable
private fun PermissionRationale(
    permanentlyDenied: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = if (permanentlyDenied) {
                "Camera permission is turned off. Enable it in Settings to scan documents."
            } else {
                "Camera access is needed to scan documents"
            },
            color = Color.White,
            fontSize = 16.sp
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (permanentlyDenied) "Open Settings" else "Grant permission",
            color = Color(0xFF90CAF9),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(50.dp))
                .clickable(
                    onClick = if (permanentlyDenied) onOpenSettings else onRequest
                )
                .padding(horizontal = 20.dp, vertical = 10.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Cancel",
            color = Color.Gray,
            fontSize = 15.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(50.dp))
                .clickable(onClick = onClose)
                .padding(horizontal = 20.dp, vertical = 10.dp)
        )
    }
}

private fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

private fun Context.shouldShowCameraRationale(): Boolean =
    (this as? android.app.Activity)
        ?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
        ?: true

private fun Context.openAppSettings() {
    startActivity(
        Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}
