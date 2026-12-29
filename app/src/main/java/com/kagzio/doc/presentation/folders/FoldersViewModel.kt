package com.kagzio.doc.presentation.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.core.ui.UiText
import com.kagzio.doc.domain.usecase.ObserveFoldersUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class FoldersViewModel @Inject constructor(
    observeFolders: ObserveFoldersUseCase,
    private val folderRepository: com.kagzio.doc.domain.repository.FolderRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FoldersUiState())
    val uiState: StateFlow<FoldersUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            folderRepository.deleteEmptySeedFolders()
        }
        viewModelScope.launch {
            observeFolders()
                .catch { throwable ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = UiText.Literal(
                                throwable.message ?: "Could not load your folders",
                            ),
                        )
                    }
                }
                .collect { folders ->
                    _uiState.update {
                        it.copy(isLoading = false, folders = folders, error = null)
                    }
                }
        }
    }

    /** Creates a new folder with the given name and color. */
    fun createFolder(name: String, color: Long = 0xFF1E40AFL) = viewModelScope.launch {
        val folder = com.kagzio.doc.domain.model.Folder(
            id = java.util.UUID.randomUUID().toString(),
            label = name.trim(),
            documentCount = 0,
            color = color,
            isSeed = false,
        )
        try {
            folderRepository.saveFolder(folder)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            _uiState.update { it.copy(error = UiText.Literal(e.message ?: "Could not create folder")) }
        }
    }

    /**
     * Deletes a folder. Documents inside are orphaned (folder_id set to null).
     * If the folder has zero documents, it deletes instantly.
     * The caller is responsible for checking documentCount before calling.
     */
    fun deleteFolder(id: String) = viewModelScope.launch {
        folderRepository.deleteFolder(id)
    }
}

