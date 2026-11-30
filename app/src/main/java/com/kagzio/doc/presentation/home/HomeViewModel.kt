package com.kagzio.doc.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.ui.UiText
import com.kagzio.doc.data.local.SettingsPreferences
import com.kagzio.doc.domain.model.DocumentDetail
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.domain.repository.DocumentRepository
import com.kagzio.doc.domain.usecase.ExportDocumentPdfUseCase
import com.kagzio.doc.domain.usecase.GetDocumentDetailUseCase
import com.kagzio.doc.domain.usecase.ObserveDocumentsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import android.content.Context
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.flow.combine

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeDocuments: ObserveDocumentsUseCase,
    private val uiMapper: HomeUiMapper,
    private val documentRepository: DocumentRepository,
    private val exportDocumentPdf: ExportDocumentPdfUseCase,
    private val getDocumentDetail: GetDocumentDetailUseCase,
    private val settingsPreferences: SettingsPreferences,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                observeDocuments(),
                documentRepository.observeFavouriteDocuments(),
                settingsPreferences.favouriteDocumentsEnabled,
            ) { documents, favourites, showFavourites ->
                Triple(documents, favourites, showFavourites)
            }
                .catch { throwable ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = UiText.Literal(
                                throwable.message ?: "Could not load your documents",
                            ),
                        )
                    }
                }
                .collect { (documents, favourites, showFavourites) ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            documents = uiMapper.mapAll(documents),
                            favouriteDocuments = uiMapper.mapAll(favourites),
                            showFavourites = showFavourites,
                            error = null,
                        )
                    }
                }
        }
    }

    /** Toggles the favourite status of a document. */
    fun toggleFavourite(documentId: Long, isFavourite: Boolean) = viewModelScope.launch {
        documentRepository.setFavourite(documentId, isFavourite)
    }

    /** Removes the document from Room and app storage. The observed list refreshes automatically. */
    fun deleteDocument(documentId: Long) = viewModelScope.launch {
        documentRepository.deleteDocument(documentId)
    }

    /** Exports the document as a PDF and hands the result to [onShareReady] for sharing. */
    fun shareDocument(documentId: Long, onShareReady: (ExportedFile) -> Unit) =
        viewModelScope.launch {
            when (val detailResult = getDocumentDetail(documentId)) {
                is AppResult.Failure -> return@launch
                is AppResult.Success -> {
                    val detail = detailResult.value
                    // CSV/XLSX documents share their source file, not a PDF rendition.
                    if (detail.documentType == DocumentType.CSV && detail.sourcePath != null) {
                        shareCsv(detail, onShareReady)
                        return@launch
                    }
                    if (detail.documentType == DocumentType.XLSX && detail.sourcePath != null) {
                        shareXlsx(detail, onShareReady)
                        return@launch
                    }
                    when (val result = exportDocumentPdf(detail, null, ExportTarget.Share)) {
                        is AppResult.Success -> onShareReady(result.value)
                        is AppResult.Failure -> {
                            _uiState.update {
                                it.copy(error = UiText.Literal("Could not share document"))
                            }
                        }
                    }
                }
            }
        }

    /** Shares the CSV source file (as it exists on disk) without mutating the stored path. */
    private fun shareCsv(detail: DocumentDetail, onShareReady: (ExportedFile) -> Unit) =
        viewModelScope.launch {
            val source = File(detail.sourcePath ?: return@launch)
            if (!source.exists()) {
                _uiState.update { it.copy(error = UiText.Literal("Could not share document")) }
                return@launch
            }
            val fileName = detail.title.ifBlank { "document" }.replace(Regex("[^A-Za-z0-9 _-]"), "_") + ".csv"
            val target = File(context.cacheDir, "exports/share_${System.currentTimeMillis()}.csv").apply {
                parentFile?.mkdirs()
            }
            source.inputStream().use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target).toString()
            onShareReady(ExportedFile(fileName, uri))
        }

    /** Shares the XLSX source file (as it exists on disk) without mutating the stored path. */
    private fun shareXlsx(detail: DocumentDetail, onShareReady: (ExportedFile) -> Unit) =
        viewModelScope.launch {
            val source = File(detail.sourcePath ?: return@launch)
            if (!source.exists()) {
                _uiState.update { it.copy(error = UiText.Literal("Could not share document")) }
                return@launch
            }
            val fileName = detail.title.ifBlank { "document" }.replace(Regex("[^A-Za-z0-9 _-]"), "_") + ".xlsx"
            val target = File(context.cacheDir, "exports/share_${System.currentTimeMillis()}.xlsx").apply {
                parentFile?.mkdirs()
            }
            source.inputStream().use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target).toString()
            onShareReady(ExportedFile(fileName, uri))
        }
}
