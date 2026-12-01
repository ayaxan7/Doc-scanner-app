package com.kagzio.doc.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.data.auth.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthNetworkState(val isLoading: Boolean = false, val error: String? = null)
sealed interface AuthEvent { data object OtpSent : AuthEvent; data object Authenticated : AuthEvent }

@HiltViewModel
class AuthViewModel @Inject constructor(private val repository: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(AuthNetworkState())
    val state = _state.asStateFlow()
    private val _events = MutableSharedFlow<AuthEvent>()
    val events = _events.asSharedFlow()

    init { viewModelScope.launch { if (repository.restoreSession().isSuccess) _events.emit(AuthEvent.Authenticated) } }

    fun requestOtp(phone: String, signUp: Boolean) = runRequest {
        repository.requestOtp(phone, signUp).getOrThrow()
        _events.emit(AuthEvent.OtpSent)
    }

    fun verifyOtp(phone: String, name: String, otp: String, signUp: Boolean) = runRequest {
        repository.verifyOtp(phone, name, otp, signUp).getOrThrow()
        _events.emit(AuthEvent.Authenticated)
    }

    private fun runRequest(block: suspend () -> Unit) = viewModelScope.launch {
        _state.value = AuthNetworkState(isLoading = true)
        runCatching { block() }.onFailure { _state.value = AuthNetworkState(error = it.message ?: "Something went wrong") }
        if (_state.value.error == null) _state.value = AuthNetworkState()
    }

    fun clearError() { _state.value = AuthNetworkState() }
}
