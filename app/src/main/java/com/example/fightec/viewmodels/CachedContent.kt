package com.example.fightec.viewmodels

import com.example.fightec.services.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * What a screen with an offline cache shows (and-004, ROOM-04): the cached data at once, then
 * whatever [fetch] stores in it. If [fetch] fails, the cache stays on screen marked as stale;
 * with nothing cached, the error of and-003 is shown.
 */
class CachedContent<T>(
    private val scope: CoroutineScope,
    cache: Flow<T>,
    isEmpty: (T) -> Boolean,
    private val fetch: suspend () -> ApiResult<Unit>
) {
    /** null while the request is in progress. */
    private val lastFetch = MutableStateFlow<ApiResult<Unit>?>(null)
    private var job: Job? = null

    val state: StateFlow<UiState<T>> = combine(cache, lastFetch) { data, result ->
        val failure = when (result) {
            is ApiResult.NetworkError -> ErrorReason.OFFLINE
            is ApiResult.HttpError -> ErrorReason.SERVER
            else -> null
        }
        when {
            // The token is already gone and the app is on its way to the login (ops-001, GSI-07).
            result == ApiResult.Unauthorized -> UiState.Loading
            !isEmpty(data) -> UiState.Success(data, isStale = failure != null)
            result == null -> UiState.Loading
            failure != null -> UiState.Error(failure)
            else -> UiState.Success(data)
        }
    }.stateIn(scope, SharingStarted.Eagerly, UiState.Loading)

    val isRefreshing: StateFlow<Boolean> =
        lastFetch.map { it == null }.stateIn(scope, SharingStarted.Eagerly, true)

    init {
        refresh()
    }

    /** Also used by "Reintentar" and "Actualizar". A newer call replaces the one in progress. */
    fun refresh() {
        job?.cancel()
        lastFetch.value = null
        job = scope.launch { lastFetch.value = fetch() }
    }
}
