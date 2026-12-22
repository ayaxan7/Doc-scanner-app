package com.kagzio.doc.presentation.ocr

import android.content.ContentValues
import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonObject
import com.kagzio.doc.data.auth.AuthApi
import com.kagzio.doc.data.file.FileFormatSupport
import com.kagzio.doc.domain.repository.DocumentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class OcrLanguage(val code: String, val name: String)
data class OcrOutput(val id: String, val name: String, val extension: String)
enum class OcrOutputMode { BOTH, TEXT, PDF }
enum class OcrStep { UPLOAD, OPTIONS, PROCESSING, RESULT }

data class OcrUiState(
    val step: OcrStep = OcrStep.UPLOAD,
    val fileName: String = "",
    val filePath: String? = null,
    val fileSizeBytes: Long = 0L,
    val pageCount: Int = 1,
    val languages: List<OcrLanguage> = emptyList(),
    val primary: OcrLanguage? = null,
    val secondary: OcrLanguage? = null,
    val outputMode: OcrOutputMode = OcrOutputMode.BOTH,
    val progress: Int = 0,
    val text: String = "",
    val outputs: List<OcrOutput> = emptyList(),
    val localOutputPath: String? = null,
    val jobId: String? = null,
    val error: String? = null,
    val isLoading: Boolean = false,
)

sealed interface OcrEvent {
    data class ShowMessage(val message: String) : OcrEvent
}

@HiltViewModel
class OcrViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: AuthApi,
    private val documentRepository: DocumentRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(OcrUiState())
    val state: StateFlow<OcrUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<OcrEvent>()
    val events: SharedFlow<OcrEvent> = _events.asSharedFlow()

    init {
        loadLanguages()
    }

    private fun loadLanguages() = viewModelScope.launch {
        runCatching {
            val json = api.ocrLanguages().body() ?: return@runCatching
            val list = json.getAsJsonArray("languages")
                .map { it.asJsonObject }
                .map { OcrLanguage(it["code"].asString, it["name"].asString) }
            val defaultPrimary = list.firstOrNull { it.code.equals("eng", true) } ?: list.firstOrNull()
            _state.update { it.copy(languages = list, primary = it.primary ?: defaultPrimary) }
        }
    }

    fun pick(uri: Uri) = viewModelScope.launch {
        _state.update { it.copy(isLoading = true, error = null) }
        try {
            val (name, file, pages) = withContext(Dispatchers.IO) {
                val resolvedName = queryDisplayName(uri) ?: "ocr_${System.currentTimeMillis()}"
                val safeName = resolvedName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                val dest = File(context.cacheDir, "ocr-input-${UUID.randomUUID()}-$safeName")
                if (!FileFormatSupport.copyUriToFile(context, uri, dest)) {
                    error("Unable to read this file.")
                }
                val pageCount = if (resolvedName.endsWith(".pdf", ignoreCase = true)) {
                    runCatching {
                        ParcelFileDescriptor.open(dest, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                            PdfRenderer(pfd).use { it.pageCount.coerceAtLeast(1) }
                        }
                    }.getOrDefault(1)
                } else 1
                Triple(resolvedName, dest, pageCount)
            }
            _state.update {
                it.copy(
                    step = OcrStep.OPTIONS,
                    fileName = name,
                    filePath = file.absolutePath,
                    fileSizeBytes = file.length(),
                    pageCount = pages,
                    isLoading = false,
                    error = null,
                )
            }
        } catch (e: Exception) {
            val msg = e.message ?: "Unable to open this file."
            _state.update { it.copy(isLoading = false, error = msg) }
            _events.emit(OcrEvent.ShowMessage(msg))
        }
    }

    fun removeFile() {
        _state.update {
            OcrUiState(
                languages = it.languages,
                primary = it.primary,
            )
        }
    }

    fun primary(language: OcrLanguage) = _state.update {
        it.copy(primary = language, secondary = if (it.secondary?.code == language.code) null else it.secondary)
    }

    fun secondary(language: OcrLanguage?) = _state.update { it.copy(secondary = language) }

    fun output(mode: OcrOutputMode) = _state.update { it.copy(outputMode = mode) }

    fun run() = viewModelScope.launch {
        val s = _state.value
        val path = s.filePath ?: return@launch
        val primary = s.primary ?: run {
            _state.update { it.copy(error = "Select a primary language.") }
            return@launch
        }
        _state.update { it.copy(step = OcrStep.PROCESSING, isLoading = true, error = null, progress = 0) }
        try {
            val lang = listOf(primary.code, s.secondary?.code).filterNotNull().joinToString("+")
            val outputStr = when (s.outputMode) {
                OcrOutputMode.BOTH -> "both"
                OcrOutputMode.TEXT -> "txt"
                OcrOutputMode.PDF -> "pdf"
            }
            val options = "{\"lang\":\"$lang\",\"output\":\"$outputStr\",\"force\":true}"
            val part = MultipartBody.Part.createFormData(
                "files",
                s.fileName,
                File(path).asRequestBody("application/octet-stream".toMediaType()),
            )
            val submitted = api.submitOcr(part, options.toRequestBody("application/json".toMediaType()))
            if (!submitted.isSuccessful) error("OCR request failed (${submitted.code()}).")
            val id = submitted.body()?.get("id")?.asString ?: error("OCR job was not created.")

            var result: JsonObject? = null
            repeat(300) {
                delay(1000)
                val job = api.getJob(id).body() ?: return@repeat
                _state.update {
                    it.copy(progress = job.get("progress")?.takeIf { p -> !p.isJsonNull }?.asInt ?: it.progress)
                }
                val status = job.get("status")?.asString
                if (status == "done") {
                    result = job.getAsJsonObject("result")
                    return@repeat
                }
                if (status == "failed") {
                    error(job.getAsJsonObject("error")?.get("message")?.asString ?: "OCR failed.")
                }
            }
            val r = result ?: error("OCR timed out.")
            val text = r.getAsJsonObject("data")?.get("preview")?.asString.orEmpty()
            val files = r.getAsJsonArray("files")
                ?.map { it.asJsonObject }
                ?.map { OcrOutput(it["id"].asString, it["name"].asString, it["name"].asString.substringAfterLast('.', "")) }
                .orEmpty()

            val base = s.fileName.substringBeforeLast('.', s.fileName)
            val outDir = File(context.filesDir, "ocr_outputs").apply { mkdirs() }
            var storedOutputPath: String? = null

            val pdf = files.firstOrNull { it.extension.equals("pdf", true) }
            if (pdf != null) {
                val response = api.downloadJobFile(id, pdf.id)
                if (response.isSuccessful) {
                    val stored = outDir.resolve("Kagzio - $base-searchable.pdf")
                    response.body()?.byteStream()?.use { input -> stored.outputStream().use { output -> input.copyTo(output) } }
                    storedOutputPath = stored.absolutePath
                    documentRepository.saveDocument(
                        title = stored.nameWithoutExtension,
                        createdAt = System.currentTimeMillis(),
                        pagePaths = emptyList(),
                        sourcePath = stored.absolutePath,
                    )
                }
            }
            if (storedOutputPath == null && text.isNotBlank()) {
                val txtFile = outDir.resolve("Kagzio - $base.txt")
                txtFile.writeText(text)
                storedOutputPath = txtFile.absolutePath
            }

            _state.update {
                it.copy(
                    step = OcrStep.RESULT,
                    isLoading = false,
                    progress = 100,
                    text = text,
                    outputs = files,
                    localOutputPath = storedOutputPath,
                    jobId = id,
                )
            }
        } catch (e: Exception) {
            val msg = e.message ?: "OCR failed."
            _state.update { it.copy(step = OcrStep.OPTIONS, isLoading = false, error = msg) }
            _events.emit(OcrEvent.ShowMessage(msg))
        }
    }

    fun download(output: OcrOutput) = viewModelScope.launch {
        val id = _state.value.jobId ?: return@launch
        runCatching {
            withContext(Dispatchers.IO) {
                val response = api.downloadJobFile(id, output.id)
                if (!response.isSuccessful) error("Download failed.")
                val fileName = "Kagzio - ${output.name}"
                val mime = if (output.extension.equals("pdf", true)) "application/pdf" else "text/plain"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val resolver = context.contentResolver
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, mime)
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ScanApp")
                    }
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: error("Unable to create download.")
                    resolver.openOutputStream(uri)?.use { out ->
                        response.body()?.byteStream()?.use { it.copyTo(out) }
                    }
                } else {
                    val dir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                        "ScanApp",
                    ).apply { mkdirs() }
                    File(dir, fileName).outputStream().use { out ->
                        response.body()?.byteStream()?.use { it.copyTo(out) }
                    }
                }
            }
            _events.emit(OcrEvent.ShowMessage("Saved to Downloads/ScanApp"))
        }.onFailure { failure ->
            val msg = failure.message ?: "Download failed."
            _state.update { it.copy(error = msg) }
            _events.emit(OcrEvent.ShowMessage(msg))
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }
}
