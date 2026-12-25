package com.kagzio.doc.presentation.document

import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.kagzio.doc.R
import com.kagzio.doc.domain.model.PageFilter
import com.kagzio.doc.presentation.document.components.AnalysingScreen
import com.kagzio.doc.presentation.theme.PrimaryBlue

@Composable
fun DocumentContent(
    uiState: DocumentUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToolClick: (String) -> Unit,
    onSaveCrop: (Int, List<Offset>, String, () -> Unit) -> Unit = { _, _, _, _ -> },
    onRotatePage: (Int, () -> Unit) -> Unit = { _, _ -> },
    onFlipPage: (Int, () -> Unit) -> Unit = { _, _ -> },
    onTransformPage: (Int, Float, Float, () -> Unit) -> Unit = { _, _, _, _ -> },
    onAddPage: () -> Unit = {},
    onDeletePage: (Int) -> Unit = {},
    onSave: () -> Unit = {},
    onDownload: () -> Unit,
    onShare: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    isExporting: Boolean = false,
    originalPagePaths: Map<Int, String> = emptyMap(),
    onGetLastCropQuad: (Int) -> List<Offset>? = { null },
    onGetLastCropAspectRatio: (Int) -> String? = { null },
    onAddTextToPage: (Int, String, Float, Float, Float, Float, () -> Unit) -> Unit = { _, _, _, _, _, _, _ -> },
    onBurnAllTextSigns: (List<TextSignState>, () -> Unit) -> Unit = { _, onDone -> onDone() },
    onApplyFilter: (Int, PageFilter, () -> Unit) -> Unit = { _, _, onDone -> onDone() },
    onApplyFilterToAllPages: (PageFilter, () -> Unit) -> Unit = { _, onDone -> onDone() },
    onGetAppliedFilter: (Int) -> PageFilter = { PageFilter.ORIGINAL },
    onCsvTextChanged: (String) -> Unit = {},
    onXlsxCellChanged: (Int, Int, String) -> Unit = { _, _, _ -> },
    previewMode: Boolean = false,
    onEnterEditMode: () -> Unit = {},
    onSummarize: () -> Unit = {},
    openSummary: Boolean = false,
    onHelpClick: (() -> Unit)? = null,
    onAskAiClick: (() -> Unit)? = null,
) {
    if (uiState.isPreparing) {
        AnalysingScreen(messages = listOf("Preparing your document…", "Loading content and naming your file…"))
        return
    }

    var onPendingBackAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var isSummaryTabActive by remember(previewMode, openSummary) { mutableStateOf(openSummary) }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White),
        ) {
            DocumentTopBar(
                title = uiState.title,
                onBack = {
                    val backAction = onPendingBackAction
                    if (backAction != null) {
                        backAction()
                    } else {
                        onBack()
                    }
                },
                onSave = onSave,
                showSaveIcon = !previewMode && !openSummary && !uiState.isDocx && !uiState.isDoc && !uiState.isXlsx && !uiState.isXls,
                onDownload = onDownload,
                isExporting = isExporting,
                showEditIcon = previewMode && !uiState.isDocx && !uiState.isDoc && !uiState.isXlsx && !uiState.isXls,
                onEditClick = onEnterEditMode,
                onSummarizeClick = if (previewMode) onSummarize else null,
                onHelpClick = onHelpClick,
            )

            when {
                openSummary && uiState.analysisError != null && !uiState.hasAnalysis -> AnalysisFailedBody(
                    message = uiState.analysisError.literalOrNull() ?: "Could not generate summary",
                    onRetry = onRetry,
                )
                (uiState.isDocx || uiState.isDoc || uiState.isXlsx || uiState.isXls) && openSummary -> SummaryPage(uiState, onDownload, onShare)
                uiState.isDocx || uiState.isDoc -> {
                    uiState.wordPreviewPath?.let { ReadOnlyWordHtml(it) }
                        ?: androidx.compose.material3.Text(uiState.previewError ?: "Word preview is unavailable.", Modifier.padding(20.dp))
                }
                uiState.isXlsx || uiState.isXls -> {
                    uiState.sourcePath?.let { SpreadsheetViewer(it) }
                        ?: androidx.compose.material3.Text("Spreadsheet file is unavailable.", Modifier.padding(20.dp))
                }
                uiState.isCsv -> CsvTabs(
                    uiState = uiState,
                    onCsvTextChanged = onCsvTextChanged,
                    onDownload = onDownload,
                    onShare = onShare,
                    isExporting = isExporting,
                    previewMode = previewMode,
                    openSummary = openSummary,
                    onTabChanged = { isSummaryTabActive = (it == 1) },
                )


                uiState.analysisError != null && !uiState.hasAnalysis -> AnalysisFailedBody(
                    message = uiState.analysisError.literalOrNull() ?: "",
                    onRetry = onRetry,
                )

                else -> ReviewPager(
                    uiState = uiState,
                    onBack = onBack,
                    onRegisterBackAction = { onPendingBackAction = it },
                    onToolClick = onToolClick,
                    onSaveCrop = onSaveCrop,
                    onRotatePage = onRotatePage,
                    onFlipPage = onFlipPage,
                    onTransformPage = onTransformPage,
                    onAddPage = onAddPage,
                    onDeletePage = onDeletePage,
                    onSave = onSave,
                    onDownload = onDownload,
                    onShare = onShare,
                    originalPagePaths = originalPagePaths,
                    onGetLastCropQuad = onGetLastCropQuad,
                    onGetLastCropAspectRatio = onGetLastCropAspectRatio,
                    onAddTextToPage = onAddTextToPage,
                    onBurnAllTextSigns = onBurnAllTextSigns,
                    onApplyFilter = onApplyFilter,
                    onApplyFilterToAllPages = onApplyFilterToAllPages,
                    onGetAppliedFilter = onGetAppliedFilter,
                    previewMode = previewMode,
                    openSummary = openSummary,
                    onTabChanged = { isSummaryTabActive = (it == 1) },
                )
            }
        }

        val showAskAiFab = (previewMode || isSummaryTabActive) && onAskAiClick != null
        if (showAskAiFab) {
            val fabBottomPadding = if (isSummaryTabActive) 96.dp else 20.dp
            FloatingActionButton(
                onClick = onAskAiClick!!,
                containerColor = PrimaryBlue,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = fabBottomPadding),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_ai_chat),
                    contentDescription = "Ask AI",
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        )
    }
}
