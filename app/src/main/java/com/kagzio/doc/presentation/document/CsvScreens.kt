package com.kagzio.doc.presentation.document

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kagzio.doc.R
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.presentation.theme.PrimaryBlue

@Composable
fun CsvEditPage(
    uiState: DocumentUiState,
    onCsvTextChanged: (String) -> Unit,
    isEditable: Boolean = true,
) {
    val csvText = uiState.csvText ?: return

    var text by remember(csvText) { mutableStateOf(csvText) }

    val containerShape = RoundedCornerShape(20.dp)

    val containerModifier = Modifier
        .fillMaxWidth()
        .height(600.dp)
        .padding(horizontal = 16.dp)
        .clip(containerShape)
        .navigationBarsPadding()
        .background(Color.White)
        .border(2.dp, PrimaryBlue, containerShape)
    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.TopStart
    ) {
        if (isEditable) {
            TextField(
                value = text,
                onValueChange = {
                    text = it
                    onCsvTextChanged(it)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                singleLine = false,
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Done
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    disabledContainerColor = Color.White,
                    errorContainerColor = Color.White,
                    focusedTextColor = Color.Black,
                    unfocusedTextColor = Color.Black,
                    cursorColor = PrimaryBlue,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )
        } else {
            Text(
                text = text.ifBlank { "No content" },
                color = Color.Black,
                fontSize = 14.sp,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            )
        }
    }
}

@Composable
fun CsvTabs(
    uiState: DocumentUiState,
    onCsvTextChanged: (String) -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    isExporting: Boolean,
    previewMode: Boolean = false,
    openSummary: Boolean = false,
    onTabChanged: (Int) -> Unit = {},
) {
    val requestSummary = LocalRequestSummary.current
    var selectedTab by remember(previewMode, openSummary) { mutableStateOf(if (openSummary) 1 else 0) }
    val scrollState = rememberScrollState()

    Column(modifier = Modifier.fillMaxSize()) {
        if (!previewMode) {
            Spacer(modifier = Modifier.height(12.dp))
            SegmentedTabs(selectedIndex = selectedTab, onSelect = { selectedTab = it; onTabChanged(it); if (it == 1) requestSummary() })
            Spacer(modifier = Modifier.height(8.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState),
        ) {
            when (selectedTab) {
                0 -> CsvEditPage(uiState = uiState, onCsvTextChanged = onCsvTextChanged, isEditable = !previewMode)
                1 -> CsvSummaryPage(
                    uiState = uiState,
                    onDownload = onDownload,
                    onShare = onShare,
                    isExporting = isExporting,
                )
            }
        }
    }
}

@Composable
fun CsvSummaryPage(
    uiState: DocumentUiState,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    isExporting: Boolean,
) {
    val csvText = uiState.csvText.orEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Read-only CSV document preview card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(2.dp, PrimaryBlue, RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .padding(10.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                Text(
                    text = csvText.ifBlank { "No content" },
                    color = Color(0xFF1E2229),
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = uiState.title.ifBlank { "CSV Document" },
                color = Color(0xFF1E2229),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )

            if (uiState.hashtags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                SummaryHashtagRow(hashtags = uiState.hashtags)
            }

            Spacer(modifier = Modifier.height(14.dp))

            DocumentSummaryGradientCard(summary = uiState.summary)

            if (uiState.keyPoints.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                KeyPointsGradientCard(keyPoints = uiState.keyPoints)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        CsvBottomBar(
            uiState = uiState,
            isExporting = isExporting,
            onDownload = onDownload,
            onShare = onShare,
        )
    }
}

@Composable
fun CsvBottomBar(
    uiState: DocumentUiState,
    isExporting: Boolean,
    onDownload: () -> Unit,
    onShare: () -> Unit,
) {
    val downloadLabel = when (uiState.documentType) {
        DocumentType.CSV -> if (uiState.sourcePath?.endsWith(".txt", ignoreCase = true) == true) "Save as TXT" else "Save as CSV"
        DocumentType.DOCX -> "Save as DOCX"
        DocumentType.DOC -> "Save as DOC"
        DocumentType.XLSX -> "Save as XLSX"
        DocumentType.XLS -> "Save as XLS"
        else -> "Save as PDF"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(60.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(PrimaryBlue)
                .clickable(enabled = !isExporting, onClick = onDownload)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_download),
                contentDescription = "Download",
                tint = Color.White,
                modifier = Modifier.size(26.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = "Download",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = downloadLabel,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
