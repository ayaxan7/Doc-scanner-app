package com.chirag.scanapp.presentation.document.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chirag.scanapp.R
import kotlin.math.roundToInt

/**
 * A floating, draggable, pinch-to-resize text overlay that sits on top of the document page.
 *
 * Position is tracked in absolute pixels (relative to the container that calls this).
 * [containerSize] is the pixel size of that container so we can clamp the position.
 *
 * @param text          The text to display.
 * @param containerSize Pixel size of the parent container (the page image box).
 * @param onCopy        Called when the user taps the copy button.
 * @param onDelete      Called when the user taps the delete button (no burn).
 * @param onStateChanged  Called whenever position/scale/rotation changes — allows the
 *                        parent to remember the latest state for burning.
 */
@Composable
fun BoxScope.TextSignatureOverlay(
    text: String,
    containerSize: IntSize,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onStateChanged: (normX: Float, normY: Float, scale: Float, degrees: Float) -> Unit,
) {
    // Start centred in the container
    var offsetX by remember(containerSize) {
        mutableFloatStateOf(containerSize.width / 2f)
    }
    var offsetY by remember(containerSize) {
        mutableFloatStateOf(containerSize.height / 2f)
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableFloatStateOf(0f) }

    var overlaySize by remember { mutableStateOf(IntSize.Zero) }

    fun reportState() {
        if (containerSize.width > 0 && containerSize.height > 0) {
            onStateChanged(
                (offsetX / containerSize.width).coerceIn(0f, 1f),
                (offsetY / containerSize.height).coerceIn(0f, 1f),
                scale,
                rotation,
            )
        }
    }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (offsetX - overlaySize.width / 2f).roundToInt(),
                    y = (offsetY - overlaySize.height / 2f).roundToInt(),
                )
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = rotation
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
            }
            .onSizeChanged {
                overlaySize = it
                reportState()
            }
            // Two-finger: pinch to resize + drag centre + rotate
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, rotDelta ->
                    scale = (scale * zoom).coerceIn(0.3f, 5f)
                    rotation += rotDelta
                    offsetX = (offsetX + pan.x).coerceIn(0f, containerSize.width.toFloat())
                    offsetY = (offsetY + pan.y).coerceIn(0f, containerSize.height.toFloat())
                    reportState()
                }
            }
            // Single-finger: drag the whole box
            .pointerInput(Unit) {
                detectDragGestures { _, drag ->
                    offsetX = (offsetX + drag.x).coerceIn(0f, containerSize.width.toFloat())
                    offsetY = (offsetY + drag.y).coerceIn(0f, containerSize.height.toFloat())
                    reportState()
                }
            }
            .wrapContentSize(),
    ) {
        // Dashed border box with transparent/semi-trans background
        Box(
            modifier = Modifier
                .wrapContentSize()
                .drawBehind {
                    val stroke = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    )
                    drawRoundRect(
                        color = Color(0xFF333333),
                        cornerRadius = CornerRadius(6.dp.toPx()),
                        style = stroke
                    )
                }
                .background(Color.White.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = 28.sp,
                fontWeight = FontWeight.Normal,
                fontStyle = FontStyle.Italic,
                fontFamily = FontFamily.Cursive,
                color = Color(0xFF1E293B),
            )
        }

        // Resize button positioned at the right corner/edge of dashed box
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 12.dp, y = 12.dp)
                .size(32.dp)
                .clip(CircleShape)
                .background(Color(0xFF262626))
                .pointerInput(Unit) {
                    detectDragGestures { _, drag ->
                        // Single finger drag on resize handle: drag outward increases scale, inward decreases
                        val delta = (drag.x + drag.y) / 100f
                        scale = (scale + delta).coerceIn(0.3f, 5f)
                        reportState()
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_resize),
                contentDescription = "Resize",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }

        // Floating pill bar below dashed box with Copy and Delete buttons
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 20.dp, y = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy sign",
                        tint = Color(0xFF555555),
                        modifier = Modifier.size(16.dp),
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete sign",
                        tint = Color(0xFF555555),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
