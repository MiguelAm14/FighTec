package com.example.fightec.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fightec.R
import com.example.fightec.entities.CharacterInfo
import com.example.fightec.entities.GameCatalog
import com.example.fightec.entities.Sfx

/** [onFight] gets the chosen arena's ID, or null for "Al azar" (and-006, ARENA-04). */
@Composable
fun CharacterSelectScreen(
    onFight: (playerId: Int, arenaId: Int?) -> Unit,
    onBack: () -> Unit
) {
    var selectedId by remember { mutableIntStateOf(GameCatalog.characters.first().id) }
    // 0 is "Al azar"; n is GameCatalog.arenas[n - 1]. Saveable, so it survives the fight (ARENA-03).
    var arenaChoice by rememberSaveable { mutableIntStateOf(0) }
    // The backdrop shows the chosen arena; for "Al azar", the entrance (and-007, MENU-08)
    val backdrop = GameCatalog.arenas.getOrNull(arenaChoice - 1) ?: GameCatalog.arena(1)

    Box(Modifier.fillMaxSize().background(Color(0xFF14121F))) {
        RetroBackdrop(backdrop, dim = 0.72f)
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(R.string.select_title), style = pixelTextStyle(20.sp, PixelYellow))
            Spacer(Modifier.height(12.dp))

            Row(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GameCatalog.characters.forEach { c ->
                    CharacterCard(
                        character = c,
                        selected = c.id == selectedId,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) { selectedId = c.id }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PixelButton(stringResource(R.string.common_back), onBack, sound = Sfx.UI_BACK)

                Spacer(Modifier.weight(1f))

                ArenaPicker(choice = arenaChoice, onChoice = { arenaChoice = it })

                Spacer(Modifier.weight(1f))

                PixelButton(
                    stringResource(R.string.select_fight),
                    onClick = { onFight(selectedId, GameCatalog.arenas.getOrNull(arenaChoice - 1)?.id) },
                    face = PixelRed,
                    fontSize = 16.sp
                )
            }
        }
    }
}

/** ◀ thumbnail + name ▶ over "Al azar" and every arena, in a loop (ARENA-03). */
@Composable
private fun ArenaPicker(choice: Int, onChoice: (Int) -> Unit) {
    val arenas = GameCatalog.arenas
    val options = arenas.size + 1
    val arena = arenas.getOrNull(choice - 1)
    val arrowPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    val previousDescription = stringResource(R.string.select_arena_previous_cd)
    val nextDescription = stringResource(R.string.select_arena_next_cd)

    Row(verticalAlignment = Alignment.CenterVertically) {
        PixelButtonBox(
            onClick = { onChoice((choice - 1 + options) % options) },
            modifier = Modifier.semantics { contentDescription = previousDescription },
            contentPadding = arrowPadding,
            sound = Sfx.UI_MOVE
        ) {
            PixelArrow(pointsRight = false, pixel = 2.dp)
        }
        Column(Modifier.width(190.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // 126x56 dp inside the frame keeps the arenas' 20:9 shape
            Box(Modifier.pixelPanel(PixelOutline, border = PixelYellow).padding(3.dp)) {
                val thumb = Modifier.width(126.dp).height(56.dp)
                if (arena == null) {
                    Box(thumb.background(Color(0xFF231E36)), contentAlignment = Alignment.Center) {
                        Text("?", style = pixelTextStyle(24.sp, PixelYellow))
                    }
                } else {
                    Image(
                        bitmap = ImageBitmap.imageResource(arena.image),
                        contentDescription = stringResource(arena.name),
                        filterQuality = FilterQuality.None,
                        contentScale = ContentScale.Crop,
                        modifier = thumb
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(arena?.name ?: R.string.select_random),
                style = pixelTextStyle(8.sp),
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
        PixelButtonBox(
            onClick = { onChoice((choice + 1) % options) },
            modifier = Modifier.semantics { contentDescription = nextDescription },
            contentPadding = arrowPadding,
            sound = Sfx.UI_MOVE
        ) {
            PixelArrow(pointsRight = true, pixel = 2.dp)
        }
    }
}

@Composable
private fun CharacterCard(
    character: CharacterInfo,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val sounds = LocalSoundPlayer.current
    Column(
        modifier
            .pixelPanel(
                fill = if (selected) Color(0xD93D3560) else Color(0xB3231E36),
                border = if (selected) PixelYellow else PixelOutline,
                borderWidth = if (selected) 4.dp else 3.dp
            )
            .clickable {
                sounds?.play(Sfx.UI_MOVE)  // SOUND-07
                onClick()
            }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            bitmap = ImageBitmap.imageResource(character.attack),
            contentDescription = character.name,
            filterQuality = FilterQuality.None,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer(scaleX = if (character.mirrorToFace(facingRight = true)) -1f else 1f)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            character.name,
            style = pixelTextStyle(9.sp, if (selected) PixelYellow else Color.White),
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}
