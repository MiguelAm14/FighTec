package com.example.fightec.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fightec.R
import com.example.fightec.entities.ArenaInfo
import com.example.fightec.entities.AudioSettings
import com.example.fightec.entities.CharacterInfo
import com.example.fightec.entities.Sfx
import kotlinx.coroutines.delay

// 16-bit look shared by every screen (and-007): pixel font, buttons, panels and backdrops.

/** Press Start 2P, under the SIL Open Font License (assets/licenses/PressStart2P-OFL.txt). */
val PixelFont = FontFamily(Font(R.font.press_start_2p))

val PixelOutline = Color(0xFF1C0A22)
val PixelRed = Color(0xFFD0342C)
val PixelBlue = Color(0xFF2B4C9B)
val PixelYellow = Color(0xFFFFC107)
val PixelGreen = Color(0xFF5DBB4C)
val PixelMuted = Color(0xFFB8B4CC)
val PixelPanelFill = Color(0xE6231E36)

/** Pixel font text with a hard drop shadow, like the text of an arcade screen. */
fun pixelTextStyle(size: TextUnit, color: Color = Color.White) = TextStyle(
    fontFamily = PixelFont,
    fontSize = size,
    // A little air between lines, since the font fills its whole em square
    lineHeight = size * 1.4f,
    color = color,
    shadow = Shadow(PixelOutline, offset = Offset(4f, 4f), blurRadius = 0f)
)

/**
 * A square button with a thick outline, cut corners and a light and a dark edge. It sinks
 * into its base while pressed, so the press reads without a ripple.
 */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    face: Color = PixelBlue,
    fontSize: TextUnit = 12.sp,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    sound: Sfx? = Sfx.UI_CONFIRM
) {
    PixelButtonBox(onClick, modifier, face, enabled, contentPadding, sound) {
        Text(text, style = pixelTextStyle(fontSize, if (enabled) Color.White else PixelMuted))
    }
}

/**
 * [PixelButton] with any content, such as a [PixelArrow]. A tap plays [sound]: "confirm" by
 * default, [Sfx.UI_BACK] for going back and [Sfx.UI_MOVE] for arrows and choices (and-008, SOUND-07).
 */
@Composable
fun PixelButtonBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    face: Color = PixelBlue,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    sound: Sfx? = Sfx.UI_CONFIRM,
    content: @Composable BoxScope.() -> Unit
) {
    val sounds = LocalSoundPlayer.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth = 4.dp
    val fill = if (enabled) face else Color(0xFF55506A)

    Box(
        modifier
            .clickable(
                interactionSource = interaction, indication = null, enabled = enabled,
                role = Role.Button,
                onClick = {
                    sound?.let { sounds?.play(it) }
                    onClick()
                }
            )
            .padding(bottom = depth)
            // The base under the face: what is left visible below it is the button's depth
            .drawBehind {
                pixelRect(PixelOutline, Offset(0f, depth.toPx()), size, 3.dp.toPx())
            }
            .offset(y = if (pressed) depth else 0.dp)
            .drawBehind { bevelBox(fill, PixelOutline, 3.dp.toPx(), edge = 3.dp.toPx()) }
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/** A panel with a pixel outline and a thin light top and dark bottom edge, for cards and rows. */
fun Modifier.pixelPanel(
    fill: Color = PixelPanelFill,
    border: Color = PixelOutline,
    borderWidth: Dp = 3.dp
) = drawBehind { bevelBox(fill, border, borderWidth.toPx(), edge = 2.dp.toPx()) }

private fun DrawScope.bevelBox(fill: Color, border: Color, p: Float, edge: Float) {
    // The outline is a frame, not a filled rectangle, so a see-through fill stays see-through.
    // Its corner pixels are left out, which rounds the box the pixel-art way.
    drawRect(border, Offset(p, 0f), Size(size.width - 2 * p, p))
    drawRect(border, Offset(p, size.height - p), Size(size.width - 2 * p, p))
    drawRect(border, Offset(0f, p), Size(p, size.height - 2 * p))
    drawRect(border, Offset(size.width - p, p), Size(p, size.height - 2 * p))
    val inner = Size(size.width - 2 * p, size.height - 2 * p)
    drawRect(fill, Offset(p, p), inner)
    drawRect(lighten(fill), Offset(p, p), Size(inner.width, edge))
    drawRect(lighten(fill), Offset(p, p), Size(edge, inner.height))
    drawRect(darken(fill), Offset(p, size.height - p - edge), Size(inner.width, edge))
    drawRect(darken(fill), Offset(size.width - p - edge, p), Size(edge, inner.height))
}

/** A rectangle with its four corner pixels cut out. */
private fun DrawScope.pixelRect(color: Color, topLeft: Offset, size: Size, p: Float) {
    drawRect(color, Offset(topLeft.x + p, topLeft.y), Size(size.width - 2 * p, size.height))
    drawRect(color, Offset(topLeft.x, topLeft.y + p), Size(size.width, size.height - 2 * p))
}

private fun lighten(c: Color) = Color(
    red = c.red + (1 - c.red) * 0.3f, green = c.green + (1 - c.green) * 0.3f,
    blue = c.blue + (1 - c.blue) * 0.3f, alpha = c.alpha
)

private fun darken(c: Color) = Color(red = c.red * 0.6f, green = c.green * 0.6f, blue = c.blue * 0.6f, alpha = c.alpha)

/** Faint horizontal lines over the content, like a CRT screen. */
fun Modifier.scanlines(alpha: Float = 0.14f) = drawWithContent {
    drawContent()
    val step = 3.dp.toPx()
    val line = 1.dp.toPx()
    var y = 0f
    while (y < size.height) {
        drawRect(Color.Black.copy(alpha = alpha), Offset(0f, y), Size(size.width, line))
        y += step
    }
}

/**
 * An arena as the screen's background, darkened so the content reads over it. [dim] is how
 * dark the middle of the screen gets: list screens use more than the title screens.
 */
@Composable
fun RetroBackdrop(arena: ArenaInfo, dim: Float = 0.5f) {
    Image(
        bitmap = ImageBitmap.imageResource(arena.image),
        contentDescription = null,
        filterQuality = FilterQuality.None,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
    )
    val night = Color(0xFF0A0814)
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to night.copy(alpha = 0.85f),
                0.45f to night.copy(alpha = dim),
                1f to night.copy(alpha = 0.9f)
            )
        ).scanlines()
    )
}

/** The FIGHTEC logo, scaled by a whole number so every art pixel is the same size (MENU-02). */
@Composable
fun PixelLogo(maxWidth: Dp) {
    val logo = ImageBitmap.imageResource(R.drawable.menu_logo)
    val density = LocalDensity.current
    val scale = with(density) { (maxWidth.toPx() / logo.width).toInt().coerceAtLeast(1) }
    Image(
        bitmap = logo,
        contentDescription = "FIGHTEC",
        filterQuality = FilterQuality.None,
        modifier = with(density) { Modifier.size((logo.width * scale).toDp(), (logo.height * scale).toDp()) }
    )
}

/** A fighter of a title screen, standing on the bottom edge and facing the given way. */
@Composable
fun TitleFighter(character: CharacterInfo, facingRight: Boolean, modifier: Modifier, heightFraction: Float = 0.78f) {
    Image(
        bitmap = ImageBitmap.imageResource(character.attack),
        contentDescription = null,
        filterQuality = FilterQuality.None,
        modifier = modifier
            .fillMaxHeight(heightFraction)
            .aspectRatio(1f)
            .graphicsLayer(scaleX = if (character.mirrorToFace(facingRight)) -1f else 1f)
    )
}

/** Whether the sprite must be mirrored so the character looks right ([facingRight]) or left. */
fun CharacterInfo.mirrorToFace(facingRight: Boolean) = facesRight != facingRight

/**
 * A triangle made of pixel columns with a dark outline, pointing right or left. The font's own
 * arrows do not look like pixel art.
 */
@Composable
fun PixelArrow(pointsRight: Boolean, modifier: Modifier = Modifier, color: Color = PixelYellow, pixel: Dp = 3.dp) {
    // A 7 x 13 grid: column c of the outline covers rows c..12-c, the fill sits one pixel inside
    Canvas(modifier.size(pixel * 7, pixel * 13)) {
        val p = pixel.toPx()
        fun col(c: Int) = if (pointsRight) c * p else (6 - c) * p
        for (c in 0..6) drawRect(PixelOutline, Offset(col(c), c * p), Size(p, (13 - 2 * c) * p))
        for (c in 1..5) drawRect(color, Offset(col(c), (c + 1) * p), Size(p, (11 - 2 * c) * p))
    }
}

/** A row of blocks lit one after another, in steps: the 16-bit version of a spinner. */
@Composable
fun PixelLoader(modifier: Modifier = Modifier, color: Color = PixelYellow) {
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(120)
            step = (step + 1) % 8
        }
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(8) { i ->
            val lit = i == step || i == (step + 7) % 8
            Box(
                Modifier.size(10.dp)
                    .background(PixelOutline)
                    .padding(2.dp)
                    .background(if (lit) color else color.copy(alpha = 0.25f))
            )
        }
    }
}

/** A square avatar with the first letter of the name (and-003 §2), in pixel style. */
@Composable
fun PixelAvatar(name: String, size: Dp = 36.dp) {
    Box(
        Modifier.size(size).pixelPanel(PixelYellow, borderWidth = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().take(1).uppercase().ifEmpty { "?" },
            style = pixelTextStyle((size.value / 2.4f).sp, PixelOutline).copy(shadow = null)
        )
    }
}

/** Padding of the small icon buttons: the mute button and the volume arrows. */
private val IconButtonPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)

/**
 * Mutes and unmutes the music (and-009, TUNE-08): a pixel speaker with waves while the music
 * plays, crossed out and on red while it is muted. In the fight [sound] is null, because the
 * fight's controls make no interface sound (TUNE-09).
 */
@Composable
fun MuteButton(muted: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, sound: Sfx? = Sfx.UI_MOVE) {
    val description = stringResource(if (muted) R.string.music_unmute else R.string.music_mute)
    PixelButtonBox(
        onToggle,
        modifier.semantics { contentDescription = description },
        face = if (muted) PixelRed else PixelBlue,
        contentPadding = IconButtonPadding,
        sound = sound
    ) { PixelSpeaker(muted) }
}

/** An 11 x 9 grid: the box and the cone on the left, three waves or a cross on the right. */
@Composable
private fun PixelSpeaker(muted: Boolean, pixel: Dp = 2.dp, color: Color = Color.White) {
    Canvas(Modifier.size(pixel * 11, pixel * 9)) {
        val p = pixel.toPx()
        fun column(c: Int, fromRow: Int, rows: Int = 1) =
            drawRect(color, Offset(c * p, fromRow * p), Size(p, rows * p))
        column(0, 3, 3); column(1, 3, 3)                       // box
        column(2, 2, 5); column(3, 1, 7); column(4, 0, 9)      // cone
        if (muted) {
            for (i in 0..4) { column(6 + i, 2 + i); column(10 - i, 2 + i) }
        } else {
            column(6, 3, 3); column(8, 2, 5); column(10, 1, 7)
        }
    }
}

/**
 * A volume control (and-009, TUNE-07): ◀ and ▶ around ten blocks, one per step of 10 %, and the
 * percentage. [dimmed] greys the blocks out, for the muted music. With [sound] null the arrows
 * make no sound of their own, so the caller can play a sample at the new volume.
 */
@Composable
fun PixelVolumeMeter(
    volume: Int,
    description: String,
    onDown: () -> Unit,
    onUp: () -> Unit,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    sound: Sfx? = Sfx.UI_MOVE
) {
    val percent = stringResource(R.string.settings_percent, volume)
    val down = stringResource(R.string.settings_down_cd, description)
    val up = stringResource(R.string.settings_up_cd, description)
    val lit = volume / AudioSettings.STEP
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PixelButtonBox(onDown, Modifier.semantics { contentDescription = down }, contentPadding = IconButtonPadding, sound = sound) {
            PixelArrow(pointsRight = false, color = Color.White, pixel = 2.dp)
        }
        Row(
            Modifier.clearAndSetSemantics {
                contentDescription = description
                stateDescription = percent
            },
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(AudioSettings.MAX_VOLUME / AudioSettings.STEP) { i ->
                val fill = when {
                    i >= lit -> Color(0xFF3A3450)
                    dimmed -> PixelMuted
                    else -> PixelYellow
                }
                Box(Modifier.size(width = 14.dp, height = 24.dp).background(PixelOutline).padding(3.dp).background(fill))
            }
        }
        PixelButtonBox(onUp, Modifier.semantics { contentDescription = up }, contentPadding = IconButtonPadding, sound = sound) {
            PixelArrow(pointsRight = true, color = Color.White, pixel = 2.dp)
        }
        Text(
            percent,
            style = pixelTextStyle(12.sp, if (dimmed) PixelMuted else Color.White),
            textAlign = TextAlign.End,
            modifier = Modifier.width(72.dp)
        )
    }
}
