package com.kagzio.doc.presentation.ocr

import android.widget.Toast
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.kagzio.doc.R
import com.kagzio.doc.presentation.components.MoreToolsMenu
import com.kagzio.doc.presentation.components.ToolActionHeight
import com.kagzio.doc.presentation.components.ToolActionShape
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.TextDark
import com.kagzio.doc.presentation.theme.TextGray

private fun tightStyle(
    fontSize: Int,
    fontWeight: FontWeight = FontWeight.Normal,
    color: Color = TextDark,
    textAlign: TextAlign = TextAlign.Unspecified,
): TextStyle = TextStyle(
    fontSize = fontSize.sp,
    lineHeight = fontSize.sp,
    fontWeight = fontWeight,
    color = color,
    textAlign = textAlign,
)

@Composable
fun OcrScreen(
    onBack: () -> Unit,
    onHelpClick: () -> Unit = {},
    onMoreTool: (String, String) -> Unit = { _, _ -> },
    onBeforeSummary: (() -> Unit) -> Unit = { it() },
    onSummaryCompleted: (Long) -> Unit = {},
    viewModel: OcrViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var pendingTool by remember { mutableStateOf<String?>(null) }
    var chosenFormat by remember { mutableStateOf("pdf") }
    var showSummary by remember { mutableStateOf(false) }
    val compatible = listOf("merge", "split", "convert", "compress", "summary").associateWith { tool ->
        state.localOutputs.filter { (format, path) ->
            if (tool == "compress") format == "pdf"
            else com.kagzio.doc.data.file.FileFormatSupport.supportsTool(tool, path)
        }
    }
    pendingTool?.let { tool ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingTool = null },
            title = { Text("Choose file for ${tool.replaceFirstChar { it.uppercase() }}") },
            text = { Column {
                listOf("pdf" to "PDF document", "txt" to "Text file (.txt)").forEach { (format, label) ->
                    if (compatible[tool]?.containsKey(format) == true) Row(
                        Modifier.fillMaxWidth().clickable { chosenFormat = format },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.RadioButton(selected = chosenFormat == format, onClick = { chosenFormat = format })
                        Text(label)
                    }
                }
            } },
            confirmButton = { androidx.compose.material3.TextButton(onClick = {
                compatible[tool]?.get(chosenFormat)?.let { onMoreTool(tool, it) }
                pendingTool = null
            }) { Text("OK", color = PrimaryBlue) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { pendingTool = null }) { Text("Cancel") } },
        )
    }
    if (showSummary) {
        androidx.activity.compose.BackHandler { showSummary = false }
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            OcrTopBar(onBack = { showSummary = false }, onHelpClick = onHelpClick)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
                state.localOutputs["pdf"]?.let { path ->
                    Box(Modifier.fillMaxWidth().height(320.dp)) {
                        com.kagzio.doc.presentation.document.ReadOnlyPdfPages(path)
                    }
                }
                Text("Document Summary", style = tightStyle(20, FontWeight.Bold))
                Text(state.summary.orEmpty(), modifier = Modifier.padding(vertical = 16.dp))
                androidx.compose.material3.TextButton(onClick = { onBeforeSummary(viewModel::summarize) }) { Text("Regenerate") }
            }
        }
        return
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.pick(uri)
    }

    val openPicker: () -> Unit = {
        picker.launch(arrayOf("application/pdf", "image/*"))
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is OcrEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
                is OcrEvent.SummaryCompleted -> onSummaryCompleted(event.bytesProcessed)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding(),
    ) {
        OcrTopBar(onBack = onBack, onHelpClick = onHelpClick)

        Box(modifier = Modifier.weight(1f)) {
            when (state.step) {
                OcrStep.UPLOAD, OcrStep.OPTIONS -> {
                    OcrUploadAndOptionsContent(
                        state = state,
                        onChooseFile = openPicker,
                        onRemoveFile = viewModel::removeFile,
                        onPrimarySelected = viewModel::primary,
                        onSecondarySelected = viewModel::secondary,
                        onOutputModeSelected = viewModel::output,
                    )
                }
                OcrStep.PROCESSING -> {
                    OcrProcessingSection(stageLabel = state.stageLabel)
                }
                OcrStep.RESULT -> {
                    OcrResultSection(
                        state = state,
                        onCopyText = {
                            clipboard.setText(AnnotatedString(state.text))
                            Toast.makeText(context, "Text copied", Toast.LENGTH_SHORT).show()
                        },
                        onDownload = viewModel::download,
                    )
                }
            }
        }

        // Bottom Bar
        when (state.step) {
            OcrStep.UPLOAD, OcrStep.OPTIONS -> {
                val enabled = state.filePath != null && state.primary != null && !state.isLoading
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    Button(
                        onClick = viewModel::run,
                        enabled = enabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ToolActionHeight),
                        shape = ToolActionShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryBlue,
                            disabledContainerColor = PrimaryBlue.copy(alpha = 0.4f),
                        ),
                    ) {
                        Text("Extract text", style = tightStyle(15, FontWeight.SemiBold, Color.White))
                    }
                }
            }
            OcrStep.PROCESSING -> Unit
            OcrStep.RESULT -> {
                val pdfOut = state.outputs.firstOrNull { it.extension.equals("pdf", true) }
                val txtOut = state.outputs.firstOrNull { it.extension.equals("txt", true) }
                val primaryDownload = pdfOut ?: txtOut ?: state.outputs.firstOrNull()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .navigationBarsPadding(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { primaryDownload?.let(viewModel::download) },
                        enabled = primaryDownload != null,
                        modifier = Modifier
                            .weight(1f)
                            .height(ToolActionHeight),
                        shape = ToolActionShape,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = Color.White,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (pdfOut != null) "Download PDF" else "Download TXT",
                            style = tightStyle(14, FontWeight.SemiBold, Color.White),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    MoreToolsMenu(
                        currentTool = "ocr",
                        onToolSelected = { tool ->
                            val outputs = compatible[tool].orEmpty()
                            if (tool == "summary") { onBeforeSummary { showSummary = true; viewModel.summarize() } }
                            else if (outputs.size == 1) onMoreTool(tool, outputs.values.first())
                            else if (outputs.size > 1) { chosenFormat = "pdf"; pendingTool = tool }
                        },
                        modifier = Modifier.weight(1f),
                        outputFilePath = state.localOutputPath,
                        supportedOutputCounts = compatible.mapValues { it.value.size },
                        totalOutputs = state.localOutputs.size,
                    )
                }
            }
        }
    }
}

@Composable
private fun OcrTopBar(
    onBack: () -> Unit,
    onHelpClick: () -> Unit,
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
            text = "Extract Text",
            style = tightStyle(18, FontWeight.SemiBold, Color.White),
            modifier = Modifier.align(Alignment.Center),
        )
        IconButton(onClick = onHelpClick, modifier = Modifier.align(Alignment.CenterEnd)) {
            Icon(
                painter = painterResource(id = R.drawable.ic_profile_help),
                contentDescription = "Extract Text guide",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun OcrUploadAndOptionsContent(
    state: OcrUiState,
    onChooseFile: () -> Unit,
    onRemoveFile: () -> Unit,
    onPrimarySelected: (OcrLanguage) -> Unit,
    onSecondarySelected: (OcrLanguage?) -> Unit,
    onOutputModeSelected: (OcrOutputMode) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            OcrDropZoneBox(onChooseFile = onChooseFile)
        }

        if (state.filePath != null) {
            item {
                OcrFileCard(
                    fileName = state.fileName,
                    fileSizeBytes = state.fileSizeBytes,
                    pageCount = state.pageCount,
                    onRemove = onRemoveFile,
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF8F9FC)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        OcrLanguageDropdown(
                            label = "Language in the document",
                            selectedText = state.primary?.name ?: "Select language",
                            items = state.languages,
                            includeNone = false,
                            onSelected = { lang -> lang?.let(onPrimarySelected) },
                        )

                        OcrLanguageDropdown(
                            label = "Second language (optional)",
                            selectedText = state.secondary?.name ?: "None",
                            items = state.languages.filter { it.code != state.primary?.code },
                            includeNone = true,
                            onSelected = onSecondarySelected,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Output", style = tightStyle(14, FontWeight.SemiBold, TextDark))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    OcrOutputMode.BOTH to "Text + PDF",
                                    OcrOutputMode.TEXT to "Text only",
                                    OcrOutputMode.PDF to "PDF only",
                                ).forEach { (mode, label) ->
                                    val selected = state.outputMode == mode
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) PrimaryBlue else Color.White)
                                            .border(
                                                width = 1.dp,
                                                color = if (selected) PrimaryBlue else Color(0xFFCBD5E1),
                                                shape = RoundedCornerShape(10.dp),
                                            )
                                            .clickable { onOutputModeSelected(mode) }
                                            .padding(vertical = 11.dp, horizontal = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            style = tightStyle(
                                                fontSize = 12,
                                                fontWeight = FontWeight.Medium,
                                                color = if (selected) Color.White else TextDark,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        state.error?.let { err ->
            item {
                Text(err, style = tightStyle(13, color = Color(0xFFDC2626)))
            }
        }
    }
}

@Composable
private fun OcrDropZoneBox(onChooseFile: () -> Unit) {
    val dashColor = PrimaryBlue
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onChooseFile),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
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
                text = "Upload a scanned PDF or an image and we will read the text in it.",
                style = tightStyle(12, color = TextGray, textAlign = TextAlign.Center),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onChooseFile,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
            ) {
                Text("Choose a file", style = tightStyle(14, FontWeight.Medium, Color.White))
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
private fun OcrFileCard(
    fileName: String,
    fileSizeBytes: Long,
    pageCount: Int,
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
            Icon(
                painter = painterResource(id = R.drawable.ic_merge_pdf_preview_icon),
                contentDescription = "File icon",
                modifier = Modifier.size(36.dp),
                tint = Color.Unspecified,
            )
            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = fileName,
                    style = tightStyle(14, FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                val pageText = if (pageCount == 1) "1 page" else "$pageCount pages"
                Text(
                    text = "${formatFileSize(fileSizeBytes)} · $pageText",
                    style = tightStyle(12, color = TextGray),
                )
            }

            val badge = fileName.substringAfterLast('.', "FILE").uppercase().take(5)
            Box(
                modifier = Modifier
                    .border(1.dp, PrimaryBlue.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = badge,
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

@Composable
private fun OcrLanguageDropdown(
    label: String,
    selectedText: String,
    items: List<OcrLanguage>,
    includeNone: Boolean,
    onSelected: (OcrLanguage?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = tightStyle(13, FontWeight.SemiBold, TextDark))
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedText,
                    style = tightStyle(14, FontWeight.Normal, TextDark),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Select",
                    tint = TextGray,
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                if (includeNone) {
                    DropdownMenuItem(
                        text = { Text("None") },
                        onClick = {
                            expanded = false
                            onSelected(null)
                        },
                    )
                }
                items.forEach { lang ->
                    DropdownMenuItem(
                        text = { Text(lang.name) },
                        onClick = {
                            expanded = false
                            onSelected(lang)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun OcrProcessingSection(stageLabel: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = PrimaryBlue, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Text(stageLabel, style = tightStyle(16))
        }
    }
}

@Composable
private fun OcrResultSection(
    state: OcrUiState,
    onCopyText: () -> Unit,
    onDownload: (OcrOutput) -> Unit,
) {
    val pageText = if (state.pageCount == 1) "1 page" else "${state.pageCount} pages"
    val charCount = state.text.length

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Output preview", style = tightStyle(15, FontWeight.SemiBold))
            Box(
                modifier = Modifier
                    .background(PrimaryBlue.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "$pageText · $charCount chars",
                    style = tightStyle(11, FontWeight.Medium, PrimaryBlue),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Scrollable OCR Text Box
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFF6F7FB))
                .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
        ) {
            Text(
                text = state.text.ifBlank { "No text preview available." },
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 13.sp,
                color = TextDark,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Quick Copy + TXT download row (when both PDF and TXT exist)
        val txtOut = state.outputs.firstOrNull { it.extension.equals("txt", true) }
        val hasPdf = state.outputs.any { it.extension.equals("pdf", true) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onCopyText,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                shape = RoundedCornerShape(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = PrimaryBlue,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy text", style = tightStyle(13, FontWeight.Medium, PrimaryBlue))
            }

            if (hasPdf && txtOut != null) {
                OutlinedButton(
                    onClick = { onDownload(txtOut) },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileDownload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = PrimaryBlue,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download TXT", style = tightStyle(13, FontWeight.Medium, PrimaryBlue))
                }
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
}
