package com.example.fightec

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.fightec.ui.theme.FighTecTheme
import com.example.fightec.ui.FightArenaScreen
import com.example.fightec.ui.AppNavigation
import com.example.fightec.ui.LocalMusicPlayer
import com.example.fightec.ui.LocalSoundPlayer


// AppCompatActivity: on Android 12 or lower, the in-app language (I18N-05) only works with it.
class MainActivity : AppCompatActivity() {

    private val container get() = (application as FighTecApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FighTecTheme {
                CompositionLocalProvider(
                    LocalSoundPlayer provides container.soundPlayer,
                    LocalMusicPlayer provides container.musicPlayer
                ) {
                    AppNavigation()
                }
            }
        }
    }

    // The music stops while the app is in the background and goes on when it comes back (SOUND-08)
    override fun onStart() {
        super.onStart()
        container.musicPlayer.resume()
    }

    override fun onStop() {
        super.onStop()
        container.musicPlayer.pause()
    }
}


