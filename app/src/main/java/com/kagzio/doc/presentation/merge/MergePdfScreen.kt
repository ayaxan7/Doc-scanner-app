package com.kagzio.doc.presentation.merge

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kagzio.doc.R
import com.kagzio.doc.domain.model.MergePdfFile
import com.kagzio.doc.domain.model.MergePdfPage
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.TextGray
import com.kagzio.doc.presentation.components.MoreToolsMenu
import java.io.File
import kotlin.math.roundToInt
import androidx.core.net.toUri
import androidx.core.graphics.createBitmap

private fun tightStyle(
    size: Int,
    weight: FontWeight = FontWeight.Normal,
    color: Color = Color(0xFF1F2937),
    textAlign: TextAlign = TextAlign.Unspecified,
) = TextStyle(
    fontSize = size.sp,
    lineHeight = size.sp,
    fontWeight = weight,
    color = color,
    textAlign = textAlign,
)

@Composable
fun MergePdfScreen(
    onBack: () -> Unit,
    onCompleted: (Long) -> Unit = {},
    onMoreTool: (String, String) -> Unit = { _, _ -> },
    initialFile: String? = null,
    viewModel: MergePdfViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    uiState.error?.let { message ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = viewModel::dismissError,
            title = { Text("Unable to complete this action") },
            text = { Text(message) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = viewModel::dismissError) {
                    Text("OK", color = PrimaryBlue)
                }
            },
        )
    }
    LaunchedEffect(initialFile) {
        initialFile?.let {
            val uri = Uri.fromFile(java.io.File(it))
            viewModel.addPdfFiles(listOf(uri))
        }
    }

    LaunchedEffect(uiState.step) {
        if (uiState.step == MergePdfStep.PREVIEW) onCompleted(uiState.files.sumOf { it.fileSizeBytes })
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.addPdfFiles(uris)
        }
    }

    val openPicker: () -> Unit = { pdfPickerLauncher.launch(arrayOf("application/pdf")) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MergePdfEvent.OpenFile -> {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(event.uri.toUri(), event.mimeType)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        Toast.makeText(context, "No app to open this file", Toast.LENGTH_SHORT).show()
                    }
                }
                is MergePdfEvent.ShowError -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding(),
    ) {
        // ── Top Bar ──
        MergePdfTopBar(onBack = onBack)

        // ── Content ──
        Box(modifier = Modifier.weight(1f)) {
            when (uiState.step) {
                MergePdfStep.UPLOAD, MergePdfStep.ORDER -> {
                    MergeContentGrid(
                        step = uiState.step,
                        files = uiState.files,
                        pages = uiState.pages,
                        isLoading = uiState.isLoading,
                        onChooseFiles = openPicker,
                        onRemoveFile = viewModel::removeFile,
                        onSwap = viewModel::swapPages,
                        onPageTapped = viewModel::onPageTapped,
                        outputQuality = uiState.outputQuality,
                        onQualitySelected = viewModel::setOutputQuality,
                    )
                }
                MergePdfStep.MERGING -> {
                    MergingSection()
                }
                MergePdfStep.PREVIEW, MergePdfStep.COMPLETE -> {
                    PreviewSection(
                        mergedPageCount = uiState.mergedPageCount,
                        mergedFileSize = uiState.mergedFileSize,
                        mergedOutputPath = uiState.mergedOutputPath,
                    )
                }
            }
        }

        // ── Bottom Button ──
        BottomActionButton(
            uiState = uiState,
            onContinue = viewModel::onContinue,
            onMerge = viewModel::startMerge,
            onDownload = viewModel::downloadMergedFile,
            onMoreTool = { tool -> uiState.mergedOutputPath?.let { onMoreTool(tool, it) } },
        )
    }

    // ── Page preview dialog ──
    uiState.previewBitmap?.let { bitmap ->
        PagePreviewDialog(
            bitmap = bitmap,
            onDismiss = viewModel::dismissPreview,
        )
    }

    // ── Merge complete dialog ──
    if (uiState.step == MergePdfStep.COMPLETE) {
        MergeCompleteDialog(
            fileCount = uiState.files.size,
            onDone = onBack,
            onOpenFile = viewModel::openFile,
        )
    }
}

@Composable
private fun MergePdfTopBar(onBack: () -> Unit) {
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
            text = "Merge",
            style = tightStyle(18, FontWeight.SemiBold, Color.White),
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

@Composable
private fun MergeContentGrid(
    step: MergePdfStep,
    files: List<MergePdfFile>,
    pages: List<MergePdfPage>,
    isLoading: Boolean,
    onChooseFiles: () -> Unit,
    onRemoveFile: (String) -> Unit,
    onSwap: (Int, Int) -> Unit,
    onPageTapped: (MergePdfPage) -> Unit,
    outputQuality: com.kagzio.doc.domain.model.MergeOutputQuality,
    onQualitySelected: (com.kagzio.doc.domain.model.MergeOutputQuality) -> Unit,
) {
    val columns = 5
    val gridState = rememberLazyGridState()

    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var targetIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }

    var cellWidthPx by remember { mutableStateOf(0f) }
    var cellHeightPx by remember { mutableStateOf(0f) }
    val density = LocalDensity.current
    val spacingXPx = with(density) { 6.dp.toPx() }
    val spacingYPx = with(density) { 8.dp.toPx() }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // ── 1. Header Text (Upload step only) ──
        if (step == MergePdfStep.UPLOAD) {
            item(span = { GridItemSpan(columns) }) {
                Column {
                    Text(
                        text = "Combine Documents Into One",
                        style = tightStyle(18, FontWeight.Bold),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Merge multiple files into a single, organized document in just a few clicks.",
                        style = tightStyle(13, color = TextGray),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        // ── 2. Drop Zone Box (ALWAYS visible in both upload and final order stages) ──
        item(span = { GridItemSpan(columns) }) {
            DropZoneBox(onChooseFiles = onChooseFiles)
        }

        // ── 3. Loading Indicator ──
        if (isLoading) {
            item(span = { GridItemSpan(columns) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = PrimaryBlue, modifier = Modifier.size(32.dp))
                }
            }
        }

        // ── 4. Uploaded File Cards (ALWAYS visible in both upload and final order stages) ──
        items(files, key = { "file_${it.id}" }, span = { GridItemSpan(columns) }) { file ->
            FileCard(file = file, onRemove = { onRemoveFile(file.id) })
        }

        if (files.isNotEmpty()) {
            item(span = { GridItemSpan(columns) }) {
                Column(Modifier.padding(top = 12.dp)) {
                    Text("Output quality", style = tightStyle(16, FontWeight.SemiBold))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        com.kagzio.doc.domain.model.MergeOutputQuality.entries.forEach { quality ->
                            val selected = outputQuality == quality
                            OutlinedButton(
                                onClick = { onQualitySelected(quality) },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) PrimaryBlue else Color.Black),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) Color(0xFFEEF2FF) else Color.White,
                                    contentColor = if (selected) PrimaryBlue else Color.Black,
                                ),
                            ) { Text(quality.label) }
                        }
                    }
                }
            }
        }

        // ── 5. Final Order Section (Visible in ORDER step) ──
        if (step == MergePdfStep.ORDER) {
            item(span = { GridItemSpan(columns) }) {
                Column(modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = "Final order", style = tightStyle(16, FontWeight.SemiBold))
                        Text(
                            text = "${pages.size} pages",
                            style = tightStyle(13, FontWeight.Medium, PrimaryBlue),
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pages flow left to right. Hold and drag a page to swap its position.",
                        style = tightStyle(12, color = TextGray),
                    )
                }
            }

            // ── 6. Page Thumbnails with drag-to-swap ──
            itemsIndexed(pages, key = { _, page -> "page_${page.id}" }) { index, page ->
                val isDragging = draggingIndex == index
                val isTarget = targetIndex == index && draggingIndex != null && draggingIndex != index

                PageThumbnailCell(
                    page = page,
                    index = index,
                    isDragging = isDragging,
                    isTarget = isTarget,
                    dragOffset = if (isDragging) dragOffset else Offset.Zero,
                    onClick = { onPageTapped(page) },
                    onCellSizeMeasured = { w, h ->
                        cellWidthPx = w
                        cellHeightPx = h
                    },
                    onDragStart = { startIndex ->
                        draggingIndex = startIndex
                        dragOffset = Offset.Zero
                        targetIndex = null
                    },
                    onDrag = { dragAmount ->
                        dragOffset += dragAmount
                        val currentDragIdx = draggingIndex
                        if (currentDragIdx != null && cellWidthPx > 0f && cellHeightPx > 0f) {
                            val totalCellW = cellWidthPx + spacingXPx
                            val totalCellH = cellHeightPx + spacingYPx
                            val fromCol = currentDragIdx % columns
                            val fromRow = currentDragIdx / columns
                            val deltaCol = (dragOffset.x / totalCellW).roundToInt()
                            val deltaRow = (dragOffset.y / totalCellH).roundToInt()
                            val targetCol = (fromCol + deltaCol).coerceIn(0, columns - 1)
                            val targetRow = (fromRow + deltaRow).coerceAtLeast(0)
                            val calculatedTarget = (targetRow * columns + targetCol).coerceIn(0, pages.size - 1)
                            targetIndex = if (calculatedTarget != currentDragIdx) calculatedTarget else null
                        }
                    },
                    onDragEnd = {
                        val from = draggingIndex
                        val to = targetIndex
                        if (from != null && to != null && from != to) {
                            onSwap(from, to)
                        }
                        draggingIndex = null
                        targetIndex = null
                        dragOffset = Offset.Zero
                    },
                    onDragCancel = {
                        draggingIndex = null
                        targetIndex = null
                        dragOffset = Offset.Zero
                    },
                )
            }
        }
    }
}

@Composable
private fun DropZoneBox(onChooseFiles: () -> Unit) {
    val dashColor = PrimaryBlue
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onChooseFiles() }, // Entire box is clickable
        contentAlignment = Alignment.Center,
    ) {
        // Dashed border via Canvas
        androidx.compose.foundation.Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = Stroke(
                width = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
            )
            drawRoundRect(
                color = dashColor.copy(alpha = 0.5f),
                style = stroke,
                cornerRadius = CornerRadius(16.dp.toPx()),
            )
        }

        Column(
            modifier = Modifier.padding(vertical = 28.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_drop_file),
                contentDescription = "Drop file",
                modifier = Modifier.size(60.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Drop a file to get started",
                style = tightStyle(16, FontWeight.SemiBold),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Upload your file and choose the format you want to convert it to.",
                style = tightStyle(12, color = TextGray, textAlign = TextAlign.Center),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onChooseFiles,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
            ) {
                Text("Choose PDF files", style = tightStyle(14, FontWeight.Medium, Color.White))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Maximum file size: 50MB per file",
                style = tightStyle(11, color = TextGray),
            )
        }
    }
}

@Composable
private fun FileCard(file: MergePdfFile, onRemove: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8F9FC)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_merge_pdf_preview_icon),
                contentDescription = "Merge PDF Preview Icon",
                modifier = Modifier.size(36.dp),
                tint = Color.Unspecified,
            )
            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.fileName,
                    style = tightStyle(14, FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                val pageText = if (file.pageCount == 1) "1 page" else "${file.pageCount} pages"
                Text(
                    text = "${formatFileSize(file.fileSizeBytes)} · $pageText",
                    style = tightStyle(12, color = TextGray),
                )
            }

            // Page range badge: "one page" if 1 page, else "1 - N"
            val badgeLabel = if (file.pageCount == 1) "one page" else "1 - ${file.pageCount}"
            Box(
                modifier = Modifier
                    .border(1.dp, PrimaryBlue, RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = badgeLabel,
                    style = tightStyle(12, FontWeight.Medium, PrimaryBlue),
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove",
                modifier = Modifier
                    .size(20.dp)
                    .clickable { onRemove() },
                tint = TextGray,
            )
        }
    }
}

// =====================================================================
// Page Thumbnail Cell (with long-press drag-to-swap and tap-to-preview)
// =====================================================================

@Composable
private fun PageThumbnailCell(
    page: MergePdfPage,
    index: Int,
    isDragging: Boolean,
    isTarget: Boolean,
    dragOffset: Offset,
    onClick: () -> Unit,
    onCellSizeMeasured: (Float, Float) -> Unit,
    onDragStart: (Int) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val currentIndex by rememberUpdatedState(index)
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    val thumbBitmap = remember(page.thumbnailPath) {
        BitmapFactory.decodeFile(page.thumbnailPath)
    }

    val borderColor = when {
        isDragging -> PrimaryBlue
        isTarget -> Color(0xFF55EACE)
        else -> Color(0xFFE5E7EB)
    }

    val elevation by animateDpAsState(if (isDragging) 12.dp else 0.dp, label = "elevation")

    Box(
        modifier = Modifier
            .aspectRatio(0.75f)
            .onGloballyPositioned { coordinates ->
                val size = coordinates.size
                if (size.width > 0 && size.height > 0) {
                    onCellSizeMeasured(size.width.toFloat(), size.height.toFloat())
                }
            }
            .then(if (isDragging) Modifier.zIndex(30f) else Modifier)
            .offset { IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt()) }
            .shadow(elevation, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
            .border(2.dp, borderColor, RoundedCornerShape(6.dp))
            .background(if (isTarget) Color(0xFFEEF2FF) else Color.White)
            .pointerInput(page.id, index) {
                detectTapGestures(onTap = { currentOnClick() })
            }
            .pointerInput(page.id, index) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { _ ->
                        currentOnDragStart(currentIndex)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentOnDrag(dragAmount)
                    },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragCancel() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        if (thumbBitmap != null) {
            Image(
                bitmap = thumbBitmap.asImageBitmap(),
                contentDescription = "Page ${page.displayNumber}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = "${page.displayNumber}",
                style = tightStyle(14, FontWeight.Medium, TextGray),
            )
        }
    }
}

// =====================================================================
// Merging (progress) Section
// =====================================================================

@Composable
private fun MergingSection() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = PrimaryBlue, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Text("Merging your PDFs…", style = tightStyle(16))
        }
    }
}

// =====================================================================
// Preview Section (after merge, before download)
// =====================================================================

@Composable
private fun PreviewSection(
    mergedPageCount: Int,
    mergedFileSize: Long,
    mergedOutputPath: String?,
) {
    val pageBitmaps = remember(mergedOutputPath) {
        mergedOutputPath?.let { path ->
            try {
                val file = File(path)
                if (!file.exists()) return@let null
                val pfd = android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = android.graphics.pdf.PdfRenderer(pfd)
                if (renderer.pageCount > 0) {
                    val pages = (0 until renderer.pageCount).map { index ->
                        val page = renderer.openPage(index)
                        val w = 600
                        val h = (w * page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)).toInt().coerceAtLeast(1)
                        val bmp = createBitmap(w, h)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()
                        bmp
                    }
                    renderer.close()
                    pfd.close()
                    pages
                } else {
                    renderer.close()
                    pfd.close()
                    emptyList()
                }
            } catch (_: Exception) { null }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8F9FC)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Output preview",
                            style = tightStyle(15, FontWeight.SemiBold),
                        )
                        Box(
                            modifier = Modifier
                                .background(PrimaryBlue.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "$mergedPageCount pages merged",
                                style = tightStyle(11, color = PrimaryBlue),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        pageBitmaps.orEmpty().forEachIndexed { index, bitmap ->
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Page ${index + 1}",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFE5E7EB)),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(text = "KAGZIO merged.pdf", style = tightStyle(14, FontWeight.Medium))
                    Text(text = formatFileSize(mergedFileSize), style = tightStyle(12, color = TextGray))
                }
            }
        }
    }
}

// =====================================================================
// Bottom Action Button
// =====================================================================

@Composable
private fun BottomActionButton(
    uiState: MergePdfUiState,
    onContinue: () -> Unit,
    onMerge: () -> Unit,
    onDownload: () -> Unit,
    onMoreTool: (String) -> Unit,
) {
    val (text, enabled, action) = when (uiState.step) {
        MergePdfStep.UPLOAD -> Triple(
            "Continue",
            uiState.files.size >= 2 && !uiState.isLoading,
            onContinue,
        )
        MergePdfStep.ORDER -> Triple(
            "Merge ${uiState.files.size} PDFs",
            !uiState.isLoading,
            onMerge,
        )
        MergePdfStep.MERGING -> Triple("Merging…", false, {})
        MergePdfStep.PREVIEW -> Triple("Download", true, onDownload)
        MergePdfStep.COMPLETE -> return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .windowInsetsPadding(WindowInsets.navigationBars),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = action,
            enabled = enabled,
            modifier = Modifier.weight(1f).height(com.kagzio.doc.presentation.components.ToolActionHeight),
            shape = com.kagzio.doc.presentation.components.ToolActionShape,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
        ) {
            if (uiState.step == MergePdfStep.ORDER) {
                Icon(painter = painterResource(id = R.drawable.ic_merge), contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(text, style = tightStyle(15, FontWeight.SemiBold, Color.White))
        }
        if (uiState.step == MergePdfStep.PREVIEW) {
            MoreToolsMenu("merge", onMoreTool, Modifier.weight(1f))
        }
    }
}

// =====================================================================
// Page Preview Dialog
// =====================================================================

@Composable
private fun PagePreviewDialog(bitmap: Bitmap, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close", style = tightStyle(14, FontWeight.Medium, Color.White))
            }
        },
        text = {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Page preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp)),
            )
        },
    )
}

// =====================================================================
// Merge Complete Dialog
// =====================================================================

@Composable
private fun MergeCompleteDialog(
    fileCount: Int,
    onDone: () -> Unit,
    onOpenFile: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        icon = {
            Image(
                painter = painterResource(id = R.drawable.ic_merge_succesfull),
                contentDescription = "Merge success",
                modifier = Modifier.size(80.dp),
            )
        },
        title = {
            Text(
                text = "Merge Complete!",
                style = tightStyle(20, FontWeight.Bold, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Text(
                text = "Your $fileCount files have been combined into one file.",
                style = tightStyle(14, color = TextGray, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDone,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(44.dp),
            ) {
                Text("Done", style = tightStyle(14, FontWeight.Medium, PrimaryBlue))
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenFile,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                modifier = Modifier.height(44.dp),
            ) {
                Text("Open File", style = tightStyle(14, FontWeight.Medium, Color.White))
            }
        },
    )
}

// =====================================================================
// Utils
// =====================================================================

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
        bytes >= 1_024 -> "%.0f KB".format(bytes / 1_024.0)
        else -> "$bytes B"
    }
}
