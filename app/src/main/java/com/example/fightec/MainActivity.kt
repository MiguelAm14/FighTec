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
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.fightec.ui.theme.FighTecTheme
import com.example.fightec.ui.FightArenaScreen
import com.example.fightec.ui.AppNavigation


// AppCompatActivity: on Android 12 or lower, the in-app language (I18N-05) only works with it.
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FighTecTheme {
                AppNavigation()
            }
        }
        }
    }


