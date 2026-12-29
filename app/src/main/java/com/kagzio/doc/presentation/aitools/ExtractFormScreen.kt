package com.kagzio.doc.presentation.aitools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kagzio.doc.R
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.presentation.components.ToolActionHeight
import com.kagzio.doc.presentation.components.ToolActionShape
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.TextDark
import com.kagzio.doc.presentation.theme.TextGray

private val AI_SUPPORTED_MIME_TYPES = arrayOf(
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
fun ExtractFormScreen(
    onBack: () -> Unit,
    onHelpClick: () -> Unit = {},
    onCompleted: (Long) -> Unit = {},
    onBeforeOperate: (() -> Unit) -> Unit = { it() },
    viewModel: ExtractFormViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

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
                is ExtractFormEvent.Completed -> onCompleted(event.bytesProcessed)
                is ExtractFormEvent.Downloaded -> Toast.makeText(
                    context,
                    "Saved ${event.file.fileName} to Downloads",
                    Toast.LENGTH_LONG,
                ).show()
                is ExtractFormEvent.ShareReady -> {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, event.file.uri.toUri())
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, event.file.fileName))
                }
                is ExtractFormEvent.Failed -> Toast.makeText(
                    context,
                    event.message,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    Scaffold(
        containerColor = Color.White,
        topBar = {
            AiToolTopBar(
                title = "Extract Form",
                onBack = onBack,
                actionText = if (state.hasCompleted && state.hasForm) "New file" else null,
                onActionClick = viewModel::removeFile,
                onHelpClick = onHelpClick,
            )
        },
        bottomBar = {
            when {
                state.hasCompleted && state.hasForm && state.generatedPdfFile != null -> {
                    Surface(color = Color.White, shadowElevation = 6.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { viewModel.exportPdf(ExportTarget.Downloads) },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                shape = ToolActionShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(ToolActionHeight),
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_download),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download PDF", style = tightStyle(14, FontWeight.SemiBold, Color.White))
                            }
                            OutlinedButton(
                                onClick = { viewModel.exportPdf(ExportTarget.Share) },
                                shape = ToolActionShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(ToolActionHeight),
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_share),
                                    contentDescription = null,
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share PDF", style = tightStyle(14, FontWeight.SemiBold, PrimaryBlue))
                            }
                        }
                    }
                }

                !state.hasCompleted && !state.isProcessing -> {
                    AiToolPrimaryBottomButton(
                        text = "Extract Form",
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
                                text = "Extract Form Fields",
                                style = tightStyle(18, FontWeight.Bold),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Upload a form document (PDF, image, Word, Excel, or CSV) to extract structured fields and generate a clean PDF.",
                                style = tightStyle(13, color = TextGray),
                            )
                        }

                        AiToolDropZoneBox(
                            subtitle = "Upload your form document to extract all fields into text and a separate PDF.",
                            buttonLabel = "Choose file",
                            onChooseFile = { picker.launch(AI_SUPPORTED_MIME_TYPES) },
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

                !state.hasForm -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "No form fields found in this document",
                            style = tightStyle(16, FontWeight.SemiBold),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "This file appears to contain regular text without structured form fields.",
                            style = tightStyle(13, color = TextGray),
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
                            .padding(16.dp),
                    ) {
                        Text(
                            text = "${state.fields.size} Form Fields Extracted",
                            style = tightStyle(15, FontWeight.Bold),
                        )

                        Spacer(modifier = Modifier.height(10.dp))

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
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.fields.forEachIndexed { idx, field ->
                                    Text(
                                        text = "${field.label}: ${field.value.ifBlank { "—" }}",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        color = TextDark,
                                    )
                                    if (idx < state.fields.lastIndex) {
                                        HorizontalDivider(color = Color(0xFFE2E8F0))
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Form Fields", state.formattedText))
                                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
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
                    }
                }
            }
        }
    }
}
