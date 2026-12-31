package com.kagzio.doc.presentation.document

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.core.csv.CsvParser
import com.kagzio.doc.core.docx.DocxPageRenderer
import com.kagzio.doc.core.docx.DocxParser
import com.kagzio.doc.core.docx.DocxThumbnailGenerator
import com.kagzio.doc.core.error.AppError
import com.kagzio.doc.core.legacy.DocParser
import com.kagzio.doc.core.legacy.XlsDocument
import com.kagzio.doc.core.legacy.XlsParser
import com.kagzio.doc.core.notification.NotificationHelper
import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.ui.UiText
import com.kagzio.doc.core.xlsx.DocumentThumbnailGenerator
import com.kagzio.doc.core.xlsx.XlsxDocument
import com.kagzio.doc.core.xlsx.XlsxParser
import com.kagzio.doc.core.xlsx.XlsxSerializer
import com.kagzio.doc.data.file.DocumentCsvExporter
import com.kagzio.doc.data.file.DocumentDocxExporter
import com.kagzio.doc.data.file.DocumentXlsxExporter
import com.kagzio.doc.domain.model.AnalysisInput
import com.kagzio.doc.domain.model.DocumentAnalysis
import com.kagzio.doc.domain.model.DocumentDetail
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.domain.model.PageFilter
import com.kagzio.doc.domain.model.Quad
import com.kagzio.doc.domain.repository.DocumentAnalyzer
import com.kagzio.doc.domain.repository.DocumentRepository
import com.kagzio.doc.domain.repository.ScanSessionRepository
import com.kagzio.doc.domain.usecase.AddTextSignatureUseCase
import com.kagzio.doc.domain.usecase.AnalyseDocumentUseCase
import com.kagzio.doc.domain.usecase.ApplyFilterUseCase
import com.kagzio.doc.domain.usecase.AssignDocumentToFolderUseCase
import com.kagzio.doc.domain.usecase.CategorizeDocumentUseCase
import com.kagzio.doc.domain.usecase.ExportDocumentPdfUseCase
import com.kagzio.doc.domain.usecase.FlipPageUseCase
import com.kagzio.doc.domain.usecase.GetDocumentDetailUseCase
import com.kagzio.doc.domain.usecase.ProcessCaptureUseCase
import com.kagzio.doc.domain.usecase.RotatePageUseCase
import com.kagzio.doc.domain.usecase.SaveDocumentAnalysisUseCase
import com.kagzio.doc.domain.usecase.SaveDocumentPdfUseCase
import com.kagzio.doc.domain.usecase.TransformPageUseCase
import com.kagzio.doc.presentation.chat.DocumentChatSessionHolder
import com.kagzio.doc.presentation.navigation.ARG_DOCUMENT_ID
import com.kagzio.doc.presentation.scanner.PendingScanPagesHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@HiltViewModel
class DocumentViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val getDocumentDetail: GetDocumentDetailUseCase,
    private val analyseDocument: AnalyseDocumentUseCase,
    private val saveDocumentAnalysis: SaveDocumentAnalysisUseCase,
    private val exportDocumentPdf: ExportDocumentPdfUseCase,
    private val processCapture: ProcessCaptureUseCase? = null,
    private val rotatePage: RotatePageUseCase? = null,
    private val flipPageUseCase: FlipPageUseCase? = null,
    private val transformPageUseCase: TransformPageUseCase? = null,
    private val applyFilterUseCase: ApplyFilterUseCase? = null,
    private val addTextSignatureUseCase: AddTextSignatureUseCase? = null,
    private val saveDocumentPdf: SaveDocumentPdfUseCase? = null,
    private val documentRepository: DocumentRepository? = null,
    private val scanSessionRepository: ScanSessionRepository? = null,
    private val pendingScanPages: PendingScanPagesHolder? = null,
    private val notificationHelper: NotificationHelper? = null,
    private val documentCsvExporter: DocumentCsvExporter? = null,
    private val documentAnalyzer: DocumentAnalyzer? = null,
    private val categorizeDocumentUseCase: CategorizeDocumentUseCase? = null,
    private val assignDocumentToFolderUseCase: AssignDocumentToFolderUseCase? = null,
    private val documentXlsxExporter: DocumentXlsxExporter? = null,
    private val documentDocxExporter: DocumentDocxExporter? = null,
    private val xlsxParser: XlsxParser? = null,
    private val xlsxSerializer: XlsxSerializer? = null,
    private val docxParser: DocxParser? = null,
    private val docxThumbnailGenerator: DocxThumbnailGenerator? = null,
    private val docxPageRenderer: DocxPageRenderer,
    private val wordHtmlRenderer: com.kagzio.doc.core.docx.WordHtmlRenderer? = null,
    private val docParser: DocParser? = null,
    private val xlsParser: XlsParser? = null,
    private val thumbnailGenerator: DocumentThumbnailGenerator? = null,
    private val documentChatSessionHolder: DocumentChatSessionHolder? = null,
) : ViewModel() {

    companion object {
        /** How many leading CSV/XLSX rows to send to the AI analyser for a summary. */
        const val MAX_CSV_ANALYSIS_ROWS = 30
    }

    private val documentId: Long = savedStateHandle.get<Long>(ARG_DOCUMENT_ID)
        ?: savedStateHandle.get<String>(ARG_DOCUMENT_ID)?.toLongOrNull()
        ?: 0L

    /** True once a Room record exists for this document (i.e. the user tapped Save). */
    private var isSaved = documentId > 0

    /** The Room ID used for persistence. Starts as the route arg; updated after auto-save. */
    private var currentDocumentId: Long = documentId
    private var restoredHistoricalVersion = false
    private var hasPendingEdits = false
    private var hasGeneratedTitle = false

    /** Original XLSX source bytes, kept as the base for ZIP-preserving write-back. */
    private var xlsxOriginalBytes: ByteArray? = null

    /** Original DOCX source bytes, kept as the base for write-back. */
    private var docxOriginalBytes: ByteArray? = null

    /** Original DOC source bytes. */
    private var docOriginalBytes: ByteArray? = null

    /** Original XLS source bytes. */
    private var xlsOriginalBytes: ByteArray? = null

    private val _uiState = MutableStateFlow(DocumentUiState(documentId = documentId))
    val uiState: StateFlow<DocumentUiState> = _uiState.asStateFlow()
    val versions = MutableStateFlow<List<com.kagzio.doc.data.file.DocumentVersion>>(emptyList())

    fun exportVersion(version: com.kagzio.doc.data.file.DocumentVersion, target: ExportTarget) {
        viewModelScope.launch {
            try {
                val snapshot = version.document
                val type = DocumentType.fromStoredValue(snapshot.documentType)
                val exported = if (type == DocumentType.CSV) {
                    val source = requireNotNull(snapshot.sourcePath)
                    val text = withContext(Dispatchers.IO) { File(source).readText() }
                    val exporter = requireNotNull(documentCsvExporter)
                    if (source.endsWith(".txt", true)) exporter.exportTxt(snapshot.title, text, target)
                    else exporter.exportCsv(snapshot.title, text, target)
                } else {
                    val detail = DocumentDetail(snapshot.id, snapshot.title, snapshot.createdAt, snapshot.pagePaths)
                    when (val result = exportDocumentPdf(detail, null, target)) {
                        is AppResult.Success -> result.value
                        is AppResult.Failure -> throw result.error
                    }
                }
                val mime = if (type != DocumentType.CSV) "application/pdf"
                    else if (snapshot.sourcePath?.endsWith(".txt", true) == true) "text/plain" else "text/csv"
                _events.send(if (target == ExportTarget.Downloads)
                    DocumentEvent.Downloaded(exported.fileName, exported.uri, mime)
                    else DocumentEvent.ShareReady(exported.uri, exported.fileName))
            } catch (error: Exception) {
                _events.send(DocumentEvent.Failed(UiText.Literal(error.message ?: "Could not export this version.")))
            }
        }
    }

    fun saveVersion(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                val loaded = document
                if (hasPendingEdits && loaded != null && !uiState.value.isPreparing) {
                    if (loaded.documentType == DocumentType.CSV && uiState.value.csvDirty) {
                        val text = uiState.value.csvText.orEmpty()
                        loaded.sourcePath?.let { path -> withContext(Dispatchers.IO) { writeWorkingText(path, text) } }
                        _uiState.update { it.copy(csvDirty = false) }
                    }
                    documentRepository?.updateDocument(
                        currentDocumentId,
                        currentTitle(loaded.title),
                        loaded.pagePaths.size,
                        loaded.pagePaths,
                        loaded.documentType.storedValue,
                        loaded.sourcePath,
                    )
                    versions.value = documentRepository?.checkpointVersions(currentDocumentId).orEmpty()
                    hasPendingEdits = false
                } else {
                    val existing = documentRepository?.getVersions(currentDocumentId).orEmpty()
                    versions.value = if (existing.isEmpty() && loaded != null && !uiState.value.isPreparing) {
                        documentRepository?.checkpointVersions(currentDocumentId).orEmpty()
                    } else {
                        existing
                    }
                }
                onComplete()
            } catch (error: Exception) {
                _events.send(DocumentEvent.Failed(UiText.Literal(error.message ?: "Could not save version history.")))
            }
        }
    }

    fun restoreVersion(id: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            try {
                documentRepository?.restoreVersion(currentDocumentId, id)
                restoredHistoricalVersion = true
                hasPendingEdits = false
                document = null
                originalPagePaths.clear()
                lastCropQuads.clear()
                lastCropAspectRatios.clear()
                preFilterPagePaths.clear()
                appliedPageFilters.clear()
                _uiState.update { it.copy(isPreparing = true, originalPagePaths = emptyMap()) }
                loadAndAnalyse()
                onComplete()
            } catch (error: Exception) {
                _events.send(DocumentEvent.Failed(UiText.Literal(error.message ?: "Could not restore this version.")))
                onComplete()
            }
        }
    }

    private val _events = Channel<DocumentEvent>(Channel.BUFFERED)
    val events: Flow<DocumentEvent> = _events.receiveAsFlow()

    private var document: DocumentDetail? = null

    /** True while the loaded document is a CSV (image tools are disabled for it). */
    private val isCsvDocument: Boolean
        get() = document?.documentType == DocumentType.CSV

    /** True while the loaded document is an XLSX (image tools are disabled for it). */
    private val isXlsxDocument: Boolean
        get() = document?.documentType == DocumentType.XLSX

    /** True while the loaded document is a DOCX (image tools are disabled for it). */
    private val isDocxDocument: Boolean
        get() = document?.documentType == DocumentType.DOCX

    /** True while the loaded document is a DOC (image tools are disabled for it). */
    private val isDocDocument: Boolean
        get() = document?.documentType == DocumentType.DOC

    /** True while the loaded document is an XLS (image tools are disabled for it). */
    private val isXlsDocument: Boolean
        get() = document?.documentType == DocumentType.XLS

    /** Crop session state — in-memory only, not persisted to Room. */
    private val originalPagePaths = mutableMapOf<Int, String>()
    private val lastCropQuads = mutableMapOf<Int, List<Offset>>()
    private val lastCropAspectRatios = mutableMapOf<Int, String>()

    /** Returns the last crop quad for [pageIndex] relative to its original image (null if never cropped). */
    fun getLastCropQuad(pageIndex: Int): List<Offset>? = lastCropQuads[pageIndex]

    /** Returns the last crop aspect ratio name for [pageIndex] (null if never cropped). */
    fun getLastCropAspectRatio(pageIndex: Int): String? = lastCropAspectRatios[pageIndex]

    /** Returns the per-page original image paths (session-only). */
    fun getOriginalPagePaths(): Map<Int, String> = originalPagePaths.toMap()

    init {
        loadAndAnalyse()
    }

    fun retry() = loadAndAnalyse()

    fun download() {
        val loaded = document ?: return
        when (loaded.documentType) {
            DocumentType.CSV -> downloadCsv()
            DocumentType.XLSX -> downloadXlsx()
            DocumentType.DOCX -> downloadDocx()
            DocumentType.DOC -> downloadDoc()
            DocumentType.XLS -> downloadXls()
            else -> export(ExportTarget.Downloads)
        }
    }

    fun share() {
        val loaded = document ?: return
        when (loaded.documentType) {
            DocumentType.CSV -> shareCsv()
            DocumentType.XLSX -> shareXlsx()
            DocumentType.DOCX -> shareDocx()
            DocumentType.DOC -> shareDoc()
            DocumentType.XLS -> shareXls()
            else -> export(ExportTarget.Share)
        }
    }

    /** Returns the raw in-session CSV text (null when not a CSV document). */
    private fun csvText(): String? {
        val loaded = document ?: return null
        if (loaded.documentType != DocumentType.CSV) return null
        return uiState.value.csvText
    }

    /** Returns the in-session XLSX document (null when not an XLSX document). */
    private fun xlsxDocument(): XlsxDocument? {
        val loaded = document ?: return null
        if (loaded.documentType != DocumentType.XLSX) return null
        return uiState.value.xlsxDocument
    }

    /** Returns the in-session XLS document (null when not an XLS document). */
    private fun xlsDocument(): XlsDocument? {
        val loaded = document ?: return null
        if (loaded.documentType != DocumentType.XLS) return null
        return uiState.value.xlsDocument
    }

    /** Persists edited CSV back to the stored source path, then exports a copy to Downloads. */
    private fun downloadCsv() {
        val loaded = document ?: return
        val sourcePath = loaded.sourcePath ?: return
        val text = csvText() ?: return
        val exporter = documentCsvExporter ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                File(sourcePath).outputStream().use { out ->
                    out.write(text.toByteArray(Charsets.UTF_8))
                }
                val isTxt = sourcePath.endsWith(".txt", ignoreCase = true)
                val exported = if (isTxt) {
                    exporter.exportTxt(loaded.title, text, ExportTarget.Downloads)
                } else {
                    exporter.exportCsv(loaded.title, text, ExportTarget.Downloads)
                }
                _events.send(
                    DocumentEvent.Downloaded(
                        exported.fileName,
                        exported.uri,
                        if (isTxt) "text/plain" else "text/csv"
                    )
                )
                _uiState.update { it.copy(isExporting = false, csvDirty = false) }
            } catch (e: Exception) {
                _events.send(DocumentEvent.Failed(errorText(AppError.from(e))))
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    /** Exports the edited CSV to a temp/share file without mutating the stored source path. */
    private fun shareCsv() {
        val loaded = document ?: return
        val text = csvText() ?: return
        val exporter = documentCsvExporter ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val isTxt = loaded.sourcePath?.endsWith(".txt", ignoreCase = true) == true
            val exported = if (isTxt) {
                exporter.exportTxt(loaded.title, text, ExportTarget.Share)
            } else {
                exporter.exportCsv(loaded.title, text, ExportTarget.Share)
            }
            _events.send(DocumentEvent.ShareReady(exported.uri, exported.fileName))
            _uiState.update { it.copy(isExporting = false) }
        }
    }

    /** Persists edited XLSX back to the stored source path, then exports a copy to Downloads. */
    private fun downloadXlsx() {
        val loaded = document ?: return
        val sourcePath = loaded.sourcePath ?: return
        val doc = xlsxDocument() ?: return
        val exporter = documentXlsxExporter ?: return
        val serializer = xlsxSerializer ?: return
        val originalBytes = xlsxOriginalBytes ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                val editedBytes = serializer.serialize(originalBytes, doc)
                File(sourcePath).outputStream().use { out ->
                    out.write(editedBytes)
                }
                xlsxOriginalBytes = editedBytes
                // Persist the document record to Room so it shows correctly in Home screen.
                documentRepository?.updateDocument(
                    loaded.id,
                    loaded.title,
                    0,
                    emptyList(),
                    loaded.documentType.storedValue,
                    loaded.sourcePath,
                )
                val exported =
                    exporter.exportXlsx(loaded.title, editedBytes, ExportTarget.Downloads)
                _events.send(
                    DocumentEvent.Downloaded(
                        exported.fileName,
                        exported.uri,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    )
                )
                _uiState.update { it.copy(isExporting = false, xlsxDirty = false) }
            } catch (e: Exception) {
                _events.send(DocumentEvent.Failed(UiText.Literal("XLSX download failed: ${e.message}")))
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    /** Exports the edited XLSX to a temp/share file without mutating the stored source path. */
    private fun shareXlsx() {
        val loaded = document ?: return
        val doc = xlsxDocument() ?: return
        val exporter = documentXlsxExporter ?: return
        val serializer = xlsxSerializer ?: return
        val originalBytes = xlsxOriginalBytes ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val editedBytes = serializer.serialize(originalBytes, doc)
            val exported = exporter.exportXlsx(loaded.title, editedBytes, ExportTarget.Share)
            _events.send(DocumentEvent.ShareReady(exported.uri, exported.fileName))
            _uiState.update { it.copy(isExporting = false) }
        }
    }

    /** Persists edited DOCX back to the stored source path, then exports a copy to Downloads. */
    private fun downloadDocx() {
        val loaded = document ?: return
        val sourcePath = loaded.sourcePath ?: return
        val exporter = documentDocxExporter ?: return
        val originalBytes = docxOriginalBytes ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                File(sourcePath).outputStream().use { out ->
                    out.write(originalBytes)
                }
                val exported =
                    exporter.exportDocx(loaded.title, originalBytes, ExportTarget.Downloads)
                _events.send(
                    DocumentEvent.Downloaded(
                        exported.fileName,
                        exported.uri,
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    )
                )
                _uiState.update { it.copy(isExporting = false) }
            } catch (e: Exception) {
                _events.send(DocumentEvent.Failed(UiText.Literal("DOCX download failed: ${e.message}")))
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    /** Exports the DOCX to a temp/share file without mutating the stored source path. */
    private fun shareDocx() {
        val loaded = document ?: return
        val exporter = documentDocxExporter ?: return
        val originalBytes = docxOriginalBytes ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val exported = exporter.exportDocx(loaded.title, originalBytes, ExportTarget.Share)
            _events.send(DocumentEvent.ShareReady(exported.uri, exported.fileName))
            _uiState.update { it.copy(isExporting = false) }
        }
    }

    /** Exports the DOC to a temp/share file without mutating the stored source path. */
    private fun downloadDoc() {
        val loaded = document ?: return
        val sourcePath = loaded.sourcePath ?: return
        val originalBytes = docOriginalBytes ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                File(sourcePath).outputStream().use { out ->
                    out.write(originalBytes)
                }
                val exporter = documentDocxExporter
                    ?: return@launch
                val exported =
                    exporter.exportDocx(loaded.title, originalBytes, ExportTarget.Downloads)
                _events.send(
                    DocumentEvent.Downloaded(
                        exported.fileName,
                        exported.uri,
                        "application/msword"
                    )
                )
                _uiState.update { it.copy(isExporting = false) }
            } catch (e: Exception) {
                _events.send(DocumentEvent.Failed(UiText.Literal("DOC download failed: ${e.message}")))
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    /** Exports the DOC to a temp/share file without mutating the stored source path. */
    private fun shareDoc() {
        val loaded = document ?: return
        val exporter = documentDocxExporter ?: return
        val originalBytes = docOriginalBytes ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val exported = exporter.exportDocx(loaded.title, originalBytes, ExportTarget.Share)
            _events.send(DocumentEvent.ShareReady(exported.uri, exported.fileName))
            _uiState.update { it.copy(isExporting = false) }
        }
    }

    /** Exports the XLS to a temp/share file without mutating the stored source path. */
    private fun downloadXls() {
        val loaded = document ?: return
        val sourcePath = loaded.sourcePath ?: return
        val originalBytes = xlsOriginalBytes ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                File(sourcePath).outputStream().use { out ->
                    out.write(originalBytes)
                }
                val exporter = documentDocxExporter
                    ?: return@launch
                val exported =
                    exporter.exportDocx(loaded.title, originalBytes, ExportTarget.Downloads)
                _events.send(
                    DocumentEvent.Downloaded(
                        exported.fileName,
                        exported.uri,
                        "application/vnd.ms-excel"
                    )
                )
                _uiState.update { it.copy(isExporting = false) }
            } catch (e: Exception) {
                _events.send(DocumentEvent.Failed(UiText.Literal("XLS download failed: ${e.message}")))
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    /** Exports the XLS to a temp/share file without mutating the stored source path. */
    private fun shareXls() {
        val loaded = document ?: return
        val exporter = documentDocxExporter ?: return
        val originalBytes = xlsOriginalBytes ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val exported = exporter.exportDocx(loaded.title, originalBytes, ExportTarget.Share)
            _events.send(DocumentEvent.ShareReady(exported.uri, exported.fileName))
            _uiState.update { it.copy(isExporting = false) }
        }
    }

    /** Returns the most up-to-date document title, preferring the UI state and non-generic values. */
    private fun currentTitle(fallback: String = "Scanned document"): String {
        val uiTitle = _uiState.value.title
        val docTitle = document?.title
        return when {
            uiTitle.isNotBlank() && !DocumentAnalysis.isGenericTitle(uiTitle) -> uiTitle
            docTitle != null && docTitle.isNotBlank() && !DocumentAnalysis.isGenericTitle(docTitle) -> docTitle
            uiTitle.isNotBlank() -> uiTitle
            docTitle != null && docTitle.isNotBlank() -> docTitle
            else -> fallback
        }
    }

    override fun onCleared() {
        super.onCleared()
        // Always clear the pending scan pages holder so stale state (empty paths, SCANNED type)
        // doesn't leak into a newly opened document and create ghost "Scanned document" entries.
        pendingScanPages?.clear()
        documentChatSessionHolder?.clear()
        // CSV/XLSX/DOCX/DOC/XLS edits are not persisted on exit: leaving without Download discards them.
        if (document?.documentType == DocumentType.CSV || document?.documentType == DocumentType.XLSX || document?.documentType == DocumentType.DOCX || document?.documentType == DocumentType.DOC || document?.documentType == DocumentType.XLS) return
        // Persist the latest state only when edits were actually made in this session
        val loaded = document ?: return
        if (!hasPendingEdits) return
        viewModelScope.launch {
            val titleToSave = currentTitle(loaded.title)
            documentRepository?.updateDocument(
                currentDocumentId,
                titleToSave,
                loaded.pagePaths.size,
                loaded.pagePaths,
                loaded.documentType.storedValue,
                loaded.sourcePath,
            )
            val analysisToSave = document?.analysis ?: loaded.analysis
            analysisToSave?.let { analysis ->
                documentRepository?.updateAnalysis(currentDocumentId, analysis)
            }
        }
    }

    val hasNotificationPermission: Boolean
        get() = notificationHelper?.hasNotificationPermission() == true

    fun showDownloadNotification(
        fileName: String,
        uri: String,
        mimeType: String = "application/pdf"
    ) {
        notificationHelper?.showDownloadNotification(fileName, uri, mimeType)
    }

    /** Persists the current document (possibly cropped) to Room and renders it as a PDF. */
    fun savePdf() {
        val loaded = document ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                val targetId = when {
                    isSaved -> currentDocumentId
                    else -> {
                        scanSessionRepository?.commitSession()
                        documentRepository?.saveDocument(
                            currentTitle(loaded.title),
                            loaded.createdAt,
                            loaded.pagePaths
                        ) ?: return@launch
                    }
                }
                if (!isSaved) isSaved = true
                when (val result = saveDocumentPdf?.invoke(loaded.copy(id = targetId))) {
                    is AppResult.Success -> {
                        documentRepository?.updateDocumentPdf(
                            targetId,
                            result.value.uri.removePrefix("file://")
                        )
                        if (hasPendingEdits || versions.value.isEmpty()) {
                            versions.value = documentRepository?.checkpointVersions(targetId).orEmpty()
                            hasPendingEdits = false
                        }
                        _events.send(DocumentEvent.Saved(result.value.fileName))
                        _uiState.update { it.copy(pagePaths = loaded.pagePaths) }
                    }

                    is AppResult.Failure -> _events.send(DocumentEvent.Failed(errorText(result.error)))
                    null -> {}
                }
            } finally {
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    fun onToolClick(tool: String) {
        // Edit tools (add, rotate, filter, add sign) are placeholders for future passes.
    }

    /** Burns [text] as a signature onto the page at [pageIndex] at the given normalised position. */
    fun addTextToPage(
        pageIndex: Int,
        text: String,
        normalizedX: Float,
        normalizedY: Float,
        scale: Float,
        degrees: Float,
        onDone: () -> Unit = {},
    ) {
        val loaded = document ?: return
        if (isCsvDocument) return
        val paths = loaded.pagePaths
        if (pageIndex < 0 || pageIndex >= paths.size) return
        val path = paths[pageIndex]
        viewModelScope.launch {
            val output = File(path).parentFile
                ?.resolve("textsign-${System.currentTimeMillis()}.jpg")
                ?: return@launch
            when (val result = addTextSignatureUseCase?.invoke(
                path, text, normalizedX, normalizedY, scale, degrees, output.absolutePath
            )) {
                is AppResult.Success -> {
                    val updated = paths.toMutableList()
                    updated[pageIndex] = result.value
                    preFilterPagePaths.remove(pageIndex)
                    appliedPageFilters[pageIndex] = PageFilter.ORIGINAL
                    hasPendingEdits = true
                    document = (document ?: loaded).copy(pagePaths = updated)
                    _uiState.update { it.copy(pagePaths = updated) }
                    documentRepository?.updateDocument(
                        currentDocumentId,
                        currentTitle(loaded.title),
                        updated.size,
                        updated
                    )
                    onDone()
                }

                else -> {}
            }
        }
    }

    /** Sequentially burns all [signs] onto their respective pages and updates the document. */
    fun burnAllTextSignatures(
        signs: List<TextSignState>,
        onDone: () -> Unit = {},
    ) {
        if (isCsvDocument) {
            onDone()
            return
        }
        if (signs.isEmpty()) {
            onDone()
            return
        }
        val loaded = document ?: run {
            onDone()
            return
        }
        viewModelScope.launch {
            val currentPaths = loaded.pagePaths.toMutableList()
            val signsByPage = signs.groupBy { it.pageIndex }
            for ((pageIndex, pageSigns) in signsByPage) {
                if (pageIndex < 0 || pageIndex >= currentPaths.size) continue
                preFilterPagePaths.remove(pageIndex)
                appliedPageFilters[pageIndex] = PageFilter.ORIGINAL
                var currentPath = currentPaths[pageIndex]
                for (sign in pageSigns) {
                    val output = File(currentPath).parentFile
                        ?.resolve("sign-${System.currentTimeMillis()}-${sign.id.take(4)}.jpg")
                        ?: continue
                    val result = when {
                        !sign.imagePath.isNullOrBlank() -> {
                            addTextSignatureUseCase?.burnImage(
                                sourcePath = currentPath,
                                imagePath = sign.imagePath,
                                normalizedX = sign.normX,
                                normalizedY = sign.normY,
                                scale = sign.scale,
                                degrees = sign.degrees,
                                outputPath = output.absolutePath,
                            )
                        }

                        !sign.text.isNullOrBlank() -> {
                            addTextSignatureUseCase?.invoke(
                                sourcePath = currentPath,
                                text = sign.text,
                                normalizedX = sign.normX,
                                normalizedY = sign.normY,
                                scale = sign.scale,
                                degrees = sign.degrees,
                                outputPath = output.absolutePath,
                            )
                        }

                        else -> null
                    }
                    if (result is AppResult.Success) {
                        currentPath = result.value
                    }
                }
                currentPaths[pageIndex] = currentPath
            }
            hasPendingEdits = true
            document = (document ?: loaded).copy(pagePaths = currentPaths)
            _uiState.update { it.copy(pagePaths = currentPaths) }
            documentRepository?.updateDocument(
                currentDocumentId,
                currentTitle(loaded.title),
                currentPaths.size,
                currentPaths
            )
            onDone()
        }
    }

    private fun loadAndAnalyse() {
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalysing = true, analysisError = null) }
            val loaded = when {
                currentDocumentId > 0 -> {
                    when (val result = getDocumentDetail(currentDocumentId)) {
                        is AppResult.Failure -> {
                            val message = errorText(result.error)
                            _uiState.update {
                                it.copy(
                                    isPreparing = false,
                                    isAnalysing = false,
                                    analysisError = message
                                )
                            }
                            _events.send(DocumentEvent.Failed(message))
                            return@launch
                        }

                        is AppResult.Success -> result.value
                    }
                }

                else -> {
                    // Unsaved document built from the pages carried by the scan session (or an import).
                    val pages = pendingScanPages?.paths?.value ?: emptyList()
                    val type = pendingScanPages?.documentType?.value ?: DocumentType.SCANNED
                    val source = pendingScanPages?.sourcePath?.value
                    pendingScanPages?.clear()
                    DocumentDetail(
                        id = 0L,
                        title = when (type) {
                            DocumentType.XLSX -> "XLSX document"
                            DocumentType.CSV -> "CSV document"
                            DocumentType.DOCX -> "DOCX document"
                            DocumentType.DOC -> "DOC document"
                            DocumentType.XLS -> "XLS document"
                            else -> "Scanned document"
                        },
                        createdAt = System.currentTimeMillis(),
                        pagePaths = pages,
                        analysis = null,
                        documentType = type,
                        sourcePath = source,
                    )
                }
            }
            document = loaded
            // Older documents may have been stored with document_type=SCANNED but a .xlsx/.csv
            // source path; infer the true type from the file extension so legacy imports are
            // handled correctly.
            val effectiveType = when {
                loaded.sourcePath?.endsWith(".xlsx", ignoreCase = true) == true ->
                    DocumentType.XLSX

                loaded.sourcePath?.endsWith(".docx", ignoreCase = true) == true ->
                    DocumentType.DOCX

                loaded.sourcePath?.endsWith(".doc", ignoreCase = true) == true ->
                    DocumentType.DOC

                loaded.sourcePath?.endsWith(".xls", ignoreCase = true) == true ->
                    DocumentType.XLS

                loaded.sourcePath?.endsWith(".csv", ignoreCase = true) == true ->
                    DocumentType.CSV

                else -> loaded.documentType
            }
            val effectiveIsCsv = effectiveType == DocumentType.CSV
            val effectiveIsXlsx = effectiveType == DocumentType.XLSX
            val effectiveIsDocx = effectiveType == DocumentType.DOCX
            val effectiveIsDoc = effectiveType == DocumentType.DOC
            val effectiveIsXls = effectiveType == DocumentType.XLS
            // Auto-persist new unsaved documents to Room immediately (no Save button needed),
            // but only if there is actual content to persist (pages or a source path).
            if (documentId == 0L && (loaded.pagePaths.isNotEmpty() || loaded.sourcePath != null)) {
                scanSessionRepository?.commitSession()
                // Generate thumbnail for CSV/XLSX/DOCX documents
                var thumbnailPath: String? = null
                if (effectiveIsCsv || effectiveIsXlsx) {
                    var thumbHeaders: List<String> = emptyList()
                    var thumbRows: List<List<String>> = emptyList()
                    if (effectiveIsCsv) {
                        val csvText = loadCsvText(loaded.sourcePath) ?: ""
                        val csvDoc = CsvParser.parse(csvText)
                        thumbHeaders = csvDoc.headers
                        thumbRows = csvDoc.rows
                    } else if (effectiveIsXlsx) {
                        val xlsxDoc = uiState.value.xlsxDocument
                        if (xlsxDoc != null) {
                            thumbHeaders = xlsxDoc.headers
                            thumbRows = xlsxDoc.rows
                        }
                    }
                    if (thumbnailGenerator != null && (thumbHeaders.isNotEmpty() || thumbRows.isNotEmpty())) {
                        val bitmap = thumbnailGenerator.generateThumbnail(thumbHeaders, thumbRows)
                        thumbnailPath = saveThumbnailBitmap(bitmap, loaded.title)
                    }
                }
                val newId = documentRepository?.saveDocument(
                    loaded.title,
                    loaded.createdAt,
                    loaded.pagePaths,
                    loaded.documentType.storedValue,
                    loaded.sourcePath,
                    thumbnailPath,
                ) ?: return@launch
                currentDocumentId = newId
                isSaved = true
            }
            val isCsv = loaded.documentType == DocumentType.CSV
            val isXlsx = loaded.documentType == DocumentType.XLSX
            val isDocx = loaded.documentType == DocumentType.DOCX
            val isDoc = loaded.documentType == DocumentType.DOC
            val isXls = loaded.documentType == DocumentType.XLS
            if (effectiveIsCsv || effectiveIsXlsx || effectiveIsDocx || effectiveIsDoc || effectiveIsXls) {
                val title = loaded.title.ifBlank {
                    when (effectiveType) {
                        DocumentType.XLSX -> "XLSX document"
                        DocumentType.CSV -> "CSV document"
                        DocumentType.DOCX -> "DOCX document"
                        DocumentType.DOC -> "DOC document"
                        DocumentType.XLS -> "XLS document"
                        else -> "Scanned document"
                    }
                }
                // Render DOCX/DOC to page images for the page-based viewer (like PDF/scanned docs).
                var wordPreviewPath: String? = null
                var previewError: String? = null
                if (effectiveIsDocx || effectiveIsDoc) {
                    try {
                        wordPreviewPath =
                            requireNotNull(wordHtmlRenderer).render(File(requireNotNull(loaded.sourcePath)))
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        previewError = "Unable to preview this Word file: ${e.message}"
                    } catch (e: LinkageError) {
                        previewError = "The Word renderer could not load this document."
                    }
                }
                val docxPagePaths = loaded.pagePaths
                // Optional analysis input must not prevent the original file from being viewed.
                val officeText = withContext(Dispatchers.IO) {
                    try {
                        if (effectiveIsDocx) loadDocxDocument(loaded.sourcePath)
                        else if (effectiveIsDoc) loadDocDocument(loaded.sourcePath) else null
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    } catch (_: LinkageError) {
                        null
                    }
                }
                val workbook = withContext(Dispatchers.IO) {
                    try {
                        if (effectiveIsXlsx) loadXlsxDocument(loaded.sourcePath) else null
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                }
                val legacyWorkbook = withContext(Dispatchers.IO) {
                    try {
                        if (effectiveIsXls) loadXlsDocument(loaded.sourcePath) else null
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    } catch (_: LinkageError) {
                        null
                    }
                }
                _uiState.update {
                    it.copy(
                        title = title,
                        wordPreviewPath = wordPreviewPath,
                        previewError = previewError,
                        pagePaths = docxPagePaths,
                        documentType = effectiveType,
                        sourcePath = loaded.sourcePath,
                        summary = loaded.analysis?.summary.orEmpty(),
                        keyPoints = loaded.analysis?.keyPoints.orEmpty(),
                        hashtags = loaded.analysis?.hashtags.orEmpty(),
                        isAnalysing = false,
                        csvText = if (effectiveIsCsv) loadCsvText(loaded.sourcePath) else null,
                        xlsxDocument = workbook,
                        docxDocument = if (effectiveIsDocx) officeText else null,
                        docDocument = if (effectiveIsDoc) officeText else null,
                        xlsDocument = legacyWorkbook,
                    )
                }
                // Categorize documents that already have analysis but no folder yet
                if (loaded.analysis != null && loaded.folderId == null) {
                    categorizeIfNeeded(loaded)
                }
                // Generate thumbnail for CSV/XLSX/DOCX/DOC/XLS documents that don't have one yet
                if ((effectiveIsCsv || effectiveIsXlsx || effectiveIsDocx || effectiveIsDoc || effectiveIsXls) && uiState.value.thumbnailPath == null) {
                    if (effectiveIsCsv || effectiveIsXlsx) {
                        var thumbHeaders: List<String> = emptyList()
                        var thumbRows: List<List<String>> = emptyList()
                        if (effectiveIsCsv) {
                            val csvText = loadCsvText(loaded.sourcePath) ?: ""
                            val csvDoc = CsvParser.parse(csvText)
                            thumbHeaders = csvDoc.headers
                            thumbRows = csvDoc.rows
                        } else if (effectiveIsXlsx) {
                            val xlsxDoc = uiState.value.xlsxDocument
                            if (xlsxDoc != null) {
                                thumbHeaders = xlsxDoc.headers
                                thumbRows = xlsxDoc.rows
                            }
                        }
                        if (thumbnailGenerator != null && (thumbHeaders.isNotEmpty() || thumbRows.isNotEmpty())) {
                            val bitmap =
                                thumbnailGenerator.generateThumbnail(thumbHeaders, thumbRows)
                            val newThumbnailPath = saveThumbnailBitmap(bitmap, loaded.title)
                            documentRepository?.updateDocumentThumbnail(
                                currentDocumentId,
                                newThumbnailPath
                            )
                            _uiState.update { it.copy(thumbnailPath = newThumbnailPath) }
                        }
                    } else if (effectiveIsDoc) {
                        val docBytes = loaded.sourcePath?.takeIf { it.isNotBlank() }
                            ?.let { File(it).readBytes() }
                        if (docBytes != null && docxThumbnailGenerator != null) {
                            runCatching {
                                val bitmap = docxThumbnailGenerator.generateThumbnail(docBytes)
                                val newThumbnailPath = saveThumbnailBitmap(bitmap, loaded.title)
                                documentRepository?.updateDocumentThumbnail(
                                    currentDocumentId,
                                    newThumbnailPath
                                )
                                _uiState.update { it.copy(thumbnailPath = newThumbnailPath) }
                            }
                        }
                    }
                }
                // Keep original bytes as base for ZIP-preserving write-back.
                if (effectiveIsXlsx) {
                    xlsxOriginalBytes =
                        loaded.sourcePath?.takeIf { it.isNotBlank() }?.let { File(it).readBytes() }
                }
                if (effectiveIsDocx) {
                    docxOriginalBytes =
                        loaded.sourcePath?.takeIf { it.isNotBlank() }?.let { File(it).readBytes() }
                }
                if (effectiveIsDoc) {
                    docOriginalBytes =
                        loaded.sourcePath?.takeIf { it.isNotBlank() }?.let { File(it).readBytes() }
                }
                if (effectiveIsXls) {
                    xlsOriginalBytes =
                        loaded.sourcePath?.takeIf { it.isNotBlank() }?.let { File(it).readBytes() }
                }

            } else {
                val validPages = loaded.pagePaths.filter { it.isNotBlank() && File(it).exists() }
                if (validPages.isEmpty() && (loaded.sourcePath.isNullOrBlank() || !File(loaded.sourcePath).let { it.exists() && it.length() > 0L })) {
                    if (currentDocumentId > 0L) {
                        documentRepository?.deleteDocument(currentDocumentId)
                    }
                    _events.send(DocumentEvent.Deleted(currentDocumentId))
                    return@launch
                }
                _uiState.update {
                    it.copy(
                        title = loaded.title,
                        pagePaths = validPages,
                        documentType = loaded.documentType,
                        sourcePath = loaded.sourcePath,
                        summary = loaded.analysis?.summary.orEmpty(),
                        keyPoints = loaded.analysis?.keyPoints.orEmpty(),
                        hashtags = loaded.analysis?.hashtags.orEmpty(),
                        isAnalysing = false,
                        csvText = null,
                        xlsxDocument = null,
                        docxDocument = null,
                        docDocument = null,
                        xlsDocument = null,
                    )
                }

            }
            prepareTitle()
            _uiState.update { it.copy(isPreparing = false) }
        }
    }

    private suspend fun prepareTitle() {
        val loaded = document ?: return
        if (documentId == 0L && !restoredHistoricalVersion && !hasGeneratedTitle) {
            hasGeneratedTitle = true
            try {
                val state = uiState.value
                val text = state.docxDocument ?: state.csvText ?: state.docDocument
                val input = if (!text.isNullOrBlank()) AnalysisInput.Text(text.take(12000))
                else AnalysisInput.Images(state.pagePaths.take(2))
                val title = documentAnalyzer?.generateTitle(input)?.trim().orEmpty()
                if (title.isNotBlank()) {
                    val name = "KAGZIO " + title.removePrefix("KAGZIO ")
                        .replace(Regex("[/\\\\:*?\"<>|]"), "").take(120)
                    val latest = document ?: loaded
                    documentRepository?.updateDocument(
                        currentDocumentId,
                        name,
                        latest.pagePaths.size,
                        latest.pagePaths,
                        uiState.value.documentType.storedValue,
                        latest.sourcePath
                    )
                    document = latest.copy(title = name)
                    _uiState.update { it.copy(title = name) }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) { /* Keep the imported filename when naming is unavailable. */
            }
        }
        _uiState.update { it.copy(isPreparing = false) }
    }

    /**
     * Populates [documentChatSessionHolder] with the active document's title and content
     * so [com.kagzio.doc.presentation.chat.DocumentChatScreen] can answer questions about it.
     */
    fun prepareAiChat(): Boolean {
        val holder = documentChatSessionHolder ?: return false
        val loaded = document ?: return false
        val state = uiState.value
        val input: AnalysisInput = when {
            state.isCsv -> {
                val text = state.csvText ?: loadCsvText(loaded.sourcePath).orEmpty()
                if (text.isBlank()) return false
                AnalysisInput.Text(text)
            }
            state.isDocx -> {
                val text = state.docxDocument.orEmpty()
                if (text.isBlank()) return false
                AnalysisInput.Text(text)
            }
            state.isDoc -> {
                val text = state.docDocument.orEmpty()
                if (text.isBlank()) return false
                AnalysisInput.Text(text)
            }
            state.isXlsx -> {
                val doc = xlsxDocument() ?: return false
                val text = buildString {
                    append(doc.headers.joinToString("\t"))
                    doc.rows.take(100).forEach { row ->
                        append("\n")
                        append(row.joinToString("\t"))
                    }
                }
                if (text.isBlank()) return false
                AnalysisInput.Text(text)
            }
            state.isXls -> {
                val doc = xlsDocument() ?: return false
                val text = buildString {
                    append(doc.headers.joinToString("\t"))
                    doc.rows.take(100).forEach { row ->
                        append("\n")
                        append(row.joinToString("\t"))
                    }
                }
                if (text.isBlank()) return false
                AnalysisInput.Text(text)
            }
            else -> {
                if (loaded.pagePaths.isEmpty()) return false
                AnalysisInput.Images(loaded.pagePaths)
            }
        }
        val key = "$currentDocumentId:${loaded.sourcePath ?: loaded.pagePaths.firstOrNull().orEmpty()}"
        holder.attachDocument(
            sessionKey = key,
            documentTitle = currentTitle(loaded.title),
            input = input,
        )
        return true
    }

    fun requestSummary() {
        val loaded = document ?: return
        if (uiState.value.isPreparing || uiState.value.isAnalysing || loaded.analysis != null || uiState.value.hasAnalysis) return
        _uiState.update { it.copy(isAnalysing = true, analysisError = null) }
        when {
            uiState.value.isCsv -> analyseCsvText(loaded, loadCsvText(loaded.sourcePath).orEmpty())
            uiState.value.isXlsx -> analyseXlsxText(loaded)
            uiState.value.isDocx -> analyseDocxText(loaded)
            uiState.value.isDoc -> analyseDocText(loaded)
            uiState.value.isXls -> analyseXlsText(loaded)
            else -> viewModelScope.launch { analysePages(loaded) }
        }
    }

    /** Reads the stored CSV source file into editable text (session-only, not persisted). */
    private fun loadCsvText(sourcePath: String?): String? =
        sourcePath?.takeIf { it.isNotBlank() }?.let { File(it).readText() } ?: null

    /** Reads the stored XLSX source file into an editable document (session-only, not persisted). */
    private fun loadXlsxDocument(sourcePath: String?): XlsxDocument? {
        val parser = xlsxParser ?: return null
        return sourcePath?.takeIf { it.isNotBlank() }?.let { path ->
            parser.parse(File(path).readBytes())
        } ?: null
    }

    /** Reads the stored DOCX source file into extracted text (session-only, not persisted). */
    private fun loadDocxDocument(sourcePath: String?): String? {
        val parser = docxParser ?: return null
        return runCatching {
            sourcePath?.takeIf { it.isNotBlank() }?.let { path ->
                parser.parseText(File(path).readBytes())
            }
        }.getOrNull()
    }

    /** Reads the stored DOC source file into extracted text (session-only, not persisted). */
    private fun loadDocDocument(sourcePath: String?): String? {
        val parser = docParser ?: return null
        return sourcePath?.takeIf { it.isNotBlank() }?.let { path ->
            parser.parseText(File(path).readBytes())
        } ?: null
    }

    /** Reads the stored XLS source file into an editable document (session-only, not persisted). */
    private fun loadXlsDocument(sourcePath: String?): XlsDocument? {
        val parser = xlsParser ?: return null
        return sourcePath?.takeIf { it.isNotBlank() }?.let { path ->
            parser.parse(File(path).readBytes())
        } ?: null
    }

    /** Summarises the first N rows of a CSV document with the AI analyser. */
    private fun analyseCsvText(loaded: DocumentDetail, csvText: String) {
        viewModelScope.launch {
            val analyzer = documentAnalyzer
            if (analyzer == null) {
                _uiState.update { it.copy(isAnalysing = false) }
                return@launch
            }
            val rows = csvText.lines().take(MAX_CSV_ANALYSIS_ROWS).joinToString("\n")
            try {
                val analysis = analyzer.analyse(AnalysisInput.Text(rows))
                saveDocumentAnalysis(currentDocumentId, analysis)
                val title = analysis.title.ifBlank { currentTitle(loaded.title) }
                val updatedDoc = (document ?: loaded).copy(title = title, analysis = analysis)
                document = updatedDoc
                _uiState.update {
                    it.copy(
                        isAnalysing = false,
                        title = title,
                        summary = analysis.summary,
                        keyPoints = analysis.keyPoints,
                        hashtags = analysis.hashtags,
                        analysisError = null,
                    )
                }
                categorizeIfNeeded(updatedDoc)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAnalysing = false,
                        analysisError = errorText(
                            AppError.Ai(
                                e.message ?: "Could not analyse CSV"
                            )
                        ),
                    )
                }
            }
        }
    }

    /** Summarises the first N rows of the first XLSX sheet with the AI analyser. */
    private fun analyseXlsxText(loaded: DocumentDetail) {
        viewModelScope.launch {
            val analyzer = documentAnalyzer
            val doc = xlsxDocument()
            if (analyzer == null || doc == null) {
                _uiState.update { it.copy(isAnalysing = false) }
                return@launch
            }
            val rows = buildString {
                append(doc.headers.joinToString("\t"))
                doc.rows.take(MAX_CSV_ANALYSIS_ROWS).forEach { row ->
                    append("\n")
                    append(row.joinToString("\t"))
                }
            }
            try {
                val analysis = analyzer.analyse(AnalysisInput.Text(rows))
                saveDocumentAnalysis(currentDocumentId, analysis)
                val title = analysis.title.ifBlank { currentTitle(loaded.title) }
                val updatedDoc = (document ?: loaded).copy(title = title, analysis = analysis)
                document = updatedDoc
                _uiState.update {
                    it.copy(
                        isAnalysing = false,
                        title = title,
                        summary = analysis.summary,
                        keyPoints = analysis.keyPoints,
                        hashtags = analysis.hashtags,
                        analysisError = null,
                    )
                }
                categorizeIfNeeded(updatedDoc)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAnalysing = false,
                        analysisError = errorText(
                            AppError.Ai(
                                e.message ?: "Could not analyse XLSX"
                            )
                        ),
                    )
                }
            }
        }
    }

    /** Summarises the DOCX text with the AI analyser. */
    private fun analyseDocxText(loaded: DocumentDetail) {
        viewModelScope.launch {
            val analyzer = documentAnalyzer
            val docxText = loadDocxDocument(loaded.sourcePath) ?: ""
            if (analyzer == null) {
                _uiState.update { it.copy(isAnalysing = false) }
                return@launch
            }
            val rows = docxText.lines().take(MAX_CSV_ANALYSIS_ROWS).joinToString("\n")
            try {
                val analysis = analyzer.analyse(AnalysisInput.Text(rows))
                saveDocumentAnalysis(currentDocumentId, analysis)
                val title = analysis.title.ifBlank { currentTitle(loaded.title) }
                val updatedDoc = (document ?: loaded).copy(title = title, analysis = analysis)
                document = updatedDoc
                _uiState.update {
                    it.copy(
                        isAnalysing = false,
                        title = title,
                        summary = analysis.summary,
                        keyPoints = analysis.keyPoints,
                        hashtags = analysis.hashtags,
                        analysisError = null,
                    )
                }
                categorizeIfNeeded(updatedDoc)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAnalysing = false,
                        analysisError = errorText(
                            AppError.Ai(
                                e.message ?: "Could not analyse DOCX"
                            )
                        ),
                    )
                }
            }
        }
    }

    /** Summarises the DOC text with the AI analyser. */
    private fun analyseDocText(loaded: DocumentDetail) {
        viewModelScope.launch {
            val analyzer = documentAnalyzer
            val docText = loadDocDocument(loaded.sourcePath) ?: ""
            if (analyzer == null) {
                _uiState.update { it.copy(isAnalysing = false) }
                return@launch
            }
            val rows = docText.lines().take(MAX_CSV_ANALYSIS_ROWS).joinToString("\n")
            try {
                val analysis = analyzer.analyse(AnalysisInput.Text(rows))
                saveDocumentAnalysis(currentDocumentId, analysis)
                val title = analysis.title.ifBlank { currentTitle(loaded.title) }
                val updatedDoc = (document ?: loaded).copy(title = title, analysis = analysis)
                document = updatedDoc
                _uiState.update {
                    it.copy(
                        isAnalysing = false,
                        title = title,
                        summary = analysis.summary,
                        keyPoints = analysis.keyPoints,
                        hashtags = analysis.hashtags,
                        analysisError = null,
                    )
                }
                categorizeIfNeeded(updatedDoc)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAnalysing = false,
                        analysisError = errorText(
                            AppError.Ai(
                                e.message ?: "Could not analyse DOC"
                            )
                        ),
                    )
                }
            }
        }
    }

    /** Summarises the first N rows of the first XLS sheet with the AI analyser. */
    private fun analyseXlsText(loaded: DocumentDetail) {
        viewModelScope.launch {
            val analyzer = documentAnalyzer
            val doc = xlsDocument()
            if (analyzer == null || doc == null) {
                _uiState.update { it.copy(isAnalysing = false) }
                return@launch
            }
            val rows = buildString {
                append(doc.headers.joinToString("\t"))
                doc.rows.take(MAX_CSV_ANALYSIS_ROWS).forEach { row ->
                    append("\n")
                    append(row.joinToString("\t"))
                }
            }
            try {
                val analysis = analyzer.analyse(AnalysisInput.Text(rows))
                saveDocumentAnalysis(currentDocumentId, analysis)
                val title = analysis.title.ifBlank { currentTitle(loaded.title) }
                val updatedDoc = (document ?: loaded).copy(title = title, analysis = analysis)
                document = updatedDoc
                _uiState.update {
                    it.copy(
                        isAnalysing = false,
                        title = title,
                        summary = analysis.summary,
                        keyPoints = analysis.keyPoints,
                        hashtags = analysis.hashtags,
                        analysisError = null,
                    )
                }
                categorizeIfNeeded(updatedDoc)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAnalysing = false,
                        analysisError = errorText(
                            AppError.Ai(
                                e.message ?: "Could not analyse XLS"
                            )
                        ),
                    )
                }
            }
        }
    }

    /** Replaces the in-session CSV text and marks it dirty. */
    fun updateCsvText(text: String) {
        val loaded = document ?: return
        if (loaded.documentType != DocumentType.CSV) return
        _uiState.update { it.copy(csvText = text, csvDirty = true) }
        hasPendingEdits = true
        // Persist the working text without creating a history entry per keystroke.
        // The prior committed version is already held in independent snapshot files.
        viewModelScope.launch {
            loaded.sourcePath?.let { path ->
                withContext(Dispatchers.IO) {
                    synchronized(csvWriteLock) {
                        if (document?.sourcePath == path) writeWorkingText(path, uiState.value.csvText.orEmpty())
                    }
                }
            }
        }
    }

    private val csvWriteLock = Any()

    private fun writeWorkingText(path: String, text: String) = synchronized(csvWriteLock) {
        val file = android.util.AtomicFile(File(path))
        val stream = file.startWrite()
        try { stream.write(text.toByteArray(Charsets.UTF_8)); file.finishWrite(stream) }
        catch (error: Exception) { file.failWrite(stream); throw error }
    }

    /** Replaces a single XLSX cell value in the in-session document, marks it dirty, and auto-saves to sourcePath. */
    fun updateXlsxCell(rowIndex: Int, colIndex: Int, text: String) {
        val loaded = document ?: return
        if (loaded.documentType != DocumentType.XLSX) return
        val current = uiState.value.xlsxDocument ?: return
        if (rowIndex < 0 || rowIndex >= current.rows.size) return
        if (colIndex < 0 || colIndex >= current.columnCount) return
        val updatedRow = current.rows[rowIndex].toMutableList().apply {
            while (size <= colIndex) add("")
            set(colIndex, text)
        }
        val updatedRows = current.rows.toMutableList().apply { set(rowIndex, updatedRow) }
        val updatedDoc = current.copy(rows = updatedRows)
        _uiState.update {
            it.copy(
                xlsxDocument = updatedDoc,
                xlsxDirty = true,
            )
        }
        hasPendingEdits = true
        // Auto-save: persist edits to sourcePath immediately so reopening preserves them.
        viewModelScope.launch {
            persistXlsxEdits(updatedDoc)
        }
    }

    /** Serialises the edited XLSX grid into the original ZIP and writes it back to sourcePath. */
    private suspend fun persistXlsxEdits(doc: XlsxDocument) {
        val loaded = document ?: return
        val sourcePath = loaded.sourcePath ?: return
        val serializer = xlsxSerializer ?: return
        val originalBytes = xlsxOriginalBytes ?: return
        val editedBytes = serializer.serialize(originalBytes, doc)
        File(sourcePath).outputStream().use { out ->
            out.write(editedBytes)
        }
        xlsxOriginalBytes = editedBytes
        // Persist the document record to Room so it shows correctly in Home screen.
        documentRepository?.updateDocument(
            loaded.id,
            loaded.title,
            0,
            emptyList(),
            loaded.documentType.storedValue,
            loaded.sourcePath,
        )
    }

    /** Saves a thumbnail bitmap to the app cache dir and returns its path. */
    private suspend fun saveThumbnailBitmap(bitmap: Bitmap, title: String): String? {
        val fileName =
            "${title.ifBlank { "document" }.replace(Regex("[^A-Za-z0-9 _-]"), "_")}_thumb.png"
        val file = File(context.cacheDir, "thumbnails/$fileName").apply {
            parentFile?.mkdirs()
        }
        return file.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 80, out)
            file.absolutePath
        }
    }

    private suspend fun analysePages(loaded: DocumentDetail) {
        if (loaded.analysis != null) {
            _uiState.update { it.copy(isAnalysing = false) }
            return
        }
        when (val result = analyseDocument(loaded.pagePaths)) {
            is AppResult.Failure ->
                _uiState.update {
                    it.copy(isAnalysing = false, analysisError = errorText(result.error))
                }

            is AppResult.Success -> {
                val analysis = result.value
                val title = analysis.title.ifBlank { currentTitle(loaded.title) }
                val updatedDoc = (document ?: loaded).copy(title = title, analysis = analysis)
                document = updatedDoc
                saveDocumentAnalysis(currentDocumentId, analysis)
                _uiState.update {
                    it.copy(
                        isAnalysing = false,
                        title = title,
                        summary = analysis.summary,
                        keyPoints = analysis.keyPoints,
                        hashtags = analysis.hashtags,
                        analysisError = null,
                    )
                }
                categorizeIfNeeded(updatedDoc)
            }
        }
    }

    /** Assignment survives navigation and process death through WorkManager. */
    private fun categorizeIfNeeded(loaded: DocumentDetail) {
        if (loaded.folderId == null) com.kagzio.doc.data.worker.CategorizationScheduler.enqueue(
            context
        )
    }

    fun cropPage(
        pageIndex: Int,
        quad: List<Offset>,
        aspectRatioName: String? = null,
        onDone: () -> Unit = {}
    ) {
        val loaded = document ?: return
        if (isCsvDocument) return
        val paths = loaded.pagePaths
        if (pageIndex < 0 || pageIndex >= paths.size) return
        val basePath = originalPagePaths[pageIndex] ?: paths[pageIndex]
        val quadCopy = quad.toList()
        viewModelScope.launch {
            val output =
                File(basePath).parentFile?.resolve("cropped-${System.currentTimeMillis()}.jpg")
                    ?: return@launch
            val q = Quad.fromList(quadCopy.map { Quad.Point(it.x, it.y) })
            when (val result = processCapture?.invoke(basePath, q, output.absolutePath)) {
                is AppResult.Success -> {
                    val updated = paths.toMutableList()
                    updated[pageIndex] = result.value
                    originalPagePaths[pageIndex] = basePath
                    lastCropQuads[pageIndex] = quadCopy
                    aspectRatioName?.let { lastCropAspectRatios[pageIndex] = it }
                    preFilterPagePaths.remove(pageIndex)
                    appliedPageFilters[pageIndex] = PageFilter.ORIGINAL
                    hasPendingEdits = true
                    document = (document ?: loaded).copy(pagePaths = updated)
                    _uiState.update {
                        it.copy(
                            pagePaths = updated,
                            originalPagePaths = originalPagePaths.toMap(),
                        )
                    }
                    documentRepository?.updateDocument(
                        currentDocumentId,
                        currentTitle(loaded.title),
                        updated.size,
                        updated
                    )
                    onDone()
                }

                else -> {}
            }
        }
    }

    /** Rotates the page at [pageIndex] 90° clockwise and replaces its path in the document. */
    fun rotatePage(pageIndex: Int, onDone: (() -> Unit) = {}) {
        val loaded = document ?: return
        if (isCsvDocument) return
        val paths = loaded.pagePaths
        if (pageIndex < 0 || pageIndex >= paths.size) return

        // If page has been cropped (has stored original + quad), rotate the original image,
        // transform the stored quad by 90° clockwise, then re-warp to produce a new cropped preview.
        if (originalPagePaths.containsKey(pageIndex) && lastCropQuads.containsKey(pageIndex)) {
            val orig = originalPagePaths[pageIndex]!!
            val quad = lastCropQuads[pageIndex]!!
            val origDir = File(orig).parentFile
            val newOrig =
                origDir?.resolve("rotated-original-${System.currentTimeMillis()}.jpg") ?: return
            val newCropped = origDir.resolve("cropped-${System.currentTimeMillis()}.jpg") ?: return
            viewModelScope.launch {
                when (val rotResult = rotatePage?.invoke(orig, 90, newOrig.absolutePath)) {
                    is AppResult.Success -> {
                        val rotatedQuad = quad.map { Offset(1f - it.y, it.x) }
                        val q = Quad.fromList(rotatedQuad.map { Quad.Point(it.x, it.y) })
                        when (val warpResult = processCapture?.invoke(
                            newOrig.absolutePath,
                            q,
                            newCropped.absolutePath
                        )) {
                            is AppResult.Success -> {
                                val updatedPaths = paths.toMutableList()
                                updatedPaths[pageIndex] = warpResult.value
                                originalPagePaths[pageIndex] = newOrig.absolutePath
                                lastCropQuads[pageIndex] = rotatedQuad
                                preFilterPagePaths.remove(pageIndex)
                                appliedPageFilters[pageIndex] = PageFilter.ORIGINAL
                                hasPendingEdits = true
                                document = (document ?: loaded).copy(pagePaths = updatedPaths)
                                _uiState.update {
                                    it.copy(
                                        pagePaths = updatedPaths,
                                        originalPagePaths = originalPagePaths.toMap(),
                                    )
                                }
                                documentRepository?.updateDocument(
                                    currentDocumentId,
                                    currentTitle(loaded.title),
                                    updatedPaths.size,
                                    updatedPaths
                                )
                                onDone()
                            }

                            else -> {}
                        }
                    }

                    else -> {}
                }
            }
            return
        }

        val path = paths[pageIndex]
        viewModelScope.launch {
            val output = File(path).parentFile?.resolve("rotated-${System.currentTimeMillis()}.jpg")
                ?: return@launch
            when (val result = rotatePage?.invoke(path, 90, output.absolutePath)) {
                is AppResult.Success -> {
                    val updated = paths.toMutableList()
                    updated[pageIndex] = result.value
                    preFilterPagePaths.remove(pageIndex)
                    appliedPageFilters[pageIndex] = PageFilter.ORIGINAL
                    hasPendingEdits = true
                    document = (document ?: loaded).copy(pagePaths = updated)
                    _uiState.update { it.copy(pagePaths = updated) }
                    documentRepository?.updateDocument(
                        currentDocumentId,
                        currentTitle(loaded.title),
                        updated.size,
                        updated
                    )
                    onDone()
                }

                else -> {}
            }
        }
    }

    /** Flips the page at [pageIndex] horizontally (mirror) and replaces its path in the document. */
    fun flipPage(pageIndex: Int, onDone: (() -> Unit) = {}) {
        val loaded = document ?: return
        if (isCsvDocument) return
        val paths = loaded.pagePaths
        if (pageIndex < 0 || pageIndex >= paths.size) return

        val path = paths[pageIndex]
        viewModelScope.launch {
            val output = File(path).parentFile?.resolve("flipped-${System.currentTimeMillis()}.jpg")
                ?: return@launch
            when (val result = flipPageUseCase?.invoke(path, output.absolutePath)) {
                is AppResult.Success -> {
                    val updated = paths.toMutableList()
                    updated[pageIndex] = result.value
                    preFilterPagePaths.remove(pageIndex)
                    appliedPageFilters[pageIndex] = PageFilter.ORIGINAL
                    hasPendingEdits = true
                    document = (document ?: loaded).copy(pagePaths = updated)
                    _uiState.update { it.copy(pagePaths = updated) }
                    documentRepository?.updateDocument(
                        currentDocumentId,
                        currentTitle(loaded.title),
                        updated.size,
                        updated
                    )
                    onDone()
                }

                else -> {}
            }
        }
    }

    /** Transforms the page at [pageIndex] with [degrees] and [zoomScale] and replaces its path in the document. */
    fun transformPage(pageIndex: Int, degrees: Float, zoomScale: Float, onDone: (() -> Unit) = {}) {
        val loaded = document ?: return
        if (isCsvDocument) return
        val paths = loaded.pagePaths
        if (pageIndex < 0 || pageIndex >= paths.size) return
        if (degrees == 0f && zoomScale == 1f) return

        val path = paths[pageIndex]
        viewModelScope.launch {
            val output =
                File(path).parentFile?.resolve("transformed-${System.currentTimeMillis()}.jpg")
                    ?: return@launch
            when (val result =
                transformPageUseCase?.invoke(path, degrees, zoomScale, output.absolutePath)) {
                is AppResult.Success -> {
                    val updated = paths.toMutableList()
                    updated[pageIndex] = result.value
                    preFilterPagePaths.remove(pageIndex)
                    appliedPageFilters[pageIndex] = PageFilter.ORIGINAL
                    hasPendingEdits = true
                    document = (document ?: loaded).copy(pagePaths = updated)
                    _uiState.update { it.copy(pagePaths = updated) }
                    documentRepository?.updateDocument(
                        currentDocumentId,
                        currentTitle(loaded.title),
                        updated.size,
                        updated
                    )
                    onDone()
                }

                else -> {}
            }
        }
    }

    // ── Filter state ─────────────────────────────────────────────────────────
    /** Stores the pre-filter image path for each page index so we can reapply different filters. */
    private val preFilterPagePaths = mutableMapOf<Int, String>()

    /** Tracks the filter applied to each page index (session-only). */
    private val appliedPageFilters = mutableMapOf<Int, PageFilter>()

    /** Returns the filter applied to [pageIndex], or ORIGINAL if none applied yet. */
    fun getAppliedFilter(pageIndex: Int): PageFilter =
        appliedPageFilters[pageIndex] ?: PageFilter.ORIGINAL

    /** Returns the original (pre-filter) path for a page, or the current page path. */
    fun getPreFilterPath(pageIndex: Int): String? = preFilterPagePaths[pageIndex]

    /** Applies [filter] to the page at [pageIndex]. [onDone] is called on the main thread once finished. */
    fun applyFilter(pageIndex: Int, filter: PageFilter, onDone: () -> Unit = {}) {
        val loaded = document ?: return
        if (isCsvDocument) {
            onDone(); return
        }
        val paths = loaded.pagePaths
        if (pageIndex < 0 || pageIndex >= paths.size) return

        // Use the pre-filter snapshot as the source (so filters don't stack).
        val sourcePath = preFilterPagePaths[pageIndex] ?: paths[pageIndex]

        if (filter == PageFilter.ORIGINAL) {
            // Revert to the original.
            val updated = paths.toMutableList()
            updated[pageIndex] = sourcePath
            hasPendingEdits = true
            document = (document ?: loaded).copy(pagePaths = updated)
            appliedPageFilters[pageIndex] = PageFilter.ORIGINAL
            _uiState.update { it.copy(pagePaths = updated) }
            viewModelScope.launch {
                documentRepository?.updateDocument(
                    currentDocumentId,
                    currentTitle(loaded.title),
                    updated.size,
                    updated
                )
                onDone()
            }
            return
        }

        viewModelScope.launch {
            val output = File(sourcePath).parentFile
                ?.resolve("filter-${filter.name.lowercase()}-${System.currentTimeMillis()}.jpg")
                ?: return@launch
            when (val result =
                applyFilterUseCase?.invoke(sourcePath, filter, output.absolutePath)) {
                is AppResult.Success -> {
                    // Remember the pristine source for future filter switches.
                    preFilterPagePaths[pageIndex] = sourcePath
                    appliedPageFilters[pageIndex] = filter
                    val updated = paths.toMutableList()
                    updated[pageIndex] = result.value
                    document = (document ?: loaded).copy(pagePaths = updated)
                    _uiState.update { it.copy(pagePaths = updated) }
                    documentRepository?.updateDocument(
                        currentDocumentId,
                        currentTitle(loaded.title),
                        updated.size,
                        updated
                    )
                    onDone()
                }

                else -> {
                    onDone()
                }
            }
        }
    }

    /** Applies [filter] to **all** pages in the document. [onDone] is called when the batch finishes. */
    fun applyFilterToAllPages(filter: PageFilter, onDone: () -> Unit = {}) {
        val loaded = document ?: run { onDone(); return }
        if (isCsvDocument) {
            onDone(); return
        }
        val paths = loaded.pagePaths
        if (paths.isEmpty()) {
            onDone(); return
        }

        viewModelScope.launch {
            val updatedPaths = paths.toMutableList()
            for (i in paths.indices) {
                val sourcePath = preFilterPagePaths[i] ?: paths[i]

                if (filter == PageFilter.ORIGINAL) {
                    updatedPaths[i] = sourcePath
                    appliedPageFilters[i] = PageFilter.ORIGINAL
                    continue
                }

                val output = File(sourcePath).parentFile
                    ?.resolve("filter-${filter.name.lowercase()}-${System.currentTimeMillis()}-$i.jpg")
                    ?: continue
                when (val result =
                    applyFilterUseCase?.invoke(sourcePath, filter, output.absolutePath)) {
                    is AppResult.Success -> {
                        preFilterPagePaths[i] = sourcePath
                        appliedPageFilters[i] = filter
                        updatedPaths[i] = result.value
                    }

                    else -> { /* skip failed pages */
                    }
                }
            }
            document = (document ?: loaded).copy(pagePaths = updatedPaths)
            hasPendingEdits = true
            _uiState.update { it.copy(pagePaths = updatedPaths) }
            documentRepository?.updateDocument(
                currentDocumentId,
                currentTitle(loaded.title),
                updatedPaths.size,
                updatedPaths
            )
            onDone()
        }
    }

    /** Appends scanned pages to the current document and persists to Room. */
    fun appendPages(pagePaths: List<String>) {
        if (isCsvDocument) return
        if (pagePaths.isEmpty()) return
        val loaded = document ?: return
        val updated = loaded.pagePaths + pagePaths
        document = (document ?: loaded).copy(pagePaths = updated)
        hasPendingEdits = true
        _uiState.update { it.copy(pagePaths = updated) }
        viewModelScope.launch {
            documentRepository?.updateDocument(
                currentDocumentId,
                currentTitle(loaded.title),
                updated.size,
                updated
            )
        }
    }

    /** Removes the page at [index] and persists to Room. */
    fun deletePage(index: Int) {
        if (isCsvDocument) return
        val loaded = document ?: return
        val paths = loaded.pagePaths
        if (index < 0 || index >= paths.size) return
        val updated = paths.toMutableList()
        updated.removeAt(index)
        document = (document ?: loaded).copy(pagePaths = updated)
        hasPendingEdits = true
        _uiState.update { it.copy(pagePaths = updated) }

        // Remap crop session state: remove deleted index, shift keys > index down by 1.
        val newOriginals = mutableMapOf<Int, String>()
        val newQuads = mutableMapOf<Int, List<Offset>>()
        val newRatios = mutableMapOf<Int, String>()
        originalPagePaths.entries.forEach { (key, value) ->
            val newKey = if (key == index) null else if (key > index) key - 1 else key
            if (newKey != null) newOriginals[newKey] = value
        }
        lastCropQuads.entries.forEach { (key, value) ->
            val newKey = if (key == index) null else if (key > index) key - 1 else key
            if (newKey != null) newQuads[newKey] = value
        }
        lastCropAspectRatios.entries.forEach { (key, value) ->
            val newKey = if (key == index) null else if (key > index) key - 1 else key
            if (newKey != null) newRatios[newKey] = value
        }
        originalPagePaths.clear()
        originalPagePaths.putAll(newOriginals)
        lastCropQuads.clear()
        lastCropQuads.putAll(newQuads)
        lastCropAspectRatios.clear()
        lastCropAspectRatios.putAll(newRatios)

        val newPreFilter = mutableMapOf<Int, String>()
        preFilterPagePaths.entries.forEach { (key, value) ->
            val newKey = if (key == index) null else if (key > index) key - 1 else key
            if (newKey != null) newPreFilter[newKey] = value
        }
        preFilterPagePaths.clear()
        preFilterPagePaths.putAll(newPreFilter)

        val newAppliedFilters = mutableMapOf<Int, PageFilter>()
        appliedPageFilters.entries.forEach { (key, value) ->
            val newKey = if (key == index) null else if (key > index) key - 1 else key
            if (newKey != null) newAppliedFilters[newKey] = value
        }
        appliedPageFilters.clear()
        appliedPageFilters.putAll(newAppliedFilters)

        viewModelScope.launch {
            if (updated.isEmpty()) {
                if (currentDocumentId > 0L) {
                    documentRepository?.deleteDocument(currentDocumentId)
                }
                _events.send(DocumentEvent.Deleted(currentDocumentId))
            } else {
                documentRepository?.updateDocument(
                    currentDocumentId,
                    currentTitle(loaded.title),
                    updated.size,
                    updated
                )
            }
        }
    }

    private fun export(target: ExportTarget) {
        val loaded = document ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            // Exported PDFs should not include the AI summary page
            when (val result = exportDocumentPdf(loaded, null, target)) {
                is AppResult.Failure -> _events.send(DocumentEvent.Failed(errorText(result.error)))
                is AppResult.Success -> {
                    val event = if (target == ExportTarget.Downloads) {
                        DocumentEvent.Downloaded(result.value.fileName, result.value.uri)
                    } else {
                        DocumentEvent.ShareReady(result.value.uri, result.value.fileName)
                    }
                    _events.send(event)
                }
            }
            _uiState.update { it.copy(isExporting = false) }
        }
    }

    private fun errorText(error: AppError): UiText =
        UiText.Literal(error.message.orEmpty())
}
