package com.kagzio.doc.presentation.document

import android.content.Intent
import android.util.Log
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kagzio.doc.domain.model.PageFilter
import com.kagzio.doc.presentation.scanner.PendingScanPagesHolder
import com.kagzio.doc.presentation.theme.ScanAppTheme
import kotlinx.coroutines.launch

@Composable
fun DocumentScreen(
    viewModel: DocumentViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onNavigateHome: () -> Unit = onBack,
    onAddPage: () -> Unit,
    pendingScanPages: PendingScanPagesHolder,
    onCsvTextChanged: (String) -> Unit = { _ -> },
    onXlsxCellChanged: (Int, Int, String) -> Unit = { _, _, _ -> },
    previewMode: Boolean = false,
    initialSummary: Boolean = false,
    onHelpClick: (String) -> Unit = {},
    onAskAiClick: () -> Unit = {},
    onBeforeSummary: (() -> Unit) -> Unit = { it() },
    onSummaryCompleted: (Long) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    var isPreviewMode by remember { mutableStateOf(previewMode) }
    var openSummary by remember { mutableStateOf(initialSummary) }
    var wasAnalysing by remember { mutableStateOf(false) }
    val guardedRequestSummary: () -> Unit = {
        if (!uiState.isPreparing && !uiState.isAnalysing && !uiState.hasAnalysis) {
            onBeforeSummary(viewModel::requestSummary)
        }
    }
    LaunchedEffect(uiState.isAnalysing, uiState.hasAnalysis) {
        if (wasAnalysing && !uiState.isAnalysing && uiState.hasAnalysis) {
            val bytes = uiState.pagePaths.sumOf { java.io.File(it).length() }.coerceAtLeast(1L)
            onSummaryCompleted(bytes)
        }
        wasAnalysing = uiState.isAnalysing
    }
    LaunchedEffect(initialSummary, uiState.isPreparing) {
        if (initialSummary && !uiState.isPreparing) guardedRequestSummary()
    }
    val readOnlyOffice = uiState.isDocx || uiState.isDoc || uiState.isXlsx || uiState.isXls
    var showHistory by remember { mutableStateOf(false) }
    val versions by viewModel.versions.collectAsStateWithLifecycle()
    val saveAndBack: () -> Unit = {
        if (readOnlyOffice || isPreviewMode) onBack() else viewModel.saveVersion(onBack)
    }
    androidx.activity.compose.BackHandler(enabled = !readOnlyOffice && !showHistory) { saveAndBack() }
    LaunchedEffect(uiState.isPreparing, uiState.documentId) {
        if (!uiState.isPreparing && !readOnlyOffice) viewModel.saveVersion()
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, readOnlyOffice) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP && !readOnlyOffice) viewModel.saveVersion()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (showHistory) VersionHistoryScreen(versions, onClose = { showHistory = false },
        onExport = viewModel::exportVersion, onHelp = { onHelpClick("edit") }, onEdit = { id ->
        viewModel.restoreVersion(id) { showHistory = false; isPreviewMode = false }
    })
    val returnToDocument: () -> Unit = {
        openSummary = false
        isPreviewMode = true
    }
    androidx.activity.compose.BackHandler(enabled = readOnlyOffice && openSummary) {
        returnToDocument()
    }

    // Apply pages appended from another scan session to this document.
    val pendingPaths by pendingScanPages.paths.collectAsState(emptyList())
    val appendTargetId by pendingScanPages.appendToDocumentId.collectAsState(null)
    LaunchedEffect(pendingPaths, appendTargetId) {
        if (pendingPaths.isNotEmpty() && appendTargetId != null) {
            viewModel.appendPages(pendingPaths)
            pendingScanPages.clear()
        }
    }

    LaunchedEffect(Unit) {
        coroutineScope.launch {
            viewModel.events.collect { event ->
                when (event) {
                    is DocumentEvent.Saved -> {
                        snackbarHostState.showSnackbar("Saved to app storage: ${event.fileName}")
                    }

                    is DocumentEvent.Downloaded -> {
                        if (viewModel.hasNotificationPermission) {
                            viewModel.showDownloadNotification(
                                event.fileName,
                                event.uri,
                                event.mimeType
                            )
                        } else {
                            snackbarHostState.showSnackbar("Download successful!!! View the document in your device's files")
                        }
                    }

                    is DocumentEvent.Failed -> {
                        snackbarHostState.showSnackbar(
                            "Something went wrong"
                        )
                        Log.e("DocumentScreen", "Error: ${event.message.literalOrNull()} ")
                    }

                    is DocumentEvent.ShareReady -> {
                        val shareMime = when (event.fileName.substringAfterLast('.', "pdf").lowercase()) {
                            "txt" -> "text/plain"
                            "csv" -> "text/csv"
                            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                            "doc" -> "application/msword"
                            else -> "application/pdf"
                        }
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = shareMime

                            putExtra(Intent.EXTRA_STREAM, event.uri.toUri())
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, event.fileName))
                    }

                    is DocumentEvent.Deleted -> {
                        onNavigateHome()
                    }
                }
            }
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalRequestSummary provides guardedRequestSummary,
        LocalVersionHistory provides { viewModel.saveVersion { showHistory = true } }) {
    DocumentContent(
        uiState = uiState,
        onBack = { if (readOnlyOffice && openSummary) returnToDocument() else saveAndBack() },
        onRetry = { if (openSummary) guardedRequestSummary() else viewModel.retry() },
        onToolClick = viewModel::onToolClick,
        onSaveCrop = { pageIndex, quad, ratioName, onDone ->
            viewModel.cropPage(
                pageIndex, quad, ratioName, onDone
            )
        },
        onRotatePage = viewModel::rotatePage,
        onFlipPage = viewModel::flipPage,
        onTransformPage = viewModel::transformPage,
        onAddPage = onAddPage,
        onDeletePage = viewModel::deletePage,
        onSave = { viewModel.saveVersion { android.widget.Toast.makeText(context, "Saved", android.widget.Toast.LENGTH_SHORT).show() } },
        onDownload = viewModel::download,
        onShare = viewModel::share,
        snackbarHostState = snackbarHostState,
        isExporting = uiState.isExporting,
        originalPagePaths = uiState.originalPagePaths,
        onGetLastCropQuad = viewModel::getLastCropQuad,
        onGetLastCropAspectRatio = viewModel::getLastCropAspectRatio,
        onAddTextToPage = viewModel::addTextToPage,
        onBurnAllTextSigns = viewModel::burnAllTextSignatures,
        onApplyFilter = viewModel::applyFilter,
        onApplyFilterToAllPages = viewModel::applyFilterToAllPages,
        onGetAppliedFilter = viewModel::getAppliedFilter,
        onCsvTextChanged = viewModel::updateCsvText,
        onXlsxCellChanged = viewModel::updateXlsxCell,
        previewMode = isPreviewMode,
        onEnterEditMode = { if (!uiState.isDocx) isPreviewMode = false },
        onSummarize = {
            openSummary = true
            isPreviewMode = false
            guardedRequestSummary()
        },
        openSummary = openSummary,
        onHelpClick = { onHelpClick(if (openSummary) "summary" else "edit") },
        onAskAiClick = {
            if (viewModel.prepareAiChat()) {
                onAskAiClick()
            } else {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Document content is not ready for AI chat yet.")
                }
            }
        },
    )
    }
}

@Composable
fun DocumentScreen(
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
    onHelpClick: (String) -> Unit = {},
) {
    DocumentContent(
        uiState = uiState,
        onBack = onBack,
        onRetry = onRetry,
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
        snackbarHostState = snackbarHostState,
        isExporting = isExporting,
        originalPagePaths = uiState.originalPagePaths,
        onAddTextToPage = onAddTextToPage,
        onBurnAllTextSigns = onBurnAllTextSigns,
        onApplyFilter = onApplyFilter,
        onApplyFilterToAllPages = onApplyFilterToAllPages,
        onGetAppliedFilter = onGetAppliedFilter,
        onCsvTextChanged = onCsvTextChanged,
        onXlsxCellChanged = onXlsxCellChanged,
        previewMode = previewMode,
        onEnterEditMode = onEnterEditMode,
                onSummarize = onSummarize,
                openSummary = openSummary,
        onHelpClick = { onHelpClick(if (openSummary) "summary" else "edit") },
    )
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun DocumentScreenPreview() {
    ScanAppTheme {
        DocumentScreen(
            uiState = DocumentUiState(
                isAnalysing = false,
                title = "Sample Document.pdf",
                summary = "This is a sample summary of the scanned document containing important details and key insights.",
                keyPoints = listOf(
                    "First key point extracted from document",
                    "Second key point with important info",
                    "Third key point regarding terms"
                ),
                hashtags = listOf("sample", "invoice", "document"),
            ), onBack = {}, onRetry = {}, onToolClick = {}, onDownload = {}, onShare = {})
    }
}
