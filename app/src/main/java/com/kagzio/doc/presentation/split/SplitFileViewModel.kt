package com.kagzio.doc.presentation.split

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.data.file.PdfSplitManager
import com.kagzio.doc.data.file.SplitFileRange
import com.kagzio.doc.data.file.SplitOutputItem
import com.kagzio.doc.data.file.SplitPageItem
import com.kagzio.doc.data.file.SplitSourceFile
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SplitDocStep {
    UPLOAD,
    FILE_PICKED,
    SETTINGS,
    SPLITTING,
    PREVIEW,
    COMPLETE,
}

enum class SplitMode(val label: String) {
    EQUAL_GROUPS("Divide the PDF into approximately equal page groups"),
    CUSTOM_RANGES("Choose custom page ranges"),
    EVERY_PAGE("Split every page into its own file"),
}

data class SplitFileUiState(
    val step: SplitDocStep = SplitDocStep.UPLOAD,
    val sourceFile: SplitSourceFile? = null,
    val splitMode: SplitMode = SplitMode.EQUAL_GROUPS,
    val numGroups: Int = 2,
    val ranges: List<SplitFileRange> = emptyList(),
    val activeFileIndex: Int = 0,
    val isCustomizeExpanded: Boolean = false,
    val pages: List<SplitPageItem> = emptyList(),
    val previewingPage: SplitPageItem? = null,
    val splitOutputs: List<SplitOutputItem> = emptyList(),
    val lastExportedUri: String? = null,
    val lastExportedMimeType: String = "application/pdf",
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    val maxFilesLimit: Int = MAX_SPLIT_FILES

    val canSplit: Boolean
        get() {
            val total = sourceFile?.pageCount ?: return false
            if (ranges.isEmpty()) return false
            return ranges.all { range ->
                if (range.selectedPages.isNotEmpty()) {
                    range.selectedPages.all { it in 1..total }
                } else {
                    val from = range.fromPage ?: 0
                    val to = range.toPage ?: 0
                    from in 1..total && to in from..total
                }
            }
        }

    companion object {
        const val MAX_SPLIT_FILES = 50
    }
}

sealed interface SplitFileEvent {
    data class OpenFile(val uri: String, val mimeType: String) : SplitFileEvent
    data class ShowSnackbar(val message: String) : SplitFileEvent
}

@HiltViewModel
class SplitFileViewModel @Inject constructor(
    private val pdfSplitManager: PdfSplitManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplitFileUiState())
    val uiState: StateFlow<SplitFileUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SplitFileEvent>()
    val events: SharedFlow<SplitFileEvent> = _events.asSharedFlow()

    fun setSourceFile(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val prepared = pdfSplitManager.prepareSourceFile(uri)
                val defaultGroups = 2.coerceAtMost(prepared.pageCount.coerceAtLeast(1))
                val initialRanges = buildEqualGroupRanges(prepared.pageCount, defaultGroups)

                _uiState.update { state ->
                    state.copy(
                        sourceFile = prepared,
                        pages = prepared.pages,
                        splitMode = SplitMode.EQUAL_GROUPS,
                        numGroups = defaultGroups,
                        ranges = initialRanges,
                        activeFileIndex = 0,
                        isCustomizeExpanded = false,
                        step = SplitDocStep.FILE_PICKED,
                        isLoading = false,
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = "Failed to open document: ${e.message}") }
            }
        }
    }

    fun removeFile() {
        _uiState.update { SplitFileUiState() }
    }

    fun onContinueClick() {
        if (_uiState.value.sourceFile != null) {
            _uiState.update { it.copy(step = SplitDocStep.SETTINGS) }
        }
    }

    fun onSplitModeSelected(mode: SplitMode) {
        val totalPages = _uiState.value.sourceFile?.pageCount ?: return
        _uiState.update { state ->
            when (mode) {
                SplitMode.EQUAL_GROUPS -> {
                    val maxGroups = totalPages.coerceAtMost(SplitFileUiState.MAX_SPLIT_FILES).coerceAtLeast(1)
                    val clamped = state.numGroups.coerceIn(1, maxGroups)
                    state.copy(
                        splitMode = mode,
                        numGroups = clamped,
                        ranges = buildEqualGroupRanges(totalPages, clamped),
                        activeFileIndex = 0,
                        isCustomizeExpanded = false,
                    )
                }
                SplitMode.EVERY_PAGE -> {
                    state.copy(
                        splitMode = mode,
                        ranges = buildEveryPageRanges(totalPages),
                        activeFileIndex = 0,
                        isCustomizeExpanded = false,
                    )
                }
                SplitMode.CUSTOM_RANGES -> {
                    val initialCount = 2.coerceAtMost(totalPages.coerceAtLeast(1))
                    state.copy(
                        splitMode = mode,
                        ranges = buildEqualGroupRanges(totalPages, initialCount),
                        activeFileIndex = 0,
                        isCustomizeExpanded = false,
                    )
                }
            }
        }
    }

    fun onNumGroupsChanged(newCount: Int) {
        val totalPages = _uiState.value.sourceFile?.pageCount ?: return
        val maxGroups = totalPages.coerceAtMost(SplitFileUiState.MAX_SPLIT_FILES).coerceAtLeast(1)
        val clamped = newCount.coerceIn(1, maxGroups)
        _uiState.update { state ->
            state.copy(
                numGroups = clamped,
                ranges = buildEqualGroupRanges(totalPages, clamped),
            )
        }
    }

    fun onCustomizeClick() {
        val state = _uiState.value
        if (state.sourceFile == null) return
        when (state.splitMode) {
            SplitMode.EQUAL_GROUPS, SplitMode.EVERY_PAGE -> {
                _uiState.update {
                    it.copy(
                        splitMode = SplitMode.CUSTOM_RANGES,
                        activeFileIndex = it.activeFileIndex.coerceIn(0, (it.ranges.size - 1).coerceAtLeast(0)),
                        isCustomizeExpanded = true,
                    )
                }
            }
            SplitMode.CUSTOM_RANGES -> {
                _uiState.update { it.copy(isCustomizeExpanded = !it.isCustomizeExpanded) }
            }
        }
    }

    fun onActiveFileChanged(index: Int) {
        _uiState.update { state ->
            if (index in state.ranges.indices) state.copy(activeFileIndex = index) else state
        }
    }

    fun onAddFile() {
        _uiState.update { state ->
            if (state.splitMode != SplitMode.CUSTOM_RANGES || state.ranges.size >= SplitFileUiState.MAX_SPLIT_FILES) {
                return@update state
            }
            val nextIdx = state.ranges.size + 1
            val updated = state.ranges + SplitFileRange(
                fileIndex = nextIdx,
                fromPage = null,
                toPage = null,
                selectedPages = emptySet(),
            )
            state.copy(ranges = updated, activeFileIndex = updated.lastIndex)
        }
    }

    fun onRemoveFile(index: Int) {
        _uiState.update { state ->
            if (state.splitMode != SplitMode.CUSTOM_RANGES || state.ranges.size <= 1 || index !in state.ranges.indices) {
                return@update state
            }
            val updated = state.ranges.toMutableList().apply { removeAt(index) }
                .mapIndexed { idx, r -> r.copy(fileIndex = idx + 1) }
            val newActive = state.activeFileIndex.coerceIn(0, updated.lastIndex)
            state.copy(ranges = updated, activeFileIndex = newActive)
        }
    }

    fun onRangeFromChanged(index: Int, fromStr: String) {
        val fromInt = fromStr.filter { it.isDigit() }.toIntOrNull()
        val totalPages = _uiState.value.sourceFile?.pageCount ?: 1
        _uiState.update { state ->
            val updated = state.ranges.toMutableList()
            if (index in updated.indices) {
                val current = updated[index]
                val toInt = current.toPage
                val picked = if (fromInt != null && toInt != null && fromInt in 1..totalPages && toInt in fromInt..totalPages) {
                    (fromInt..toInt).toSet()
                } else {
                    emptySet()
                }
                updated[index] = current.copy(fromPage = fromInt, selectedPages = picked)
            }
            state.copy(ranges = updated, activeFileIndex = index)
        }
    }

    fun onRangeToChanged(index: Int, toStr: String) {
        val toInt = toStr.filter { it.isDigit() }.toIntOrNull()
        val totalPages = _uiState.value.sourceFile?.pageCount ?: 1
        _uiState.update { state ->
            val updated = state.ranges.toMutableList()
            if (index in updated.indices) {
                val current = updated[index]
                val fromInt = current.fromPage
                val picked = if (fromInt != null && toInt != null && fromInt in 1..totalPages && toInt in fromInt..totalPages) {
                    (fromInt..toInt).toSet()
                } else {
                    emptySet()
                }
                updated[index] = current.copy(toPage = toInt, selectedPages = picked)
            }
            state.copy(ranges = updated, activeFileIndex = index)
        }
    }

    fun onTogglePageForActiveFile(pageNum: Int) {
        val totalPages = _uiState.value.sourceFile?.pageCount ?: return
        if (pageNum !in 1..totalPages) return
        _uiState.update { state ->
            if (state.splitMode != SplitMode.CUSTOM_RANGES) return@update state
            val idx = state.activeFileIndex
            if (idx !in state.ranges.indices) return@update state
            val updated = state.ranges.toMutableList()
            val current = updated[idx]
            val nextSet = current.selectedPages.toMutableSet().apply {
                if (pageNum in this) remove(pageNum) else add(pageNum)
            }
            updated[idx] = current.copy(
                fromPage = nextSet.minOrNull(),
                toPage = nextSet.maxOrNull(),
                selectedPages = nextSet,
            )
            state.copy(ranges = updated)
        }
    }

    fun previewPage(page: SplitPageItem) {
        _uiState.update { it.copy(previewingPage = page) }
    }

    fun dismissPreviewDialog() {
        _uiState.update { it.copy(previewingPage = null) }
    }

    fun startSplit() {
        val src = _uiState.value.sourceFile ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(step = SplitDocStep.SPLITTING, isLoading = true, error = null) }
            try {
                val state = _uiState.value
                val outputs = pdfSplitManager.splitByRanges(src, state.ranges, state.pages)

                _uiState.update {
                    it.copy(
                        step = SplitDocStep.PREVIEW,
                        isLoading = false,
                        splitOutputs = outputs,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        step = SplitDocStep.SETTINGS,
                        isLoading = false,
                        error = "Failed to split: ${e.message}",
                    )
                }
            }
        }
    }

    fun downloadSingleFile(item: SplitOutputItem, index: Int) {
        val src = _uiState.value.sourceFile ?: return
        viewModelScope.launch {
            try {
                val exported = pdfSplitManager.downloadSplitFile(item, src.fileName, index + 1)
                _uiState.update {
                    it.copy(
                        step = SplitDocStep.COMPLETE,
                        lastExportedUri = exported.uri,
                        lastExportedMimeType = mimeForExtension(item.file.extension),
                    )
                }
            } catch (_: Exception) {
                _events.emit(SplitFileEvent.ShowSnackbar("Download failed"))
            }
        }
    }

    fun downloadAllFiles() {
        val src = _uiState.value.sourceFile ?: return
        val outputs = _uiState.value.splitOutputs
        if (outputs.isEmpty()) return
        viewModelScope.launch {
            try {
                if (outputs.size > 10) {
                    val exportedZip = pdfSplitManager.downloadAllAsZip(outputs, src.fileName)
                    _uiState.update {
                        it.copy(
                            step = SplitDocStep.COMPLETE,
                            lastExportedUri = exportedZip.uri,
                            lastExportedMimeType = "application/zip",
                        )
                    }
                } else {
                    val exportedList = pdfSplitManager.downloadAllSplitFiles(outputs, src.fileName)
                    _uiState.update {
                        it.copy(
                            step = SplitDocStep.COMPLETE,
                            lastExportedUri = exportedList.firstOrNull()?.uri,
                            lastExportedMimeType = mimeForExtension(outputs.firstOrNull()?.file?.extension.orEmpty()),
                        )
                    }
                }
            } catch (_: Exception) {
                _events.emit(SplitFileEvent.ShowSnackbar("Download failed"))
            }
        }
    }

    fun openFile() {
        val uri = _uiState.value.lastExportedUri ?: return
        val mime = _uiState.value.lastExportedMimeType
        _uiState.update { it.copy(step = SplitDocStep.PREVIEW) }
        viewModelScope.launch {
            _events.emit(SplitFileEvent.OpenFile(uri, mime))
        }
    }

    private fun mimeForExtension(ext: String): String = when (ext.lowercase()) {
        "pdf" -> "application/pdf"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "txt" -> "text/plain"
        "csv" -> "text/csv"
        "zip" -> "application/zip"
        else -> "*/*"
    }

    fun reset() {
        _uiState.update { SplitFileUiState() }
    }

    private fun buildEqualGroupRanges(totalPages: Int, numGroups: Int): List<SplitFileRange> {
        if (totalPages <= 0) return emptyList()
        val count = numGroups.coerceIn(1, totalPages.coerceAtMost(SplitFileUiState.MAX_SPLIT_FILES))
        val base = totalPages / count
        val rem = totalPages % count
        val list = mutableListOf<SplitFileRange>()
        var cursor = 1
        for (i in 0 until count) {
            val size = base + if (i < rem) 1 else 0
            val from = cursor
            val to = (cursor + size - 1).coerceAtMost(totalPages)
            list.add(
                SplitFileRange(
                    fileIndex = i + 1,
                    fromPage = from,
                    toPage = to,
                    selectedPages = (from..to).toSet(),
                ),
            )
            cursor = to + 1
        }
        return list
    }

    private fun buildEveryPageRanges(totalPages: Int): List<SplitFileRange> {
        val count = totalPages.coerceAtMost(SplitFileUiState.MAX_SPLIT_FILES)
        return (1..count).map { page ->
            SplitFileRange(
                fileIndex = page,
                fromPage = page,
                toPage = page,
                selectedPages = setOf(page),
            )
        }
    }
}
