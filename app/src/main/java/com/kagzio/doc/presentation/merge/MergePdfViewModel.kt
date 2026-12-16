package com.kagzio.doc.presentation.merge

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.data.file.FileFormatSupport
import com.kagzio.doc.data.file.PdfMergeManager
import com.kagzio.doc.data.file.ToolFileFamily
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.model.MergePdfFile
import com.kagzio.doc.domain.model.MergePdfPage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MergePdfStep { UPLOAD, ORDER, MERGING, PREVIEW, COMPLETE }

data class MergePdfUiState(
    val outputQuality: com.kagzio.doc.domain.model.MergeOutputQuality = com.kagzio.doc.domain.model.MergeOutputQuality.MEDIUM,
    val step: MergePdfStep = MergePdfStep.UPLOAD,
    val files: List<MergePdfFile> = emptyList(),
    val pages: List<MergePdfPage> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val mergedOutputPath: String? = null,
    val mergedFileSize: Long = 0L,
    val mergedPageCount: Int = 0,
    val exportedFile: ExportedFile? = null,
    val previewBitmap: Bitmap? = null,
    val previewHtmlPath: String? = null,
    val lockedFamily: ToolFileFamily? = null,
)

sealed interface MergePdfEvent {
    data class OpenFile(val uri: String, val mimeType: String) : MergePdfEvent
    data class ShowError(val message: String) : MergePdfEvent
}

@HiltViewModel
class MergePdfViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val pdfMergeManager: PdfMergeManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MergePdfUiState())
    val uiState: StateFlow<MergePdfUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<MergePdfEvent>()
    val events: SharedFlow<MergePdfEvent> = _events.asSharedFlow()

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }

    fun addPdfFiles(uris: List<Uri>) {
        if (uris.isEmpty() || _uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                var expectedFamily = _uiState.value.lockedFamily
                    ?: _uiState.value.files.firstOrNull()?.let { FileFormatSupport.detectFamily(it.fileName) }
                val newFiles = mutableListOf<MergePdfFile>()
                for (uri in uris) {
                    val prepared = pdfMergeManager.prepareMergeFile(uri, expectedFamily)
                    if (expectedFamily == null) {
                        expectedFamily = FileFormatSupport.detectFamily(prepared.fileName)
                    }
                    newFiles.add(prepared)
                }
                val isOrderStep = _uiState.value.step == MergePdfStep.ORDER
                val newPages = if (isOrderStep) {
                    newFiles.flatMap { pdfMergeManager.renderPageThumbnails(it) }
                } else emptyList()

                _uiState.update { state ->
                    state.copy(
                        files = state.files + newFiles,
                        pages = if (isOrderStep) state.pages + newPages else state.pages,
                        lockedFamily = expectedFamily,
                        isLoading = false,
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                _uiState.update { it.copy(isLoading = false) }
                throw e
            } catch (e: Exception) {
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "Unable to open selected file(s)."
                _uiState.update { it.copy(isLoading = false, error = msg) }
                _events.emit(MergePdfEvent.ShowError(msg))
            }
        }
    }

    fun removeFile(fileId: String) {
        if (_uiState.value.isLoading) return
        _uiState.update { state ->
            val remainingFiles = state.files.filter { it.id != fileId }
            val remainingPages = state.pages.filter { it.fileId != fileId }
            val nextStep = if (remainingFiles.size < 2 && state.step == MergePdfStep.ORDER) {
                MergePdfStep.UPLOAD
            } else {
                state.step
            }
            state.copy(
                files = remainingFiles,
                pages = remainingPages,
                step = nextStep,
                lockedFamily = if (remainingFiles.isEmpty()) null else state.lockedFamily,
            )
        }
    }

    fun onContinue() {
        val files = _uiState.value.files
        if (files.size < 2 || _uiState.value.isLoading || _uiState.value.step != MergePdfStep.UPLOAD) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val allPages = mutableListOf<MergePdfPage>()
                for (file in files) {
                    val pages = pdfMergeManager.renderPageThumbnails(file)
                    allPages.addAll(pages)
                }
                _uiState.update { state ->
                    state.copy(
                        step = MergePdfStep.ORDER,
                        pages = allPages,
                        isLoading = false,
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                _uiState.update { it.copy(isLoading = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = "Unable to load page previews. Please retry, or remove any damaged or password-protected file.") }
            }
        }
    }

    fun swapPages(fromIndex: Int, toIndex: Int) {
        _uiState.update { state ->
            val mutable = state.pages.toMutableList()
            if (fromIndex in mutable.indices && toIndex in mutable.indices) {
                val temp = mutable[fromIndex]
                mutable[fromIndex] = mutable[toIndex]
                mutable[toIndex] = temp
            }
            state.copy(pages = mutable)
        }
    }

    fun onPageTapped(page: MergePdfPage) {
        viewModelScope.launch {
            val file = _uiState.value.files.firstOrNull { it.id == page.fileId } ?: return@launch
            try {
                val bitmap = pdfMergeManager.renderLargePreview(page, file)
                _uiState.update { it.copy(previewBitmap = bitmap) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Unable to preview this page. Please try again or remove the affected file.") }
            }
        }
    }

    fun dismissPreview() {
        _uiState.update { state ->
            state.previewBitmap?.recycle()
            state.copy(previewBitmap = null, previewHtmlPath = null)
        }
    }

    fun startMerge() {
        if (_uiState.value.isLoading || _uiState.value.step != MergePdfStep.ORDER || _uiState.value.pages.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(step = MergePdfStep.MERGING, isLoading = true, error = null) }
            try {
                val state = _uiState.value
                val outputDir = File(appContext.cacheDir, "merge_output").apply { mkdirs() }
                val outputFile = pdfMergeManager.mergeAnyFiles(
                    files = state.files,
                    pages = state.pages,
                    outputDir = outputDir,
                    quality = state.outputQuality,
                )

                // Save to Room DB with AI analysis
                pdfMergeManager.saveMergedDocumentToApp(outputFile, state.pages)

                _uiState.update {
                    it.copy(
                        step = MergePdfStep.PREVIEW,
                        isLoading = false,
                        mergedOutputPath = outputFile.absolutePath,
                        mergedFileSize = outputFile.length(),
                        mergedPageCount = state.pages.size,
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                _uiState.update { it.copy(isLoading = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(step = MergePdfStep.ORDER, isLoading = false, error = "Merge failed: ${e.message}")
                }
            }
        }
    }

    fun downloadMergedFile() {
        val outputPath = _uiState.value.mergedOutputPath ?: return
        viewModelScope.launch {
            try {
                val exported = pdfMergeManager.downloadMergedPdf(File(outputPath))
                _uiState.update {
                    it.copy(step = MergePdfStep.COMPLETE, exportedFile = exported)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                _uiState.update { it.copy(isLoading = false) }
                throw e
            } catch (e: Exception) {
                _events.emit(MergePdfEvent.ShowError("Download failed"))
            }
        }
    }

    fun openFile() {
        val exported = _uiState.value.exportedFile ?: return
        val ext = (_uiState.value.mergedOutputPath ?: exported.fileName).substringAfterLast('.', "pdf").lowercase()
        val mime = when (ext) {
            "pdf" -> "application/pdf"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "txt" -> "text/plain"
            "csv" -> "text/csv"
            else -> "*/*"
        }
        _uiState.update { it.copy(step = MergePdfStep.PREVIEW) }
        viewModelScope.launch {
            _events.emit(MergePdfEvent.OpenFile(exported.uri, mime))
        }
    }

    fun reset() {
        _uiState.update { MergePdfUiState() }
    }

    fun setOutputQuality(quality: com.kagzio.doc.domain.model.MergeOutputQuality) {
        _uiState.update { if (it.isLoading) it else it.copy(outputQuality = quality) }
    }
}
