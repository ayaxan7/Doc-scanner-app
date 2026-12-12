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
    private val deadlines = mutableMapOf<String, Long>()
    private val _cooldowns = MutableStateFlow<Map<String, Int>>(emptyMap())
    val cooldowns = _cooldowns.asStateFlow()
    private val _sent = MutableStateFlow<Set<String>>(emptySet())
    val sent = _sent.asStateFlow()

    fun otpKey(phone: String, signUp: Boolean) = "$phone:$signUp"

    init {
        viewModelScope.launch {
            while (true) {
                val now = android.os.SystemClock.elapsedRealtime()
                _cooldowns.value = deadlines.mapValues { (_, deadline) ->
                    ((deadline - now).coerceAtLeast(0L).plus(999) / 1000).toInt()
                }
                kotlinx.coroutines.delay(250)
            }
        }
    }

    private fun setCooldown(key: String, seconds: Int) {
        deadlines[key] = android.os.SystemClock.elapsedRealtime() + seconds.coerceAtLeast(0).toLong() * 1000
        _cooldowns.value = _cooldowns.value + (key to seconds.coerceAtLeast(0))
    }

    fun requestOtp(phone: String, signUp: Boolean) = runRequest {
        val key = otpKey(phone, signUp)
        if ((deadlines[key] ?: 0L) > android.os.SystemClock.elapsedRealtime()) return@runRequest
        val response = repository.requestOtp(phone, signUp).onFailure { error ->
            (error as? AuthRepository.AuthRequestException)?.retryAfterSec?.let { setCooldown(key, it) }
        }.getOrThrow()
        setCooldown(key, response.cooldownSec)
        _sent.value = _sent.value + key
        _events.emit(AuthEvent.OtpSent)
    }

    fun verifyOtp(phone: String, name: String, otp: String, signUp: Boolean) = runRequest {
        repository.verifyOtp(phone, name, otp, signUp).getOrThrow()
        _events.emit(AuthEvent.Authenticated)
    }

    private fun runRequest(block: suspend () -> Unit) = viewModelScope.launch {
        if (_state.value.isLoading) return@launch
        _state.value = AuthNetworkState(isLoading = true)
        runCatching { block() }.onFailure { _state.value = AuthNetworkState(error = it.message ?: "Something went wrong") }
        if (_state.value.error == null) _state.value = AuthNetworkState()
    }

    fun clearError() { _state.value = _state.value.copy(error = null) }
}
