package com.kagzio.doc.presentation.compress

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kagzio.doc.R
import com.kagzio.doc.domain.model.MergePdfFile
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.TagBlueBg
import com.kagzio.doc.presentation.theme.TextGray
import java.io.File
import kotlin.math.roundToInt

// ── Line-height helper: line height is ALWAYS equal to font size ─────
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
fun CompressDocScreen(
    onBack: () -> Unit,
    onCompleted: (Long) -> Unit = {},
    viewModel: CompressDocViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(uiState.step) {
        if (uiState.step == CompressDocStep.PREVIEW) onCompleted(uiState.file?.fileSizeBytes ?: 0L)
    }

    // Single PDF picker for compress flow
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.setPdfFile(uri)
        }
    }

    val openPicker: () -> Unit = { pdfPickerLauncher.launch(arrayOf("application/pdf")) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is CompressDocEvent.OpenFile -> {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(Uri.parse(event.uri), event.mimeType)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        Toast.makeText(context, "No app to open this file", Toast.LENGTH_SHORT).show()
                    }
                }
                is CompressDocEvent.ShowError -> {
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
        CompressDocTopBar(onBack = onBack)

        // ── Content ──
        Box(modifier = Modifier.weight(1f)) {
            when (uiState.step) {
                CompressDocStep.UPLOAD, CompressDocStep.READY -> {
                    CompressConfigContent(
                        file = uiState.file,
                        qualityPercentage = uiState.qualityPercentage,
                        selectedPreset = uiState.selectedPreset,
                        estimatedCompressedSize = uiState.estimatedCompressedSize,
                        isLoading = uiState.isLoading,
                        onChooseFile = openPicker,
                        onRemoveFile = viewModel::removeFile,
                        onSelectPreset = viewModel::selectPreset,
                        onQualityChanged = viewModel::setQualityPercentage,
                    )
                }
                CompressDocStep.COMPRESSING -> {
                    CompressingSection()
                }
                CompressDocStep.PREVIEW, CompressDocStep.COMPLETE -> {
                    CompressPreviewSection(
                        file = uiState.file,
                        compressedFileSize = uiState.compressedFileSize,
                        compressedOutputPath = uiState.compressedOutputPath,
                    )
                }
            }
        }

        // ── Bottom Action Button ──
        if (uiState.step != CompressDocStep.COMPLETE) {
            CompressBottomButton(
                step = uiState.step,
                hasFile = uiState.file != null,
                isLoading = uiState.isLoading,
                onCompress = viewModel::startCompress,
                onDownload = viewModel::downloadCompressedFile,
            )
        }
    }

    // ── Compression Complete Dialog ──
    if (uiState.step == CompressDocStep.COMPLETE) {
        CompressionCompleteDialog(
            onDone = onBack,
            onOpenFile = viewModel::openFile,
        )
    }
}

// =====================================================================
// Top Bar
// =====================================================================

@Composable
private fun CompressDocTopBar(onBack: () -> Unit) {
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
            text = "Compress Doc",
            style = tightStyle(18, FontWeight.SemiBold, Color.White),
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

// =====================================================================
// Config Content (Screen 1 & Screen 2)
// =====================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompressConfigContent(
    file: MergePdfFile?,
    qualityPercentage: Int,
    selectedPreset: CompressPreset?,
    estimatedCompressedSize: Long,
    isLoading: Boolean,
    onChooseFile: () -> Unit,
    onRemoveFile: () -> Unit,
    onSelectPreset: (CompressPreset) -> Unit,
    onQualityChanged: (Int) -> Unit,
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
                    text = "Make Your Files Smaller, Easily.",
                    style = tightStyle(18, FontWeight.Bold),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Reduce PDF and image file sizes while keeping the quality you need — ready to share, upload, or store.",
                    style = tightStyle(13, color = TextGray),
                )
            }
        }

        // ── Drop Zone Box (HIDDEN when file is uploaded) ──
        if (file == null) {
            item {
                CompressDropZoneBox(onChooseFile = onChooseFile)
            }
        }

        // ── Loading indicator ──
        if (isLoading) {
            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryBlue, modifier = Modifier.size(32.dp))
                }
            }
        }

        // ── Uploaded File Card (Visible when file is picked) ──
        if (file != null) {
            item {
                CompressFileCard(file = file, onRemove = onRemoveFile)
            }

            // ── Compression Settings Section ──
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header row: "Compress Doc" + "70% / 100%"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Compress Doc",
                            style = tightStyle(16, FontWeight.SemiBold),
                        )
                        Text(
                            text = "$qualityPercentage% / 100%",
                            style = tightStyle(13, FontWeight.Medium, PrimaryBlue),
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Preset buttons: Low, Medium, High (rectangular with subtle rounded corners)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CompressPreset.entries.forEach { preset ->
                            val isSelected = selectedPreset == preset
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) PrimaryBlue else Color(0xFF1F2937),
                                        shape = RoundedCornerShape(4.dp),
                                    )
                                    .background(if (isSelected) TagBlueBg else Color.White)
                                    .clickable { onSelectPreset(preset) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = preset.label,
                                    style = tightStyle(
                                        size = 13,
                                        weight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) PrimaryBlue else Color(0xFF1F2937),
                                    ),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Dynamic slider with circular knob
                    Slider(
                        value = qualityPercentage / 100f,
                        onValueChange = { frac ->
                            onQualityChanged((frac * 100).roundToInt())
                        },
                        valueRange = 0.20f..0.95f,
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .shadow(2.dp, CircleShape)
                                    .background(PrimaryBlue, CircleShape)
                                    .border(2.5.dp, Color.White, CircleShape),
                            )
                        },
                        track = { sliderState ->
                            SliderDefaults.Track(
                                sliderState = sliderState,
                                colors = SliderDefaults.colors(
                                    activeTrackColor = PrimaryBlue,
                                    inactiveTrackColor = Color(0xFFE5E7EB),
                                ),
                                modifier = Modifier.height(8.dp),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Real-time calculated sizes
                    Text(
                        text = "org : ${formatFileSize(file.fileSizeBytes)} / compress : ${formatFileSize(estimatedCompressedSize)}",
                        style = tightStyle(12, FontWeight.Medium, PrimaryBlue),
                    )
                }
            } 
            }
    }
}

// =====================================================================
// Drop Zone Box (reuses visual style with Compress Doc copy)
// =====================================================================

@Composable
private fun CompressDropZoneBox(onChooseFile: () -> Unit) {
    val dashColor = PrimaryBlue
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onChooseFile() },
        contentAlignment = Alignment.Center,
    ) {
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
                style = tightStyle(16, FontWeight.SemiBold),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Upload a PDF or image and choose how much you want to reduce its size.",
                style = tightStyle(12, color = TextGray, textAlign = TextAlign.Center),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onChooseFile,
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

// =====================================================================
// File Card (with "PDF" badge)
// =====================================================================

@Composable
private fun CompressFileCard(file: MergePdfFile, onRemove: () -> Unit) {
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
                contentDescription = "PDF Preview Icon",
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

            // PDF capsule badge
            Box(
                modifier = Modifier
                    .border(1.dp, PrimaryBlue.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "PDF",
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
// Merging / Compressing in Progress Section
// =====================================================================

@Composable
private fun CompressingSection() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = PrimaryBlue, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Text("Compressing your document…", style = tightStyle(16))
        }
    }
}

// =====================================================================
// Output Preview Section
// =====================================================================

@Composable
private fun CompressPreviewSection(
    file: MergePdfFile?,
    compressedFileSize: Long,
    compressedOutputPath: String?,
) {
    val firstPageBitmap = remember(compressedOutputPath) {
        compressedOutputPath?.let { path ->
            try {
                val f = File(path)
                if (!f.exists()) return@let null
                val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY) ?: return@let null
                val renderer = android.graphics.pdf.PdfRenderer(pfd)
                if (renderer.pageCount > 0) {
                    val page = renderer.openPage(0)
                    val w = 600
                    val h = (w * page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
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

    val pageCount = file?.pageCount ?: 1
    val baseName = file?.fileName?.removeSuffix(".pdf")?.removeSuffix(".PDF") ?: "document"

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
                                text = "Page 1 of $pageCount · compressed",
                                style = tightStyle(11, color = PrimaryBlue),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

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

                    Text(text = "$baseName compressed kagzio.pdf", style = tightStyle(14, FontWeight.Medium))
                    Text(text = formatFileSize(compressedFileSize), style = tightStyle(12, color = TextGray))
                }
            }
        }
    }
}

// =====================================================================
// Bottom Action Button
// =====================================================================

@Composable
private fun CompressBottomButton(
    step: CompressDocStep,
    hasFile: Boolean,
    isLoading: Boolean,
    onCompress: () -> Unit,
    onDownload: () -> Unit,
) {
    val (label, enabled, action) = when (step) {
        CompressDocStep.UPLOAD -> Triple("continue", false, {})
        CompressDocStep.READY -> Triple("Compress file", !isLoading, onCompress)
        CompressDocStep.COMPRESSING -> Triple("Compressing…", false, {})
        CompressDocStep.PREVIEW -> Triple("Download", true, onDownload)
        CompressDocStep.COMPLETE -> return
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
        if (step == CompressDocStep.READY) {
            Icon(
                painter = painterResource(id = R.drawable.ic_compress),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = Color.White,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(label, style = tightStyle(15, FontWeight.SemiBold, Color.White))
    }
}

// =====================================================================
// Compression Complete Dialog
// =====================================================================

@Composable
private fun CompressionCompleteDialog(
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
                contentDescription = "Compression success",
                modifier = Modifier.size(80.dp),
            )
        },
        title = {
            Text(
                text = "Compression Complete!",
                style = tightStyle(20, FontWeight.Bold, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Text(
                text = "Your PDF has been compressed successfully",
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

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
        bytes >= 1_024 -> "%.0f KB".format(bytes / 1_024.0)
        else -> "$bytes B"
    }
}
