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
import java.io.FileOutputStream
import java.util.UUID

@Composable
fun DocumentContent(
    uiState: DocumentUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToolClick: (String) -> Unit,
    onSaveCrop: (Int, List<Offset>, String, () -> Unit) -> Unit = { _, _, _, _ -> },
    onRotatePage: (Int, () -> Unit) -> Unit = { _, _ -> },
    onFlipPage: (Int, () -> Unit) -> Unit = { _, _ -> },
    onTransformPage: (Int, Float, Float, () -> Unit) -> Unit = { _, _, _, _ -> },
    onAddPage: () -> Unit = {},
    onDeletePage: (Int) -> Unit = {},
    onSave: () -> Unit = {},
    onDownload: () -> Unit,
    onShare: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    isExporting: Boolean = false,
    originalPagePaths: Map<Int, String> = emptyMap(),
    onGetLastCropQuad: (Int) -> List<Offset>? = { null },
    onGetLastCropAspectRatio: (Int) -> String? = { null },
    onAddTextToPage: (Int, String, Float, Float, Float, Float, () -> Unit) -> Unit = { _, _, _, _, _, _, _ -> },
    onBurnAllTextSigns: (List<TextSignState>, () -> Unit) -> Unit = { _, onDone -> onDone() },
    onApplyFilter: (Int, PageFilter, () -> Unit) -> Unit = { _, _, onDone -> onDone() },
    onApplyFilterToAllPages: (PageFilter, () -> Unit) -> Unit = { _, onDone -> onDone() },
    onGetAppliedFilter: (Int) -> PageFilter = { PageFilter.ORIGINAL },
    onCsvTextChanged: (String) -> Unit = {},
    onXlsxCellChanged: (Int, Int, String) -> Unit = { _, _, _ -> },
) {
    var onPendingBackAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White),
        ) {
            DocumentTopBar(
                title = uiState.title,
                onBack = {
                    val backAction = onPendingBackAction
                    if (backAction != null) {
                        backAction()
                    } else {
                        onBack()
                    }
                },
                onSave = onSave,
                onDownload = onDownload,
                isExporting = isExporting,
            )

            when {
                uiState.isCsv -> CsvTabs(
                    uiState = uiState,
                    onCsvTextChanged = onCsvTextChanged,
                    onDownload = onDownload,
                    onShare = onShare,
                    isExporting = isExporting,
                )

                uiState.isXlsx -> XlsxTabs(
                    uiState = uiState,
                    onXlsxCellChanged = onXlsxCellChanged,
                    onDownload = onDownload,
                    onShare = onShare,
                    isExporting = isExporting,
                )

                uiState.isAnalysing -> AnalysingBody()

                uiState.analysisError != null && !uiState.hasAnalysis -> AnalysisFailedBody(
                    message = uiState.analysisError.literalOrNull() ?: "",
                    onRetry = onRetry,
                )

                else -> ReviewPager(
                    uiState = uiState,
                    onBack = onBack,
                    onRegisterBackAction = { onPendingBackAction = it },
                    onToolClick = onToolClick,
                    onSaveCrop = onSaveCrop,
                    onRotatePage = onRotatePage,
                    onFlipPage = onFlipPage,
                    onTransformPage = onTransformPage,
                    onAddPage = onAddPage,
                    onDeletePage = onDeletePage,
                    onSave = onSave,
                    onDownload = onDownload,
                    onShare = onShare,
                    originalPagePaths = originalPagePaths,
                    onGetLastCropQuad = onGetLastCropQuad,
                    onGetLastCropAspectRatio = onGetLastCropAspectRatio,
                    onAddTextToPage = onAddTextToPage,
                    onBurnAllTextSigns = onBurnAllTextSigns,
                    onApplyFilter = onApplyFilter,
                    onApplyFilterToAllPages = onApplyFilterToAllPages,
                    onGetAppliedFilter = onGetAppliedFilter,
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        )
    }
}
