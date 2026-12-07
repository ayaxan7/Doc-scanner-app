package com.kagzio.doc.presentation.split

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kagzio.doc.R
import com.kagzio.doc.data.file.SplitFileRange
import com.kagzio.doc.data.file.SplitOutputItem
import com.kagzio.doc.data.file.SplitPageItem
import com.kagzio.doc.data.file.SplitSourceFile
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.SecondaryColor
import com.kagzio.doc.presentation.theme.TagBlueBg
import com.kagzio.doc.presentation.theme.TextDark
import com.kagzio.doc.presentation.theme.TextGray
import kotlin.math.roundToInt

private fun tightStyle(
    size: Int,
    weight: FontWeight = FontWeight.Normal,
    color: Color = TextDark,
    textAlign: TextAlign = TextAlign.Unspecified,
): TextStyle = TextStyle(
    fontSize = size.sp,
    lineHeight = size.sp,
    fontWeight = weight,
    color = color,
    textAlign = textAlign,
)

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> "%.1f MB".format(mb)
        kb >= 1.0 -> "%.0f KB".format(kb)
        else -> "$bytes B"
    }
}

@Composable
fun SplitFileScreen(
    onBack: () -> Unit,
    onCompleted: () -> Unit = {},
    viewModel: SplitFileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.step) {
        if (uiState.step == SplitDocStep.PREVIEW) onCompleted()
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        uri?.let { viewModel.setSourceFile(it) }
    }

    val openPicker = {
        filePickerLauncher.launch(
            arrayOf(
                "application/pdf",
                "application/msword",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "*/*",
            ),
        )
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SplitFileEvent.OpenFile -> {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(event.uri.toUri(), event.mimeType)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Open File"))
                    } catch (_: Exception) {
                        snackbarHostState.showSnackbar("No app found to open this file")
                    }
                }
                is SplitFileEvent.ShowSnackbar -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // ── Top Bar ──
            SplitTopBar(onBack = onBack)

            // ── Content Area ──
            Box(modifier = Modifier.weight(1f)) {
                when (uiState.step) {
                    SplitDocStep.UPLOAD, SplitDocStep.FILE_PICKED, SplitDocStep.SETTINGS -> {
                        SplitConfigContent(
                            step = uiState.step,
                            sourceFile = uiState.sourceFile,
                            numFilesInput = uiState.numFilesInput,
                            ranges = uiState.ranges,
                            isCustomizeExpanded = uiState.isCustomizeExpanded,
                            pages = uiState.pages,
                            isSelectionMode = uiState.isSelectionMode,
                            selectedPageIds = uiState.selectedPageIds,
                            isLoading = uiState.isLoading,
                            onChooseFile = openPicker,
                            onRemoveFile = viewModel::removeFile,
                            onNumFilesChanged = viewModel::onNumFilesChanged,
                            onRangeFromChanged = viewModel::onRangeFromChanged,
                            onRangeToChanged = viewModel::onRangeToChanged,
                            onToggleCustomize = viewModel::toggleCustomizeExpanded,
                            onPageClick = viewModel::onPageClick,
                            onEnterSelection = viewModel::enterSelectionMode,
                            onExitSelection = viewModel::exitSelectionMode,
                            onSwapPages = viewModel::swapPages,
                        )
                    }
                    SplitDocStep.SPLITTING -> {
                        SplittingProgressSection()
                    }
                    SplitDocStep.PREVIEW, SplitDocStep.COMPLETE -> {
                        SplitPreviewSection(
                            outputs = uiState.splitOutputs,
                            onDownloadSingle = viewModel::downloadSingleFile,
                        )
                    }
                }
            }

            // ── Bottom Action Button (hidden on COMPLETE) ──
            if (uiState.step != SplitDocStep.COMPLETE) {
                SplitBottomButton(
                    step = uiState.step,
                    hasFile = uiState.sourceFile != null,
                    canSplit = uiState.canSplit,
                    isLoading = uiState.isLoading,
                    outputCount = uiState.splitOutputs.size,
                    onContinue = viewModel::onContinueClick,
                    onSplit = viewModel::startSplit,
                    onDownloadAll = viewModel::downloadAllFiles,
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp),
        )

        // ── Single Page Preview Dialog ──
        uiState.previewingPage?.let { page ->
            PagePreviewDialog(
                page = page,
                onDismiss = viewModel::dismissPreviewDialog,
            )
        }

        // ── Split Complete Dialog ──
        if (uiState.step == SplitDocStep.COMPLETE) {
            SplitCompleteDialog(
                onDone = onBack,
                onOpenFile = viewModel::openFile,
            )
        }
    }
}

// =====================================================================
// Top Bar
// =====================================================================

@Composable
private fun SplitTopBar(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(PrimaryBlue)
            .padding(horizontal = 4.dp, vertical = 12.dp),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
            )
        }
        Text(
            text = "Split File",
            style = tightStyle(18, FontWeight.SemiBold, Color.White),
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

// =====================================================================
// Configuration Content (Screens 1, 2, and 3)
// =====================================================================

@Composable
private fun SplitConfigContent(
    step: SplitDocStep,
    sourceFile: SplitSourceFile?,
    numFilesInput: String,
    ranges: List<SplitFileRange>,
    isCustomizeExpanded: Boolean,
    pages: List<SplitPageItem>,
    isSelectionMode: Boolean,
    selectedPageIds: Set<String>,
    isLoading: Boolean,
    onChooseFile: () -> Unit,
    onRemoveFile: () -> Unit,
    onNumFilesChanged: (String) -> Unit,
    onRangeFromChanged: (Int, String) -> Unit,
    onRangeToChanged: (Int, String) -> Unit,
    onToggleCustomize: () -> Unit,
    onPageClick: (SplitPageItem) -> Unit,
    onEnterSelection: (String) -> Unit,
    onExitSelection: () -> Unit,
    onSwapPages: (Int, Int) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // ── Header Text ──
        item {
            Column {
                Text(
                    text = "Split Your Doc",
                    style = tightStyle(18, FontWeight.Bold),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Separate a large PDF into smaller files by selecting the pages you need.",
                    style = tightStyle(13, color = TextGray),
                )
            }
        }

        // ── Drop Zone Box (Visible in Upload & File Picked) ──
        if (step != SplitDocStep.SETTINGS) {
            item {
                SplitDropZoneBox(onChooseFile = onChooseFile)
            }
        }

        // ── Loading Indicator ──
        if (isLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryBlue, modifier = Modifier.size(32.dp))
                }
            }
        }

        // ── Uploaded File Card ──
        if (sourceFile != null) {
            item {
                SplitFileCard(file = sourceFile, onRemove = onRemoveFile)
            }
        }

        // ── Settings Sections (Visible in Screen 3) ──
        if (step == SplitDocStep.SETTINGS && sourceFile != null) {
            // "Split into a number of files"
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Split into a number of files",
                        style = tightStyle(16, FontWeight.SemiBold),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SplitCompactTextField(
                        value = numFilesInput,
                        onValueChange = onNumFilesChanged,
                        placeholder = "Divide the PDF into approximately equal page groups",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // "Choose exactly which pages go into each file."
            if (ranges.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Choose exactly which pages go into each file.",
                            style = tightStyle(16, FontWeight.SemiBold),
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        ranges.forEachIndexed { index, range ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "File ${range.fileIndex}",
                                    style = tightStyle(14, FontWeight.SemiBold),
                                    modifier = Modifier.width(50.dp),
                                )

                                SplitCompactTextField(
                                    value = range.fromPage?.toString() ?: "",
                                    onValueChange = { onRangeFromChanged(index, it) },
                                    placeholder = "From",
                                    modifier = Modifier.weight(1f),
                                )

                                SplitCompactTextField(
                                    value = range.toPage?.toString() ?: "",
                                    onValueChange = { onRangeToChanged(index, it) },
                                    placeholder = "To",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // "Customize your Doc" pill button
                        Button(
                            onClick = onToggleCustomize,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                            border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(PrimaryBlue)),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "Customize your Doc",
                                style = tightStyle(13, FontWeight.SemiBold, PrimaryBlue),
                            )
                        }
                    }
                }
            }

            // "Pick your Pages" Section
            if (isCustomizeExpanded && pages.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Pick your Pages",
                                style = tightStyle(16, FontWeight.SemiBold),
                            )

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val counterText = if (isSelectionMode) {
                                    "${selectedPageIds.size} / ${pages.size}"
                                } else {
                                    "${pages.size} pages"
                                }
                                Text(
                                    text = counterText,
                                    style = tightStyle(13, FontWeight.Medium, PrimaryBlue),
                                )

                                if (isSelectionMode) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    IconButton(
                                        onClick = onExitSelection,
                                        modifier = Modifier.size(24.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Exit selection mode",
                                            tint = PrimaryBlue,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Grid of reorderable / selectable page thumbnails
                        PagesInteractiveGrid(
                            pages = pages,
                            isSelectionMode = isSelectionMode,
                            selectedPageIds = selectedPageIds,
                            onPageClick = onPageClick,
                            onEnterSelection = onEnterSelection,
                            onSwapPages = onSwapPages,
                        )
                    }
                }
            }
        }
    }
}

// =====================================================================
// Compact Input Text Field
// =====================================================================

@Composable
private fun SplitCompactTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Number,
) {
    var isFocused by remember { mutableStateOf(false) }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = tightStyle(14, FontWeight.Normal, TextDark),
        cursorBrush = SolidColor(PrimaryBlue),
        modifier = modifier
            .height(40.dp)
            .onFocusChanged { isFocused = it.isFocused },
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .border(
                        width = 1.dp,
                        color = if (isFocused) PrimaryBlue else Color(0xFFBFDBFE),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = tightStyle(13, color = TextGray),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                innerTextField()
            }
        },
    )
}

// =====================================================================
// Drop Zone Box
// =====================================================================

@Composable
private fun SplitDropZoneBox(onChooseFile: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onChooseFile() }
            .padding(2.dp),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRoundRect(
                color = SecondaryColor,
                style = Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(24f, 16f), 0f),
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_drop_file),
                contentDescription = null,
                modifier = Modifier.size(56.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Drop a file to get started",
                style = tightStyle(16, FontWeight.Bold),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Upload your PDF and divide it into multiple documents using custom page ranges.",
                style = tightStyle(12, color = TextGray, textAlign = TextAlign.Center),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onChooseFile,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "Choose PDF files",
                    style = tightStyle(13, FontWeight.SemiBold, Color.White),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Maximum file size: 50MB per file",
                style = tightStyle(11, color = TextGray),
            )
        }
    }
}

// =====================================================================
// Uploaded File Card
// =====================================================================

@Composable
private fun SplitFileCard(
    file: SplitSourceFile,
    onRemove: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(12.dp))
            .background(Color(0xFFF8FAFC))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_merge_pdf_preview_icon),
                contentDescription = null,
                modifier = Modifier.size(36.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.fileName,
                    style = tightStyle(14, FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                val pageText = if (file.pageCount == 1) "1 page" else "${file.pageCount} pages"
                Text(
                    text = "${formatFileSize(file.fileSizeBytes)} · $pageText",
                    style = tightStyle(11, color = TextGray),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))

            // Format Badge (e.g. "PDF", "DOCX")
            val badge = if (file.isPdf) "PDF" else "DOCX"
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(12.dp))
                    .background(TagBlueBg)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badge,
                    style = tightStyle(11, FontWeight.SemiBold, PrimaryBlue),
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove",
                    tint = TextGray,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

// =====================================================================
// Interactive Page Grid (Rearrange + 500ms Hold Selection + Tap Preview)
// =====================================================================

@Composable
private fun PagesInteractiveGrid(
    pages: List<SplitPageItem>,
    isSelectionMode: Boolean,
    selectedPageIds: Set<String>,
    onPageClick: (SplitPageItem) -> Unit,
    onEnterSelection: (String) -> Unit,
    onSwapPages: (Int, Int) -> Unit,
) {
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var cellWidthPx by remember { mutableFloatStateOf(0f) }
    var cellHeightPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val spacingPx = with(density) { 10.dp.toPx() }

    val currentPages = rememberUpdatedState(pages)
    val columns = 3

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp),
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            gridItemsIndexed(pages, key = { _, item -> item.id }) { index, page ->
                val isDragging = draggingIndex == index
                val isSelected = page.id in selectedPageIds
                val currentIndex = rememberUpdatedState(index)

                Box(
                    modifier = Modifier
                        .aspectRatio(0.75f)
                        .onGloballyPositioned { coords ->
                            if (cellWidthPx == 0f) cellWidthPx = coords.size.width.toFloat()
                            if (cellHeightPx == 0f) cellHeightPx = coords.size.height.toFloat()
                        }
                        .graphicsLayer {
                            if (isDragging) {
                                translationX = dragOffset.x
                                translationY = dragOffset.y
                                scaleX = 1.06f
                                scaleY = 1.06f
                                alpha = 0.92f
                                shadowElevation = 16f
                            }
                        }
                        .zIndex(if (isDragging) 10f else 1f)
                        .clip(RoundedCornerShape(12.dp))
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) PrimaryBlue else Color(0xFFE5E7EB),
                            shape = RoundedCornerShape(12.dp),
                        )
                        .background(Color.White)
                        .pointerInput(page.id, isSelectionMode) {
                            detectTapGestures(
                                onTap = { onPageClick(page) },
                                onLongPress = {
                                    if (!isSelectionMode) {
                                        onEnterSelection(page.id)
                                    }
                                },
                            )
                        }
                        .pointerInput(page.id, index) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggingIndex = currentIndex.value
                                    dragOffset = Offset.Zero
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffset += dragAmount

                                    val curIdx = draggingIndex
                                    if (curIdx >= 0 && cellWidthPx > 0f && cellHeightPx > 0f) {
                                        val totalCellW = cellWidthPx + spacingPx
                                        val totalCellH = cellHeightPx + spacingPx

                                        val deltaCol = (dragOffset.x / totalCellW).roundToInt()
                                        val deltaRow = (dragOffset.y / totalCellH).roundToInt()

                                        val curRow = curIdx / columns
                                        val curCol = curIdx % columns

                                        val targetRow = curRow + deltaRow
                                        val targetCol = curCol + deltaCol

                                        if (targetCol in 0 until columns && targetRow >= 0) {
                                            val targetIdx = targetRow * columns + targetCol
                                            if (targetIdx in currentPages.value.indices && targetIdx != curIdx) {
                                                onSwapPages(curIdx, targetIdx)
                                                draggingIndex = targetIdx
                                                dragOffset = Offset(
                                                    dragOffset.x - (targetCol - curCol) * totalCellW,
                                                    dragOffset.y - (targetRow - curRow) * totalCellH,
                                                )
                                            }
                                        }
                                    }
                                },
                                onDragEnd = {
                                    draggingIndex = -1
                                    dragOffset = Offset.Zero
                                },
                                onDragCancel = {
                                    draggingIndex = -1
                                    dragOffset = Offset.Zero
                                },
                            )
                        },
                ) {
                    // Page Thumbnail Image
                    AsyncImage(
                        model = page.thumbnailPath,
                        contentDescription = "Page ${page.displayPageNumber}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )

                    // Page number badge
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "Page ${index + 1}",
                            style = tightStyle(10, FontWeight.Medium, Color.White),
                        )
                    }

                    // Selection indicator checkmark
                    if (isSelectionMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) PrimaryBlue else Color.White)
                                .border(1.5.dp, if (isSelected) PrimaryBlue else Color(0xFF9CA3AF), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// Progress Indicator Section
// =====================================================================

@Composable
private fun SplittingProgressSection() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = PrimaryBlue,
                modifier = Modifier.size(48.dp),
                strokeWidth = 3.dp,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Splitting your document...",
                style = tightStyle(15, FontWeight.Medium, PrimaryBlue),
            )
        }
    }
}

// =====================================================================
// Output Preview Section (Screen 4)
// =====================================================================

@Composable
private fun SplitPreviewSection(
    outputs: List<SplitOutputItem>,
    onDownloadSingle: (SplitOutputItem, Int) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        itemsIndexed(outputs) { index, item ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(16.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header Row: "Output preview" + Badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Output preview",
                            style = tightStyle(16, FontWeight.Bold),
                        )

                        val pageText = if (item.pageCount == 1) "1 page" else "${item.pageCount} pages"
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(TagBlueBg)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "$pageText pdf",
                                style = tightStyle(11, FontWeight.Medium, PrimaryBlue),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Preview Image Container
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFE2E8F0)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (item.previewThumbnailPath != null) {
                            AsyncImage(
                                model = item.previewThumbnailPath,
                                contentDescription = "Preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit,
                            )
                        } else {
                            Image(
                                painter = painterResource(R.drawable.ic_merge_pdf_preview_icon),
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // File Name, Size, and Single Download Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.fileName,
                                style = tightStyle(14, FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = formatFileSize(item.fileSizeBytes),
                                style = tightStyle(12, FontWeight.Medium, TextGray),
                            )
                        }

                        Button(
                            onClick = { onDownloadSingle(item, index) },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FileDownload,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Download",
                                style = tightStyle(13, FontWeight.SemiBold, Color.White),
                            )
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// Bottom Action Buttons
// =====================================================================

@Composable
private fun SplitBottomButton(
    step: SplitDocStep,
    hasFile: Boolean,
    canSplit: Boolean,
    isLoading: Boolean,
    outputCount: Int,
    onContinue: () -> Unit,
    onSplit: () -> Unit,
    onDownloadAll: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        when (step) {
            SplitDocStep.UPLOAD, SplitDocStep.FILE_PICKED -> {
                Button(
                    onClick = onContinue,
                    enabled = hasFile && !isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryBlue,
                        disabledContainerColor = PrimaryBlue.copy(alpha = 0.5f),
                    ),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    Text(
                        text = "continue",
                        style = tightStyle(16, FontWeight.SemiBold, Color.White),
                    )
                }
            }
            SplitDocStep.SETTINGS -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Tap to preview • Hold to select • Drag to reorder",
                        style = tightStyle(12, color = TextGray),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp, start = 4.dp, end = 4.dp),
                    )
                    Button(
                        onClick = onSplit,
                        enabled = canSplit && !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryBlue,
                            disabledContainerColor = PrimaryBlue.copy(alpha = 0.5f),
                        ),
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_split),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Split File",
                            style = tightStyle(16, FontWeight.SemiBold, Color.White),
                        )
                    }
                }
            }
            SplitDocStep.SPLITTING -> Unit
            SplitDocStep.PREVIEW -> {
                val btnText = if (outputCount > 1) "Download $outputCount Files" else "Download File"
                Button(
                    onClick = onDownloadAll,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileDownload,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = btnText,
                        style = tightStyle(16, FontWeight.SemiBold, Color.White),
                    )
                }
            }
            SplitDocStep.COMPLETE -> Unit
        }
    }
}

// =====================================================================
// Single Page Preview Dialog
// =====================================================================

@Composable
private fun PagePreviewDialog(
    page: SplitPageItem,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .padding(16.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Page ${page.displayPageNumber}",
                        style = tightStyle(16, FontWeight.Bold),
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = TextGray,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFF1F5F9)),
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = page.thumbnailPath,
                        contentDescription = "Page ${page.displayPageNumber}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                }
            }
        }
    }
}

// =====================================================================
// Split Complete Dialog
// =====================================================================

@Composable
private fun SplitCompleteDialog(
    onDone: () -> Unit,
    onOpenFile: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDone,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 36.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(28.dp))

                Text(
                    text = "Split Complete",
                    style = tightStyle(20, FontWeight.Bold, Color(0xFF1F2937)),
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Your PDF has been successfully split into separate files.",
                    style = tightStyle(13, color = TextGray, textAlign = TextAlign.Center),
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, PrimaryBlue, RoundedCornerShape(22.dp))
                            .clickable { onDone() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Done",
                            style = tightStyle(14, FontWeight.SemiBold, PrimaryBlue),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(PrimaryBlue)
                            .clickable { onOpenFile() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Open File",
                            style = tightStyle(14, FontWeight.SemiBold, Color.White),
                        )
                    }
                }
            }

            // Floating success icon at top
            Image(
                painter = painterResource(R.drawable.ic_merge_succesfull),
                contentDescription = null,
                modifier = Modifier.size(72.dp),
            )
        }
    }
}
