package com.example.fightec.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.fightec.services.MusicPlayer
import com.example.fightec.services.SoundPlayer

// The app's players for the screens (and-008), provided by MainActivity.
// Null in previews and tests, where nothing sounds.
val LocalSoundPlayer = staticCompositionLocalOf<SoundPlayer?> { null }
val LocalMusicPlayer = staticCompositionLocalOf<MusicPlayer?> { null }
