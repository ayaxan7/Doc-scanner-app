package com.chirag.scanapp.presentation.ui.screens.scan

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import coil3.compose.AsyncImage
import com.chirag.scanapp.presentation.ui.screens.scan.components.CropOverlay
import com.chirag.scanapp.presentation.ui.theme.PrimaryBlue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLDecoder
import kotlin.math.max
import kotlin.math.min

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

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var initialQuad by remember { mutableStateOf<List<Offset>?>(null) }

    LaunchedEffect(path) {
        withContext(Dispatchers.IO) {
            val bmp = decodeSampledBitmap(path, maxDimension = 2400)
            val quad = bmp?.let { DocumentCornerDetector.detect(it) }
            withContext(Dispatchers.Main) {
                sourceBitmap = bmp
                initialQuad = if (bmp == null) {
                    null
                } else if (quad != null && quad.size == 4) {
                    quad.map { Offset(it.x / bmp.width, it.y / bmp.height) }
                } else {
                    fullFrameQuad(bmp.width, bmp.height)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val bmp = sourceBitmap
        val quad = initialQuad
        if (bmp == null || quad == null) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            CropContent(
                bitmap = bmp,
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
private fun CropContent(
    bitmap: Bitmap,
    initialQuad: List<Offset>,
    rawPath: String,
    viewModel: ScanViewModel,
    onRetake: () -> Unit,
    onContinue: () -> Unit
) {
    var imageSize by remember { mutableStateOf(IntSize.Zero) }
    var normalizedNodes by remember { mutableStateOf(initialQuad) }
    var isProcessing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // FitCenter rect of the bitmap inside the image area (measured area, above the bottom bar).
    val rect = remember(imageSize) {
        if (imageSize == IntSize.Zero || imageSize.width == 0 || imageSize.height == 0) Rect.Zero
        else fitCenterRect(
            srcWidth = bitmap.width.toFloat(),
            srcHeight = bitmap.height.toFloat(),
            dstWidth = imageSize.width.toFloat(),
            dstHeight = imageSize.height.toFloat()
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .onSizeChanged { imageSize = it }
        ) {
            AsyncImage(
                model = File(rawPath),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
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
                        scope.launch(Dispatchers.IO) {
                            val out = viewModel.newWarpedPageFile()
                            val ok = warpQuadToFile(
                                bitmap = bitmap,
                                quad = normalizedNodes,
                                outFile = out
                            )
                            withContext(Dispatchers.Main) {
                                isProcessing = false
                                if (ok) {
                                    viewModel.onPageCropped(out.absolutePath)
                                    onContinue()
                                }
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
    dstHeight: Float
): Rect {
    val scale = min(dstWidth / srcWidth, dstHeight / srcHeight)
    val w = srcWidth * scale
    val h = srcHeight * scale
    val left = (dstWidth - w) / 2f
    val top = (dstHeight - h) / 2f
    return Rect(left, top, left + w, top + h)
}

private fun fullFrameQuad(width: Int, height: Int): List<Offset> {
    val insetX = 0.05f
    val insetY = 0.05f
    return listOf(
        Offset(insetX, insetY),
        Offset(1f - insetX, insetY),
        Offset(1f - insetX, 1f - insetY),
        Offset(insetX, 1f - insetY)
    )
}

private fun decodeSampledBitmap(path: String, maxDimension: Int): Bitmap? {
    val file = File(path)
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sampleSize = 1
    val largest = max(bounds.outWidth, bounds.outHeight)
    while (largest / sampleSize > maxDimension) sampleSize *= 2

    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return BitmapFactory.decodeFile(file.absolutePath, opts)
}

/**
 * Perspective-warps the quad (normalized 0..1 coords) into a rectangle and
 * writes it as a JPEG to [outFile]. Returns false on failure.
 */
private fun warpQuadToFile(
    bitmap: Bitmap,
    quad: List<Offset>,
    outFile: File
): Boolean {
    return try {
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val src = FloatArray(8)
        for (i in 0 until 4) {
            src[i * 2] = quad[i].x.coerceIn(0f, 1f) * w
            src[i * 2 + 1] = quad[i].y.coerceIn(0f, 1f) * h
        }

        // Output size = average of opposite edge lengths.
        val top = dist(src[0], src[1], src[2], src[3])
        val bottom = dist(src[6], src[7], src[4], src[5])
        val left = dist(src[0], src[1], src[6], src[7])
        val right = dist(src[2], src[3], src[4], src[5])
        var outW = ((top + bottom) / 2f).toInt().coerceAtLeast(32)
        var outH = ((left + right) / 2f).toInt().coerceAtLeast(32)

        // Keep the warped page within a sane resolution.
        val maxOut = 2400
        if (outW > maxOut || outH > maxOut) {
            val s = maxOut.toFloat() / max(outW, outH)
            outW = (outW * s).toInt().coerceAtLeast(32)
            outH = (outH * s).toInt().coerceAtLeast(32)
        }

        val dst = floatArrayOf(
            0f, 0f,
            outW.toFloat(), 0f,
            outW.toFloat(), outH.toFloat(),
            0f, outH.toFloat()
        )

        val matrix = Matrix()
        matrix.setPolyToPoly(src, 0, dst, 0, 4)

        val tile = android.graphics.Shader.TileMode.CLAMP
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            isFilterBitmap = true
            shader = android.graphics.BitmapShader(bitmap, tile, tile)
        }
        (paint.shader as android.graphics.BitmapShader).setLocalMatrix(matrix)

        val output = createBitmap(outW, outH)
        val canvas = android.graphics.Canvas(output)
        canvas.drawPaint(paint)

        outFile.parentFile?.mkdirs()
        java.io.FileOutputStream(outFile).use { fos ->
            output.compress(Bitmap.CompressFormat.JPEG, 90, fos)
        }
        output.recycle()
        true
    } catch (e: Exception) {
        false
    }
}

private fun dist(x1: Float, y1: Float, x2: Float, y2: Float): Float {
    val dx = x2 - x1
    val dy = y2 - y1
    return kotlin.math.sqrt(dx * dx + dy * dy)
}
