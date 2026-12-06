package com.example.fightec.repositories

import com.example.fightec.entities.User
import com.example.fightec.entities.dto.GoogleLoginRequest
import com.example.fightec.entities.dto.toUser
import com.example.fightec.services.ApiResult
import com.example.fightec.services.ApiService
import com.example.fightec.services.TokenStore
import com.example.fightec.services.map
import com.example.fightec.services.safeApiCall
import kotlinx.coroutines.flow.StateFlow

class AuthRepository(
    private val api: ApiService,
    private val tokenStore: TokenStore
) {
    /** null when there is no session. */
    val token: StateFlow<String?> = tokenStore.token

    /** true once the stored token has been read (ops-001, GSI-06). */
    val isSessionLoaded: StateFlow<Boolean> = tokenStore.isLoaded

    /** Exchanges a Google idToken for the backend JWT and saves it (contract §5.1). */
    suspend fun loginWithGoogle(idToken: String): ApiResult<User> {
        val result = safeApiCall { api.loginWithGoogle(GoogleLoginRequest(idToken)) }
        if (result is ApiResult.Success) tokenStore.save(result.data.token)
        return result.map { it.user.toUser() }
    }

    suspend fun logout() {
        tokenStore.clear()
    }
}
