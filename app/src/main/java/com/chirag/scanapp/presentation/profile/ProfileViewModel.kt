package com.chirag.scanapp.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chirag.scanapp.BuildConfig
import com.chirag.scanapp.domain.usecase.GetDocumentStatsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.chirag.scanapp.core.result.fold

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val getDocumentStats: GetDocumentStatsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState(appVersion = BuildConfig.VERSION_NAME))
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            getDocumentStats().fold(
                onSuccess = { stats ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            documentCount = stats.documentCount,
                            pageCount = stats.pageCount,
                            storageBytes = stats.totalSizeBytes,
                        )
                    }
                },
                onFailure = {
                    _uiState.update { state -> state.copy(isLoading = false) }
                },
            )
        }
    }
}
