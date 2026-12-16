package com.kagzio.doc.presentation.convert

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.data.file.ConvertFormat
import com.kagzio.doc.data.file.ConvertQuality
import com.kagzio.doc.data.file.ConvertSourceFile
import com.kagzio.doc.data.file.ConvertedFileResult
import com.kagzio.doc.data.file.FileConvertManager
import com.kagzio.doc.domain.model.ExportedFile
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

enum class ConvertStep {
    UPLOAD,
    FILE_PICKED,
    SETTINGS,
    CONVERTING,
    PREVIEW,
    COMPLETE,
}

data class ConvertFilesUiState(
    val step: ConvertStep = ConvertStep.UPLOAD,
    val sourceFile: ConvertSourceFile? = null,
    val targetFormat: ConvertFormat = ConvertFormat.DOCX,
    val quality: ConvertQuality = ConvertQuality.BALANCE,
    val isLoading: Boolean = false,
    val error: String? = null,
    val conversionResult: ConvertedFileResult? = null,
    val exportedFile: ExportedFile? = null,
) {
    /**
     * Formats available in dropdown based on input format.
     */
    val availableTargetFormats: List<ConvertFormat>
        get() = when (sourceFile?.detectedFormat) {
            ConvertFormat.PDF -> listOf(
                ConvertFormat.DOCX,
                ConvertFormat.JPEG,
                ConvertFormat.PNG,
                ConvertFormat.JPG,
                ConvertFormat.TXT,
            )
            ConvertFormat.DOC, ConvertFormat.DOCX, ConvertFormat.WORD -> listOf(
                ConvertFormat.PDF,
                ConvertFormat.JPEG,
                ConvertFormat.PNG,
                ConvertFormat.JPG,
                ConvertFormat.TXT,
            )
            ConvertFormat.JPEG, ConvertFormat.JPG, ConvertFormat.PNG, ConvertFormat.WEBP -> listOf(
                ConvertFormat.PDF,
                ConvertFormat.DOCX,
                ConvertFormat.PNG,
                ConvertFormat.JPG,
            )
            ConvertFormat.TXT, ConvertFormat.CSV -> listOf(
                ConvertFormat.PDF,
                ConvertFormat.DOCX,
                ConvertFormat.JPEG,
                ConvertFormat.PNG,
                ConvertFormat.TXT,
                ConvertFormat.CSV,
            )
            else -> listOf(
                ConvertFormat.PDF,
                ConvertFormat.DOCX,
                ConvertFormat.JPEG,
                ConvertFormat.PNG,
                ConvertFormat.JPG,
                ConvertFormat.TXT,
            )
        }
}

sealed interface ConvertFilesEvent {
    data class OpenFile(val uri: String, val mimeType: String) : ConvertFilesEvent
    data class ShowError(val message: String) : ConvertFilesEvent
}

@HiltViewModel
class ConvertFilesViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val fileConvertManager: FileConvertManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConvertFilesUiState())
    val uiState: StateFlow<ConvertFilesUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ConvertFilesEvent>()
    val events: SharedFlow<ConvertFilesEvent> = _events.asSharedFlow()

    fun setSourceFile(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val prepared = fileConvertManager.prepareSourceFile(uri)
                val defaultTarget = if (prepared.detectedFormat == ConvertFormat.PDF) {
                    ConvertFormat.WORD
                } else {
                    ConvertFormat.PDF
                }
                _uiState.update { state ->
                    state.copy(
                        sourceFile = prepared,
                        targetFormat = defaultTarget,
                        step = ConvertStep.FILE_PICKED,
                        isLoading = false,
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = "Failed to open file") }
            }
        }
    }

    fun removeFile() {
        _uiState.update {
            it.copy(
                sourceFile = null,
                step = ConvertStep.UPLOAD,
                conversionResult = null,
                exportedFile = null,
            )
        }
    }

    fun onContinueClick() {
        if (_uiState.value.sourceFile != null) {
            _uiState.update { it.copy(step = ConvertStep.SETTINGS) }
        }
    }

    fun selectTargetFormat(format: ConvertFormat) {
        _uiState.update { it.copy(targetFormat = format) }
    }

    fun selectQuality(quality: ConvertQuality) {
        _uiState.update { it.copy(quality = quality) }
    }

    fun startConvert() {
        val src = _uiState.value.sourceFile ?: return
        val target = _uiState.value.targetFormat
        val quality = _uiState.value.quality

        viewModelScope.launch {
            _uiState.update { it.copy(step = ConvertStep.CONVERTING, isLoading = true, error = null) }
            try {
                val result = fileConvertManager.convertFile(
                    source = src,
                    targetFormat = target,
                    quality = quality,
                )

                // Save to Room DB with AI title & categorization
                fileConvertManager.saveConvertedDocumentToApp(result, src.fileName)

                _uiState.update {
                    it.copy(
                        step = ConvertStep.PREVIEW,
                        isLoading = false,
                        conversionResult = result,
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(
                        step = ConvertStep.SETTINGS,
                        isLoading = false,
                        error = "Conversion failed: ${e.message}",
                    )
                }
            }
        }
    }

    fun downloadConvertedFile() {
        val src = _uiState.value.sourceFile ?: return
        val result = _uiState.value.conversionResult ?: return

        viewModelScope.launch {
            try {
                val exported = fileConvertManager.downloadConvertedFile(result, src.fileName)
                _uiState.update {
                    it.copy(step = ConvertStep.COMPLETE, exportedFile = exported)
                }
            } catch (e: Exception) {
                _events.emit(ConvertFilesEvent.ShowError("Download failed"))
            }
        }
    }

    fun openFile() {
        val exported = _uiState.value.exportedFile ?: return
        val mime = _uiState.value.conversionResult?.let {
            if (it.isZip) "application/zip" else it.targetFormat.mimeType
        } ?: "application/pdf"

        _uiState.update { it.copy(step = ConvertStep.PREVIEW) }
        viewModelScope.launch {
            _events.emit(ConvertFilesEvent.OpenFile(exported.uri, mime))
        }
    }

    fun reset() {
        _uiState.update { ConvertFilesUiState() }
    }
}
