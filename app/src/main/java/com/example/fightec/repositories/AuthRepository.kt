package com.example.fightec.repositories

import android.content.Context
import com.example.fightec.entities.LoginError
import com.example.fightec.entities.User
import com.example.fightec.entities.dto.GoogleLoginRequest
import com.example.fightec.entities.dto.toUser
import com.example.fightec.services.ApiResult
import com.example.fightec.services.ApiService
import com.example.fightec.services.GoogleSignInClient
import com.example.fightec.services.GoogleTokenResult
import com.example.fightec.services.TokenStore
import com.example.fightec.services.map
import com.example.fightec.services.safeApiCall
import kotlinx.coroutines.flow.StateFlow

sealed interface SignInResult {
    data class Success(val user: User) : SignInResult
    /** The user closed the account sheet: no error message. */
    data object Cancelled : SignInResult
    data class Failure(val reason: LoginError) : SignInResult
}

class AuthRepository(
    private val api: ApiService,
    private val tokenStore: TokenStore,
    private val google: GoogleSignInClient,
    private val fights: FightRepository
) {
    /** null when there is no session. */
    val token: StateFlow<String?> = tokenStore.token

    /** true once the stored token has been read (ops-001, GSI-06). */
    val isSessionLoaded: StateFlow<Boolean> = tokenStore.isLoaded

    /** Asks Google for an idToken and exchanges it for the backend JWT (GSI-02 to GSI-05). */
    suspend fun signInWithGoogle(activityContext: Context): SignInResult =
        when (val google = google.requestIdToken(activityContext)) {
            is GoogleTokenResult.Token -> when (val result = loginWithGoogle(google.idToken)) {
                is ApiResult.Success -> SignInResult.Success(result.data)
                is ApiResult.Unauthorized -> SignInResult.Failure(LoginError.UNVERIFIED)
                is ApiResult.NetworkError -> SignInResult.Failure(LoginError.OFFLINE)
                is ApiResult.HttpError -> SignInResult.Failure(LoginError.UNKNOWN)
            }
            GoogleTokenResult.Cancelled -> SignInResult.Cancelled
            GoogleTokenResult.NoAccount -> SignInResult.Failure(LoginError.NO_ACCOUNT)
            GoogleTokenResult.Failed -> SignInResult.Failure(LoginError.UNKNOWN)
        }

    /** Exchanges a Google idToken for the backend JWT and saves it (contract §5.1). */
    private suspend fun loginWithGoogle(idToken: String): ApiResult<User> {
        val result = safeApiCall { api.loginWithGoogle(GoogleLoginRequest(idToken)) }
        if (result is ApiResult.Success) {
            // A session can also end with an expired token, which keeps the pending fights.
            // Someone else must not see them or send them as their own (and-004, ROOM-09).
            if (tokenStore.rememberUser(result.data.user.id)) fights.clearLocal()
            tokenStore.save(result.data.token)
        }
        return result.map { it.user.toUser() }
    }

    suspend fun logout() {
        // One last try to send the pending fights, then they go with the history (ROOM-09).
        fights.flushPending()
        fights.clearLocal()
        // The token goes last: clearing it sends the app to the login screen (GSI-07).
        google.clearState()
        tokenStore.clear()
    }
}
