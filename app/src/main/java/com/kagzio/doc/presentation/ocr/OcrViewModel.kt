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
    val stageLabel: String = "Uploading document…",
    val localOutputs: Map<String, String> = emptyMap(),
    val summary: String? = null,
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
    private val analyzer: com.kagzio.doc.domain.repository.DocumentAnalyzer,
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
        _state.update { it.copy(step = OcrStep.PROCESSING, isLoading = true, error = null, progress = 0, stageLabel = "Uploading document…", summary = null) }
        var stage = "uploading the document"
        var diagnosticJobId: String? = null
        fun log(message: String) {
            if (com.kagzio.doc.BuildConfig.DEBUG) android.util.Log.d("KagzioOCR", message)
        }
        log("Starting OCR: output=${s.outputMode}, bytes=${File(path).length()}")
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
            log("Submit HTTP ${submitted.code()}")
            if (!submitted.isSuccessful) error("OCR request failed (${submitted.code()}).")
            val id = submitted.body()?.get("id")?.asString ?: error("OCR job was not created.")
            diagnosticJobId = id
            log("Job created: $id")

            var result: JsonObject? = null
            stage = "checking OCR progress"
            _state.update { it.copy(stageLabel = "Reading your document…") }
            for (attempt in 0 until 300) {
                delay(1000)
                val response = api.getJob(id)
                log("Poll ${attempt + 1}: job=$id HTTP ${response.code()}")
                if (!response.isSuccessful) error("Could not check OCR progress (${response.code()}).")
                val job = response.body() ?: error("OCR returned an empty job response.")
                val progress = job.get("progress")
                val percentage = when {
                    progress == null || progress.isJsonNull -> null
                    progress.isJsonObject -> progress.asJsonObject.get("pct")
                    else -> progress
                }
                val progressValue = percentage?.takeIf {
                    it.isJsonPrimitive && it.asJsonPrimitive.isNumber
                }?.asInt?.coerceIn(0, 100)
                _state.update {
                    it.copy(progress = progressValue ?: it.progress)
                }
                val status = job.get("status")?.asString
                log("Job=$id status=$status progress=$progressValue")
                if (status == "done") {
                    result = job.getAsJsonObject("result")
                    break
                }
                if (status == "failed") {
                    val failure = job.get("error")
                    val details = failure?.takeIf { it.isJsonObject }?.asJsonObject
                    val message = details?.get("message")
                        ?.takeIf { it.isJsonPrimitive }?.asString
                        ?: failure?.takeIf { it.isJsonPrimitive }?.asString
                        ?: "The server could not process this document."
                    val code = details?.get("code")?.takeIf { it.isJsonPrimitive }?.asString
                    error(buildString {
                        append(message)
                        if (!code.isNullOrBlank()) append(" ($code)")
                        append("\nReference: $id")
                    })
                }
            }
            stage = "reading OCR results"
            _state.update { it.copy(stageLabel = "Preparing your files…") }
            val r = result ?: error("OCR timed out.")
            var text = r.getAsJsonObject("data")?.get("preview")?.asString.orEmpty()
            val files = r.getAsJsonArray("files")
                ?.map { it.asJsonObject }
                ?.map { OcrOutput(it["id"].asString, it["name"].asString, it["name"].asString.substringAfterLast('.', "")) }
                .orEmpty()

            val base = s.fileName.substringBeforeLast('.', s.fileName)
            val localOutputs = mutableMapOf<String, String>()
            val txtOutput = files.firstOrNull { it.extension.equals("txt", true) }
            if (txtOutput != null) {
                val response = api.downloadJobFile(id, txtOutput.id)
                check(response.isSuccessful) { "Text download failed (${response.code()})." }
                text = withContext(Dispatchers.IO) {
                    requireNotNull(response.body()).use { it.string() }
                }
                withContext(Dispatchers.IO) {
                    val txt = File.createTempFile("ocr_", ".txt", context.cacheDir)
                    txt.writeText(text)
                    localOutputs["txt"] = txt.absolutePath
                }
            }
            val outDir = File(context.filesDir, "ocr_outputs").apply { mkdirs() }
            var storedOutputPath: String? = null

            val pdf = files.firstOrNull { it.extension.equals("pdf", true) }
            log("Results: job=$id outputs=${files.size}, hasPdf=${pdf != null}, textCharacters=${text.length}")
            if (pdf != null) {
                stage = "saving the searchable PDF"
                val response = api.downloadJobFile(id, pdf.id)
                log("PDF download: job=$id HTTP ${response.code()}")
                if (response.isSuccessful) {
                    val stored = outDir.resolve("Kagzio - $base-searchable.pdf")
                    withContext(Dispatchers.IO) {
                        val body = response.body() ?: error("The PDF download was empty.")
                        body.use {
                            it.byteStream().use { input ->
                                stored.outputStream().use { output -> input.copyTo(output) }
                            }
                        }
                    }
                    storedOutputPath = stored.absolutePath
                    localOutputs["pdf"] = stored.absolutePath
                    log("PDF saved: job=$id bytes=${stored.length()}")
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
                withContext(Dispatchers.IO) { txtFile.writeText(text) }
                storedOutputPath = txtFile.absolutePath
            }

            log("OCR complete: job=$id")
            _state.update {
                it.copy(
                    step = OcrStep.RESULT,
                    isLoading = false,
                    progress = 100,
                    text = text,
                    outputs = files,
                    localOutputPath = storedOutputPath,
                    localOutputs = localOutputs.toMap(),
                    jobId = id,
                )
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            log("OCR cancelled: job=$diagnosticJobId stage=$stage")
            throw e
        } catch (e: Exception) {
            if (com.kagzio.doc.BuildConfig.DEBUG) {
                // Log stack frames without exception messages, which can include
                // server response bodies or private local filenames.
                android.util.Log.e("KagzioOCR", "Failure: job=$diagnosticJobId stage=$stage type=${e.javaClass.name}\n${e.stackTrace.joinToString("\n")}")
            }
            val msg = "Could not finish $stage: ${e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName}"
            _state.update { it.copy(step = OcrStep.OPTIONS, isLoading = false, error = msg) }
            _events.emit(OcrEvent.ShowMessage(msg))
        }
    }

    fun summarize() = viewModelScope.launch {
        _state.update { it.copy(summary = "Generating summary…") }
        try {
            val result = analyzer.analyse(com.kagzio.doc.domain.model.AnalysisInput.Text(_state.value.text))
            _state.update { it.copy(summary = result.summary) }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e
        } catch (e: Exception) {
            _state.update { it.copy(summary = "Could not generate summary. Please try again.") }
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
