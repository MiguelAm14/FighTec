package com.example.fightec.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fightec.entities.GameCatalog
import com.example.fightec.viewmodels.MenuViewModel
import kotlinx.coroutines.delay

@Composable
fun MenuScreen(
    onPlay: () -> Unit,
    onRanking: () -> Unit,
    onHistory: () -> Unit,
    onProfile: () -> Unit,
    vm: MenuViewModel = viewModel(factory = MenuViewModel.Factory)
) {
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

        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PixelLogo(maxWidth = logoWidth)
            Spacer(Modifier.height(14.dp))
            Text("TORNEO ARCADE ESCOLAR", style = pixelTextStyle(12.sp, PixelYellow))
            Spacer(Modifier.height(30.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelArrow(pointsRight = true, Modifier.alpha(if (cursorOn) 1f else 0f))
                Spacer(Modifier.width(12.dp))
                PixelButton("JUGAR", onPlay, face = PixelRed, fontSize = 20.sp, modifier = Modifier.width(240.dp))
                Spacer(Modifier.width(33.dp))   // balances the cursor, so JUGAR stays centered
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PixelButton("RANKING", onRanking)
                PixelButton("HISTORIAL", onHistory)
                PixelButton("PERFIL", onProfile)
            }
        }
    }
}
