package com.example.fightec.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fightec.R
import com.example.fightec.entities.Sfx
import com.example.fightec.ui.components.ScreenFrame
import com.example.fightec.viewmodels.SettingsViewModel

/**
 * AJUSTES (and-009, TUNE-06 and TUNE-07): the music and effects volumes, and the mute button.
 * The menu theme keeps playing here, so a change of the music volume is heard at once.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val settings by vm.settings.collectAsState()
    val sounds = LocalSoundPlayer.current

    ScreenFrame(title = stringResource(R.string.settings_title), onBack = onBack) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.pixelPanel().padding(horizontal = 28.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                SettingRow(stringResource(R.string.settings_music)) {
                    PixelVolumeMeter(
                        volume = settings.musicVolume,
                        description = stringResource(R.string.settings_music_cd),
                        onDown = vm::musicDown,
                        onUp = vm::musicUp,
                        dimmed = settings.musicMuted
                    )
                    Spacer(Modifier.width(16.dp))
                    MuteButton(settings.musicMuted, vm::toggleMute)
                }
                SettingRow(stringResource(R.string.settings_sfx)) {
                    // The arrows' sound is the sample: it plays after the change, at the new volume
                    PixelVolumeMeter(
                        volume = settings.sfxVolume,
                        description = stringResource(R.string.settings_sfx_cd),
                        onDown = { sounds?.play(Sfx.UI_MOVE, vm.sfxDown().sfxGain) },
                        onUp = { sounds?.play(Sfx.UI_MOVE, vm.sfxUp().sfxGain) },
                        sound = null
                    )
                    // As wide as the gap and the mute button above, so both bars line up
                    Spacer(Modifier.width(16.dp + MuteButtonWidth))
                }
            }
        }
    }
}

@Composable
private fun SettingRow(label: String, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = pixelTextStyle(12.sp, PixelYellow), modifier = Modifier.width(120.dp))
        content()
    }
}

/** The speaker's 22 dp plus the button's padding on both sides. */
private val MuteButtonWidth = 42.dp
