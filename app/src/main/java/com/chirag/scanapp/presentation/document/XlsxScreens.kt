package com.chirag.scanapp.presentation.document

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.chirag.scanapp.R
import com.chirag.scanapp.domain.model.DocumentType
import com.chirag.scanapp.domain.model.PageFilter
import com.chirag.scanapp.presentation.document.components.DrawSignatureDialog
import com.chirag.scanapp.presentation.document.components.FilterEditBar
import com.chirag.scanapp.presentation.document.components.RotateControl
import com.chirag.scanapp.presentation.document.components.RotateEditBar
import com.chirag.scanapp.presentation.document.components.SignOptionBottomSheet
import com.chirag.scanapp.presentation.document.components.TextSignatureItem
import com.chirag.scanapp.presentation.scanner.PendingScanPagesHolder
import com.chirag.scanapp.presentation.scanner.components.CropOverlay
import com.chirag.scanapp.presentation.theme.PrimaryBlue
import com.chirag.scanapp.presentation.theme.ScanAppTheme
import com.chirag.scanapp.presentation.theme.TextGray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import com.chirag.scanapp.core.xlsx.XlsxDocument

@Composable
fun XlsxTabs(
    uiState: DocumentUiState,
    onXlsxCellChanged: (Int, Int, String) -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    isExporting: Boolean,
) {
    var selectedTab by remember { mutableStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(modifier = Modifier.height(12.dp))
        SegmentedTabs(selectedIndex = selectedTab, onSelect = { selectedTab = it })
        Spacer(modifier = Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .weight(1f),
        ) {
            when (selectedTab) {
                0 -> XlsxEditPage(
                    uiState = uiState,
                    onCellChanged = onXlsxCellChanged,
                )
                1 -> XlsxSummaryPage(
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
fun XlsxEditPage(
    uiState: DocumentUiState,
    onCellChanged: (Int, Int, String) -> Unit,
) {
    val doc = uiState.xlsxDocument ?: return

    var selectedCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var editText by remember { mutableStateOf("") }

    val containerShape = RoundedCornerShape(20.dp)

    // Dedicated edit field above the grid
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val cellLabel = selectedCell?.let { "(${it.first + 1}, ${it.second + 1})" } ?: ""
        Text(
            text = if (selectedCell == null) "Tap a cell to edit" else "Editing $cellLabel",
            color = Color.Gray,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        val keyboardController = LocalSoftwareKeyboardController.current

        TextField(
            value = editText,
            onValueChange = { newText ->
                editText = newText
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                selectedCell?.let { (r, c) -> onCellChanged(r, c, editText) }
                keyboardController?.hide()
            }),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp)
                )
                .border(
                    width = 1.dp,
                    color = Color.Gray,
                    shape = RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 10.dp),
            textStyle = TextStyle(
                fontSize = 14.sp,
                color = Color.Black,
                textAlign = TextAlign.Start
            ),
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedTextColor = Color.Black,
                unfocusedTextColor = Color.Black,
                cursorColor = PrimaryBlue,
                disabledContainerColor = Color.White,
                errorContainerColor = Color.White,
            ),
        )
    }

    // Grid container
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(containerShape)
            .background(Color.White)
            .border(2.dp, PrimaryBlue, containerShape),
        contentAlignment = Alignment.TopStart,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
        ) {
            itemsIndexed(doc.rows) { rowIndex, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 2.dp),
                ) {
                    // Header cell for first row
                    if (rowIndex == 0) {
                        doc.headers.forEachIndexed { colIndex, header ->
                            val isSelected = selectedCell == Pair(rowIndex, colIndex)
                            Box(
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(40.dp)
                                    .padding(horizontal = 2.dp)
                                    .background(if (isSelected) Color.LightGray else Color.White)
                                    .border(
                                        if (isSelected) 1.5.dp else 0.5.dp,
                                        if (isSelected) PrimaryBlue else Color.Gray,
                                        RoundedCornerShape(4.dp),
                                    )
                                    .clickable { selectedCell = Pair(rowIndex, colIndex); editText = header },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = header,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E2229),
                                    lineHeight = 13.sp,
                                    modifier = Modifier.padding(
                                        horizontal = 4.dp
                                    )
                                )
                            }
                        }
                    } else {
                        // Data cells
                        (0 until doc.columnCount).forEach { colIndex ->
                            val value = row.getOrElse(colIndex) { "" }
                            val isSelected = selectedCell == Pair(rowIndex, colIndex)
                            val scrollState = rememberScrollState()
                            Box(
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(40.dp)
                                    .padding(horizontal = 2.dp)
                                    .background(
                                        if (isSelected) Color.LightGray else Color.White
                                    )
                                    .border(
                                        if (isSelected) 1.5.dp else 0.5.dp,
                                        if (isSelected) PrimaryBlue else Color.Gray,
                                        RoundedCornerShape(4.dp)
                                    )
                                    .clickable {
                                        selectedCell = Pair(rowIndex, colIndex)
                                        editText = value
                                    }
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = value.ifEmpty { "—" },
                                    fontSize = 13.sp,
                                    lineHeight = 13.sp,
                                    color = if (value.isEmpty()) Color.Gray else Color(0xFF1E2229),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(scrollState)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun XlsxSummaryPage(
    uiState: DocumentUiState,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    isExporting: Boolean,
) {
    val doc = uiState.xlsxDocument

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // Scrollable content
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Read-only XLSX preview card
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
                doc?.let { xlsxDoc ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        // Header row
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            xlsxDoc.headers.forEach { header ->
                                Box(
                                    modifier = Modifier
                                        .width(120.dp)
                                        .padding(
                                            horizontal = 2.dp,
                                            vertical = 4.dp
                                        ),
                                ) {
                                    Text(
                                        text = header,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1E2229),
                                        lineHeight = 12.sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Data rows
                        xlsxDoc.rows.forEach { row ->
                            Row(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 2.dp),
                            ) {
                                (0 until xlsxDoc.columnCount).forEach { colIndex ->
                                    val value = row.getOrElse(colIndex) { "" }

                                    Box(
                                        modifier = Modifier
                                            .width(120.dp)
                                            .padding(
                                                horizontal = 2.dp,
                                                vertical = 2.dp
                                            ),
                                    ) {
                                        Text(
                                            text = value.ifEmpty { "—" },
                                            fontSize = 12.sp,
                                            lineHeight = 12.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.MiddleEllipsis,
                                            color = if (value.isEmpty()) {
                                                Color.Gray
                                            } else {
                                                Color(0xFF1E2229)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = uiState.title.ifBlank { "XLSX Document" },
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

        // Fixed bottom bar
        CsvBottomBar(
            uiState = uiState,
            isExporting = isExporting,
            onDownload = onDownload,
            onShare = onShare,
        )
    }
}
