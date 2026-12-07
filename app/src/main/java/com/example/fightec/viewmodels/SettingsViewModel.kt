package com.example.fightec.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fightec.appContainer
import com.example.fightec.entities.AudioSettings
import com.example.fightec.repositories.SettingsRepository

/**
 * The sound settings for the settings screen and the mute buttons (and-009). The rules of the
 * scale and the mute live in [AudioSettings]; this only hands them to the repository.
 */
class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {

    val settings = repository.settings
    val isLoaded = repository.isLoaded

    fun musicUp() = repository.update { it.musicUp() }
    fun musicDown() = repository.update { it.musicDown() }
    fun sfxUp() = repository.update { it.sfxUp() }
    fun sfxDown() = repository.update { it.sfxDown() }
    fun toggleMute() = repository.update { it.toggleMute() }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(appContainer().settingsRepository) }
        }
    }
}
