package com.chirag.scanapp.presentation.document

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.chirag.scanapp.R
import com.chirag.scanapp.domain.model.DocumentType
import com.chirag.scanapp.domain.model.PageFilter
import com.chirag.scanapp.presentation.document.components.DrawSignatureDialog
import com.chirag.scanapp.presentation.document.components.FilterEditBar
import com.chirag.scanapp.presentation.document.components.RotateControl
import com.chirag.scanapp.presentation.document.components.RotateEditBar
import com.chirag.scanapp.presentation.document.components.SignOptionBottomSheet
import com.chirag.scanapp.presentation.document.components.TextSignatureItem
import com.chirag.scanapp.presentation.scanner.PendingScanPagesHolder
import com.chirag.scanapp.presentation.scanner.components.CropOverlay
import com.chirag.scanapp.presentation.theme.PrimaryBlue
import com.chirag.scanapp.presentation.theme.ScanAppTheme
import com.chirag.scanapp.presentation.theme.TextGray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
