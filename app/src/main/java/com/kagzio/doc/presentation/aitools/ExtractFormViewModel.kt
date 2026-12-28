package com.kagzio.doc.presentation.aitools

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.data.file.AiExtractionFileHelper
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.repository.AiExtractionRepository
import com.kagzio.doc.domain.repository.FormField
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExtractFormUiState(
    val selectedUri: Uri? = null,
    val selectedFileName: String? = null,
    val selectedFileSizeBytes: Long = 0L,
    val formatBadge: String = "FILE",
    val isProcessing: Boolean = false,
    val statusLabel: String = "",
    val hasCompleted: Boolean = false,
    val hasForm: Boolean = false,
    val fields: List<FormField> = emptyList(),
    val generatedPdfFile: File? = null,
    val error: String? = null,
) {
    val formattedText: String
        get() = fields.joinToString("\n") { "${it.label}: ${it.value.ifBlank { "—" }}" }
}

sealed interface ExtractFormEvent {
    data class Completed(val bytesProcessed: Long) : ExtractFormEvent
    data class Downloaded(val file: ExportedFile) : ExtractFormEvent
    data class ShareReady(val file: ExportedFile) : ExtractFormEvent
    data class Failed(val message: String) : ExtractFormEvent
}

@HiltViewModel
class ExtractFormViewModel @Inject constructor(
    private val fileHelper: AiExtractionFileHelper,
    private val extractionRepository: AiExtractionRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExtractFormUiState())
    val uiState: StateFlow<ExtractFormUiState> = _uiState.asStateFlow()

    private val _events = Channel<ExtractFormEvent>(Channel.BUFFERED)
    val events: Flow<ExtractFormEvent> = _events.receiveAsFlow()

    fun selectUri(uri: Uri) {
        if (_uiState.value.isProcessing) return
        viewModelScope.launch {
            val meta = fileHelper.inspectUri(uri)
            _uiState.value = ExtractFormUiState(
                selectedUri = uri,
                selectedFileName = meta.displayName,
                selectedFileSizeBytes = meta.bytesSize,
                formatBadge = meta.formatBadge,
            )
        }
    }

    fun removeFile() {
        if (_uiState.value.isProcessing) return
        _uiState.value = ExtractFormUiState()
    }

    fun startExtraction() {
        val uri = _uiState.value.selectedUri ?: return
        if (_uiState.value.isProcessing) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    statusLabel = "Reading document…",
                    error = null,
                )
            }
            try {
                val loaded = fileHelper.loadUri(uri)
                _uiState.update {
                    it.copy(
                        selectedFileName = loaded.displayName,
                        selectedFileSizeBytes = loaded.bytesSize,
                        statusLabel = "Extracting form fields…",
                    )
                }
                val result = extractionRepository.extractForm(loaded.input)
                val pdfFile = if (result.hasForm && result.fields.isNotEmpty()) {
                    _uiState.update { it.copy(statusLabel = "Building PDF…") }
                    fileHelper.generateFormPdf(loaded.displayName, result.fields)
                } else {
                    null
                }
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        statusLabel = "",
                        hasCompleted = true,
                        hasForm = result.hasForm && result.fields.isNotEmpty(),
                        fields = result.fields,
                        generatedPdfFile = pdfFile,
                        error = null,
                    )
                }
                _events.send(ExtractFormEvent.Completed(loaded.bytesSize))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        statusLabel = "",
                        error = e.message ?: "Could not extract form fields.",
                    )
                }
            }
        }
    }

    fun exportPdf(target: ExportTarget) {
        val pdfFile = _uiState.value.generatedPdfFile ?: return
        viewModelScope.launch {
            try {
                val exported = fileHelper.exportCachedFile(pdfFile, "application/pdf", target)
                when (target) {
                    ExportTarget.Downloads -> _events.send(ExtractFormEvent.Downloaded(exported))
                    ExportTarget.Share -> _events.send(ExtractFormEvent.ShareReady(exported))
                }
            } catch (e: Exception) {
                _events.send(ExtractFormEvent.Failed(e.message ?: "Could not export PDF."))
            }
        }
    }
}
