package com.example.fightec.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fightec.R
import com.example.fightec.entities.ArenaInfo
import com.example.fightec.entities.AttackType
import com.example.fightec.entities.CharacterInfo
import com.example.fightec.entities.Fighter
import com.example.fightec.entities.Winner
import com.example.fightec.viewmodels.FightViewModel
import com.example.fightec.viewmodels.SettingsViewModel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FightArenaScreen(
    playerChar: CharacterInfo,
    enemyChar: CharacterInfo,
    arena: ArenaInfo,
    onFightEnd: (playerWon: Boolean) -> Unit,
    vm: FightViewModel = viewModel(factory = FightViewModel.Factory),
    settingsVm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val settings by settingsVm.settings.collectAsState()
    val player by vm.player.collectAsState()
    val enemy by vm.enemy.collectAsState()
    val winner by vm.winner.collectAsState()
    val shake by vm.shake.collectAsState()
    val sounds = LocalSoundPlayer.current
    val music = LocalMusicPlayer.current

    LaunchedEffect(Unit) {
        // Listening starts before the fight does, so FIGHT_START of the first frame is heard (and-008)
        launch(start = CoroutineStart.UNDISPATCHED) { vm.sounds.collect { sounds?.play(it) } }
        vm.startFight()
    }

    // Al terminar la pelea, deja ver la pose de victoria 2.5 s y pasa a la pantalla de resultado.
    // La música del escenario se corta con el KO (SOUND-04).
    LaunchedEffect(winner) {
        if (winner != null) {
            music?.stop()
            delay(2500)
            onFightEnd(winner == Winner.PLAYER)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val unit: Dp = maxWidth / FightViewModel.WORLD_WIDTH

        // Escena (arena + luchadores): es lo que se sacude con el especial
        val shakeOffset = if (shake > 0) (if (shake % 2 == 0) 10f else -10f) else 0f
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer(translationX = shakeOffset, translationY = shakeOffset / 2)
        ) {
            // Pixel art at 320x144: scaled up without smoothing, like the sprites (ARENA-02)
            Image(
                bitmap = ImageBitmap.imageResource(arena.image),
                contentDescription = null,
                filterQuality = FilterQuality.None,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            FighterSprite(
                player, enemy, playerChar,
                isWinner = winner == Winner.PLAYER, isLoser = winner == Winner.ENEMY, unit = unit
            )
            FighterSprite(
                enemy, player, enemyChar,
                isWinner = winner == Winner.ENEMY, isLoser = winner == Winner.PLAYER, unit = unit
            )
        }

        // Barras de vida y energía, con el nombre de cada luchador (and-007, MENU-10).
        // Las del rival se vacían hacia la derecha, como en los juegos de pelea.
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(playerChar.name, style = pixelTextStyle(10.sp))
                StatBar(player.hp, Color(0xFFE8382E), 18.dp)
                StatBar(player.energy, PixelYellow, 10.dp, modifier = Modifier.fillMaxWidth(0.6f))
            }
            // Mutes the music without stopping the fight, and makes no interface sound (TUNE-09)
            MuteButton(settings.musicMuted, settingsVm::toggleMute, sound = null)
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(enemyChar.name, style = pixelTextStyle(10.sp))
                StatBar(enemy.hp, Color(0xFFE8382E), 18.dp, fromRight = true)
                StatBar(enemy.energy, PixelYellow, 10.dp, fromRight = true, modifier = Modifier.fillMaxWidth(0.6f))
            }
        }

        // Controles: izquierda (movimiento), un poco más hacia la derecha
        Row(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 56.dp, top = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HoldButton("◀", stringResource(R.string.fight_cd_left)) { pressed -> vm.setMoveDirection(if (pressed) -1 else 0) }
            HoldButton("▶", stringResource(R.string.fight_cd_right)) { pressed -> vm.setMoveDirection(if (pressed) 1 else 0) }
        }

        // Controles: derecha (acciones)
        Row(
            Modifier.align(Alignment.BottomEnd).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HoldButton("🛡", stringResource(R.string.fight_cd_block)) { pressed -> vm.setBlocking(pressed) }
            HoldButton("⬆", stringResource(R.string.fight_cd_jump)) { pressed -> if (pressed) vm.jump() }
            HoldButton("👊", stringResource(R.string.fight_cd_punch)) { pressed -> if (pressed) vm.punch() }
            HoldButton("🦶", stringResource(R.string.fight_cd_kick)) { pressed -> if (pressed) vm.kick() }
            HoldButton(
                "⭐",
                stringResource(R.string.fight_cd_special),
                background = if (player.energy >= FightViewModel.MAX_ENERGY)
                    Color(0xFFFFC107).copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.5f)
            ) { pressed -> if (pressed) vm.special() }
        }

        // Mensaje de fin de pelea
        if (winner != null) {
            Text(
                stringResource(if (winner == Winner.PLAYER) R.string.fight_win else R.string.fight_lose),
                style = pixelTextStyle(32.sp, if (winner == Winner.PLAYER) PixelYellow else Color(0xFFFF6B5E)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .pixelPanel()
                    .padding(horizontal = 32.dp, vertical = 20.dp)
            )
        }
    }
}

@Composable
private fun BoxScope.FighterSprite(
    fighter: Fighter, opponent: Fighter, character: CharacterInfo,
    isWinner: Boolean, isLoser: Boolean, unit: Dp
) {
    val isFacingLeft = fighter.x > opponent.x
    val flip = if (character.facesRight) isFacingLeft else !isFacingLeft
    val sprite = when {
        isWinner -> character.victory
        isLoser || fighter.isHurt -> character.hurt
        else -> character.attack
    }
    val lungeSize = when (fighter.attackType) {
        AttackType.SPECIAL -> 40f
        AttackType.KICK -> 25f
        else -> 15f
    }
    val lunge = if (fighter.isAttacking) (if (isFacingLeft) -lungeSize else lungeSize) else 0f
    val drawX = (fighter.x + lunge).coerceIn(0f, FightViewModel.MAX_X)

    val tint = when {
        fighter.isHurt -> ColorFilter.tint(Color.Red.copy(alpha = 0.4f), BlendMode.SrcAtop)
        fighter.isBlocking -> ColorFilter.tint(Color(0xFF3399FF).copy(alpha = 0.45f), BlendMode.SrcAtop)
        fighter.attackType == AttackType.SPECIAL ->
            ColorFilter.tint(Color(0xFFFFC107).copy(alpha = 0.4f), BlendMode.SrcAtop)
        else -> null
    }

    // Drawn larger than the fighter's box, with the feet on the same spot: only the look
    // changes, the hits still use the distance between the fighters (ARENA-06).
    val spriteSize = FightViewModel.FIGHTER_WIDTH * SPRITE_SCALE
    val spriteX = drawX - (spriteSize - FightViewModel.FIGHTER_WIDTH) / 2

    Image(
        bitmap = ImageBitmap.imageResource(sprite),
        contentDescription = character.name,
        filterQuality = FilterQuality.None,
        colorFilter = tint,
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(bottom = 90.dp)
            .offset(x = unit * spriteX, y = -(unit * fighter.y))
            .size(unit * spriteSize)
            .graphicsLayer(scaleX = if (flip) -1f else 1f)
    )
}

/** How much larger the sprite is drawn than the fighter's box (ARENA-06). */
private const val SPRITE_SCALE = 1.3f

/** A pixel bar: dark outline, empty part, fill with a light top line. [fromRight] fills it from the right. */
@Composable
private fun StatBar(value: Int, color: Color, height: Dp, modifier: Modifier = Modifier, fromRight: Boolean = false) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(PixelOutline)
            .padding(3.dp)
            .background(Color(0xFF3A3450)),
        contentAlignment = if (fromRight) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(value / 100f)
                .background(color)
                .drawBehind {
                    drawRect(Color.White.copy(alpha = 0.35f), size = Size(size.width, size.height / 3))
                }
        )
    }
}

@Composable
private fun HoldButton(
    label: String,
    description: String,
    modifier: Modifier = Modifier,
    background: Color = Color.Black.copy(alpha = 0.5f),
    onPress: (Boolean) -> Unit
) {
    // Same outline as the pixel buttons, see-through so the fight shows behind (MENU-10)
    Box(
        modifier = modifier
            .size(72.dp)
            .pixelPanel(fill = background, border = PixelOutline.copy(alpha = 0.8f))
            // TalkBack reads the name of the action, not the emoji (I18N-03)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
            }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    onPress(true)
                    tryAwaitRelease()
                    onPress(false)
                })
            },
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontSize = 26.sp) }
}