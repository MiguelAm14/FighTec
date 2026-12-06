package com.example.fightec.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fightec.services.ApiResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What a screen that reads from the API is showing (and-003, SCREENS-02). */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    /** [isStale]: the server could not be reached and this is cached data (and-004, ROOM-04). */
    data class Success<T>(val data: T, val isStale: Boolean = false) : UiState<T>
    data class Error(val reason: ErrorReason) : UiState<Nothing>
}

/** A reason, not a text: the screens choose the words (SCREENS-09). */
enum class ErrorReason { OFFLINE, SERVER }

fun <T> ApiResult<T>.toUiState(): UiState<T> = when (this) {
    is ApiResult.Success -> UiState.Success(data)
    is ApiResult.NetworkError -> UiState.Error(ErrorReason.OFFLINE)
    is ApiResult.HttpError -> UiState.Error(ErrorReason.SERVER)
    // The token is already gone and the app is on its way to the login (ops-001, GSI-07).
    ApiResult.Unauthorized -> UiState.Loading
}

/**
 * Shared loading logic of the screens. Subclasses call [load] from their own `init`,
 * once their properties exist.
 */
abstract class LoadingViewModel<T> : ViewModel() {

    private val _state = MutableStateFlow<UiState<T>>(UiState.Loading)
    val state: StateFlow<UiState<T>> = _state.asStateFlow()

    private var loadJob: Job? = null

    /** Also used by "Reintentar" and "Actualizar". A newer call replaces the one in progress. */
    fun load() {
        loadJob?.cancel()
        _state.value = UiState.Loading
        loadJob = viewModelScope.launch { _state.value = fetch().toUiState() }
    }

    protected abstract suspend fun fetch(): ApiResult<T>
}
