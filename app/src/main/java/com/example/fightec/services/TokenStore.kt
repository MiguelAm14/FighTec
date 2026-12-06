package com.example.fightec.services

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Context.authDataStore by preferencesDataStore(name = "auth")

/**
 * Keeps the backend JWT in DataStore (and-001, NET-08).
 *
 * The token is mirrored in memory because the OkHttp interceptor is synchronous and DataStore
 * is not. [isLoaded] turns true once the stored value has been read, so the app can wait for
 * it before choosing the start screen (ops-001, GSI-06).
 *
 * [debugToken] comes from local.properties in debug builds only. It is used while nothing is
 * stored, until the first [clear], so an invalid debug token does not come back after a 401.
 */
class TokenStore(
    context: Context,
    private val scope: CoroutineScope,
    debugToken: String = ""
) {
    private val dataStore = context.applicationContext.authDataStore
    private val tokenKey = stringPreferencesKey("jwt")
    private val lastUserKey = intPreferencesKey("last_user_id")

    @Volatile
    private var fallbackToken: String? = debugToken.ifBlank { null }

    private val _token = MutableStateFlow<String?>(null)
    val token: StateFlow<String?> = _token.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    init {
        scope.launch {
            // An unreadable file counts as "no session"; otherwise the app would never start.
            val stored = dataStore.data.catch { emit(emptyPreferences()) }.first()[tokenKey]
            _token.value = stored ?: fallbackToken
            _isLoaded.value = true
        }
    }

    // Changing the token makes the app switch screens, which cancels the caller's scope.
    // NonCancellable guarantees that disk and memory stay in step.
    suspend fun save(token: String) = withContext(NonCancellable) {
        dataStore.edit { it[tokenKey] = token }
        _token.value = token
    }

    /** Remembers who signed in. True if it is someone other than the previous time. */
    suspend fun rememberUser(userId: Int): Boolean {
        var changed = false
        dataStore.edit {
            val previous = it[lastUserKey]
            changed = previous != null && previous != userId
            it[lastUserKey] = userId
        }
        return changed
    }

    suspend fun clear() = withContext(NonCancellable) {
        fallbackToken = null
        dataStore.edit { it.remove(tokenKey) }
        _token.value = null
    }

    /**
     * Called by [AuthInterceptor] on a 401. It only clears the token that was sent, so a late
     * 401 cannot erase a token saved by a newer login. Memory is cleared right away; DataStore
     * is updated in the background.
     */
    fun clearIfCurrent(sentToken: String) {
        if (_token.compareAndSet(sentToken, null)) {
            fallbackToken = null
            scope.launch { dataStore.edit { it.remove(tokenKey) } }
        }
    }
}
