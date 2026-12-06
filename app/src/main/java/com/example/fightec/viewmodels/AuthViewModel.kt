package com.example.fightec.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fightec.appContainer
import com.example.fightec.entities.LoginError
import com.example.fightec.repositories.AuthRepository
import com.example.fightec.repositories.SignInResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LoginUiState {
    data object Idle : LoginUiState
    data object Loading : LoginUiState
    data class Error(val reason: LoginError) : LoginUiState
}

enum class SessionState { LOADING, SIGNED_OUT, SIGNED_IN }

class AuthViewModel(private val auth: AuthRepository) : ViewModel() {

    /** Drives the start screen and the return to the login (ops-001, GSI-06 and GSI-07). */
    val session: StateFlow<SessionState> =
        combine(auth.isSessionLoaded, auth.token, ::sessionOf)
            .stateIn(viewModelScope, SharingStarted.Eagerly, sessionOf(auth.isSessionLoaded.value, auth.token.value))

    private val _uiState = MutableStateFlow<LoginUiState>(LoginUiState.Idle)
    val uiState = _uiState.asStateFlow()

    /** [activityContext] is only used for this call and never stored (ops-001 §4). */
    fun signIn(activityContext: Context) {
        if (_uiState.value == LoginUiState.Loading) return
        _uiState.value = LoginUiState.Loading
        viewModelScope.launch {
            _uiState.value = when (val result = auth.signInWithGoogle(activityContext)) {
                // The saved token changes [session], which leaves the login screen.
                is SignInResult.Success -> LoginUiState.Loading
                SignInResult.Cancelled -> LoginUiState.Idle
                is SignInResult.Failure -> LoginUiState.Error(result.reason)
            }
        }
    }

    private fun sessionOf(isLoaded: Boolean, token: String?) = when {
        !isLoaded -> SessionState.LOADING
        token == null -> SessionState.SIGNED_OUT
        else -> SessionState.SIGNED_IN
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { AuthViewModel(appContainer().authRepository) }
        }
    }
}
