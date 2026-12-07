package com.example.fightec.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fightec.R
import com.example.fightec.entities.GameCatalog
import com.example.fightec.entities.Sfx
import com.example.fightec.ui.PixelAvatar
import com.example.fightec.ui.PixelButton
import com.example.fightec.ui.PixelLoader
import com.example.fightec.ui.PixelMuted
import com.example.fightec.ui.PixelPanelFill
import com.example.fightec.ui.PixelYellow
import com.example.fightec.ui.RetroBackdrop
import com.example.fightec.ui.pixelPanel
import com.example.fightec.ui.pixelTextStyle
import com.example.fightec.viewmodels.ErrorReason
import com.example.fightec.viewmodels.UiState

val ScreenBackground = Color(0xFF14121F)
val Accent = PixelYellow
val CardBackground = PixelPanelFill
val MutedText = PixelMuted

/**
 * Frame of the ranking, history and profile screens: "Atrás", title and an optional action,
 * over a darkened arena (and-007, MENU-07).
 */
@Composable
fun ScreenFrame(
    title: String,
    onBack: () -> Unit,
    action: @Composable () -> Unit = {},
    content: @Composable () -> Unit
) {
    val arena = remember { GameCatalog.randomArena() }
    Box(Modifier.fillMaxSize().background(ScreenBackground)) {
        RetroBackdrop(arena, dim = 0.82f)
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // The title is centered on the screen, whether or not there is an action on the right
            Box(Modifier.fillMaxWidth()) {
                Box(Modifier.align(Alignment.CenterStart)) {
                    PixelButton(stringResource(R.string.common_back), onBack, contentPadding = SmallButtonPadding, sound = Sfx.UI_BACK)
                }
                Text(title, style = pixelTextStyle(22.sp, Accent), modifier = Modifier.align(Alignment.Center))
                Box(Modifier.align(Alignment.CenterEnd)) { action() }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().weight(1f)) { content() }
        }
    }
}

/** Padding of the buttons in a screen's header, smaller than the menu's. */
val SmallButtonPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)

/** Shows the loading or error view, or [content] once there is data (and-003, SCREENS-02). */
@Composable
fun <T> StateContent(state: UiState<T>, onRetry: () -> Unit, content: @Composable (T) -> Unit) {
    when (state) {
        UiState.Loading -> LoadingView()
        is UiState.Error -> ErrorView(state.reason, onRetry)
        is UiState.Success -> Column(Modifier.fillMaxSize()) {
            if (state.isStale) StaleNotice(onRetry)
            Box(Modifier.fillMaxWidth().weight(1f)) { content(state.data) }
        }
    }
}

@Composable
private fun StaleNotice(onRetry: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(R.string.state_stale), style = pixelTextStyle(10.sp, Accent))
        Spacer(Modifier.width(12.dp))
        PixelButton(stringResource(R.string.common_retry), onRetry, fontSize = 10.sp, contentPadding = SmallButtonPadding)
    }
}

@Composable
fun LoadingView() = Centered {
    PixelLoader()
    Spacer(Modifier.height(16.dp))
    Text(stringResource(R.string.state_loading), style = pixelTextStyle(12.sp))
}

@Composable
fun ErrorView(reason: ErrorReason, onRetry: () -> Unit) = Centered {
    val message = when (reason) {
        ErrorReason.OFFLINE -> stringResource(R.string.error_offline)
        ErrorReason.SERVER -> stringResource(R.string.error_server)
    }
    Text(message, style = pixelTextStyle(12.sp), textAlign = TextAlign.Center)
    Spacer(Modifier.height(18.dp))
    PixelButton(stringResource(R.string.common_retry), onRetry)
}

@Composable
fun EmptyView(message: String) = Centered {
    Text(message, style = pixelTextStyle(12.sp), textAlign = TextAlign.Center)
}

/** The first letter of the name, instead of the profile photo (and-003 §2). */
@Composable
fun InitialAvatar(name: String, size: Dp = 36.dp) = PixelAvatar(name, size)

/** A row or card of the list screens: a pixel panel with the usual padding. */
fun Modifier.listCard(highlight: Boolean = false) =
    pixelPanel(
        fill = if (highlight) Color(0xE63D3560) else CardBackground,
        border = if (highlight) Accent else Color(0xFF1C0A22)
    )

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) { content() }
}
