package com.chirag.scanapp.presentation.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chirag.scanapp.core.ui.UiText
import com.chirag.scanapp.domain.usecase.ObserveFoldersUseCase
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
) : ViewModel() {

    private val _uiState = MutableStateFlow(FoldersUiState())
    val uiState: StateFlow<FoldersUiState> = _uiState.asStateFlow()

    init {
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
}
