package com.kagzio.doc.presentation.aitools

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonObject
import com.kagzio.doc.data.auth.AuthApi
import com.kagzio.doc.data.file.DocumentCsvExporter
import com.kagzio.doc.domain.model.AnalysisInput
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.presentation.chat.DocumentChatSessionHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

data class SignatureFileItem(
    val uri: Uri,
    val fileName: String,
    val fileSizeBytes: Long,
    val formatBadge: String,
)

data class SignatureSection(
    val heading: String,
    val items: List<String>,
)

data class SignatureTable(
    val title: String,
    val columns: List<String>,
    val rows: List<List<String>>,
)

data class SignatureComparisonResult(
    val title: String,
    val summary: String,
    val sections: List<SignatureSection>,
    val tables: List<SignatureTable>,
    val truncated: Boolean = false,
) {
    fun toPlainTextReport(): String = buildString {
        appendLine(title.ifBlank { "Signature Comparison" })
        appendLine()
        if (summary.isNotBlank()) {
            appendLine(summary)
            appendLine()
        }
        sections.forEach { section ->
            if (section.heading.isNotBlank()) appendLine(section.heading)
            section.items.forEach { item -> appendLine("- $item") }
            appendLine()
        }
        tables.forEach { table ->
            if (table.title.isNotBlank()) appendLine(table.title)
            if (table.columns.isNotEmpty()) appendLine(table.columns.joinToString(" | "))
            table.rows.forEach { row -> appendLine(row.joinToString(" | ")) }
            appendLine()
        }
    }.trim()
}

data class SignatureComparisonUiState(
    val files: List<SignatureFileItem> = emptyList(),
    val selectedLanguage: String? = null,
    val isProcessing: Boolean = false,
    val stageLabel: String = "",
    val progressPct: Int = 0,
    val result: SignatureComparisonResult? = null,
    val error: String? = null,
)

sealed interface SignatureComparisonEvent {
    data class Completed(val bytesProcessed: Long) : SignatureComparisonEvent
    data class Downloaded(val file: ExportedFile) : SignatureComparisonEvent
    data class ShareReady(val file: ExportedFile) : SignatureComparisonEvent
    data class Failed(val message: String) : SignatureComparisonEvent
}

@HiltViewModel
class SignatureComparisonViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: AuthApi,
    private val txtExporter: DocumentCsvExporter,
    private val chatSessionHolder: DocumentChatSessionHolder,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SignatureComparisonUiState())
    val uiState: StateFlow<SignatureComparisonUiState> = _uiState.asStateFlow()

    private val _events = Channel<SignatureComparisonEvent>(Channel.BUFFERED)
    val events: Flow<SignatureComparisonEvent> = _events.receiveAsFlow()

    fun addFiles(uris: List<Uri>) {
        if (_uiState.value.isProcessing || uris.isEmpty()) return
        viewModelScope.launch {
            val resolved = withContext(Dispatchers.IO) {
                uris.mapNotNull { inspectUri(it) }
            }
            if (resolved.isEmpty()) return@launch
            _uiState.update { state ->
                val merged = (state.files + resolved)
                    .distinctBy { it.uri }
                    .take(MAX_FILES)
                val errorMsg = if (state.files.size + resolved.size > MAX_FILES) {
                    "Maximum 4 signature images allowed."
                } else {
                    null
                }
                state.copy(files = merged, error = errorMsg)
            }
        }
    }

    fun removeFile(uri: Uri) {
        if (_uiState.value.isProcessing) return
        _uiState.update { state ->
            state.copy(files = state.files.filterNot { it.uri == uri }, error = null)
        }
    }

    fun selectLanguage(language: String?) {
        _uiState.update { it.copy(selectedLanguage = language) }
    }

    fun reset() {
        if (_uiState.value.isProcessing) return
        _uiState.value = SignatureComparisonUiState()
    }

    fun compareSignatures() {
        val currentFiles = _uiState.value.files
        if (currentFiles.size < MIN_FILES) {
            _uiState.update { it.copy(error = "Please select at least 2 signature images.") }
            return
        }
        if (currentFiles.size > MAX_FILES) {
            _uiState.update { it.copy(error = "Please select at most 4 signature images.") }
            return
        }
        if (_uiState.value.isProcessing) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    stageLabel = "Uploading signatures…",
                    progressPct = 5,
                    error = null,
                    result = null,
                )
            }

            val tempFiles = mutableListOf<File>()
            try {
                val (parts, totalBytes) = withContext(Dispatchers.IO) {
                    var bytes = 0L
                    val builtParts = currentFiles.mapIndexed { idx, item ->
                        val ext = item.fileName.substringAfterLast('.', "jpg").lowercase()
                            .takeIf { it in setOf("jpg", "jpeg", "png", "webp") } ?: "jpg"
                        val tmp = File(context.cacheDir, "sig_${System.currentTimeMillis()}_$idx.$ext")
                        context.contentResolver.openInputStream(item.uri)?.use { input ->
                            tmp.outputStream().use { out -> input.copyTo(out) }
                        } ?: error("Could not read ${item.fileName}")
                        tempFiles += tmp
                        bytes += tmp.length()
                        val mime = when (ext) {
                            "png" -> "image/png"
                            "webp" -> "image/webp"
                            else -> "image/jpeg"
                        }
                        MultipartBody.Part.createFormData(
                            "files",
                            item.fileName,
                            tmp.asRequestBody(mime.toMediaType()),
                        )
                    }
                    builtParts to bytes
                }

                val optionsJson = JSONObject().apply {
                    _uiState.value.selectedLanguage?.let { put("language", it) }
                }.toString()
                val optionsBody = optionsJson.toRequestBody("application/json".toMediaType())

                val submitResp = api.submitAiSignature(parts, optionsBody)
                if (!submitResp.isSuccessful) {
                    val errText = parseErrorMessage(submitResp.errorBody()?.string())
                        ?: "Signature comparison request failed (HTTP ${submitResp.code()})"
                    throw IllegalStateException(errText)
                }

                val submitBody = submitResp.body() ?: error("Empty response from server")
                val jobId = submitBody.get("id")?.asString
                    ?: error("Missing job ID in server response")

                val completedData = pollJobUntilDone(jobId)
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        stageLabel = "",
                        progressPct = 100,
                        result = completedData,
                        error = null,
                    )
                }
                _events.send(SignatureComparisonEvent.Completed(totalBytes))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        stageLabel = "",
                        progressPct = 0,
                        error = e.message ?: "Signature comparison failed.",
                    )
                }
            } finally {
                withContext(Dispatchers.IO) {
                    tempFiles.forEach { runCatching { it.delete() } }
                }
            }
        }
    }

    private suspend fun pollJobUntilDone(jobId: String): SignatureComparisonResult {
        repeat(MAX_POLL_ATTEMPTS) { attempt ->
            val waitSeconds = if (attempt == 0) null else 20
            val resp = api.getJob(jobId, wait = waitSeconds)
            if (!resp.isSuccessful) {
                val errText = parseErrorMessage(resp.errorBody()?.string())
                    ?: "Could not retrieve job status (HTTP ${resp.code()})"
                throw IllegalStateException(errText)
            }
            val body = resp.body() ?: error("Empty job status response")
            val status = body.get("status")?.asString.orEmpty()

            val progressObj = body.get("progress")?.takeIf { it.isJsonObject }?.asJsonObject
            val pct = progressObj?.get("pct")?.takeIf { it.isJsonPrimitive }?.asInt
                ?: _uiState.value.progressPct
            val stage = progressObj?.get("stage")?.takeIf { it.isJsonPrimitive }?.asString
            val stageText = when (stage) {
                "reading" -> "Reading signatures…"
                "analyzing" -> "Analyzing signatures…"
                else -> if (status == "queued") "Queued for analysis…" else "Processing…"
            }
            _uiState.update { it.copy(stageLabel = stageText, progressPct = pct) }

            when (status) {
                "done" -> {
                    val data = body.getAsJsonObject("result")?.getAsJsonObject("data")
                        ?: error("Missing comparison data in completed job")
                    return parseComparisonResult(data)
                }
                "failed" -> {
                    val errMsg = body.get("error")
                        ?.takeIf { it.isJsonObject }
                        ?.asJsonObject
                        ?.get("message")
                        ?.asString
                        ?: "Signature comparison failed."
                    throw IllegalStateException(errMsg)
                }
            }
            delay(500L)
        }
        throw IllegalStateException("Signature comparison timed out. Please try again.")
    }

    fun exportReport(target: ExportTarget) {
        val result = _uiState.value.result ?: return
        val title = result.title.ifBlank { "Signature_Comparison" }
        val report = result.toPlainTextReport()
        viewModelScope.launch {
            try {
                val exported = txtExporter.exportTxt(title, report, target)
                when (target) {
                    ExportTarget.Downloads -> _events.send(SignatureComparisonEvent.Downloaded(exported))
                    ExportTarget.Share -> _events.send(SignatureComparisonEvent.ShareReady(exported))
                }
            } catch (e: Exception) {
                _events.send(SignatureComparisonEvent.Failed(e.message ?: "Could not export report."))
            }
        }
    }

    fun prepareAiChat(): Boolean {
        val result = _uiState.value.result ?: return false
        val report = result.toPlainTextReport()
        if (report.isBlank()) return false
        val key = "sig:${result.title}:${report.hashCode()}"
        chatSessionHolder.attachDocument(
            sessionKey = key,
            documentTitle = result.title.ifBlank { "Signature Comparison" },
            input = AnalysisInput.Text(report),
        )
        return true
    }

    private fun parseComparisonResult(data: JsonObject): SignatureComparisonResult {
        val title = data.get("title")?.takeIf { it.isJsonPrimitive }?.asString?.trim()
            .orEmpty().ifBlank { "Signature Comparison" }
        val summary = data.get("summary")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
        val truncated = data.get("truncated")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false

        val sections = buildList {
            val arr = data.get("sections")?.takeIf { it.isJsonArray }?.asJsonArray
            arr?.forEach { elem ->
                val obj = elem.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                val heading = obj.get("heading")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
                val items = obj.get("items")?.takeIf { it.isJsonArray }?.asJsonArray
                    ?.mapNotNull { it.takeIf { p -> p.isJsonPrimitive }?.asString?.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?: emptyList()
                if (heading.isNotEmpty() || items.isNotEmpty()) {
                    add(SignatureSection(heading = heading, items = items))
                }
            }
        }

        val tables = buildList {
            val arr = data.get("tables")?.takeIf { it.isJsonArray }?.asJsonArray
            arr?.forEachIndexed { idx, elem ->
                val obj = elem.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEachIndexed
                val tableTitle = obj.get("title")?.takeIf { it.isJsonPrimitive }?.asString?.trim()
                    .orEmpty().ifBlank { "Comparison Table ${idx + 1}" }
                val columns = obj.get("columns")?.takeIf { it.isJsonArray }?.asJsonArray
                    ?.map { it.takeIf { p -> p.isJsonPrimitive }?.asString?.trim().orEmpty() }
                    ?: emptyList()
                val rows = obj.get("rows")?.takeIf { it.isJsonArray }?.asJsonArray
                    ?.mapNotNull { rowElem ->
                        rowElem.takeIf { it.isJsonArray }?.asJsonArray?.map { cell ->
                            cell.takeIf { p -> p.isJsonPrimitive }?.asString?.trim().orEmpty()
                        }
                    } ?: emptyList()
                if (columns.isNotEmpty() || rows.isNotEmpty()) {
                    add(SignatureTable(title = tableTitle, columns = columns, rows = rows))
                }
            }
        }

        return SignatureComparisonResult(
            title = title,
            summary = summary,
            sections = sections,
            tables = tables,
            truncated = truncated,
        )
    }

    private fun parseErrorMessage(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val json = JSONObject(raw)
            json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun inspectUri(uri: Uri): SignatureFileItem? {
        var name = "signature.jpg"
        var size = 0L
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx).orEmpty().ifBlank { name }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
        val ext = name.substringAfterLast('.', "JPG").uppercase().take(4)
        return SignatureFileItem(
            uri = uri,
            fileName = name,
            fileSizeBytes = size,
            formatBadge = ext,
        )
    }

    companion object {
        const val MIN_FILES = 2
        const val MAX_FILES = 4
        private const val MAX_POLL_ATTEMPTS = 24

        val SUPPORTED_LANGUAGES = listOf(
            "English", "Hindi", "Marathi", "Gujarati", "Punjabi", "Bengali",
            "Assamese", "Odia", "Tamil", "Telugu", "Kannada", "Malayalam",
            "Urdu", "Nepali", "Spanish", "French", "German", "Arabic",
            "Portuguese", "Russian", "Japanese", "Chinese",
        )
    }
}
