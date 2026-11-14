package com.chirag.scanapp.presentation.document.components

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.chirag.scanapp.presentation.theme.PrimaryBlue
import com.chirag.scanapp.presentation.theme.TextGray
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

@Composable
fun DrawSignatureDialog(
    onDismiss: () -> Unit,
    onSignatureDrawn: (String) -> Unit,
) {
    val context = LocalContext.current
    var strokes by remember { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }

    val hasDrawing = strokes.isNotEmpty() || currentStroke.isNotEmpty()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .clickable(enabled = false) {}
                    .padding(20.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Draw Signature",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E293B),
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = TextGray,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // White Canvas Surface
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .border(1.5.dp, Color(0xFFE2E8F0), RoundedCornerShape(14.dp))
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        currentStroke = listOf(offset)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        currentStroke = currentStroke + change.position
                                    },
                                    onDragEnd = {
                                        if (currentStroke.isNotEmpty()) {
                                            strokes = strokes + listOf(currentStroke)
                                            currentStroke = emptyList()
                                        }
                                    },
                                    onDragCancel = {
                                        if (currentStroke.isNotEmpty()) {
                                            strokes = strokes + listOf(currentStroke)
                                            currentStroke = emptyList()
                                        }
                                    },
                                )
                            },
                    ) {
                        val strokeWidthPx = with(LocalDensity.current) { 3.5.dp.toPx() }

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            // Baseline guide
                            val lineY = size.height - 40.dp.toPx()
                            drawLine(
                                color = Color(0xFFCBD5E1),
                                start = Offset(24.dp.toPx(), lineY),
                                end = Offset(size.width - 24.dp.toPx(), lineY),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f),
                            )

                            // Render all completed strokes + active in-progress stroke
                            val allStrokes = strokes + listOfNotNull(currentStroke.takeIf { it.isNotEmpty() })
                            for (stroke in allStrokes) {
                                if (stroke.size == 1) {
                                    drawCircle(
                                        color = Color(0xFF1E293B),
                                        radius = strokeWidthPx / 2f,
                                        center = stroke.first(),
                                    )
                                } else if (stroke.size >= 2) {
                                    val path = Path().apply {
                                        moveTo(stroke[0].x, stroke[0].y)
                                        for (i in 1 until stroke.size) {
                                            val p0 = stroke[i - 1]
                                            val p1 = stroke[i]
                                            quadraticTo(p0.x, p0.y, (p0.x + p1.x) / 2f, (p0.y + p1.y) / 2f)
                                        }
                                        lineTo(stroke.last().x, stroke.last().y)
                                    }
                                    drawPath(
                                        path = path,
                                        color = Color(0xFF1E293B),
                                        style = Stroke(
                                            width = strokeWidthPx,
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round,
                                        ),
                                    )
                                }
                            }
                        }

                        if (!hasDrawing) {
                            Text(
                                text = "Sign above the line",
                                fontSize = 13.sp,
                                color = Color(0xFF94A3B8),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 24.dp, bottom = 14.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Bottom Bar: Clear and Done
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                strokes = emptyList()
                                currentStroke = emptyList()
                            },
                            enabled = hasDrawing,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Clear",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "Clear", fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        Button(
                            onClick = {
                                val allStrokes = strokes + listOfNotNull(currentStroke.takeIf { it.isNotEmpty() })
                                if (allStrokes.isEmpty()) return@Button

                                // Calculate tight bounding box of drawn points
                                var minX = Float.MAX_VALUE
                                var minY = Float.MAX_VALUE
                                var maxX = Float.MIN_VALUE
                                var maxY = Float.MIN_VALUE
                                allStrokes.forEach { stroke ->
                                    stroke.forEach { pt ->
                                        if (pt.x < minX) minX = pt.x
                                        if (pt.y < minY) minY = pt.y
                                        if (pt.x > maxX) maxX = pt.x
                                        if (pt.y > maxY) maxY = pt.y
                                    }
                                }

                                if (maxX <= minX || maxY <= minY) return@Button

                                val padding = 20f
                                val width = ((maxX - minX) + padding * 2f).coerceAtLeast(40f).roundToInt()
                                val height = ((maxY - minY) + padding * 2f).coerceAtLeast(40f).roundToInt()

                                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                val canvas = android.graphics.Canvas(bitmap)

                                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.parseColor("#1E293B")
                                    style = Paint.Style.STROKE
                                    strokeWidth = 9f
                                    strokeCap = Paint.Cap.ROUND
                                    strokeJoin = Paint.Join.ROUND
                                }

                                for (stroke in allStrokes) {
                                    if (stroke.size == 1) {
                                        val fillPaint = Paint(paint).apply { style = Paint.Style.FILL }
                                        canvas.drawCircle(
                                            stroke[0].x - minX + padding,
                                            stroke[0].y - minY + padding,
                                            4.5f,
                                            fillPaint,
                                        )
                                    } else if (stroke.size >= 2) {
                                        val path = android.graphics.Path().apply {
                                            moveTo(stroke[0].x - minX + padding, stroke[0].y - minY + padding)
                                            for (i in 1 until stroke.size) {
                                                val p0 = stroke[i - 1]
                                                val p1 = stroke[i]
                                                val x0 = p0.x - minX + padding
                                                val y0 = p0.y - minY + padding
                                                val x1 = p1.x - minX + padding
                                                val y1 = p1.y - minY + padding
                                                quadTo(x0, y0, (x0 + x1) / 2f, (y0 + y1) / 2f)
                                            }
                                            lineTo(stroke.last().x - minX + padding, stroke.last().y - minY + padding)
                                        }
                                        canvas.drawPath(path, paint)
                                    }
                                }

                                val signDir = File(context.cacheDir, "signatures").apply { mkdirs() }
                                val signFile = signDir.resolve("draw_${System.currentTimeMillis()}.png")
                                FileOutputStream(signFile).use { out ->
                                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                                }
                                bitmap.recycle()
                                onSignatureDrawn(signFile.absolutePath)
                            },
                            enabled = hasDrawing,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Done",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "Done", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

