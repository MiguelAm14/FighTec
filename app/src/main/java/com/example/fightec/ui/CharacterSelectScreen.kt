package com.example.fightec.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fightec.entities.CharacterInfo
import com.example.fightec.entities.GameCatalog

/** [onFight] gets the chosen arena's ID, or null for "Al azar" (and-006, ARENA-04). */
@Composable
fun CharacterSelectScreen(
    onFight: (playerId: Int, arenaId: Int?) -> Unit,
    onBack: () -> Unit
) {
    var selectedId by remember { mutableIntStateOf(GameCatalog.characters.first().id) }
    // 0 is "Al azar"; n is GameCatalog.arenas[n - 1]. Saveable, so it survives the fight (ARENA-03).
    var arenaChoice by rememberSaveable { mutableIntStateOf(0) }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF14121F)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("ELIGE TU LUCHADOR", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))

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

        Spacer(Modifier.height(8.dp))

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(onClick = onBack) { Text("Atrás") }

            Spacer(Modifier.weight(1f))

            ArenaPicker(choice = arenaChoice, onChoice = { arenaChoice = it })

            Spacer(Modifier.weight(1f))

            Button(onClick = {
                onFight(selectedId, GameCatalog.arenas.getOrNull(arenaChoice - 1)?.id)
            }) {
                Text("¡PELEAR!", fontSize = 18.sp)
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

    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onChoice((choice - 1 + options) % options) }) {
            Text("◀", color = Color.White, fontSize = 20.sp)
        }
        Column(Modifier.width(150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // 120x54 dp keeps the arenas' 20:9 shape
            val thumb = Modifier.width(120.dp).height(54.dp).border(2.dp, Color(0xFFFFC107))
            if (arena == null) {
                Box(thumb.background(Color.White.copy(alpha = 0.07f)), contentAlignment = Alignment.Center) {
                    Text("?", color = Color(0xFFFFC107), fontSize = 30.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Image(
                    bitmap = ImageBitmap.imageResource(arena.image),
                    contentDescription = arena.name,
                    filterQuality = FilterQuality.None,
                    contentScale = ContentScale.Crop,
                    modifier = thumb
                )
            }
            Text(arena?.name ?: "Al azar", color = Color.White, fontSize = 13.sp, maxLines = 1)
        }
        TextButton(onClick = { onChoice((choice + 1) % options) }) {
            Text("▶", color = Color.White, fontSize = 20.sp)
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
    Column(
        modifier
            .background(Color.White.copy(alpha = if (selected) 0.18f else 0.07f))
            .border(3.dp, if (selected) Color(0xFFFFC107) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(8.dp),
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
                .graphicsLayer(scaleX = if (character.facesRight) 1f else -1f)
        )
        Text(character.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}