package com.example.fightec.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fightec.R
import com.example.fightec.entities.ArenaInfo
import com.example.fightec.entities.CharacterInfo
import com.example.fightec.entities.Sfx
import com.example.fightec.entities.SubmissionState
import com.example.fightec.viewmodels.VictoryViewModel

@Composable
fun VictoryScreen(
    playerChar: CharacterInfo,
    enemyChar: CharacterInfo,
    arena: ArenaInfo,
    playerWon: Boolean,
    onRematch: () -> Unit,
    onMenu: () -> Unit,
    vm: VictoryViewModel = viewModel(factory = VictoryViewModel.Factory)
) {
    val submission by vm.submission.collectAsState()
    val winner = if (playerWon) playerChar else enemyChar

    // The jingle of the result, once: not again if the activity is recreated (SOUND-06)
    val sounds = LocalSoundPlayer.current
    var jinglePlayed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!jinglePlayed) {
            jinglePlayed = true
            sounds?.play(if (playerWon) Sfx.VICTORY else Sfx.DEFEAT)
        }
    }

    // The result over the arena where the fight took place (and-007, MENU-09)
    Box(Modifier.fillMaxSize().background(Color(0xFF14121F))) {
        RetroBackdrop(arena, dim = 0.6f)
        Row(
            Modifier.fillMaxSize().padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Image(
                bitmap = ImageBitmap.imageResource(winner.victory),
                contentDescription = winner.name,
                filterQuality = FilterQuality.None,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .graphicsLayer(scaleX = if (winner.mirrorToFace(facingRight = true)) -1f else 1f)
            )

            Column(
                Modifier.weight(1f).pixelPanel().padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(if (playerWon) R.string.victory_win else R.string.victory_lose),
                    style = pixelTextStyle(30.sp, if (playerWon) PixelYellow else Color(0xFFFF6B5E))
                )
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.victory_winner, winner.name), style = pixelTextStyle(12.sp), textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                SubmissionStatus(submission)
                Spacer(Modifier.height(20.dp))
                PixelButton(stringResource(R.string.victory_rematch), onRematch, face = PixelRed, fontSize = 16.sp)
                Spacer(Modifier.height(12.dp))
                PixelButton(stringResource(R.string.victory_menu), onMenu, sound = Sfx.UI_BACK)
            }
        }
    }
}

@Composable
private fun SubmissionStatus(state: SubmissionState) {
    val text = when (state) {
        SubmissionState.IDLE -> ""
        SubmissionState.SENDING -> stringResource(R.string.submission_sending)
        SubmissionState.SAVED -> stringResource(R.string.submission_saved)
        SubmissionState.SAVED_OFFLINE -> stringResource(R.string.submission_saved_offline)
        SubmissionState.FAILED -> stringResource(R.string.submission_failed)
    }
    val color = if (state == SubmissionState.FAILED) Color(0xFFFF6B5E) else PixelMuted
    Text(text, style = pixelTextStyle(9.sp, color), textAlign = TextAlign.Center)
}
