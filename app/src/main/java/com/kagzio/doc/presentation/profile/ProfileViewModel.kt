package com.kagzio.doc.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.BuildConfig
import com.kagzio.doc.data.billing.BillingRepository
import com.kagzio.doc.data.auth.AuthUserStore
import com.kagzio.doc.data.auth.AuthRepository
import com.kagzio.doc.domain.usecase.GetDocumentStatsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import com.kagzio.doc.core.result.fold

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val getDocumentStats: GetDocumentStatsUseCase,
    authUserStore: AuthUserStore? = null,
    private val authRepository: AuthRepository? = null,
    private val billingRepository: BillingRepository? = null,
    driveAuthManager: com.kagzio.doc.data.drive.GoogleDriveAuthManager? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState(appVersion = BuildConfig.VERSION_NAME))
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()
    private val _events = MutableSharedFlow<ProfileEvent>()
    val events = _events.asSharedFlow()

    init {
        authUserStore?.let { userStore ->
            viewModelScope.launch {
                userStore.user.collect { user ->
                    _uiState.update {
                        it.copy(isAuthenticated = user != null, userName = user?.name.orEmpty(), userPhone = user?.phone.orEmpty(), isPremium = false)
                    }
                    if (user != null) billingRepository?.getSubscription()?.onSuccess { subscription ->
                        _uiState.update { it.copy(isPremium = subscription.premium) }
                    }
                }
            }
        }
        driveAuthManager?.let { drive ->
            viewModelScope.launch {
                drive.observeLinkedAccount().collect { linked ->
                    _uiState.update { it.copy(googlePhotoUrl = linked?.photoUrl) }
                }
            }
        }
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

    fun signOut() = viewModelScope.launch {
        authRepository?.signOut()
        _events.emit(ProfileEvent.SignedOut)
    }
}

sealed interface ProfileEvent { data object SignedOut : ProfileEvent }
