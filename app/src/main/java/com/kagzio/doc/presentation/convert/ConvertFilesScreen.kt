package com.kagzio.doc.presentation.convert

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kagzio.doc.R
import com.kagzio.doc.data.file.ConvertFormat
import com.kagzio.doc.data.file.ConvertQuality
import com.kagzio.doc.data.file.ConvertSourceFile
import com.kagzio.doc.data.file.ConvertedFileResult
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.SecondaryColor
import com.kagzio.doc.presentation.theme.TagBlueBg
import com.kagzio.doc.presentation.theme.TextDark
import com.kagzio.doc.presentation.theme.TextGray
import com.kagzio.doc.presentation.components.MoreToolsMenu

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

@Composable
fun ConvertFilesScreen(
    onBack: () -> Unit,
    onCompleted: (Long) -> Unit = {},
    onMoreTool: (String, String) -> Unit = { _, _ -> },
    initialFile: String? = null,
    viewModel: ConvertFilesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(initialFile) {
        initialFile?.let {
            val uri = Uri.fromFile(java.io.File(it))
            viewModel.setSourceFile(uri)
        }
    }

    LaunchedEffect(uiState.step) {
        if (uiState.step == ConvertStep.PREVIEW) onCompleted(uiState.sourceFile?.fileSizeBytes ?: 0L)
    }
    val snackbarHostState = remember { SnackbarHostState() }

    // File picker supporting PDFs, Word documents, and images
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
                "image/jpeg",
                "image/png",
                "image/jpg",
                "*/*",
            ),
        )
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ConvertFilesEvent.OpenFile -> {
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
                is ConvertFilesEvent.ShowError -> {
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
            ConvertDocTopBar(onBack = onBack)

            // ── Content Area ──
            Box(modifier = Modifier.weight(1f)) {
                when (uiState.step) {
                    ConvertStep.UPLOAD, ConvertStep.FILE_PICKED, ConvertStep.SETTINGS -> {
                        ConvertConfigContent(
                            step = uiState.step,
                            sourceFile = uiState.sourceFile,
                            targetFormat = uiState.targetFormat,
                            quality = uiState.quality,
                            availableFormats = uiState.availableTargetFormats,
                            isLoading = uiState.isLoading,
                            onChooseFile = openPicker,
                            onRemoveFile = viewModel::removeFile,
                            onSelectTargetFormat = viewModel::selectTargetFormat,
                            onSelectQuality = viewModel::selectQuality,
                        )
                    }
                    ConvertStep.CONVERTING -> {
                        ConvertingSection()
                    }
                    ConvertStep.PREVIEW, ConvertStep.COMPLETE -> {
                        ConvertPreviewSection(
                            sourceFile = uiState.sourceFile,
                            result = uiState.conversionResult,
                        )
                    }
                }
            }

            // ── Bottom Action Button (hidden on COMPLETE) ──
            if (uiState.step != ConvertStep.COMPLETE && uiState.step != ConvertStep.PREVIEW) {
                ConvertBottomButton(
                    step = uiState.step,
                    hasFile = uiState.sourceFile != null,
                    isLoading = uiState.isLoading,
                    onContinue = viewModel::onContinueClick,
                    onConvert = viewModel::startConvert,
                    onDownload = viewModel::downloadConvertedFile,
                )
            }
            if (uiState.step == ConvertStep.PREVIEW) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .navigationBarsPadding(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = viewModel::downloadConvertedFile,
                        enabled = !uiState.isLoading,
                        modifier = Modifier.weight(1f).height(com.kagzio.doc.presentation.components.ToolActionHeight),
                        shape = com.kagzio.doc.presentation.components.ToolActionShape,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    ) { Text("Download", color = Color.White) }
                    MoreToolsMenu("convert", { tool -> uiState.conversionResult?.file?.absolutePath?.let { onMoreTool(tool, it) } }, Modifier.weight(1f))
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp),
        )

        // ── Conversion Complete Dialog ──
        if (uiState.step == ConvertStep.COMPLETE) {
            ConversionCompleteDialog(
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
private fun ConvertDocTopBar(onBack: () -> Unit) {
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
            text = "Convert Files",
            style = tightStyle(18, FontWeight.SemiBold, Color.White),
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

// =====================================================================
// Configuration Content (Screens 1, 2, and 3)
// =====================================================================

@Composable
private fun ConvertConfigContent(
    step: ConvertStep,
    sourceFile: ConvertSourceFile?,
    targetFormat: ConvertFormat,
    quality: ConvertQuality,
    availableFormats: List<ConvertFormat>,
    isLoading: Boolean,
    onChooseFile: () -> Unit,
    onRemoveFile: () -> Unit,
    onSelectTargetFormat: (ConvertFormat) -> Unit,
    onSelectQuality: (ConvertQuality) -> Unit,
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
                    text = "Convert Your Files in Seconds",
                    style = tightStyle(18, FontWeight.Bold),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Convert documents and images into the format you need — quickly, simply, and without complicated software",
                    style = tightStyle(13, color = TextGray),
                )
            }
        }

        // ── Drop Zone Box (stays visible across Screen 1, 2, 3) ──
        item {
            ConvertDropZoneBox(onChooseFile = onChooseFile)
        }

        // ── Loading Indicator ──
        if (isLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryBlue, modifier = Modifier.size(32.dp))
                }
            }
        }

        // ── Uploaded File Card (Visible in Screen 2 & 3) ──
        if (sourceFile != null) {
            item {
                ConvertFileCard(file = sourceFile, onRemove = onRemoveFile)
            }
        }

        // ── Settings Section (Visible in Screen 3) ──
        if (step == ConvertStep.SETTINGS && sourceFile != null) {
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Choose Output Format Header
                    Text(
                        text = "Choose Output Format",
                        style = tightStyle(16, FontWeight.SemiBold),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Format Selection Row: [ Original ] <-> [ Dropdown ]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Original format box
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFF1F2937), RoundedCornerShape(8.dp))
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = sourceFile.detectedFormat.displayName,
                                style = tightStyle(14, FontWeight.SemiBold, Color(0xFF1F2937)),
                            )
                        }

                        // Center swap icon button
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, PrimaryBlue, CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                                contentDescription = "Convert",
                                tint = PrimaryBlue,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        // Target format dropdown button
                        var dropdownExpanded by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.5.dp, PrimaryBlue, RoundedCornerShape(8.dp))
                                .background(TagBlueBg)
                                .clickable { dropdownExpanded = true }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = targetFormat.displayName.lowercase(),
                                    style = tightStyle(14, FontWeight.SemiBold, PrimaryBlue),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Select format",
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            DropdownMenu(
                                expanded = dropdownExpanded,
                                onDismissRequest = { dropdownExpanded = false },
                            ) {
                                availableFormats.forEach { format ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = format.displayName,
                                                style = tightStyle(14, FontWeight.Medium, Color(0xFF1F2937)),
                                            )
                                        },
                                        onClick = {
                                            onSelectTargetFormat(format)
                                            dropdownExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Output Quality Header
                    Text(
                        text = "Output quality",
                        style = tightStyle(16, FontWeight.SemiBold),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Output Quality Buttons: [ Low ]  [ Balance ]  [ High ]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ConvertQuality.entries.forEach { q ->
                            val isSelected = quality == q
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) PrimaryBlue else Color(0xFF1F2937),
                                        shape = RoundedCornerShape(8.dp),
                                    )
                                    .background(if (isSelected) TagBlueBg else Color.White)
                                    .clickable { onSelectQuality(q) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = q.label,
                                    style = tightStyle(
                                        size = 13,
                                        weight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) PrimaryBlue else Color(0xFF1F2937),
                                    ),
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
// Drop Zone Box
// =====================================================================

@Composable
private fun ConvertDropZoneBox(onChooseFile: () -> Unit) {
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
                text = "Upload your file and choose the format you want to convert it to.",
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
private fun ConvertFileCard(
    file: ConvertSourceFile,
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
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(12.dp))
                    .background(TagBlueBg)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = file.detectedFormat.badgeText,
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
// Converting Progress Section
// =====================================================================

@Composable
private fun ConvertingSection() {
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
                text = "Converting your file...",
                style = tightStyle(15, FontWeight.Medium, PrimaryBlue),
            )
        }
    }
}

// =====================================================================
// Output Preview Section (Screen 4)
// =====================================================================

@Composable
private fun ConvertPreviewSection(
    sourceFile: ConvertSourceFile?,
    result: ConvertedFileResult?,
) {
    if (result == null) return

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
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

                        val badgeLabel = when {
                            result.isZip -> "${result.pageCount} pages · zip"
                            result.targetFormat.isWord -> "Page ${result.pageCount} word"
                            else -> "${result.pageCount} pages · ${result.targetFormat.displayName.lowercase()}"
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(TagBlueBg)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = badgeLabel,
                                style = tightStyle(11, FontWeight.Medium, PrimaryBlue),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Preview Image Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFE2E8F0)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (result.previewThumbnailPath != null) {
                            AsyncImage(
                                model = result.previewThumbnailPath,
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

                    // File Name and File Size
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val displayName = if (result.targetFormat.isWord) {
                            "${sourceFile?.fileName?.substringBeforeLast('.') ?: "document"}. word"
                        } else {
                            result.fileName
                        }
                        Text(
                            text = displayName,
                            style = tightStyle(14, FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatFileSize(result.fileSizeBytes),
                            style = tightStyle(13, FontWeight.Medium, TextGray),
                        )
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
private fun ConvertBottomButton(
    step: ConvertStep,
    hasFile: Boolean,
    isLoading: Boolean,
    onContinue: () -> Unit,
    onConvert: () -> Unit,
    onDownload: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        when (step) {
            ConvertStep.UPLOAD, ConvertStep.FILE_PICKED -> {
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
            ConvertStep.SETTINGS -> {
                Button(
                    onClick = onConvert,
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
                    Icon(
                        painter = painterResource(R.drawable.ic_convert_files),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Convert File",
                        style = tightStyle(16, FontWeight.SemiBold, Color.White),
                    )
                }
            }
            ConvertStep.CONVERTING -> {
                // No action button during conversion
            }
            ConvertStep.PREVIEW -> {
                Button(
                    onClick = onDownload,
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
                        text = "Download",
                        style = tightStyle(16, FontWeight.SemiBold, Color.White),
                    )
                }
            }
            ConvertStep.COMPLETE -> Unit
        }
    }
}

// =====================================================================
// Completion Dialog
// =====================================================================

@Composable
private fun ConversionCompleteDialog(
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
                    text = "Conversion Complete!",
                    style = tightStyle(20, FontWeight.Bold, Color(0xFF1F2937)),
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Your file has been converted successfully",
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

            // Floating icon at top
            Image(
                painter = painterResource(R.drawable.ic_merge_succesfull),
                contentDescription = null,
                modifier = Modifier.size(72.dp),
            )
        }
    }
}
