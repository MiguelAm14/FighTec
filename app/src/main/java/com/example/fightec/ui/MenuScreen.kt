package com.example.fightec.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fightec.R
import com.example.fightec.entities.GameCatalog
import com.example.fightec.entities.Sfx
import com.example.fightec.ui.components.SmallButtonPadding
import com.example.fightec.viewmodels.MenuViewModel
import com.example.fightec.viewmodels.SettingsViewModel
import kotlinx.coroutines.delay

@Composable
fun MenuScreen(
    onPlay: () -> Unit,
    onRanking: () -> Unit,
    onHistory: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    vm: MenuViewModel = viewModel(factory = MenuViewModel.Factory),
    settingsVm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val settings by settingsVm.settings.collectAsState()

    // Runs again each time the player comes back to the menu.
    LaunchedEffect(Unit) { vm.syncPending() }

    // A title screen: a random arena behind, two random fighters face to face (MENU-01)
    val arena = remember { GameCatalog.randomArena() }
    val fighters = remember { GameCatalog.characters.shuffled().take(2) }

    // The cursor next to JUGAR blinks in steps, not fading (MENU-03)
    var cursorOn by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            cursorOn = !cursorOn
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF14121F))) {
        val logoWidth = maxWidth * 0.52f
        RetroBackdrop(arena)

        TitleFighter(fighters[0], facingRight = true, Modifier.align(Alignment.BottomStart))
        TitleFighter(fighters[1], facingRight = false, Modifier.align(Alignment.BottomEnd))

        // Below the system bars, so the buttons do not sit on the status icons. The mute button
        // sits next to the languages (and-009, TUNE-08).
        Row(
            Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MuteButton(settings.musicMuted, settingsVm::toggleMute)
            LanguageSwitch()
        }

        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PixelLogo(maxWidth = logoWidth)
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.game_subtitle), style = pixelTextStyle(12.sp, PixelYellow))
            Spacer(Modifier.height(30.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelArrow(pointsRight = true, Modifier.alpha(if (cursorOn) 1f else 0f))
                Spacer(Modifier.width(12.dp))
                PixelButton(stringResource(R.string.menu_play), onPlay, face = PixelRed, fontSize = 20.sp, modifier = Modifier.width(240.dp))
                Spacer(Modifier.width(33.dp))   // balances the cursor, so JUGAR stays centered
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PixelButton(stringResource(R.string.menu_ranking), onRanking)
                PixelButton(stringResource(R.string.menu_history), onHistory)
                PixelButton(stringResource(R.string.menu_profile), onProfile)
                PixelButton(stringResource(R.string.menu_settings), onSettings)
            }
        }
    }
}

/**
 * ES / EN: changes the language of the app, and the choice is kept after closing it (I18N-05,
 * I18N-06). The activity is recreated, so the whole app changes language. The active one shows
 * in red. A phone in any other language than English counts as Spanish (I18N-07).
 */
@Composable
private fun LanguageSwitch(modifier: Modifier = Modifier) {
    val english = LocalConfiguration.current.locales[0].language == "en"
    val spanishName = stringResource(R.string.language_es)
    val englishName = stringResource(R.string.language_en)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelButton(
            "ES", { setLanguage("es") },
            modifier = Modifier.semantics { contentDescription = spanishName },
            face = if (!english) PixelRed else PixelBlue,
            fontSize = 10.sp,
            contentPadding = SmallButtonPadding,
            sound = Sfx.UI_MOVE
        )
        PixelButton(
            "EN", { setLanguage("en") },
            modifier = Modifier.semantics { contentDescription = englishName },
            face = if (english) PixelRed else PixelBlue,
            fontSize = 10.sp,
            contentPadding = SmallButtonPadding,
            sound = Sfx.UI_MOVE
        )
    }
}

private fun setLanguage(tag: String) =
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
