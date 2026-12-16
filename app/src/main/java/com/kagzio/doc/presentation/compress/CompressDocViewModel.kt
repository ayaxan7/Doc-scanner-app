package com.kagzio.doc.presentation.compress

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.data.file.PdfCompressManager
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.model.MergePdfFile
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

enum class CompressDocStep {
    UPLOAD,
    READY,
    COMPRESSING,
    PREVIEW,
    COMPLETE,
}

enum class CompressPreset(val label: String, val percentage: Int) {
    LOW("Low", 50),
    MEDIUM("Medium", 75),
    HIGH("High", 85),
}

data class CompressDocUiState(
    val step: CompressDocStep = CompressDocStep.UPLOAD,
    val file: MergePdfFile? = null,
    val qualityPercentage: Int = 75,
    val selectedPreset: CompressPreset? = CompressPreset.MEDIUM,
    val isLoading: Boolean = false,
    val error: String? = null,
    val compressedOutputPath: String? = null,
    val compressedFileSize: Long = 0L,
    val exportedFile: ExportedFile? = null,
) {
    val estimatedCompressedSize: Long
        get() {
            val org = file?.fileSizeBytes ?: return 0L
            // Estimate based on selected percentage
            val ratio = (qualityPercentage / 100f).coerceIn(0.2f, 0.95f)
            return (org * ratio).toLong().coerceAtLeast(1024L)
        }
}

sealed interface CompressDocEvent {
    data class OpenFile(val uri: String, val mimeType: String) : CompressDocEvent
    data class ShowError(val message: String) : CompressDocEvent
}

@HiltViewModel
class CompressDocViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val pdfCompressManager: PdfCompressManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CompressDocUiState())
    val uiState: StateFlow<CompressDocUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<CompressDocEvent>()
    val events: SharedFlow<CompressDocEvent> = _events.asSharedFlow()

    fun setPdfFile(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val prepared = pdfCompressManager.prepareCompressFile(uri)
                _uiState.update { state ->
                    state.copy(
                        file = prepared,
                        step = CompressDocStep.READY,
                        isLoading = false,
                    )
                }
            } catch (e: Exception) {
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "Failed to open file"
                _uiState.update { it.copy(isLoading = false, error = msg) }
                _events.emit(CompressDocEvent.ShowError(msg))
            }
        }
    }

    fun removeFile() {
        _uiState.update {
            it.copy(
                file = null,
                step = CompressDocStep.UPLOAD,
                compressedOutputPath = null,
                compressedFileSize = 0L,
                exportedFile = null,
            )
        }
    }

    fun selectPreset(preset: CompressPreset) {
        _uiState.update {
            it.copy(
                qualityPercentage = preset.percentage,
                selectedPreset = preset,
            )
        }
    }

    fun setQualityPercentage(percentage: Int) {
        val clamped = percentage.coerceIn(10, 100)
        val matchingPreset = CompressPreset.entries.firstOrNull { it.percentage == clamped }
        _uiState.update {
            it.copy(
                qualityPercentage = clamped,
                selectedPreset = matchingPreset,
            )
        }
    }

    fun startCompress() {
        val currentFile = _uiState.value.file ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(step = CompressDocStep.COMPRESSING, isLoading = true, error = null) }
            try {
                val state = _uiState.value
                val outputDir = File(appContext.cacheDir, "compress_output").apply { mkdirs() }
                val outputFile = pdfCompressManager.compressAnyFile(
                    file = currentFile,
                    qualityPercent = state.qualityPercentage,
                    outputDir = outputDir,
                    targetSizeBytes = state.estimatedCompressedSize,
                )

                // Save to app Room DB with AI analysis & folder categorization
                pdfCompressManager.saveCompressedDocumentToApp(outputFile, currentFile.fileName)

                _uiState.update {
                    it.copy(
                        step = CompressDocStep.PREVIEW,
                        isLoading = false,
                        compressedOutputPath = outputFile.absolutePath,
                        compressedFileSize = outputFile.length(),
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        step = CompressDocStep.READY,
                        isLoading = false,
                        error = "Compression failed: ${e.message}",
                    )
                }
            }
        }
    }

    fun downloadCompressedFile() {
        val currentFile = _uiState.value.file ?: return
        val outputPath = _uiState.value.compressedOutputPath ?: return
        viewModelScope.launch {
            try {
                val exported = pdfCompressManager.downloadCompressedPdf(File(outputPath), currentFile.fileName)
                _uiState.update {
                    it.copy(step = CompressDocStep.COMPLETE, exportedFile = exported)
                }
            } catch (e: Exception) {
                _events.emit(CompressDocEvent.ShowError("Download failed"))
            }
        }
    }

    fun openFile() {
        val exported = _uiState.value.exportedFile ?: return
        val ext = (_uiState.value.compressedOutputPath ?: exported.fileName).substringAfterLast('.', "pdf").lowercase()
        val mime = when (ext) {
            "pdf" -> "application/pdf"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "doc" -> "application/msword"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "zip" -> "application/zip"
            else -> "*/*"
        }
        _uiState.update { it.copy(step = CompressDocStep.PREVIEW) }
        viewModelScope.launch {
            _events.emit(CompressDocEvent.OpenFile(exported.uri, mime))
        }
    }

    fun reset() {
        _uiState.update { CompressDocUiState() }
    }
}
