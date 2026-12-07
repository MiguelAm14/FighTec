package com.example.fightec

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.fightec.repositories.AuthRepository
import com.example.fightec.repositories.FightRepository
import com.example.fightec.repositories.RankingRepository
import com.example.fightec.repositories.SettingsRepository
import com.example.fightec.repositories.UserRepository
import com.example.fightec.services.AuthInterceptor
import com.example.fightec.services.GoogleSignInClient
import com.example.fightec.services.MusicPlayer
import com.example.fightec.services.RetrofitClient
import com.example.fightec.services.SoundPlayer
import com.example.fightec.services.TokenStore
import com.example.fightec.services.local.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manual dependency container (and-001, NET-11). Only the repositories use the services;
 * ViewModels get repositories from here through their factories.
 */
class AppContainer(context: Context) {

    /** For work that must outlive a screen, such as sending a fight result (and-002). */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val tokenStore = TokenStore(context, applicationScope, BuildConfig.DEBUG_TOKEN)

    private val api = RetrofitClient.create(
        baseUrl = BuildConfig.BASE_URL,
        authInterceptor = AuthInterceptor(tokenStore),
        enableLogging = BuildConfig.DEBUG
    )

    private val database = AppDatabase.create(context)

    val userRepository = UserRepository(api)
    val rankingRepository = RankingRepository(api, database.rankingDao())
    val fightRepository = FightRepository(
        api, database.fightDao(), applicationScope,
        onPendingSent = { rankingRepository.refresh() }
    )
    val authRepository = AuthRepository(
        api, tokenStore, GoogleSignInClient(context, BuildConfig.WEB_CLIENT_ID), fightRepository
    )

    /** One of each for the whole app, so the menu theme goes on between screens (and-008). */
    val soundPlayer = SoundPlayer(context)
    val musicPlayer = MusicPlayer(context)

    /** The sound settings (and-009). Every change reaches both players, on the main thread. */
    val settingsRepository = SettingsRepository(context, applicationScope)

    init {
        applicationScope.launch(Dispatchers.Main.immediate) {
            settingsRepository.settings.collect {
                musicPlayer.setVolume(it.musicGain)
                soundPlayer.volume = it.sfxGain
            }
        }
    }
}

/** For ViewModel factories: `initializer { MyViewModel(appContainer().userRepository) }`. */
fun CreationExtras.appContainer(): AppContainer =
    (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as FighTecApp).container
