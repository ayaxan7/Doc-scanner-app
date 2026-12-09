package com.kagzio.doc.presentation.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.R
import com.kagzio.doc.data.auth.AuthRepository
import com.kagzio.doc.presentation.theme.PrimaryBlue
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface StartupState {
    data object CheckingSession : StartupState
    data object Authenticated : StartupState
    data object Unauthenticated : StartupState
}

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userStore: com.kagzio.doc.data.auth.AuthUserStore,
) : ViewModel() {
    private val _state = MutableStateFlow<StartupState>(StartupState.CheckingSession)
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.value = if (userStore.user.value != null && authRepository.restoreSession().isSuccess) {
                StartupState.Authenticated
            } else {
                StartupState.Unauthenticated
            }
        }
    }
}

@Composable
fun SplashScreen(
    onSessionResolved: (authenticated: Boolean) -> Unit,
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state) {
        when (state) {
            StartupState.Authenticated -> onSessionResolved(true)
            StartupState.Unauthenticated -> onSessionResolved(false)
            StartupState.CheckingSession -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_app_logo),
            contentDescription = "Kagzio",
            tint = PrimaryBlue,
            modifier = Modifier.size(88.dp),
        )
    }
}
