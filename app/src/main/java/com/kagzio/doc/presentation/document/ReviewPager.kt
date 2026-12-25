package com.kagzio.doc.presentation.document

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kagzio.doc.domain.model.PageFilter
import com.kagzio.doc.presentation.document.components.DrawSignatureDialog
import com.kagzio.doc.presentation.document.components.FilterEditBar
import com.kagzio.doc.presentation.document.components.RotateControl
import com.kagzio.doc.presentation.document.components.RotateEditBar
import com.kagzio.doc.presentation.document.components.SavedSignature
import com.kagzio.doc.presentation.document.components.SavedSignaturesStore
import com.kagzio.doc.presentation.document.components.SignOptionBottomSheet
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.TextGray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewPager(
    uiState: DocumentUiState,
    onBack: () -> Unit,
    onRegisterBackAction: ((() -> Unit)?) -> Unit = {},
    onToolClick: (String) -> Unit,
    onSaveCrop: (Int, List<Offset>, String, () -> Unit) -> Unit = { _, _, _, _ -> },
    onRotatePage: (Int, () -> Unit) -> Unit = { _, _ -> },
    onFlipPage: (Int, () -> Unit) -> Unit = { _, _ -> },
    onTransformPage: (Int, Float, Float, () -> Unit) -> Unit = { _, _, _, _ -> },
    onAddPage: () -> Unit = {},
    onDeletePage: (Int) -> Unit = {},
    onSave: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    originalPagePaths: Map<Int, String> = emptyMap(),
    onGetLastCropQuad: (Int) -> List<Offset>? = { null },
    onGetLastCropAspectRatio: (Int) -> String? = { null },
    onAddTextToPage: (Int, String, Float, Float, Float, Float, () -> Unit) -> Unit = { _, _, _, _, _, _, _ -> },
    onBurnAllTextSigns: (List<TextSignState>, () -> Unit) -> Unit = { _, onDone -> onDone() },
    onApplyFilter: (Int, PageFilter, () -> Unit) -> Unit = { _, _, onDone -> onDone() },
    onApplyFilterToAllPages: (PageFilter, () -> Unit) -> Unit = { _, onDone -> onDone() },
    onGetAppliedFilter: (Int) -> PageFilter = { PageFilter.ORIGINAL },
    previewMode: Boolean = false,
    openSummary: Boolean = false,
    onTabChanged: (Int) -> Unit = {},
) {
    val pagePaths = uiState.pagePaths
    val totalPages = pagePaths.size
    if (totalPages == 0) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }
    val requestSummary = LocalRequestSummary.current
    var selectedTab by remember(previewMode, openSummary) { mutableStateOf(if (openSummary) 1 else 0) }
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { totalPages })
    var currentPage by remember { mutableIntStateOf(pagerState.currentPage) }
    var previousPage by remember { mutableIntStateOf(pagerState.currentPage) }
    var isCropping by remember { mutableStateOf(false) }
    var isRotating by remember { mutableStateOf(false) }
    var activeRotateControl by remember { mutableStateOf<RotateControl?>(RotateControl.ANGLE) }
    var rotateAngle by remember { mutableStateOf(0f) }
    var rotateZoom by remember { mutableStateOf(1f) }
    var selectedRatio by remember { mutableStateOf(CropAspectRatio.FREE) }
    var cropQuad by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var cropModified by remember { mutableStateOf(false) }
    var deletingPage by remember { mutableStateOf<Int?>(null) }
    val initialQuad = remember {
        listOf(
            Offset(0.04f, 0.05f), Offset(0.96f, 0.08f), Offset(0.95f, 0.95f), Offset(0.05f, 0.94f)
        )
    }
    var showSignSheet by remember { mutableStateOf(false) }
    val signSheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )
    // ── Filter mode state ─────────────────────────────────────────────────────
    var isFiltering by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf(PageFilter.ORIGINAL) }
    // ── In-session Text Signatures state ──────────────────────────────────────
    var isAddingText by remember { mutableStateOf(false) }
    var isDrawingSign by remember { mutableStateOf(false) }
    var pendingText by remember { mutableStateOf("") }
    var sessionTextSigns by remember { mutableStateOf<List<TextSignState>>(emptyList()) }
    var selectedTextSignId by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val savedSignaturesStore = remember(context) { SavedSignaturesStore(context) }
    var savedSignatures by remember { mutableStateOf(savedSignaturesStore.loadAll()) }

    val importSignLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                        BitmapFactory.decodeStream(input)
                    }
                    if (bitmap != null) {
                        val signDir = File(context.cacheDir, "signatures").apply { mkdirs() }
                        val targetFile = signDir.resolve("import_${System.currentTimeMillis()}.png")
                        FileOutputStream(targetFile).use { out ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                        bitmap.recycle()
                        val updatedSaved = savedSignaturesStore.saveImageSignature(targetFile.absolutePath)
                        withContext(Dispatchers.Main) {
                            savedSignatures = updatedSaved
                            val newSign = TextSignState(
                                pageIndex = currentPage,
                                imagePath = targetFile.absolutePath,
                                normX = 0.5f,
                                normY = 0.5f,
                            )
                            sessionTextSigns = sessionTextSigns + newSign
                            selectedTextSignId = newSign.id
                        }
                    } else {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                context, "Could not load selected image", Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Failed to import image", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    /** Burns all session text signs on [page] before page transformations (crop, rotate). */
    fun burnPageSigns(page: Int, onDone: () -> Unit = {}) {
        val signsOnPage = sessionTextSigns.filter { it.pageIndex == page }
        if (signsOnPage.isNotEmpty()) {
            onBurnAllTextSigns(signsOnPage) {
                sessionTextSigns = sessionTextSigns.filter { it.pageIndex != page }
                if (sessionTextSigns.none { it.id == selectedTextSignId }) {
                    selectedTextSignId = null
                }
                onDone()
            }
        } else {
            onDone()
        }
    }

    /** Helper to ensure all in-session text signs across all pages are burned (e.g. before exit/export). */
    fun ensureAllSessionTextsBurned(onDone: () -> Unit) {
        if (sessionTextSigns.isNotEmpty()) {
            onBurnAllTextSigns(sessionTextSigns) {
                sessionTextSigns = emptyList()
                selectedTextSignId = null
                onDone()
            }
        } else {
            onDone()
        }
    }

    val performBackWithSave: () -> Unit = {
        ensureAllSessionTextsBurned {
            if (isRotating && (rotateAngle != 0f || rotateZoom != 1f)) {
                onTransformPage(currentPage, rotateAngle, rotateZoom) { }
                rotateAngle = 0f
                rotateZoom = 1f
            }
            if (isCropping && cropModified) {
                onSaveCrop(currentPage, cropQuad, selectedRatio.name) { }
            }
            if (isFiltering) {
                isFiltering = false
            }
            onBack()
        }
    }

    LaunchedEffect(
        isRotating,
        rotateAngle,
        rotateZoom,
        isCropping,
        cropModified,
        isFiltering,
        currentPage,
        sessionTextSigns
    ) {
        onRegisterBackAction {
            if (isFiltering) {
                isFiltering = false
            } else {
                performBackWithSave()
            }
        }
    }

    // Handle system back navigation while rotate/crop is modified or active, or session texts pending
    BackHandler {
        if (isFiltering) {
            isFiltering = false
        } else {
            performBackWithSave()
        }
    }
    LaunchedEffect(pagerState.currentPage) {
        val newPage = pagerState.currentPage
        selectedTextSignId = null
        // Auto-save modified crop on page switch while cropping.
        if (isCropping && cropModified) {
            onSaveCrop(previousPage, cropQuad, selectedRatio.name) { }
        }
        // Auto-save modified rotation/zoom on page switch while rotating.
        if (isRotating && (rotateAngle != 0f || rotateZoom != 1f)) {
            onTransformPage(previousPage, rotateAngle, rotateZoom) { }
            rotateAngle = 0f
            rotateZoom = 1f
        }
        currentPage = newPage
        previousPage = newPage
        // Sync the filter editor selection to the filter applied to the newly scrolled page.
        selectedFilter = onGetAppliedFilter(newPage)
        if (isCropping) {
            // Restore last crop quad and aspect ratio for the new page (or defaults).
            cropQuad = onGetLastCropQuad(newPage) ?: initialQuad
            val restoredRatioName = onGetLastCropAspectRatio(newPage)
            selectedRatio =
                restoredRatioName?.let { runCatching { CropAspectRatio.valueOf(it) }.getOrNull() }
                    ?: selectedRatio
            cropModified = false
        } else {
            cropQuad = initialQuad
            cropModified = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!previewMode) {
                Spacer(modifier = Modifier.height(12.dp))
                SegmentedTabs(
                    selectedIndex = selectedTab,
                    onSelect = {
                        selectedTextSignId = null
                        if (isRotating && (rotateAngle != 0f || rotateZoom != 1f)) {
                            onTransformPage(currentPage, rotateAngle, rotateZoom) { }
                            rotateAngle = 0f
                            rotateZoom = 1f
                        }
                        if (isRotating) isRotating = false
                        if (isFiltering) isFiltering = false
                        selectedTab = it
                        onTabChanged(it)
                        if (it == 1) requestSummary()
                    },
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            when (selectedTab) {
                0 -> HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .clipToBounds(),
                    userScrollEnabled = !isRotating && !isCropping && selectedTextSignId == null,
                ) { index ->
                    val displayPath = if (isCropping && index == currentPage) {
                        originalPagePaths[index] ?: pagePaths[index]
                    } else {
                        pagePaths[index]
                    }
                    EditPage(
                        pagePath = displayPath,
                        pageIndex = index,
                        isCropping = isCropping && index == currentPage,
                        cropQuad = cropQuad,
                        onNodesChanged = { cropQuad = it; cropModified = true },
                        onSaveCrop = {
                            onSaveCrop(currentPage, it, selectedRatio.name) { }; isCropping =
                            false; cropQuad = initialQuad; cropModified = false
                        },
                        onDeletePage = { deletingPage = it },
                        rotationAngle = if (index == currentPage) rotateAngle else 0f,
                        zoomScale = if (index == currentPage) rotateZoom else 1f,
                        isRotating = isRotating && index == currentPage,
                        pageTextSigns = sessionTextSigns.filter { it.pageIndex == index },
                        selectedTextSignId = if (index == currentPage) selectedTextSignId else null,
                        onSelectTextSign = { id -> selectedTextSignId = id },
                        onDeselectTextSign = { selectedTextSignId = null },
                        onUpdateTextSign = { id, x, y, scale, deg ->
                            sessionTextSigns = sessionTextSigns.map { sign ->
                                if (sign.id == id) sign.copy(
                                    normX = x, normY = y, scale = scale, degrees = deg
                                )
                                else sign
                            }
                        },
                        onCopyTextSign = { id ->
                            sessionTextSigns.find { it.id == id }?.let { sign ->
                                if (!sign.text.isNullOrBlank()) {
                                    val clipboard =
                                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText("Signature", sign.text)
                                    )
                                    Toast.makeText(context, "Text copied", Toast.LENGTH_SHORT)
                                        .show()
                                } else {
                                    Toast.makeText(
                                        context, "Signature duplicated", Toast.LENGTH_SHORT
                                    ).show()
                                }
                                val duplicate = sign.copy(
                                    id = UUID.randomUUID().toString(),
                                    normX = (sign.normX + 0.04f).coerceAtMost(0.9f),
                                    normY = (sign.normY + 0.04f).coerceAtMost(0.9f),
                                )
                                sessionTextSigns = sessionTextSigns + duplicate
                                selectedTextSignId = duplicate.id
                            }
                        },
                        onDeleteTextSign = { id ->
                            sessionTextSigns = sessionTextSigns.filter { it.id != id }
                            if (selectedTextSignId == id) {
                                selectedTextSignId = null
                            }
                        },
                    )
                }

                1 -> SummaryPage(
                    uiState = uiState,
                    onDownload = { ensureAllSessionTextsBurned { onDownload() } },
                    onShare = { ensureAllSessionTextsBurned { onShare() } },
                )
            }

            if (selectedTab == 0 && !isCropping && !isRotating && !isFiltering) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (totalPages > 0) {
                        Text(
                            text = "${currentPage + 1}/$totalPages",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextGray,
                        )
                    } else {
                        Text(
                            text = "No pages yet. Tap Add to scan your first page.",
                            color = TextGray,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
            if (showSignSheet) {
                SignOptionBottomSheet(
                    sheetState = signSheetState,
                    savedSignatures = savedSignatures,
                    onDismiss = { showSignSheet = false },
                    onOptionSelected = { option ->
                        coroutineScope.launch {
                            signSheetState.hide()
                            showSignSheet = false

                            when (option) {
                                "draw" -> {
                                    selectedTextSignId = null
                                    isDrawingSign = true
                                }

                                "text" -> {
                                    selectedTextSignId = null
                                    pendingText = ""
                                    isAddingText = true
                                }

                                "import" -> {
                                    selectedTextSignId = null
                                    importSignLauncher.launch("image/*")
                                }
                            }
                        }
                    },
                    onSavedSignatureSelected = { signature ->
                        coroutineScope.launch {
                            signSheetState.hide()
                            showSignSheet = false
                            val newSign = when (signature) {
                                is SavedSignature.Image -> TextSignState(
                                    pageIndex = currentPage,
                                    imagePath = signature.imagePath,
                                    normX = 0.5f,
                                    normY = 0.5f,
                                )
                                is SavedSignature.Text -> TextSignState(
                                    pageIndex = currentPage,
                                    text = signature.text,
                                    normX = 0.5f,
                                    normY = 0.5f,
                                )
                            }
                            sessionTextSigns = sessionTextSigns + newSign
                            selectedTextSignId = newSign.id
                        }
                    },
                    onDeleteSavedSignature = { signature ->
                        savedSignatures = savedSignaturesStore.delete(signature)
                    },
                )
            }
            if (isRotating) {
                RotateEditBar(
                    activeControl = activeRotateControl,
                    onSelectControl = { activeRotateControl = it },
                    angle = rotateAngle,
                    onAngleChange = { rotateAngle = it },
                    zoom = rotateZoom,
                    onZoomChange = { rotateZoom = it },
                    onFlip = {
                        onFlipPage(currentPage) { }
                    },
                    onRotate90 = {
                        onRotatePage(currentPage) { }
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
            if (isCropping) {
                CropAspectRatioBar(
                    selectedRatio = selectedRatio, onRatioSelected = { ratio ->
                        selectedRatio = ratio
                        cropModified = true
                        cropQuad = when (ratio) {
                            CropAspectRatio.AUTO_DETECT -> initialQuad
                            CropAspectRatio.FREE -> listOf(
                                Offset(0.02f, 0.02f),
                                Offset(0.98f, 0.02f),
                                Offset(0.98f, 0.98f),
                                Offset(0.02f, 0.98f)
                            )

                            CropAspectRatio.RATIO_1_1 -> makeAspectQuad(1f / 1f)
                            CropAspectRatio.RATIO_4_5 -> makeAspectQuad(4f / 5f)
                            CropAspectRatio.RATIO_9_16 -> makeAspectQuad(9f / 16f)
                            CropAspectRatio.RATIO_4_3 -> makeAspectQuad(4f / 3f)
                        }
                    })
                Spacer(modifier = Modifier.height(10.dp))

            }
            if (isFiltering) {
                FilterEditBar(
                    selectedFilter = selectedFilter,
                    onSelectFilter = { filter ->
                        selectedFilter = filter
                        onApplyFilter(currentPage, filter) { }
                    },
                    onApplyToAllPages = {
                        onApplyFilterToAllPages(selectedFilter) {
                            Toast.makeText(
                                context,
                                "Filter applied to all pages",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            if (deletingPage != null) {
                AlertDialog(
                    onDismissRequest = { deletingPage = null },
                    title = { Text("Delete page?") },
                    text = { Text("This page will be removed from the document.") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val pageIdx = deletingPage
                                if (pageIdx != null) {
                                    sessionTextSigns =
                                        sessionTextSigns.filter { it.pageIndex != pageIdx }
                                            .map { if (it.pageIndex > pageIdx) it.copy(pageIndex = it.pageIndex - 1) else it }
                                    if (sessionTextSigns.none { it.id == selectedTextSignId }) {
                                        selectedTextSignId = null
                                    }
                                    onDeletePage(pageIdx)
                                }
                                deletingPage = null
                            }) { Text(text = "Delete", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    },
                    dismissButton = {
                        TextButton(onClick = { deletingPage = null }) { Text(text = "Cancel", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    },
                )
            }

            if (!previewMode && selectedTab == 0 && !uiState.isDocx) ToolBar(
                onToolClick = { tool ->
                    if (tool == "sign") {
                        selectedTextSignId = null
                        if (isFiltering) isFiltering = false
                        showSignSheet = true
                    } else if (isCropping && tool == "crop") {
                        // Crop toggle handled separately
                    } else if (isRotating && tool == "rotate") {
                        // Rotate toggle handled separately
                    } else if (isFiltering && tool == "filter") {
                        // Filter toggle handled separately
                    } else {
                        burnPageSigns(currentPage) {
                            if (isCropping) {
                                if (cropModified) {
                                    onSaveCrop(currentPage, cropQuad, selectedRatio.name) { }
                                }
                                cropQuad = initialQuad
                                cropModified = false
                                isCropping = false
                            }
                            if (isRotating) {
                                if (rotateAngle != 0f || rotateZoom != 1f) {
                                    onTransformPage(currentPage, rotateAngle, rotateZoom) { }
                                    rotateAngle = 0f
                                    rotateZoom = 1f
                                }
                                isRotating = false
                            }
                            if (isFiltering) {
                                isFiltering = false
                            }
                            onToolClick(tool)
                        }
                    }
                },
                isCropping = isCropping,
                isRotating = isRotating,
                isFiltering = isFiltering,
                onCropToggled = {
                    burnPageSigns(currentPage) {
                        if (isFiltering) isFiltering = false
                        if (isRotating) {
                            if (rotateAngle != 0f || rotateZoom != 1f) {
                                onTransformPage(currentPage, rotateAngle, rotateZoom) { }
                                rotateAngle = 0f
                                rotateZoom = 1f
                            }
                            isRotating = false
                        }
                        if (isCropping) {
                            if (cropModified) {
                                onSaveCrop(currentPage, cropQuad, selectedRatio.name) { }
                            }
                            cropQuad = initialQuad
                            cropModified = false
                            isCropping = false
                        } else {
                            // Enter crop mode: restore last quad and aspect ratio for current page (or defaults).
                            val restoredRatioName = onGetLastCropAspectRatio(currentPage)
                            selectedRatio =
                                restoredRatioName?.let { runCatching { CropAspectRatio.valueOf(it) }.getOrNull() }
                                    ?: selectedRatio
                            cropQuad = onGetLastCropQuad(currentPage) ?: initialQuad
                            cropModified = false
                            isCropping = true
                        }
                    }
                },
                onRotateToggled = {
                    burnPageSigns(currentPage) {
                        if (isFiltering) isFiltering = false
                        if (isCropping) {
                            if (cropModified) {
                                onSaveCrop(currentPage, cropQuad, selectedRatio.name) { }
                            }
                            cropQuad = initialQuad
                            cropModified = false
                            isCropping = false
                        }
                        if (isRotating) {
                            if (rotateAngle != 0f || rotateZoom != 1f) {
                                onTransformPage(currentPage, rotateAngle, rotateZoom) { }
                                rotateAngle = 0f
                                rotateZoom = 1f
                            }
                            isRotating = false
                        } else {
                            isRotating = true
                        }
                    }
                },
                onFilterToggled = {
                    burnPageSigns(currentPage) {
                        if (isCropping) {
                            if (cropModified) {
                                onSaveCrop(currentPage, cropQuad, selectedRatio.name) { }
                            }
                            cropQuad = initialQuad
                            cropModified = false
                            isCropping = false
                        }
                        if (isRotating) {
                            if (rotateAngle != 0f || rotateZoom != 1f) {
                                onTransformPage(currentPage, rotateAngle, rotateZoom) { }
                                rotateAngle = 0f
                                rotateZoom = 1f
                            }
                            isRotating = false
                        }
                        selectedFilter = onGetAppliedFilter(currentPage)
                        isFiltering = !isFiltering
                    }
                },
                onAddPage = {
                    burnPageSigns(currentPage) {
                        if (isFiltering) isFiltering = false
                        if (isCropping) {
                            if (cropModified) {
                                onSaveCrop(currentPage, cropQuad, selectedRatio.name) { }
                            }
                            cropQuad = initialQuad
                            cropModified = false
                            isCropping = false
                        }
                        if (isRotating) {
                            if (rotateAngle != 0f || rotateZoom != 1f) {
                                onTransformPage(currentPage, rotateAngle, rotateZoom) { }
                                rotateAngle = 0f
                                rotateZoom = 1f
                            }
                            isRotating = false
                        }
                        onAddPage()
                    }
                },
                cropQuad = cropQuad,
            )
        }
    }

    if (isAddingText) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }
        Dialog(
            onDismissRequest = {
                isAddingText = false
                keyboardController?.hide()
            }, properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f))
                    .clickable {
                        isAddingText = false
                        keyboardController?.hide()
                    },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .background(Color.White)
                        .clickable(enabled = false) {}
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextField(
                        value = pendingText,
                        onValueChange = { pendingText = it },
                        placeholder = { Text("Enter signature text…", color = TextGray) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFF1F5F9),
                            unfocusedContainerColor = Color(0xFFF1F5F9),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (pendingText.isNotBlank()) {
                                    val trimmed = pendingText.trim()
                                    val newSign = TextSignState(
                                        pageIndex = currentPage,
                                        text = trimmed,
                                        normX = 0.5f,
                                        normY = 0.5f,
                                    )
                                    sessionTextSigns = sessionTextSigns + newSign
                                    selectedTextSignId = newSign.id
                                    savedSignatures = savedSignaturesStore.saveTextSignature(trimmed)
                                }
                                isAddingText = false
                                pendingText = ""
                                keyboardController?.hide()
                            })
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(PrimaryBlue)
                            .clickable {
                                if (pendingText.isNotBlank()) {
                                    val trimmed = pendingText.trim()
                                    val newSign = TextSignState(
                                        pageIndex = currentPage,
                                        text = trimmed,
                                        normX = 0.5f,
                                        normY = 0.5f,
                                    )
                                    sessionTextSigns = sessionTextSigns + newSign
                                    selectedTextSignId = newSign.id
                                    savedSignatures = savedSignaturesStore.saveTextSignature(trimmed)
                                }
                                isAddingText = false
                                pendingText = ""
                                keyboardController?.hide()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Confirm signature text",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }

    if (isDrawingSign) {
        DrawSignatureDialog(onDismiss = { isDrawingSign = false }, onSignatureDrawn = { filePath ->
            savedSignatures = savedSignaturesStore.saveImageSignature(filePath)
            val newSign = TextSignState(
                pageIndex = currentPage,
                imagePath = filePath,
                normX = 0.5f,
                normY = 0.5f,
            )
            sessionTextSigns = sessionTextSigns + newSign
            selectedTextSignId = newSign.id
            isDrawingSign = false
        })
    }
}
