package com.example.fightec.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fightec.R
import com.example.fightec.entities.CharacterInfo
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
        val logoMaxWidthPx = with(LocalDensity.current) { (maxWidth * 0.52f).toPx() }
        Image(
            bitmap = ImageBitmap.imageResource(arena.image),
            contentDescription = null,
            filterQuality = FilterQuality.None,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Darker at the top and bottom, so the logo and the buttons read over any arena
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0xD90A0814), 0.45f to Color(0x800A0814), 1f to Color(0xE60A0814)
                )
            ).scanlines()
        )

        MenuFighter(fighters[0], facingRight = true, Modifier.align(Alignment.BottomStart))
        MenuFighter(fighters[1], facingRight = false, Modifier.align(Alignment.BottomEnd))

        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PixelLogo(maxWidthPx = logoMaxWidthPx)
            Spacer(Modifier.height(14.dp))
            Text("TORNEO ARCADE ESCOLAR", style = pixelTextStyle(12.sp, PixelYellow))
            Spacer(Modifier.height(30.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelCursor(Modifier.alpha(if (cursorOn) 1f else 0f))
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

/** The FIGHTEC logo, scaled by a whole number so every art pixel is the same size (MENU-02). */
@Composable
private fun PixelLogo(maxWidthPx: Float) {
    val logo = ImageBitmap.imageResource(R.drawable.menu_logo)
    val scale = (maxWidthPx / logo.width).toInt().coerceAtLeast(1)
    val density = LocalDensity.current
    Image(
        bitmap = logo,
        contentDescription = "FIGHTEC",
        filterQuality = FilterQuality.None,
        modifier = with(density) { Modifier.size((logo.width * scale).toDp(), (logo.height * scale).toDp()) }
    )
}

/** A right-pointing triangle made of pixel columns, with a dark outline (MENU-03). */
@Composable
private fun PixelCursor(modifier: Modifier) {
    // A 7 x 13 grid of square pixels: column c of the outline covers rows c..12-c, and the
    // yellow fill sits one pixel inside it.
    Canvas(modifier.size(21.dp, 39.dp)) {
        val p = size.width / 7
        for (c in 0..6) drawRect(PixelOutline, Offset(c * p, c * p), Size(p, (13 - 2 * c) * p))
        for (c in 1..5) drawRect(PixelYellow, Offset(c * p, (c + 1) * p), Size(p, (11 - 2 * c) * p))
    }
}

@Composable
private fun MenuFighter(character: CharacterInfo, facingRight: Boolean, modifier: Modifier) {
    // The sprites are drawn facing right unless facesRight is false (see CharacterSelectScreen)
    val flip = if (character.facesRight) !facingRight else facingRight
    Image(
        bitmap = ImageBitmap.imageResource(character.attack),
        contentDescription = null,
        filterQuality = FilterQuality.None,
        modifier = modifier
            .fillMaxHeight(0.78f)
            .aspectRatio(1f)
            .graphicsLayer(scaleX = if (flip) -1f else 1f)
    )
}
