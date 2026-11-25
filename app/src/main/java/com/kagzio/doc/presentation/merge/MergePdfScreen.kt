package com.kagzio.doc.presentation.merge

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kagzio.doc.R
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.TextGray
import java.io.File

@Composable
fun MergePdfScreen(
    onBack: () -> Unit,
    viewModel: MergePdfViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.addPdfFiles(uris)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MergePdfEvent.OpenFile -> {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(Uri.parse(event.uri), event.mimeType)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    } catch (e: Exception) {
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
                MergePdfStep.UPLOAD -> {
                    UploadSection(
                        files = uiState.files,
                        isLoading = uiState.isLoading,
                        onChooseFiles = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        onRemoveFile = viewModel::removeFile,
                    )
                }
                MergePdfStep.ORDER -> {
                    OrderSection(
                        pages = uiState.pages,
                        isLoading = uiState.isLoading,
                        onSwap = viewModel::swapPages,
                        onPageTapped = viewModel::onPageTapped,
                    )
                }
                MergePdfStep.MERGING -> {
                    MergingSection()
                }
                MergePdfStep.PREVIEW -> {
                    PreviewSection(
                        mergedPageCount = uiState.mergedPageCount,
                        mergedFileSize = uiState.mergedFileSize,
                        mergedOutputPath = uiState.mergedOutputPath,
                    )
                }
                MergePdfStep.COMPLETE -> {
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

// ─────────────────────────────────────────────────────────────────────
// Top Bar
// ─────────────────────────────────────────────────────────────────────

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
            text = "Merge PDF",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

// ─────────────────────────────────────────────────────────────────────
// Upload Section
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun UploadSection(
    files: List<com.kagzio.doc.domain.model.MergePdfFile>,
    isLoading: Boolean,
    onChooseFiles: () -> Unit,
    onRemoveFile: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        item {
            Text(
                text = "Combine Documents Into One",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F2937),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Merge multiple PDF files into a single, organized document in just a few clicks.",
                fontSize = 13.sp,
                color = TextGray,
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Drop zone
        item {
            DropZoneBox(onChooseFiles = onChooseFiles)
        }

        // Loading indicator
        if (isLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryBlue, modifier = Modifier.size(32.dp))
                }
            }
        }

        // File cards
        items(files, key = { it.id }) { file ->
            FileCard(file = file, onRemove = { onRemoveFile(file.id) })
        }
    }
}

@Composable
private fun DropZoneBox(onChooseFiles: () -> Unit) {
    val dashColor = PrimaryBlue
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 2.dp,
                color = PrimaryBlue.copy(alpha = 0.4f),
                shape = RoundedCornerShape(16.dp),
            )
            .clip(RoundedCornerShape(16.dp))
            .padding(1.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Dashed border via Canvas overlay
        androidx.compose.foundation.Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = Stroke(
                width = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
            )
            drawRoundRect(
                color = dashColor.copy(alpha = 0.5f),
                style = stroke,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
            )
        }

        Column(
            modifier = Modifier.padding(vertical = 32.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_drop_file),
                contentDescription = "Drop file",
                modifier = Modifier.size(64.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Drop a file to get started",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1F2937),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Upload your file and choose the format you want to convert it to.",
                fontSize = 12.sp,
                color = TextGray,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onChooseFiles,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
            ) {
                Text("Choose PDF files", color = Color.White, fontSize = 14.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Maximum file size: 50MB per file",
                fontSize = 11.sp,
                color = TextGray,
            )
        }
    }
}

@Composable
private fun FileCard(
    file: com.kagzio.doc.domain.model.MergePdfFile,
    onRemove: () -> Unit,
) {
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
            // PDF icon
            Icon(
                painter = painterResource(id = R.drawable.ic_drop_file),
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = Color.Unspecified,
            )
            Spacer(modifier = Modifier.width(12.dp))

            // File info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.fileName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF1F2937),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${formatFileSize(file.fileSizeBytes)} · ${file.pageCount} pages",
                    fontSize = 12.sp,
                    color = TextGray,
                )
            }

            // Page range badge
            Box(
                modifier = Modifier
                    .border(1.dp, PrimaryBlue, RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "1 - ${file.pageCount}",
                    fontSize = 12.sp,
                    color = PrimaryBlue,
                    fontWeight = FontWeight.Medium,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Remove button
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

// ─────────────────────────────────────────────────────────────────────
// Order Section (Final Order with page thumbnails grid)
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun OrderSection(
    pages: List<com.kagzio.doc.domain.model.MergePdfPage>,
    isLoading: Boolean,
    onSwap: (Int, Int) -> Unit,
    onPageTapped: (com.kagzio.doc.domain.model.MergePdfPage) -> Unit,
) {
    var dragFromIndex by remember { mutableIntStateOf(-1) }
    var dragOverIndex by remember { mutableIntStateOf(-1) }
    val columns = 5

    Column(modifier = Modifier.fillMaxSize()) {
        // Section header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Final order",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1F2937),
            )
            Text(
                text = "${pages.size} pages",
                fontSize = 13.sp,
                color = PrimaryBlue,
                fontWeight = FontWeight.Medium,
            )
        }

        Text(
            text = "Pages flow left to right. Hold and drag a page to swap its position.",
            fontSize = 12.sp,
            color = TextGray,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (isLoading) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PrimaryBlue)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(pages, key = { _, page -> page.id }) { index, page ->
                    PageThumbnailCell(
                        page = page,
                        index = index,
                        isDragSource = dragFromIndex == index,
                        isDragTarget = dragOverIndex == index,
                        onClick = { onPageTapped(page) },
                        onLongPressStart = { dragFromIndex = index },
                        onDragEnd = { targetIdx ->
                            if (dragFromIndex >= 0 && targetIdx >= 0 && dragFromIndex != targetIdx) {
                                onSwap(dragFromIndex, targetIdx)
                            }
                            dragFromIndex = -1
                            dragOverIndex = -1
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PageThumbnailCell(
    page: com.kagzio.doc.domain.model.MergePdfPage,
    index: Int,
    isDragSource: Boolean,
    isDragTarget: Boolean,
    onClick: () -> Unit,
    onLongPressStart: () -> Unit,
    onDragEnd: (Int) -> Unit,
) {
    val thumbBitmap = remember(page.thumbnailPath) {
        BitmapFactory.decodeFile(page.thumbnailPath)
    }

    val borderColor = when {
        isDragSource -> PrimaryBlue
        isDragTarget -> Color(0xFF55EACE)
        else -> Color(0xFFE5E7EB)
    }

    Box(
        modifier = Modifier
            .aspectRatio(0.75f)
            .clip(RoundedCornerShape(6.dp))
            .border(2.dp, borderColor, RoundedCornerShape(6.dp))
            .background(Color.White)
            .clickable { onClick() },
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
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = TextGray,
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────
// Merging (progress) Section
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun MergingSection() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = PrimaryBlue, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Text("Merging your PDFs…", fontSize = 16.sp, color = Color(0xFF1F2937))
        }
    }
}

// ─────────────────────────────────────────────────────────────────────
// Preview Section (after merge, before download)
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun PreviewSection(
    mergedPageCount: Int,
    mergedFileSize: Long,
    mergedOutputPath: String?,
) {
    val firstPageBitmap = remember(mergedOutputPath) {
        mergedOutputPath?.let { path ->
            try {
                val file = File(path)
                if (!file.exists()) return@let null
                val pfd = android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = android.graphics.pdf.PdfRenderer(pfd)
                if (renderer.pageCount > 0) {
                    val page = renderer.openPage(0)
                    val w = 600
                    val h = (w * page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)).toInt().coerceAtLeast(1)
                    val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    renderer.close()
                    pfd.close()
                    bmp
                } else {
                    renderer.close()
                    pfd.close()
                    null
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
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1F2937),
                        )
                        Box(
                            modifier = Modifier
                                .background(PrimaryBlue.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "Page 1 of $mergedPageCount · merged",
                                fontSize = 11.sp,
                                color = PrimaryBlue,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Preview image
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE5E7EB)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (firstPageBitmap != null) {
                            Image(
                                bitmap = firstPageBitmap.asImageBitmap(),
                                contentDescription = "Preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "KAGZIO merged.pdf",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF1F2937),
                    )
                    Text(
                        text = formatFileSize(mergedFileSize),
                        fontSize = 12.sp,
                        color = TextGray,
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────
// Bottom Action Button
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun BottomActionButton(
    uiState: MergePdfUiState,
    onContinue: () -> Unit,
    onMerge: () -> Unit,
    onDownload: () -> Unit,
) {
    val (text, enabled, action) = when (uiState.step) {
        MergePdfStep.UPLOAD -> Triple(
            "continue",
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
        MergePdfStep.COMPLETE -> return // No button on complete
    }

    Button(
        onClick = action,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .windowInsetsPadding(WindowInsets.navigationBars),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PrimaryBlue,
            disabledContainerColor = PrimaryBlue.copy(alpha = 0.4f),
        ),
    ) {
        if (uiState.step == MergePdfStep.ORDER) {
            Icon(
                painter = painterResource(id = R.drawable.ic_merge),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = Color.White,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ─────────────────────────────────────────────────────────────────────
// Page Preview Dialog
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun PagePreviewDialog(bitmap: Bitmap, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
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

// ─────────────────────────────────────────────────────────────────────
// Merge Complete Dialog
// ─────────────────────────────────────────────────────────────────────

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
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Text(
                text = "Your $fileCount PDF files have been combined into one document.",
                fontSize = 14.sp,
                color = TextGray,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDone,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(44.dp),
            ) {
                Text("Done", color = PrimaryBlue)
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenFile,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                modifier = Modifier.height(44.dp),
            ) {
                Text("Open File", color = Color.White)
            }
        },
    )
}

// ─────────────────────────────────────────────────────────────────────
// Utils
// ─────────────────────────────────────────────────────────────────────

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
        bytes >= 1_024 -> "%.0f KB".format(bytes / 1_024.0)
        else -> "$bytes B"
    }
}
