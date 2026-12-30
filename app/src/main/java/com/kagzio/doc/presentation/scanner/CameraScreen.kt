package com.kagzio.doc.presentation.scanner

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.window.Dialog
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kagzio.doc.R
import com.kagzio.doc.presentation.scanner.camera.CameraController
import com.kagzio.doc.presentation.theme.PrimaryBlue
import java.io.File
import java.net.URLEncoder
import kotlin.time.Duration.Companion.milliseconds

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

@OptIn(ExperimentalCamera2Interop::class)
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
    var showPages by remember { mutableStateOf(false) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val flashOn = uiState.isFlashOn
    androidx.activity.compose.BackHandler(enabled = isCapturing) { }
    if (showPages && uiState.cameraPages.isNotEmpty()) {
        val pages = uiState.cameraPages
        val pager = rememberPagerState(initialPage = pages.lastIndex, pageCount = { pages.size })
        val scope = rememberCoroutineScope()
        Dialog(onDismissRequest = { showPages = false }) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    Text("${pager.currentPage.coerceAtMost(pages.lastIndex) + 1} / ${pages.size}")
                    IconButton(onClick = {
                        pages.getOrNull(pager.currentPage.coerceAtMost(pages.lastIndex))?.let(viewModel::removeCapturedPage)
                        if (pages.size == 1) showPages = false
                    }, modifier = Modifier.size(40.dp)) {
                        Icon(painterResource(com.kagzio.doc.R.drawable.ic_delete_page), "Delete page", tint = Color.Black, modifier = Modifier.size(22.dp))
                    }
                    IconButton(onClick = { showPages = false }, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.Close, "Close preview", tint = Color.Black) }
                }
                Box(Modifier.fillMaxWidth()) {
                HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().height(380.dp), key = { pages[it] }) { index ->
                    AsyncImage(model = File(pages[index]), contentDescription = "Scanned page ${index + 1}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
                IconButton(
                    onClick = { scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) } },
                    enabled = pager.currentPage > 0 && !pager.isScrollInProgress,
                    modifier = Modifier.align(Alignment.CenterStart).background(Color.White.copy(alpha = 0.9f), CircleShape),
                ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous page") }
                IconButton(
                    onClick = { scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(pages.lastIndex)) } },
                    enabled = pager.currentPage < pages.lastIndex && !pager.isScrollInProgress,
                    modifier = Modifier.align(Alignment.CenterEnd).background(Color.White.copy(alpha = 0.9f), CircleShape),
                ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next page") }
                }
            }
        }
    }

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
            IconButton(onClick = { if (!isCapturing) onClose() }) {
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
            if (uiState.cameraPages.isNotEmpty()) {
                PageThumbnail(
                    pages = uiState.cameraPages,
                    onClick = { showPages = true }
                )
            } else {
                Spacer(modifier = Modifier.size(72.dp))
            }

            CaptureButton(
                isLoading = isCapturing,
                onClick = {
                    if (isCapturing) return@CaptureButton
                    isCapturing = true
                    playCaptureSound(context)
                    val path = viewModel.newCaptureFile()
                    cameraController.capture(File(path)) { success ->
                        isCapturing = false
                        if (success) {
                            onCaptured(path)
                        }
                    }
                }
            )

            if (uiState.cameraPages.isNotEmpty()) {
                DoneButton(onClick = { if (!isCapturing) onDone() })
            } else {
                Spacer(modifier = Modifier.size(72.dp))
            }
        }
    }
}

@OptIn(ExperimentalCamera2Interop::class)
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
    var previewSize by remember { mutableStateOf<IntSize?>(null) }
    var focusPosition by remember { mutableStateOf<Offset?>(null) }
    var focusVisible by remember { mutableStateOf(false) }

    val focusAlpha by animateFloatAsState(
        targetValue = if (focusVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "focusAlpha",
        finishedListener = { alpha ->
            if (alpha == 0f) {
                focusPosition = null
            }
        }
    )

    val focusScale by animateFloatAsState(
        targetValue = if (focusVisible) 1f else 1.3f,
        animationSpec = tween(durationMillis = 200),
        label = "focusScale"
    )

    LaunchedEffect(focusPosition) {
        if (focusPosition != null) {
            focusVisible = true
            delay(1000.milliseconds)
            focusVisible = false
        }
    }

    DisposableEffect(lifecycleOwner, cameraController) {
        cameraController.bindTo(lifecycleOwner, previewView)
        onDispose { cameraController.unbind() }
    }

    LaunchedEffect(torchOn) {
        cameraController.setTorch(torchOn)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { previewSize = it }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { offset ->
                            val width = previewSize?.width ?: 0
                            val height = previewSize?.height ?: 0
                            if (width > 0 && height > 0) {
                                focusPosition = offset
                                cameraController.startFocusAndMetering(offset.x, offset.y, width, height)
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoomChange: Float, _ ->
                        val newZoom = (zoomRatio + (zoomChange - 1f) * 0.5f).coerceIn(0f, 1f)
                        zoomRatio = newZoom
                        cameraController.setLinearZoom(newZoom)
                    }
                }
        )

        val currentFocus = focusPosition
        if (currentFocus != null && focusAlpha > 0f) {
            val density = LocalDensity.current
            val boxSize = 72.dp
            val boxSizePx = with(density) { boxSize.toPx() }
            val halfSizePx = boxSizePx / 2f

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (currentFocus.x - halfSizePx).roundToInt(),
                            y = (currentFocus.y - halfSizePx).roundToInt()
                        )
                    }
                    .size(boxSize)
                    .graphicsLayer {
                        scaleX = focusScale
                        scaleY = focusScale
                        alpha = focusAlpha
                    }
                    .border(
                        width = 1.5.dp,
                        color = Color.White,
                        shape = RoundedCornerShape(4.dp)
                    )
            )
        }
    }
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
        if (pages.isNotEmpty()) {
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

private fun playCaptureSound(context: Context) {
    try {
        val mediaPlayer = MediaPlayer.create(context, R.raw.sound_capture)
        mediaPlayer?.setOnCompletionListener { mp ->
            mp.release()
        }
        mediaPlayer?.start()
    } catch (_: Exception) {
    }
}

@Composable
private fun CaptureButton(
    isLoading: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(80.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(enabled = !isLoading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(46.dp),
                color = PrimaryBlue,
                strokeWidth = 3.5.dp,
                trackColor = Color.LightGray.copy(alpha = 0.3f)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .border(3.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
            )
        }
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
