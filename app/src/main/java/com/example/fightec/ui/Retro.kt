package com.example.fightec.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fightec.R

// 16-bit look shared by the screens (and-007): pixel font, pixel buttons and scanlines.

/** Press Start 2P, under the SIL Open Font License (assets/licenses/PressStart2P-OFL.txt). */
val PixelFont = FontFamily(Font(R.font.press_start_2p))

val PixelOutline = Color(0xFF1C0A22)
val PixelRed = Color(0xFFD0342C)
val PixelBlue = Color(0xFF2B4C9B)
val PixelYellow = Color(0xFFFFC107)

/** Pixel font text with a hard drop shadow, like the text of an arcade screen. */
fun pixelTextStyle(size: TextUnit, color: Color = Color.White) = TextStyle(
    fontFamily = PixelFont,
    fontSize = size,
    lineHeight = size,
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
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth = 4.dp

    Box(
        modifier
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(bottom = depth)
            // The base under the face: what is left visible below it is the button's depth
            .drawBehind {
                val p = 3.dp.toPx()
                val d = depth.toPx()
                pixelRect(PixelOutline, Offset(0f, d), Size(size.width, size.height), p)
            }
            .offset(y = if (pressed) depth else 0.dp)
            .drawBehind {
                val p = 3.dp.toPx()
                pixelRect(PixelOutline, Offset.Zero, size, p)
                val inner = Size(size.width - 2 * p, size.height - 2 * p)
                drawRect(face, Offset(p, p), inner)
                // Light top and left edges, dark bottom and right edges
                drawRect(lighten(face), Offset(p, p), Size(inner.width, p))
                drawRect(lighten(face), Offset(p, p), Size(p, inner.height))
                drawRect(darken(face), Offset(p, size.height - 2 * p), Size(inner.width, p))
                drawRect(darken(face), Offset(size.width - 2 * p, p), Size(p, inner.height))
            }
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = pixelTextStyle(fontSize))
    }
}

/** A rectangle with its four corner pixels cut out. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.pixelRect(
    color: Color, topLeft: Offset, size: Size, p: Float
) {
    drawRect(color, Offset(topLeft.x + p, topLeft.y), Size(size.width - 2 * p, size.height))
    drawRect(color, Offset(topLeft.x, topLeft.y + p), Size(size.width, size.height - 2 * p))
}

private fun lighten(c: Color) = Color(
    red = c.red + (1 - c.red) * 0.35f, green = c.green + (1 - c.green) * 0.35f,
    blue = c.blue + (1 - c.blue) * 0.35f, alpha = c.alpha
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
