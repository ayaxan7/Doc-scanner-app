package com.kagzio.doc.presentation.aitools

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kagzio.doc.R
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.domain.repository.ExtractedTable
import com.kagzio.doc.presentation.components.ToolActionHeight
import com.kagzio.doc.presentation.components.ToolActionShape
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.SecondaryColor
import com.kagzio.doc.presentation.theme.TextDark
import com.kagzio.doc.presentation.theme.TextGray

private val TABLE_SUPPORTED_MIME_TYPES = arrayOf(
    "application/pdf",
    "image/*",
    "application/msword",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/vnd.ms-excel",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "text/csv",
    "text/comma-separated-values",
)

@Composable
fun ExtractTableScreen(
    onBack: () -> Unit,
    onHelpClick: () -> Unit = {},
    onCompleted: (Long) -> Unit = {},
    onBeforeOperate: (() -> Unit) -> Unit = { it() },
    viewModel: ExtractTableViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingAction by remember { mutableStateOf<Pair<TableExportFormat, ExportTarget>?>(null) }

    val formatOptions = remember {
        listOf(
            TableExportFormat.EXCEL to "Excel",
            TableExportFormat.CSV to "CSV",
            TableExportFormat.BOTH to "Both (ZIP)",
        )
    }

    val triggerExport: (TableExportFormat, ExportTarget) -> Unit = { format, target ->
        if (state.tables.size > 1) {
            pendingAction = format to target
        } else {
            viewModel.exportTables(format, separateZip = false, target = target)
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.selectUri(uri)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ExtractTableEvent.Completed -> onCompleted(event.bytesProcessed)
                is ExtractTableEvent.Downloaded -> Toast.makeText(
                    context,
                    "Saved ${event.file.fileName} to Downloads",
                    Toast.LENGTH_LONG,
                ).show()
                is ExtractTableEvent.ShareReady -> {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = event.mimeType
                        putExtra(Intent.EXTRA_STREAM, event.file.uri.toUri())
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, event.file.fileName))
                }
                is ExtractTableEvent.Failed -> Toast.makeText(
                    context,
                    event.message,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    pendingAction?.let { (format, target) ->
        val label = when (format) {
            TableExportFormat.CSV -> "CSV"
            TableExportFormat.EXCEL -> "Excel"
            TableExportFormat.BOTH -> "CSV & Excel"
        }
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text("Export ${state.tables.size} Tables", style = tightStyle(17, FontWeight.Bold)) },
            text = {
                Text(
                    text = "Do you want all tables together or as separate files per table inside the ZIP ($label)?",
                    style = tightStyle(14, color = TextGray),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingAction = null
                        viewModel.exportTables(format, separateZip = false, target = target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                ) {
                    Text("Together")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { pendingAction = null }) {
                        Text("Cancel")
                    }
                    OutlinedButton(
                        onClick = {
                            pendingAction = null
                            viewModel.exportTables(format, separateZip = true, target = target)
                        },
                    ) {
                        Text("Separately (ZIP)", color = PrimaryBlue)
                    }
                }
            },
        )
    }

    Scaffold(
        containerColor = Color.White,
        topBar = {
            AiToolTopBar(
                title = "Extract Table",
                onBack = onBack,
                actionText = if (state.hasCompleted && state.tables.isNotEmpty()) "New file" else null,
                onActionClick = viewModel::removeFile,
                onHelpClick = onHelpClick,
            )
        },
        bottomBar = {
            when {
                state.hasCompleted && state.tables.isNotEmpty() -> {
                    Surface(color = Color.White, shadowElevation = 6.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AiToolActionPopupButton(
                                label = "Export as",
                                options = formatOptions,
                                filled = true,
                                leadingIconRes = R.drawable.ic_download,
                                onOptionSelected = { format ->
                                    triggerExport(format, ExportTarget.Downloads)
                                },
                                modifier = Modifier.weight(1f),
                            )

                            AiToolActionPopupButton(
                                label = "Share as",
                                options = formatOptions,
                                filled = false,
                                leadingIconRes = R.drawable.ic_share,
                                onOptionSelected = { format ->
                                    triggerExport(format, ExportTarget.Share)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                !state.hasCompleted && !state.isProcessing -> {
                    AiToolPrimaryBottomButton(
                        text = "Extract Table",
                        enabled = state.selectedUri != null,
                        onClick = { onBeforeOperate(viewModel::startExtraction) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                state.isProcessing -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(color = PrimaryBlue)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = state.statusLabel.ifBlank { "Processing…" },
                            style = tightStyle(15, FontWeight.Medium),
                        )
                    }
                }

                !state.hasCompleted -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column {
                            Text(
                                text = "Extract Tables From Document",
                                style = tightStyle(18, FontWeight.Bold),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Upload a document (PDF, image, Word, Excel, or CSV) to detect tables and export them as CSV or Excel.",
                                style = tightStyle(13, color = TextGray),
                            )
                        }

                        AiToolDropZoneBox(
                            subtitle = "Upload your document to detect tables, preview them, and export as CSV or Excel.",
                            buttonLabel = "Choose file",
                            onChooseFile = { picker.launch(TABLE_SUPPORTED_MIME_TYPES) },
                        )

                        state.selectedFileName?.let { fileName ->
                            AiToolUploadedFileCard(
                                fileName = fileName,
                                fileSizeBytes = state.selectedFileSizeBytes,
                                formatBadge = state.formatBadge,
                                onRemove = viewModel::removeFile,
                            )
                        }

                        state.error?.let { err ->
                            Text(
                                text = err,
                                style = tightStyle(13, color = Color(0xFFB91C1C)),
                            )
                        }
                    }
                }

                state.tables.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "No tables found in this document",
                            style = tightStyle(16, FontWeight.SemiBold),
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = { viewModel.removeFile() },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            shape = ToolActionShape,
                        ) {
                            Text("Upload Another File", style = tightStyle(14, FontWeight.SemiBold, Color.White))
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = "${state.tables.size} Table(s) Extracted",
                            style = tightStyle(15, FontWeight.Bold),
                        )

                        state.tables.forEach { table ->
                            ExtractedTablePreview(table = table)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtractedTablePreview(table: ExtractedTable) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(12.dp))
            .background(Color.White),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SecondaryColor)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = table.title,
                style = tightStyle(14, FontWeight.Bold, PrimaryBlue),
            )
            Text(
                text = "${table.rows.size} rows",
                style = tightStyle(12, color = TextGray),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            if (table.headers.isNotEmpty()) {
                Row(modifier = Modifier.background(Color(0xFFF8FAFC))) {
                    table.headers.forEach { header ->
                        TableCell(text = header, isHeader = true)
                    }
                }
            }
            table.rows.forEach { row ->
                Row {
                    val colCount = maxOf(table.headers.size, row.size)
                    for (c in 0 until colCount) {
                        TableCell(text = row.getOrElse(c) { "" }, isHeader = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun TableCell(text: String, isHeader: Boolean) {
    Box(
        modifier = Modifier
            .width(128.dp)
            .border(0.5.dp, Color(0xFFE2E8F0))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = text.ifBlank { " " },
            color = TextDark,
            fontSize = 12.5.sp,
            fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
