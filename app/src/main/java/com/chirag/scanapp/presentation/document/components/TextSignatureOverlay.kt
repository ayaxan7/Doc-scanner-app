package com.chirag.scanapp.presentation.document.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.chirag.scanapp.R
import com.chirag.scanapp.presentation.document.TextSignState
import java.io.File
import kotlin.math.roundToInt

/**
 * Renders an in-session text signature on top of the document page.
 *
 * When [isSelected] is false:
 *   Renders just the cursive text at its exact saved location and rotation.
 *   Clicking on it triggers [onSelect], making it active/selected.
 *
 * When [isSelected] is true:
 *   Renders the text inside a dashed border box with resize and copy/delete pill bar controls,
 *   supporting dragging, pinch scaling, and rotation clamped to [imageRect].
 */
@Composable
fun BoxScope.TextSignatureItem(
    state: TextSignState,
    isSelected: Boolean,
    containerSize: IntSize,
    imageRect: Rect,
    onSelect: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onStateChanged: (
        normX: Float,
        normY: Float,
        scale: Float,
        degrees: Float
    ) -> Unit,
) {
    if (isSelected) {
        SelectedTextSignatureOverlay(
            state = state,
            containerSize = containerSize,
            imageRect = imageRect,
            onCopy = onCopy,
            onDelete = onDelete,
            onStateChanged = onStateChanged
        )
    } else {
        UnselectedTextSignature(
            state = state,
            imageRect = imageRect,
            onSelect = onSelect
        )
    }
}


@Composable
private fun BoxScope.UnselectedTextSignature(
    state: TextSignState,
    imageRect: Rect,
    onSelect: () -> Unit,
) {
    var textSize by remember { mutableStateOf(IntSize.Zero) }

    val pixelX = imageRect.left + state.normX * imageRect.width
    val pixelY = imageRect.top + state.normY * imageRect.height

    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset {
                IntOffset(
                    x = (pixelX - textSize.width / 2f).roundToInt(),
                    y = (pixelY - textSize.height / 2f).roundToInt()
                )
            }
            .graphicsLayer {
                scaleX = state.scale
                scaleY = state.scale
                rotationZ = state.degrees
                transformOrigin = TransformOrigin(0.5f, 0.5f)
            }
            .onSizeChanged { textSize = it }
            .clickable(
                interactionSource = remember {
                    MutableInteractionSource()
                },
                indication = null,
                onClick = onSelect
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .wrapContentSize(),
        contentAlignment = Alignment.Center
    ) {
        SignatureContent(state = state)
    }
}



@Composable
private fun BoxScope.SelectedTextSignatureOverlay(
    state: TextSignState,
    containerSize: IntSize,
    imageRect: Rect,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onStateChanged: (
        normX: Float,
        normY: Float,
        scale: Float,
        degrees: Float
    ) -> Unit,
) {
    var offsetX by remember(containerSize, state.id) {
        mutableFloatStateOf(
            imageRect.left + state.normX * imageRect.width
        )
    }

    var offsetY by remember(containerSize, state.id) {
        mutableFloatStateOf(
            imageRect.top + state.normY * imageRect.height
        )
    }

    var scale by remember(state.id) {
        mutableFloatStateOf(state.scale)
    }

    var rotation by remember(state.id) {
        mutableFloatStateOf(state.degrees)
    }

    var dashedSize by remember {
        mutableStateOf(IntSize.Zero)
    }

    var pillSize by remember {
        mutableStateOf(IntSize.Zero)
    }

    val density = LocalDensity.current

    val counterScale = if (scale > 0.01f) {
        1f / scale
    } else {
        1f
    }

    val handleSizePx = with(density) {
        32.dp.toPx().roundToInt()
    }

    val gapPx = with(density) {
        (12.dp * counterScale).toPx().roundToInt()
    }

    fun reportState() {
        if (imageRect.width > 0f && imageRect.height > 0f) {
            onStateChanged(
                ((offsetX - imageRect.left) / imageRect.width)
                    .coerceIn(0f, 1f),
                ((offsetY - imageRect.top) / imageRect.height)
                    .coerceIn(0f, 1f),
                scale,
                rotation
            )
        }
    }

    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset {
                IntOffset(
                    x = (offsetX - dashedSize.width / 2f)
                        .roundToInt(),
                    y = (offsetY - dashedSize.height / 2f)
                        .roundToInt()
                )
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = rotation
                transformOrigin = TransformOrigin(0.5f, 0.5f)
            }

            // Two-finger: pinch to resize + drag centre + rotate
            .pointerInput(state.id) {
                detectTransformGestures { _, pan, zoom, rotDelta ->

                    scale = (scale * zoom).coerceIn(0.3f, 5f)

                    rotation += rotDelta

                    offsetX = (offsetX + pan.x)
                        .coerceIn(imageRect.left, imageRect.right)

                    offsetY = (offsetY + pan.y)
                        .coerceIn(imageRect.top, imageRect.bottom)

                    reportState()
                }
            }

            // Single-finger: drag the whole box
            .pointerInput(state.id) {
                detectDragGestures { _, drag ->

                    offsetX = (offsetX + drag.x)
                        .coerceIn(imageRect.left, imageRect.right)

                    offsetY = (offsetY + drag.y)
                        .coerceIn(imageRect.top, imageRect.bottom)

                    reportState()
                }
            }
            .wrapContentSize()
    ) {

        // -------------------------------------------------
        // DOTTED BORDER BOX
        // -------------------------------------------------

        Box(
            modifier = Modifier
                .wrapContentSize()
                .onSizeChanged {
                    dashedSize = it
                }
                .clickable(
                    interactionSource = remember {
                        MutableInteractionSource()
                    },
                    indication = null
                ) {
                    // Consume tap inside active overlay
                }
                .drawBehind {

                    val strokeWidth = 2.dp.toPx() * counterScale
                    val dashLen = 12f * counterScale
                    val gapLen = 10f * counterScale

                    val stroke = Stroke(
                        width = strokeWidth,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(dashLen, gapLen),
                            0f
                        )
                    )

                    drawRoundRect(
                        color = Color(0xFF333333),
                        cornerRadius = CornerRadius(6.dp.toPx()),
                        style = stroke
                    )
                }
                .background(
                    Color.Transparent,
                    RoundedCornerShape(6.dp)
                )
                .padding(
                    horizontal = 24.dp,
                    vertical = 20.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            SignatureContent(state = state)
        }


        // -------------------------------------------------
        // RESIZE HANDLE
        // IMPORTANT: SIBLING OF THE DOTTED BORDER BOX
        // -------------------------------------------------

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset {
                    IntOffset(
                        x = dashedSize.width - handleSizePx / 2,
                        y = dashedSize.height - handleSizePx / 2
                    )
                }
                .size(32.dp)
                .graphicsLayer {
                    scaleX = counterScale
                    scaleY = counterScale
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
                .clip(CircleShape)
                .background(Color(0xFF262626))
                .pointerInput(state.id) {
                    detectDragGestures { _, drag ->

                        val delta = (drag.x + drag.y) / 100f

                        scale = (scale + delta)
                            .coerceIn(0.3f, 5f)

                        reportState()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_resize),
                contentDescription = "Resize",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset {
                    IntOffset(
                        x=0,
//                        x = (dashedSize.width - pillSize.width)
//                            .coerceAtLeast(0),
                        y = dashedSize.height + gapPx
                    )
                }
                .onSizeChanged {
                    pillSize = it
                }
                .graphicsLayer {
                    scaleX = counterScale
                    scaleY = counterScale
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .padding(
                    horizontal = 6.dp,
                    vertical = 4.dp
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        painter = painterResource(
                            R.drawable.ic_copy_text
                        ),
                        contentDescription = "Copy sign",
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(
                    modifier = Modifier.width(4.dp)
                )

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        painter = painterResource(
                            R.drawable.ic_delete_sign
                        ),
                        contentDescription = "Delete sign",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SignatureContent(
    state: TextSignState,
) {
    if (!state.imagePath.isNullOrBlank()) {
        AsyncImage(
            model = File(state.imagePath),
            contentDescription = "Signature",
            modifier = Modifier
                .widthIn(
                    min = 80.dp,
                    max = 300.dp
                )
                .heightIn(
                    min = 40.dp,
                    max = 200.dp
                ),
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.High
        )

    } else if (!state.text.isNullOrBlank()) {
        Text(
            text = state.text,
            fontSize = 28.sp,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Italic,
            fontFamily = FontFamily.Cursive,
            color = Color(0xFF1E293B)
        )
    }
}