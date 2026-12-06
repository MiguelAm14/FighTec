package com.example.fightec.viewmodels

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fightec.appContainer
import com.example.fightec.entities.PlayerStats
import com.example.fightec.entities.User
import com.example.fightec.repositories.AuthRepository
import com.example.fightec.repositories.UserRepository
import com.example.fightec.services.ApiResult
import com.example.fightec.services.flatMap
import com.example.fightec.services.map
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ProfileData(val user: User, val stats: PlayerStats)

class ProfileViewModel(
    private val users: UserRepository,
    private val auth: AuthRepository
) : LoadingViewModel<ProfileData>() {

    private val _signingOut = MutableStateFlow(false)
    val signingOut = _signingOut.asStateFlow()

    init {
        load()
    }

    override suspend fun fetch(): ApiResult<ProfileData> = coroutineScope {
        val user = async { users.me() }
        val stats = async { users.stats() }
        user.await().flatMap { me -> stats.await().map { ProfileData(me, it) } }
    }

    /** Clearing the session takes the app to the login (ops-001, GSI-08). */
    fun logout() {
        if (_signingOut.value) return
        _signingOut.value = true
        viewModelScope.launch {
            // Leaving the screen halfway must not leave the session open.
            withContext(NonCancellable) { auth.logout() }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { ProfileViewModel(appContainer().userRepository, appContainer().authRepository) }
        }
    }
}
