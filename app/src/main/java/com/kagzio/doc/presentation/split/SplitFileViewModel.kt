package com.kagzio.doc.presentation.split

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.data.file.PdfSplitManager
import com.kagzio.doc.data.file.SplitFileRange
import com.kagzio.doc.data.file.SplitOutputItem
import com.kagzio.doc.data.file.SplitPageItem
import com.kagzio.doc.data.file.SplitSourceFile
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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

data class SplitFileUiState(
    val step: SplitDocStep = SplitDocStep.UPLOAD,
    val sourceFile: SplitSourceFile? = null,
    val numFilesInput: String = "",
    val ranges: List<SplitFileRange> = emptyList(),
    val isCustomizeExpanded: Boolean = true,
    val pages: List<SplitPageItem> = emptyList(),
    val isSelectionMode: Boolean = false,
    val selectedPageIds: Set<String> = emptySet(),
    val previewingPage: SplitPageItem? = null,
    val splitOutputs: List<SplitOutputItem> = emptyList(),
    val lastExportedUri: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    val canSplit: Boolean
        get() {
            if (sourceFile == null) return false
            // Can split if at least one valid range is defined
            val hasValidRange = ranges.isNotEmpty() && ranges.all { (it.fromPage ?: 0) > 0 && (it.toPage ?: 0) >= (it.fromPage ?: 0) }
            val hasSelectedPages = selectedPageIds.isNotEmpty()
            return hasValidRange || hasSelectedPages
        }
}

sealed interface SplitFileEvent {
    data class OpenFile(val uri: String, val mimeType: String) : SplitFileEvent
    data class ShowSnackbar(val message: String) : SplitFileEvent
}

@HiltViewModel
class SplitFileViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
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
                val initialRanges = if (prepared.pageCount >= 2) {
                    val half = prepared.pageCount / 2
                    listOf(
                        SplitFileRange(1, 1, half),
                        SplitFileRange(2, half + 1, prepared.pageCount),
                    )
                } else {
                    listOf(SplitFileRange(1, 1, 1))
                }

                _uiState.update { state ->
                    state.copy(
                        sourceFile = prepared,
                        pages = prepared.pages,
                        numFilesInput = initialRanges.size.toString(),
                        ranges = initialRanges,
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
        _uiState.update {
            it.copy(
                sourceFile = null,
                step = SplitDocStep.UPLOAD,
                pages = emptyList(),
                ranges = emptyList(),
                numFilesInput = "",
                selectedPageIds = emptySet(),
                isSelectionMode = false,
                splitOutputs = emptyList(),
            )
        }
    }

    fun onContinueClick() {
        if (_uiState.value.sourceFile != null) {
            _uiState.update { it.copy(step = SplitDocStep.SETTINGS) }
        }
    }

    fun onNumFilesChanged(input: String) {
        val filtered = input.filter { it.isDigit() }
        val count = filtered.toIntOrNull()
        val totalPages = _uiState.value.sourceFile?.pageCount ?: 1

        val newRanges = if (count != null && count > 0) {
            val clampedCount = count.coerceAtMost(30)
            val currentRanges = _uiState.value.ranges
            val pagesPerFile = (totalPages + clampedCount - 1) / clampedCount

            (1..clampedCount).map { i ->
                val existing = currentRanges.getOrNull(i - 1)
                if (existing != null && existing.fromPage != null && existing.toPage != null) {
                    existing.copy(fileIndex = i)
                } else {
                    val from = ((i - 1) * pagesPerFile + 1).coerceAtMost(totalPages)
                    val to = (i * pagesPerFile).coerceAtMost(totalPages)
                    SplitFileRange(fileIndex = i, fromPage = from, toPage = to)
                }
            }
        } else {
            emptyList()
        }

        _uiState.update {
            it.copy(
                numFilesInput = filtered,
                ranges = newRanges,
            )
        }
    }

    fun onRangeFromChanged(index: Int, fromStr: String) {
        val fromInt = fromStr.filter { it.isDigit() }.toIntOrNull()
        _uiState.update { state ->
            val updated = state.ranges.toMutableList()
            if (index in updated.indices) {
                val current = updated[index]
                updated[index] = current.copy(fromPage = fromInt)
            }
            state.copy(ranges = updated)
        }
    }

    fun onRangeToChanged(index: Int, toStr: String) {
        val toInt = toStr.filter { it.isDigit() }.toIntOrNull()
        _uiState.update { state ->
            val updated = state.ranges.toMutableList()
            if (index in updated.indices) {
                val current = updated[index]
                updated[index] = current.copy(toPage = toInt)
            }
            state.copy(ranges = updated)
        }
    }

    fun toggleCustomizeExpanded() {
        _uiState.update { it.copy(isCustomizeExpanded = !it.isCustomizeExpanded) }
    }

    fun enterSelectionMode(pageId: String) {
        _uiState.update {
            it.copy(
                isSelectionMode = true,
                selectedPageIds = setOf(pageId),
            )
        }
    }

    fun exitSelectionMode() {
        _uiState.update {
            it.copy(
                isSelectionMode = false,
                selectedPageIds = emptySet(),
            )
        }
    }

    fun onPageClick(page: SplitPageItem) {
        if (_uiState.value.isSelectionMode) {
            _uiState.update { state ->
                val updated = state.selectedPageIds.toMutableSet()
                if (page.id in updated) {
                    updated.remove(page.id)
                } else {
                    updated.add(page.id)
                }
                state.copy(selectedPageIds = updated)
            }
        } else {
            _uiState.update { it.copy(previewingPage = page) }
        }
    }

    fun dismissPreviewDialog() {
        _uiState.update { it.copy(previewingPage = null) }
    }

    fun swapPages(fromIndex: Int, toIndex: Int) {
        _uiState.update { state ->
            val list = state.pages.toMutableList()
            if (fromIndex in list.indices && toIndex in list.indices && fromIndex != toIndex) {
                val item = list.removeAt(fromIndex)
                list.add(toIndex, item)
            }
            state.copy(pages = list)
        }
    }

    fun startSplit() {
        val src = _uiState.value.sourceFile ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(step = SplitDocStep.SPLITTING, isLoading = true, error = null) }
            try {
                val state = _uiState.value
                val outputs = if (state.ranges.isNotEmpty()) {
                    pdfSplitManager.splitByRanges(src, state.ranges, state.pages)
                } else {
                    val selectedList = state.pages.filter { it.id in state.selectedPageIds }
                    pdfSplitManager.splitBySelectedPages(src, selectedList)
                }

                // Save each split document to app Room DB with AI categorization
                outputs.forEachIndexed { i, outItem ->
                    pdfSplitManager.saveSplitDocumentToApp(outItem, src.fileName, i + 1)
                }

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
        viewModelScope.launch {
            try {
                val exportedList = pdfSplitManager.downloadAllSplitFiles(outputs, src.fileName)
                _uiState.update {
                    it.copy(
                        step = SplitDocStep.COMPLETE,
                        lastExportedUri = exportedList.firstOrNull()?.uri,
                    )
                }
            } catch (_: Exception) {
                _events.emit(SplitFileEvent.ShowSnackbar("Download failed"))
            }
        }
    }

    fun openFile() {
        val uri = _uiState.value.lastExportedUri ?: return
        viewModelScope.launch {
            _events.emit(SplitFileEvent.OpenFile(uri, "application/pdf"))
        }
    }

    fun reset() {
        _uiState.update { SplitFileUiState() }
    }
}
