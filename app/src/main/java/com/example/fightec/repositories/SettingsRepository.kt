package com.example.fightec.repositories

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.fightec.entities.AudioSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/**
 * Keeps the sound settings on the phone (and-009, TUNE-10), apart from the session's "auth" file.
 * Like [com.example.fightec.services.TokenStore], the value lives in memory too: [isLoaded] turns true once the stored one has
 * been read, so the app can wait for it before the first sound. A file that cannot be read or
 * written leaves the defaults or the last values in use.
 */
class SettingsRepository(context: Context, private val scope: CoroutineScope) {

    private val dataStore = context.applicationContext.settingsDataStore
    private val musicKey = intPreferencesKey("music_volume")
    private val sfxKey = intPreferencesKey("sfx_volume")
    private val mutedKey = booleanPreferencesKey("music_muted")

    private val _settings = MutableStateFlow(AudioSettings())
    val settings: StateFlow<AudioSettings> = _settings.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    init {
        scope.launch {
            val stored = dataStore.data.catch { emit(emptyPreferences()) }.first()
            _settings.value = read(stored)
            _isLoaded.value = true
        }
    }

    /** Applies [change] at once and saves the result in the background. */
    fun update(change: (AudioSettings) -> AudioSettings): AudioSettings {
        val next = _settings.updateAndGet(change)
        scope.launch {
            runCatching {
                dataStore.edit {
                    it[musicKey] = next.musicVolume
                    it[sfxKey] = next.sfxVolume
                    it[mutedKey] = next.musicMuted
                }
            }
        }
        return next
    }

    private fun read(prefs: Preferences): AudioSettings {
        val defaults = AudioSettings()
        return AudioSettings(
            musicVolume = prefs[musicKey] ?: defaults.musicVolume,
            sfxVolume = prefs[sfxKey] ?: defaults.sfxVolume,
            musicMuted = prefs[mutedKey] ?: defaults.musicMuted
        ).normalized()
    }
}
