package com.kagzio.doc.presentation.aitools

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.data.file.AiExtractionFileHelper
import com.kagzio.doc.data.file.DocumentCsvExporter
import com.kagzio.doc.data.file.DocumentXlsxExporter
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.repository.AiExtractionRepository
import com.kagzio.doc.domain.repository.ExtractedTable
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TableExportFormat { CSV, EXCEL, BOTH }

data class ExtractTableUiState(
    val selectedUri: Uri? = null,
    val selectedFileName: String? = null,
    val selectedFileSizeBytes: Long = 0L,
    val formatBadge: String = "FILE",
    val isProcessing: Boolean = false,
    val statusLabel: String = "",
    val hasCompleted: Boolean = false,
    val tables: List<ExtractedTable> = emptyList(),
    val error: String? = null,
)

sealed interface ExtractTableEvent {
    data class Completed(val bytesProcessed: Long) : ExtractTableEvent
    data class Downloaded(val file: ExportedFile) : ExtractTableEvent
    data class ShareReady(val file: ExportedFile, val mimeType: String) : ExtractTableEvent
    data class Failed(val message: String) : ExtractTableEvent
}

@HiltViewModel
class ExtractTableViewModel @Inject constructor(
    private val fileHelper: AiExtractionFileHelper,
    private val extractionRepository: AiExtractionRepository,
    private val csvExporter: DocumentCsvExporter,
    private val xlsxExporter: DocumentXlsxExporter,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExtractTableUiState())
    val uiState: StateFlow<ExtractTableUiState> = _uiState.asStateFlow()

    private val _events = Channel<ExtractTableEvent>(Channel.BUFFERED)
    val events: Flow<ExtractTableEvent> = _events.receiveAsFlow()

    fun selectUri(uri: Uri) {
        if (_uiState.value.isProcessing) return
        viewModelScope.launch {
            val meta = fileHelper.inspectUri(uri)
            _uiState.value = ExtractTableUiState(
                selectedUri = uri,
                selectedFileName = meta.displayName,
                selectedFileSizeBytes = meta.bytesSize,
                formatBadge = meta.formatBadge,
            )
        }
    }

    fun removeFile() {
        if (_uiState.value.isProcessing) return
        _uiState.value = ExtractTableUiState()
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
                        statusLabel = "Extracting tables…",
                    )
                }
                val result = extractionRepository.extractTables(loaded.input)
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        statusLabel = "",
                        hasCompleted = true,
                        tables = result.tables,
                        error = null,
                    )
                }
                _events.send(ExtractTableEvent.Completed(loaded.bytesSize))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        statusLabel = "",
                        error = e.message ?: "Could not extract tables.",
                    )
                }
            }
        }
    }

    fun exportTables(
        format: TableExportFormat,
        separateZip: Boolean,
        target: ExportTarget = ExportTarget.Downloads,
    ) {
        val tables = _uiState.value.tables
        if (tables.isEmpty()) return
        val baseTitle = _uiState.value.selectedFileName?.substringBeforeLast('.') ?: "Extracted_Tables"

        viewModelScope.launch {
            try {
                if (format == TableExportFormat.BOTH) {
                    val entries = if (separateZip && tables.size > 1) {
                        tables.flatMapIndexed { idx, table ->
                            val safeName = table.title
                                .replace(Regex("[^A-Za-z0-9 _-]"), "")
                                .trim()
                                .replace(Regex("\\s+"), "_")
                                .ifBlank { "Table_${idx + 1}" }
                            listOf(
                                "$safeName.csv" to fileHelper.tableToCsv(table).toByteArray(Charsets.UTF_8),
                                "$safeName.xlsx" to fileHelper.tablesToXlsxBytes(listOf(table)),
                            )
                        }
                    } else {
                        listOf(
                            "$baseTitle.csv" to fileHelper.tablesToCombinedCsv(tables).toByteArray(Charsets.UTF_8),
                            "$baseTitle.xlsx" to fileHelper.tablesToXlsxBytes(tables),
                        )
                    }
                    val exported = fileHelper.exportZip("${baseTitle}_Tables", entries, target)
                    emitExport(exported, "application/zip", target)
                } else if (separateZip && tables.size > 1) {
                    val entries = tables.mapIndexed { idx, table ->
                        val safeName = table.title
                            .replace(Regex("[^A-Za-z0-9 _-]"), "")
                            .trim()
                            .replace(Regex("\\s+"), "_")
                            .ifBlank { "Table_${idx + 1}" }
                        when (format) {
                            TableExportFormat.CSV -> "$safeName.csv" to fileHelper.tableToCsv(table).toByteArray(Charsets.UTF_8)
                            TableExportFormat.EXCEL -> "$safeName.xlsx" to fileHelper.tablesToXlsxBytes(listOf(table))
                            TableExportFormat.BOTH -> error("Handled above")
                        }
                    }
                    val exported = fileHelper.exportZip("${baseTitle}_Tables", entries, target)
                    emitExport(exported, "application/zip", target)
                } else {
                    when (format) {
                        TableExportFormat.CSV -> {
                            val csvText = fileHelper.tablesToCombinedCsv(tables)
                            val exported = csvExporter.exportCsv(baseTitle, csvText, target)
                            emitExport(exported, "text/csv", target)
                        }
                        TableExportFormat.EXCEL -> {
                            val xlsxBytes = fileHelper.tablesToXlsxBytes(tables)
                            val exported = xlsxExporter.exportXlsx(baseTitle, xlsxBytes, target)
                            emitExport(
                                exported,
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                target,
                            )
                        }
                        TableExportFormat.BOTH -> Unit
                    }
                }
            } catch (e: Exception) {
                _events.send(ExtractTableEvent.Failed(e.message ?: "Could not export tables."))
            }
        }
    }

    private suspend fun emitExport(file: ExportedFile, mimeType: String, target: ExportTarget) {
        when (target) {
            ExportTarget.Downloads -> _events.send(ExtractTableEvent.Downloaded(file))
            ExportTarget.Share -> _events.send(ExtractTableEvent.ShareReady(file, mimeType))
        }
    }
}
