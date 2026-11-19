package com.chirag.kagzio.presentation.document

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.chirag.kagzio.R
import com.chirag.kagzio.presentation.document.components.TextSignatureItem
import com.chirag.kagzio.presentation.scanner.components.CropOverlay
import com.chirag.kagzio.presentation.theme.PrimaryBlue
import java.io.File

@Composable
fun EditPage(
    pagePath: String,
    pageIndex: Int,
    isCropping: Boolean,
    cropQuad: List<Offset>,
    onNodesChanged: (List<Offset>) -> Unit,
    onSaveCrop: (List<Offset>) -> Unit = {},
    onDeletePage: (Int) -> Unit = {},
    rotationAngle: Float = 0f,
    zoomScale: Float = 1f,
    isRotating: Boolean = false,
    pageTextSigns: List<TextSignState> = emptyList(),
    selectedTextSignId: String? = null,
    onSelectTextSign: (String) -> Unit = {},
    onDeselectTextSign: () -> Unit = {},
    onUpdateTextSign: (String, Float, Float, Float, Float) -> Unit = { _, _, _, _, _ -> },
    onCopyTextSign: (String) -> Unit = {},
    onDeleteTextSign: (String) -> Unit = {},
) {
    var measuredContainerSize by remember { mutableStateOf(IntSize.Zero) }

    val imagePadding = if (isCropping) 32.dp else 12.dp
    val padPx = with(LocalDensity.current) { imagePadding.toPx() }

    val imageRect = remember(measuredContainerSize, isCropping) {
        val w = measuredContainerSize.width.toFloat()
        val h = measuredContainerSize.height.toFloat()
        if (w <= 0f || h <= 0f) {
            Rect.Zero
        } else {
            Rect(left = padPx, top = padPx, right = w - padPx, bottom = h - padPx)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val containerShape = RoundedCornerShape(20.dp)
        val containerModifier: Modifier = Modifier
            .fillMaxSize()
            .padding(
                horizontal = 16.dp,
                vertical = if (isRotating) 10.dp else 6.dp,
            )
            .clip(containerShape)
            .clipToBounds()
            .then(
                if (isRotating) {
                    Modifier
                        .background(Color(0xFFF8FAFC))
                        .border(1.dp, Color(0xFFE2E8F0), containerShape)
                } else {
                    Modifier
                        .background(Color.White)
                        .border(2.dp, PrimaryBlue, containerShape)
                }
            )
            .onSizeChanged { measuredContainerSize = it }

        Box(
            modifier = containerModifier,
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = File(pagePath),
                contentDescription = "Scanned page $pageIndex",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(imagePadding)
                    .graphicsLayer {
                        rotationZ = rotationAngle
                        scaleX = zoomScale
                        scaleY = zoomScale
                    },
            )

            if (isCropping && imageRect != Rect.Zero) {
                CropOverlay(
                    imageRect = imageRect,
                    initialNormalizedNodes = cropQuad,
                    onNodesChanged = onNodesChanged,
                )
            }

            // Clicking outside any text overlay deselects the active text
            if (selectedTextSignId != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDeselectTextSign,
                        )
                )
            }

            if (measuredContainerSize != IntSize.Zero && imageRect != Rect.Zero) {
                pageTextSigns.forEach { sign ->
                    TextSignatureItem(
                        state = sign,
                        isSelected = (sign.id == selectedTextSignId),
                        containerSize = measuredContainerSize,
                        imageRect = imageRect,
                        onSelect = { onSelectTextSign(sign.id) },
                        onCopy = { onCopyTextSign(sign.id) },
                        onDelete = { onDeleteTextSign(sign.id) },
                        onStateChanged = { normX, normY, scale, degrees ->
                            onUpdateTextSign(sign.id, normX, normY, scale, degrees)
                        },
                    )
                }
            }

            if (!isCropping && !isRotating && rotationAngle == 0f && zoomScale == 1f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable { onDeletePage(pageIndex) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete_page),
                        contentDescription = "Delete page",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

fun makeAspectQuad(aspect: Float): List<Offset> {
    // Computes centered normalized rect given width / height aspect
    val w: Float
    val h: Float
    if (aspect <= 1f) {
        h = 0.92f
        w = (h * aspect).coerceAtMost(0.92f)
    } else {
        w = 0.92f
        h = (w / aspect).coerceAtMost(0.92f)
    }
    val left = (1f - w) / 2f
    val right = left + w
    val top = (1f - h) / 2f
    val bottom = top + h
    return listOf(
        Offset(left, top), Offset(right, top), Offset(right, bottom), Offset(left, bottom)
    )
}
