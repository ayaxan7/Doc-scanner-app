package com.kagzio.doc.presentation.aitools

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kagzio.doc.R
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.presentation.chat.AskAiExtendedFab
import com.kagzio.doc.presentation.chat.rememberAskAiFabVisibility
import com.kagzio.doc.presentation.components.ToolActionHeight
import com.kagzio.doc.presentation.components.ToolActionShape
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.SecondaryColor
import com.kagzio.doc.presentation.theme.TextDark
import com.kagzio.doc.presentation.theme.TextGray

private val SIGNATURE_IMAGE_MIMES = arrayOf(
    "image/jpeg",
    "image/png",
    "image/webp",
)

@Composable
fun SignatureComparisonScreen(
    onBack: () -> Unit,
    onHelpClick: () -> Unit = {},
    onAskAiClick: () -> Unit = {},
    onCompleted: (Long) -> Unit = {},
    onBeforeOperate: (() -> Unit) -> Unit = { it() },
    viewModel: SignatureComparisonViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showLanguageMenu by remember { mutableStateOf(false) }
    val (askAiFabVisible, interactionModifier) = rememberAskAiFabVisibility()

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addFiles(uris)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SignatureComparisonEvent.Completed -> onCompleted(event.bytesProcessed)
                is SignatureComparisonEvent.Downloaded -> Toast.makeText(
                    context,
                    "Saved ${event.file.fileName} to Downloads",
                    Toast.LENGTH_LONG,
                ).show()
                is SignatureComparisonEvent.ShareReady -> {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_STREAM, event.file.uri.toUri())
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, event.file.fileName))
                }
                is SignatureComparisonEvent.Failed -> Toast.makeText(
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
                title = "AI Signature Comparison",
                onBack = onBack,
                onHelpClick = onHelpClick,
            )
        },
        bottomBar = {
            when {
                state.result != null -> {
                    Surface(color = Color.White, shadowElevation = 6.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { viewModel.exportReport(ExportTarget.Downloads) },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                shape = ToolActionShape,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(ToolActionHeight),
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_download),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Download TXT",
                                    style = tightStyle(13, FontWeight.SemiBold, Color.White),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = { viewModel.exportReport(ExportTarget.Share) },
                                shape = ToolActionShape,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(ToolActionHeight),
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_share),
                                    contentDescription = null,
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Share TXT",
                                    style = tightStyle(13, FontWeight.SemiBold, PrimaryBlue),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                !state.isProcessing -> {
                    AiToolPrimaryBottomButton(
                        text = "Compare signatures",
                        enabled = state.files.size in SignatureComparisonViewModel.MIN_FILES..SignatureComparisonViewModel.MAX_FILES,
                        onClick = { onBeforeOperate(viewModel::compareSignatures) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(interactionModifier),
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
                            text = state.stageLabel.ifBlank { "Comparing signatures…" },
                            style = tightStyle(15, FontWeight.Medium),
                        )
//                        if (state.progressPct > 0) {
//                            Spacer(modifier = Modifier.height(6.dp))
//                            Text(
//                                text = "${state.progressPct}%",
//                                style = tightStyle(13, color = TextGray),
//                            )
//                        }
                    }
                }

                state.result == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column {
                            Text(
                                text = "Compare Signatures",
                                style = tightStyle(18, FontWeight.Bold),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Differences and similarities between 2 to 4 signatures (JPG, JPEG, PNG, WEBP).",
                                style = tightStyle(13, color = TextGray),
                            )
                        }

                        AiToolDropZoneBox(
                            subtitle = "Upload 2 to 4 signature images (JPG, JPEG, PNG, WEBP) to compare visual features.",
                            buttonLabel = if (state.files.isEmpty()) "Choose files" else "Add more (${state.files.size}/4)",
                            onChooseFile = { picker.launch(SIGNATURE_IMAGE_MIMES) },
                        )

                        state.files.forEach { file ->
                            AiToolUploadedFileCard(
                                fileName = file.fileName,
                                fileSizeBytes = file.fileSizeBytes,
                                formatBadge = file.formatBadge,
                                onRemove = { viewModel.removeFile(file.uri) },
                            )
                        }

                        // Language selector
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(10.dp))
                                    .background(Color(0xFFF8FAFC))
                                    .clickable { showLanguageMenu = true }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = state.selectedLanguage ?: "Same as the document",
                                    style = tightStyle(14, FontWeight.Medium),
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Select language",
                                    tint = PrimaryBlue,
                                )
                            }
                            DropdownMenu(
                                expanded = showLanguageMenu,
                                onDismissRequest = { showLanguageMenu = false },
                                containerColor = Color.White,
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Same as the document", style = tightStyle(14)) },
                                    onClick = {
                                        showLanguageMenu = false
                                        viewModel.selectLanguage(null)
                                    },
                                )
                                SignatureComparisonViewModel.SUPPORTED_LANGUAGES.forEach { lang ->
                                    DropdownMenuItem(
                                        text = { Text(lang, style = tightStyle(14)) },
                                        onClick = {
                                            showLanguageMenu = false
                                            viewModel.selectLanguage(lang)
                                        },
                                    )
                                }
                            }
                        }

                        state.error?.let { err ->
                            Text(
                                text = err,
                                style = tightStyle(13, color = Color(0xFFB91C1C)),
                            )
                        }

                        Text(
                            text = "Your files' content is sent to an AI service. AI results can be wrong, so check important details.",
                            style = tightStyle(11, color = TextGray),
                        )
                    }
                }

                else -> {
                    val result = state.result!!
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = result.title,
                            style = tightStyle(18, FontWeight.Bold),
                        )

                        if (result.summary.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFF6F7FB))
                                    .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                                    .padding(14.dp),
                            ) {
                                Text(
                                    text = result.summary,
                                    style = tightStyle(13, color = TextDark),
                                )
                            }
                        }

                        result.sections.forEach { section ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFF8FAFC))
                                    .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (section.heading.isNotBlank()) {
                                    Text(
                                        text = section.heading,
                                        style = tightStyle(15, FontWeight.Bold, PrimaryBlue),
                                    )
                                }
                                section.items.forEach { item ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("•", style = tightStyle(13, FontWeight.Bold, PrimaryBlue))
                                        Text(item, style = tightStyle(13, color = TextDark))
                                    }
                                }
                            }
                        }

                        result.tables.forEach { table ->
                            SignatureTableCard(table = table)
                        }

                        if (result.truncated) {
                            Text(
                                text = "Note: Some details were truncated by the AI service due to length.",
                                style = tightStyle(11, color = TextGray),
                            )
                        }
                    }

                    AskAiExtendedFab(
                        visible = askAiFabVisible,
                        onClick = {
                            if (viewModel.prepareAiChat()) {
                                onAskAiClick()
                            } else {
                                Toast.makeText(
                                    context,
                                    "Comparison report is unavailable for AI chat.",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SignatureTableCard(table: SignatureTable) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
    ) {
        Column {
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
                if (table.columns.isNotEmpty()) {
                    Row(modifier = Modifier.background(Color(0xFFF8FAFC))) {
                        table.columns.forEach { col ->
                            SignatureTableCell(text = col, isHeader = true)
                        }
                    }
                }
                table.rows.forEach { row ->
                    Row {
                        val colCount = maxOf(table.columns.size, row.size)
                        for (c in 0 until colCount) {
                            SignatureTableCell(text = row.getOrElse(c) { "" }, isHeader = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignatureTableCell(text: String, isHeader: Boolean) {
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
            maxLines = 4,
            lineHeight = 13.sp,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
