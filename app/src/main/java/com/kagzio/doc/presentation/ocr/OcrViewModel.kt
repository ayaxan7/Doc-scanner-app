package com.kagzio.doc.presentation.ocr

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonObject
import com.kagzio.doc.data.auth.AuthApi
import com.kagzio.doc.data.file.FileFormatSupport
import com.kagzio.doc.domain.repository.DocumentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import android.os.Environment
import android.provider.MediaStore
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

data class OcrLanguage(val code: String, val name: String)
data class OcrOutput(val id: String, val name: String, val extension: String)
enum class OcrOutputMode { BOTH, TEXT, PDF }
enum class OcrStep { UPLOAD, OPTIONS, PROCESSING, RESULT }
data class OcrUiState(
    val step: OcrStep = OcrStep.UPLOAD,
    val fileName: String = "",
    val filePath: String? = null,
    val languages: List<OcrLanguage> = emptyList(),
    val primary: OcrLanguage? = null,
    val secondary: OcrLanguage? = null,
    val outputMode: OcrOutputMode = OcrOutputMode.BOTH,
    val progress: Int = 0,
    val text: String = "",
    val outputs: List<OcrOutput> = emptyList(),
    val jobId: String? = null,
    val error: String? = null,
    val isLoading: Boolean = false,
)

@HiltViewModel
class OcrViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: AuthApi,
    private val documentRepository: DocumentRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(OcrUiState())
    val state: StateFlow<OcrUiState> = _state.asStateFlow()

    init { loadLanguages() }

    private fun loadLanguages() = viewModelScope.launch {
        runCatching {
            val json = api.ocrLanguages().body() ?: return@runCatching
            val list = json.getAsJsonArray("languages").map { it.asJsonObject }.map { OcrLanguage(it["code"].asString, it["name"].asString) }
            _state.update { it.copy(languages = list) }
        }
    }

    fun pick(uri: Uri) = viewModelScope.launch {
        val name = context.contentResolver.query(uri, arrayOf("_display_name"), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            ?: "ocr-${System.currentTimeMillis()}"
        val file = File(context.cacheDir, "ocr-input-${UUID.randomUUID()}-${name.replace(Regex("[^A-Za-z0-9._-]"), "_")}")
        if (!FileFormatSupport.copyUriToFile(context, uri, file)) { _state.update { it.copy(error = "Unable to read this file.") }; return@launch }
        _state.update { it.copy(step = OcrStep.OPTIONS, fileName = name, filePath = file.absolutePath, error = null) }
    }

    fun primary(language: OcrLanguage) = _state.update { it.copy(primary = language, secondary = if (it.secondary?.code == language.code) null else it.secondary) }
    fun secondary(language: OcrLanguage?) = _state.update { it.copy(secondary = language) }
    fun output(mode: OcrOutputMode) = _state.update { it.copy(outputMode = mode) }

    fun run() = viewModelScope.launch {
        val s = _state.value
        val path = s.filePath ?: return@launch
        val primary = s.primary ?: run { _state.update { it.copy(error = "Select a primary language.") }; return@launch }
        _state.update { it.copy(step = OcrStep.PROCESSING, isLoading = true, error = null, progress = 0) }
        try {
            val lang = listOf(primary.code, s.secondary?.code).filterNotNull().joinToString("+")
            val options = "{\"lang\":\"$lang\",\"output\":\"${s.outputMode.name.lowercase().replace("both", "both").replace("text", "txt") }\",\"force\":true}"
            val part = MultipartBody.Part.createFormData("files", s.fileName, File(path).asRequestBody("application/octet-stream".toMediaType()))
            val submitted = api.submitOcr(part, options.toRequestBody("application/json".toMediaType()))
            if (!submitted.isSuccessful) error("OCR request failed (${submitted.code()}).")
            val id = submitted.body()?.get("id")?.asString ?: error("OCR job was not created.")
            var result: JsonObject? = null
            repeat(300) {
                delay(1000)
                val job = api.getJob(id).body() ?: return@repeat
                _state.update { it.copy(progress = job.get("progress")?.takeIf { !it.isJsonNull }?.asInt ?: it.progress) }
                if (job.get("status")?.asString == "done") { result = job.getAsJsonObject("result"); return@repeat }
                if (job.get("status")?.asString == "failed") error(job.getAsJsonObject("error")?.get("message")?.asString ?: "OCR failed.")
            }
            val r = result ?: error("OCR timed out.")
            val text = r.getAsJsonObject("data")?.get("preview")?.asString.orEmpty()
            val files = r.getAsJsonArray("files")?.map { it.asJsonObject }?.map { OcrOutput(it["id"].asString, it["name"].asString, it["name"].asString.substringAfterLast('.', "")) }.orEmpty()
            val pdf = files.firstOrNull { it.extension.equals("pdf", true) }
            if (pdf != null) {
                val response = api.downloadJobFile(id, pdf.id)
                if (response.isSuccessful) {
                    val stored = File(context.filesDir, "ocr_outputs").apply { mkdirs() }.resolve("Kagzio - ${s.fileName.substringBeforeLast('.')}-searchable.pdf")
                    response.body()?.byteStream()?.use { input -> stored.outputStream().use { output -> input.copyTo(output) } }
                    documentRepository.saveDocument(
                        title = stored.nameWithoutExtension,
                        createdAt = System.currentTimeMillis(),
                        pagePaths = emptyList(),
                        sourcePath = stored.absolutePath,
                    )
                }
            }
            _state.update { it.copy(step = OcrStep.RESULT, isLoading = false, progress = 100, text = text, outputs = files, jobId = id) }
        } catch (e: Exception) { _state.update { it.copy(step = OcrStep.OPTIONS, isLoading = false, error = e.message ?: "OCR failed.") } }
    }

    fun download(output: OcrOutput) = viewModelScope.launch {
        val s = _state.value
        val id = s.jobId ?: return@launch
        runCatching {
            val response = api.downloadJobFile(id, output.id)
            if (!response.isSuccessful) error("Download failed.")
            val resolver = context.contentResolver
            val values = android.content.ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, "Kagzio - ${output.name}")
                put(MediaStore.Downloads.MIME_TYPE, if (output.extension.equals("pdf", true)) "application/pdf" else "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("Unable to create download.")
            resolver.openOutputStream(uri)?.use { out -> response.body()?.byteStream()?.use { it.copyTo(out) } }
        }.onFailure { failure -> _state.update { it.copy(error = failure.message ?: "Download failed.") } }
    }
}
