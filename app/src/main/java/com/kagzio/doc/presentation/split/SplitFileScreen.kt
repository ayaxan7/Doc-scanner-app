package com.kagzio.doc.presentation.split

import android.content.Intent
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.kagzio.doc.presentation.components.MoreToolsMenu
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
    onHelpClick: () -> Unit = {},
    onCompleted: (Long) -> Unit = {},
    onBeforeOperate: (() -> Unit) -> Unit = { it() },
    onMoreTool: (String, String) -> Unit = { _, _ -> },
    initialFile: String? = null,
    viewModel: SplitFileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingOutputTool by remember { mutableStateOf<String?>(null) }
    pendingOutputTool?.let { tool ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingOutputTool = null },
            title = { Text("Choose output file") },
            text = {
                androidx.compose.foundation.lazy.LazyColumn {
                    items(uiState.splitOutputs.size) { index ->
                        val output = uiState.splitOutputs[index]
                        androidx.compose.material3.TextButton(onClick = {
                            pendingOutputTool = null
                            onMoreTool(tool, output.file.absolutePath)
                        }) { Text(output.fileName) }
                    }
                }
            },
            confirmButton = {},
        )
    }

    LaunchedEffect(initialFile) {
        initialFile?.let {
            val uri = Uri.fromFile(java.io.File(it))
            viewModel.setSourceFile(uri)
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.step) {
        if (uiState.step == SplitDocStep.PREVIEW) onCompleted(uiState.sourceFile?.fileSizeBytes ?: 0L)
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        uri?.let { viewModel.setSourceFile(it) }
    }

    val openPicker = {
        filePickerLauncher.launch(com.kagzio.doc.data.file.FileFormatSupport.allNonExcelMimeTypes)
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
            SplitTopBar(onBack = onBack, onHelpClick = onHelpClick)

            // ── Content Area ──
            Box(modifier = Modifier.weight(1f)) {
                when (uiState.step) {
                    SplitDocStep.UPLOAD, SplitDocStep.FILE_PICKED, SplitDocStep.SETTINGS -> {
                        SplitConfigContent(
                            step = uiState.step,
                            sourceFile = uiState.sourceFile,
                            splitMode = uiState.splitMode,
                            numGroups = uiState.numGroups,
                            ranges = uiState.ranges,
                            activeFileIndex = uiState.activeFileIndex,
                            isCustomizeExpanded = uiState.isCustomizeExpanded,
                            pages = uiState.pages,
                            isLoading = uiState.isLoading,
                            onChooseFile = openPicker,
                            onRemoveFile = viewModel::removeFile,
                            onSplitModeSelected = viewModel::onSplitModeSelected,
                            onNumGroupsChanged = viewModel::onNumGroupsChanged,
                            onActiveFileChanged = viewModel::onActiveFileChanged,
                            onAddFile = viewModel::onAddFile,
                            onRemoveFileRow = viewModel::onRemoveFile,
                            onRangeFromChanged = viewModel::onRangeFromChanged,
                            onRangeToChanged = viewModel::onRangeToChanged,
                            onCustomizeClick = viewModel::onCustomizeClick,
                            onTogglePageForActiveFile = viewModel::onTogglePageForActiveFile,
                            onPreviewPage = viewModel::previewPage,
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
            if (uiState.step != SplitDocStep.COMPLETE && uiState.step != SplitDocStep.PREVIEW) {
                SplitBottomButton(
                    step = uiState.step,
                    hasFile = uiState.sourceFile != null,
                    canSplit = uiState.canSplit,
                    isLoading = uiState.isLoading,
                    outputCount = uiState.splitOutputs.size,
                    onContinue = viewModel::onContinueClick,
                    onSplit = { onBeforeOperate(viewModel::startSplit) },
                    onDownloadAll = viewModel::downloadAllFiles,
                )
            }
            if (uiState.step == SplitDocStep.PREVIEW) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .navigationBarsPadding(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = viewModel::downloadAllFiles,
                        enabled = !uiState.isLoading,
                        modifier = Modifier.weight(1f).height(com.kagzio.doc.presentation.components.ToolActionHeight),
                        shape = com.kagzio.doc.presentation.components.ToolActionShape,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = Color.White,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Download", color = Color.White)
                    }
                    MoreToolsMenu("split", { tool -> if (uiState.splitOutputs.size > 1) pendingOutputTool = tool else uiState.splitOutputs.firstOrNull()?.file?.absolutePath?.let { onMoreTool(tool, it) } }, Modifier.weight(1f), outputFilePath = uiState.splitOutputs.firstOrNull()?.file?.absolutePath)
                }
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
private fun SplitTopBar(
    onBack: () -> Unit,
    onHelpClick: () -> Unit = {},
) {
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
            text = "Split",
            style = tightStyle(18, FontWeight.SemiBold, Color.White),
            modifier = Modifier.align(Alignment.Center),
        )
        IconButton(onClick = onHelpClick, modifier = Modifier.align(Alignment.CenterEnd)) {
            Icon(
                painter = painterResource(id = R.drawable.ic_profile_help),
                contentDescription = "Split guide",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

// =====================================================================
// Configuration Content (Screens 1, 2, and 3)
// =====================================================================

@Composable
private fun SplitConfigContent(
    step: SplitDocStep,
    sourceFile: SplitSourceFile?,
    splitMode: SplitMode,
    numGroups: Int,
    ranges: List<SplitFileRange>,
    activeFileIndex: Int,
    isCustomizeExpanded: Boolean,
    pages: List<SplitPageItem>,
    isLoading: Boolean,
    onChooseFile: () -> Unit,
    onRemoveFile: () -> Unit,
    onSplitModeSelected: (SplitMode) -> Unit,
    onNumGroupsChanged: (Int) -> Unit,
    onActiveFileChanged: (Int) -> Unit,
    onAddFile: () -> Unit,
    onRemoveFileRow: (Int) -> Unit,
    onRangeFromChanged: (Int, String) -> Unit,
    onRangeToChanged: (Int, String) -> Unit,
    onCustomizeClick: () -> Unit,
    onTogglePageForActiveFile: (Int) -> Unit,
    onPreviewPage: (SplitPageItem) -> Unit,
) {
    var modeDropdownExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ── Header ──
        item {
            Column {
                Text(
                    text = "Split",
                    style = tightStyle(18, FontWeight.Bold),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Separate a large PDF into smaller files by selecting the pages you need.",
                    style = tightStyle(13, color = TextGray),
                )
            }
        }

        if (step != SplitDocStep.SETTINGS) {
            item { SplitDropZoneBox(onChooseFile = onChooseFile) }
        }

        if (isLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryBlue, modifier = Modifier.size(32.dp))
                }
            }
        }

        if (sourceFile != null) {
            item { SplitFileCard(file = sourceFile, onRemove = onRemoveFile) }
        }

        if (step == SplitDocStep.SETTINGS && sourceFile != null) {
            // "Split into a number of files" Dropdown
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Split into a number of files",
                    style = tightStyle(15, FontWeight.SemiBold),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(10.dp))
                            .clickable { modeDropdownExpanded = true }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = splitMode.label,
                            style = tightStyle(14, FontWeight.Normal, TextDark),
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select split mode",
                            tint = TextDark,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = modeDropdownExpanded,
                        onDismissRequest = { modeDropdownExpanded = false },
                        modifier = Modifier.background(Color.White),
                    ) {
                        SplitMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = mode.label,
                                        style = tightStyle(
                                            14,
                                            if (mode == splitMode) FontWeight.SemiBold else FontWeight.Normal,
                                            if (mode == splitMode) PrimaryBlue else TextDark,
                                        ),
                                    )
                                },
                                onClick = {
                                    modeDropdownExpanded = false
                                    onSplitModeSelected(mode)
                                },
                            )
                        }
                    }
                    }
                }
            }

            // "Number of files" stepper (only in EQUAL_GROUPS mode)
            if (splitMode == SplitMode.EQUAL_GROUPS) {
                item {
                    val maxGroups = sourceFile.pageCount.coerceAtMost(SplitFileUiState.MAX_SPLIT_FILES).coerceAtLeast(1)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Number of files",
                        style = tightStyle(14, FontWeight.Medium, TextGray),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(8.dp))
                                .clickable(enabled = numGroups > 1) { onNumGroupsChanged(numGroups - 1) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("−", style = tightStyle(16, FontWeight.SemiBold, if (numGroups > 1) TextDark else TextGray))
                        }
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(numGroups.toString(), style = tightStyle(14, FontWeight.SemiBold, TextDark))
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(8.dp))
                                .clickable(enabled = numGroups < maxGroups) { onNumGroupsChanged(numGroups + 1) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("+", style = tightStyle(16, FontWeight.SemiBold, if (numGroups < maxGroups) TextDark else TextGray))
                        }
                        }
                    }
                }
            }

            // "Final order" section (max ~5 rows visible, vertically scrollable)
            if (ranges.isNotEmpty()) {
                item {
                    val isEditable = splitMode == SplitMode.CUSTOM_RANGES
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Final order",
                            style = tightStyle(15, FontWeight.SemiBold),
                        )
                        Text(
                            text = "${ranges.size} / ${SplitFileUiState.MAX_SPLIT_FILES}",
                            style = tightStyle(13, FontWeight.SemiBold, PrimaryBlue),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 216.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ranges.forEachIndexed { index, range ->
                            val isActive = isEditable && index == activeFileIndex
                            val hasGap = isEditable &&
                                range.selectedPages.isNotEmpty() &&
                                range.fromPage != null &&
                                range.toPage != null &&
                                range.selectedPages.size < (range.toPage - range.fromPage + 1)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (isEditable) Modifier.clickable { onActiveFileChanged(index) }
                                        else Modifier,
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "File ${range.fileIndex}",
                                    style = tightStyle(
                                        14,
                                        FontWeight.SemiBold,
                                        if (isActive) PrimaryBlue else TextDark,
                                    ),
                                    modifier = Modifier.width(50.dp),
                                )

                                SplitCompactTextField(
                                    value = range.fromPage?.toString() ?: "",
                                    onValueChange = { onRangeFromChanged(index, it) },
                                    placeholder = "From",
                                    enabled = isEditable,
                                    highlighted = isActive,
                                    onFocus = { if (isEditable) onActiveFileChanged(index) },
                                    modifier = Modifier.weight(1f),
                                )

                                SplitCompactTextField(
                                    value = range.toPage?.toString() ?: "",
                                    onValueChange = { onRangeToChanged(index, it) },
                                    placeholder = "To",
                                    enabled = isEditable,
                                    highlighted = isActive,
                                    onFocus = { if (isEditable) onActiveFileChanged(index) },
                                    modifier = Modifier.weight(1f),
                                )

                                if (isEditable && ranges.size > 1) {
                                    IconButton(
                                        onClick = { onRemoveFileRow(index) },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove File ${range.fileIndex}",
                                            tint = TextGray,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }

                                if (hasGap) {
                                    Text(
                                        text = "${range.selectedPages.size} picked",
                                        style = tightStyle(12, FontWeight.Medium, PrimaryBlue),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // "Customize your Doc" + "+ Add file" buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val customizeActive = splitMode == SplitMode.CUSTOM_RANGES && isCustomizeExpanded
                        Button(
                            onClick = onCustomizeClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (customizeActive) PrimaryBlue else Color.White,
                            ),
                            border = if (customizeActive) null
                            else ButtonDefaults.outlinedButtonBorder(enabled = true).copy(brush = SolidColor(PrimaryBlue)),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "Customize your Doc",
                                style = tightStyle(
                                    13,
                                    FontWeight.SemiBold,
                                    if (customizeActive) Color.White else PrimaryBlue,
                                ),
                            )
                        }

                        if (splitMode == SplitMode.CUSTOM_RANGES) {
                            Button(
                                onClick = onAddFile,
                                enabled = ranges.size < SplitFileUiState.MAX_SPLIT_FILES,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    disabledContainerColor = Color(0xFFF1F5F9),
                                ),
                                border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(brush = SolidColor(Color(0xFFCBD5E1))),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = "+ Add file",
                                    style = tightStyle(13, FontWeight.Medium, TextDark),
                                )
                            }
                            }
                        }
                    }
                }
            }

            // ── "Pick Your pages" Section ──
            if (splitMode == SplitMode.CUSTOM_RANGES && isCustomizeExpanded && pages.isNotEmpty()) {
                val activePicked = ranges.getOrNull(activeFileIndex)?.selectedPages.orEmpty()
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Pick Your pages",
                            style = tightStyle(15, FontWeight.SemiBold),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Pick the pages you want to include in File ${activeFileIndex + 1}. Each file is saved as its own PDF. Long-press a page to preview.",
                            style = tightStyle(12, color = TextGray),
                        )
                    }
                }

                val rows = pages.withIndex().chunked(3)
                itemsIndexed(rows, key = { rowIdx, _ -> "pick_row_$rowIdx" }) { _, rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowItems.forEach { (idx, page) ->
                            val pageNum = idx + 1
                            val isPicked = pageNum in activePicked
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.72f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isPicked) TagBlueBg else Color(0xFFF8FAFC))
                                    .border(
                                        width = if (isPicked) 2.dp else 1.dp,
                                        color = if (isPicked) PrimaryBlue else Color(0xFFE2E8F0),
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    .pointerInput(page.id) {
                                        detectTapGestures(
                                            onTap = { onTogglePageForActiveFile(pageNum) },
                                            onLongPress = { onPreviewPage(page) },
                                        )
                                    },
                            ) {
                                AsyncImage(
                                    model = page.thumbnailPath,
                                    contentDescription = "Page $pageNum",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isPicked) PrimaryBlue else Color(0xCC0F172A))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = pageNum.toString(),
                                        style = tightStyle(11, FontWeight.SemiBold, Color.White),
                                    )
                                }
                                if (isPicked) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(PrimaryBlue),
                                        contentAlignment = Alignment.Center,
                                    ) {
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
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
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
    enabled: Boolean = true,
    highlighted: Boolean = false,
    onFocus: () -> Unit = {},
    keyboardType: KeyboardType = KeyboardType.Number,
) {
    var isFocused by remember { mutableStateOf(false) }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = tightStyle(14, FontWeight.Normal, if (enabled) TextDark else TextGray),
        cursorBrush = SolidColor(PrimaryBlue),
        modifier = modifier
            .height(40.dp)
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocus()
            },
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (enabled) Color.White else Color(0xFFF8FAFC))
                    .border(
                        width = if (isFocused || highlighted) 1.5.dp else 1.dp,
                        color = when {
                            !enabled -> Color(0xFFE2E8F0)
                            isFocused || highlighted -> PrimaryBlue
                            else -> Color(0xFFBFDBFE)
                        },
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
                                text = "$pageText • ${item.file.extension.uppercase()}",
                                style = tightStyle(11, FontWeight.Medium, PrimaryBlue),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Scrollable Output Preview Container
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(440.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFE2E8F0)),
                    ) {
                        com.kagzio.doc.presentation.components.UniversalFilePreview(item.file.absolutePath)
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
                        text = "Split Files",
                        style = tightStyle(16, FontWeight.SemiBold, Color.White),
                    )
                }
            }
            SplitDocStep.SPLITTING -> Unit
            SplitDocStep.PREVIEW -> {
                val btnText = when {
                    outputCount > 10 -> "Download ZIP ($outputCount Files)"
                    outputCount > 1 -> "Download $outputCount Files"
                    else -> "Download File"
                }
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
