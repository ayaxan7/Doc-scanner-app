package com.chirag.scanapp.presentation.scanner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.domain.model.ImageSize
import com.chirag.scanapp.domain.model.Quad
import com.chirag.scanapp.presentation.scanner.components.CropOverlay
import com.chirag.scanapp.presentation.theme.PrimaryBlue
import java.io.File
import java.net.URLDecoder
import kotlin.math.min
import kotlinx.coroutines.launch

@Composable
fun CropScreen(
    encodedPath: String,
    viewModel: ScanViewModel,
    onRetake: () -> Unit,
    onContinue: () -> Unit
) {
    val path = remember(encodedPath) {
        val decoded = runCatching { URLDecoder.decode(encodedPath, "UTF-8") }.getOrNull()
        when {
            decoded != null && File(decoded).exists() -> decoded
            File(encodedPath).exists() -> encodedPath
            else -> decoded ?: encodedPath
        }
    }

    var imageSize by remember { mutableStateOf<ImageSize?>(null) }
    var initialQuad by remember { mutableStateOf<List<Offset>?>(null) }
    var loadFailed by remember { mutableStateOf(false) }

    LaunchedEffect(path) {
        when (val result = viewModel.analyseCapture(path)) {
            is AppResult.Success -> {
                val analysed = result.value
                imageSize = analysed.imageSize
                initialQuad = analysed.quad
                    ?.asList()
                    ?.map { Offset(it.x, it.y) }
                    ?: fullFrameQuad()
            }

            is AppResult.Failure -> loadFailed = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val size = imageSize
        val quad = initialQuad
        when {
            loadFailed -> CaptureUnreadable(onRetake = onRetake)

            size == null || quad == null -> CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )

            else -> CropContent(
                imageSize = size,
                initialQuad = quad,
                rawPath = path,
                viewModel = viewModel,
                onRetake = onRetake,
                onContinue = onContinue
            )
        }
    }
}

@Composable
private fun CaptureUnreadable(onRetake: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "This photo could not be opened",
            color = Color.White,
            fontSize = 16.sp
        )
        Spacer(modifier = Modifier.size(16.dp))
        CropActionChip(
            label = "Retake",
            filled = true,
            enabled = true,
            onClick = onRetake
        )
    }
}

@Composable
private fun CropContent(
    imageSize: ImageSize,
    initialQuad: List<Offset>,
    rawPath: String,
    viewModel: ScanViewModel,
    onRetake: () -> Unit,
    onContinue: () -> Unit
) {
    var measuredSize by remember { mutableStateOf(IntSize.Zero) }
    var normalizedNodes by remember { mutableStateOf(initialQuad) }
    var isProcessing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val cropPadding = 32.dp
    val padPx = with(LocalDensity.current) { cropPadding.toPx() }

    // FitCenter rect of the image inside the image area with a 32.dp border preventing crop handles from sticking to the device edge.
    val rect = remember(measuredSize, imageSize, padPx) {
        if (measuredSize == IntSize.Zero || measuredSize.width == 0 || measuredSize.height == 0) {
            Rect.Zero
        } else {
            fitCenterRect(
                srcWidth = imageSize.width.toFloat(),
                srcHeight = imageSize.height.toFloat(),
                dstWidth = measuredSize.width.toFloat(),
                dstHeight = measuredSize.height.toFloat(),
                padding = padPx
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .onSizeChanged { measuredSize = it }
        ) {
            AsyncImage(
                model = File(rawPath),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(cropPadding)
            )

            if (rect != Rect.Zero) {
                CropOverlay(
                    imageRect = rect,
                    initialNormalizedNodes = normalizedNodes,
                    onNodesChanged = { normalizedNodes = it }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.85f))
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Text(
                text = "Drag the corners to adjust the crop",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.size(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CropActionChip(
                    label = "Retake",
                    filled = false,
                    modifier = Modifier.weight(1f),
                    enabled = !isProcessing,
                    onClick = {
                        File(rawPath).delete()
                        onRetake()
                    }
                )
                CropActionChip(
                    label = if (isProcessing) "Processing…" else "Continue",
                    filled = true,
                    modifier = Modifier.weight(1f),
                    enabled = !isProcessing,
                    onClick = {
                        if (isProcessing) return@CropActionChip
                        isProcessing = true
                        scope.launch {
                            val output = viewModel.newPageFile()
                            val quad = Quad.fromList(
                                normalizedNodes.map { point -> Quad.Point(point.x, point.y) }
                            )
                            when (
                                val result = viewModel.processCapture(rawPath, quad, output)
                            ) {
                                is AppResult.Success -> {
                                    viewModel.onPageCropped(result.value)
                                    isProcessing = false
                                    onContinue()
                                }

                                is AppResult.Failure -> isProcessing = false
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CropActionChip(
    label: String,
    filled: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val base = if (filled) {
        Modifier.background(PrimaryBlue)
    } else {
        Modifier.border(1.5.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(50.dp))
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50.dp))
            .then(base)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun fitCenterRect(
    srcWidth: Float,
    srcHeight: Float,
    dstWidth: Float,
    dstHeight: Float,
    padding: Float = 0f,
): Rect {
    val availWidth = (dstWidth - 2 * padding).coerceAtLeast(0f)
    val availHeight = (dstHeight - 2 * padding).coerceAtLeast(0f)
    if (availWidth <= 0f || availHeight <= 0f || srcWidth <= 0f || srcHeight <= 0f) {
        return Rect.Zero
    }
    val scale = min(availWidth / srcWidth, availHeight / srcHeight)
    val w = srcWidth * scale
    val h = srcHeight * scale
    val left = padding + (availWidth - w) / 2f
    val top = padding + (availHeight - h) / 2f
    return Rect(left, top, left + w, top + h)
}

private fun fullFrameQuad(): List<Offset> = listOf(
    Offset(0f, 0f),
    Offset(1f, 0f),
    Offset(1f, 1f),
    Offset(0f, 1f)
)
