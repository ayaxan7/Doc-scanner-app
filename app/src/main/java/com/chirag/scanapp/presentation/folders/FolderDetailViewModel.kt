package com.chirag.scanapp.presentation.folders

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chirag.scanapp.core.result.fold
import com.chirag.scanapp.core.ui.UiText
import com.chirag.scanapp.domain.repository.FolderRepository
import com.chirag.scanapp.domain.usecase.GetFolderDocumentsUseCase
import com.chirag.scanapp.presentation.home.HomeUiMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class FolderDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getFolderDocuments: GetFolderDocumentsUseCase,
    private val folderRepository: FolderRepository,
    private val uiMapper: HomeUiMapper,
) : ViewModel() {

    private val folderId: String = savedStateHandle.get<String>(ARG_FOLDER_ID).orEmpty()

    private val _uiState = MutableStateFlow(FolderDetailUiState())
    val uiState: StateFlow<FolderDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val folder = folderRepository.getFolder(folderId)
            _uiState.update { it.copy(title = folder?.label ?: folderId) }
        }
        viewModelScope.launch {
            getFolderDocuments(folderId).fold(
                onSuccess = { documents ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            documents = uiMapper.mapAll(documents),
                            error = null,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = UiText.Literal(
                                error.message ?: "Could not open this folder",
                            ),
                        )
                    }
                },
            )
        }
    }

    companion object {
        const val ARG_FOLDER_ID = "folderId"
    }
}
