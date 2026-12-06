package com.example.fightec.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fightec.viewmodels.ErrorReason
import com.example.fightec.viewmodels.UiState

val ScreenBackground = Color(0xFF14121F)
val Accent = Color(0xFFFFC107)
val CardBackground = Color(0xFF221F33)
val MutedText = Color(0xFFB0BEC5)

/** Frame of the ranking, history and profile screens: "Atrás", title and an optional action. */
@Composable
fun ScreenFrame(
    title: String,
    onBack: () -> Unit,
    action: @Composable () -> Unit = {},
    content: @Composable () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onBack) { Text("Atrás") }
            Text(
                title,
                color = Accent,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            action()
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().weight(1f)) { content() }
    }
}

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
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Sin conexión: mostrando datos guardados", color = Accent, fontSize = 14.sp)
        TextButton(onClick = onRetry) { Text("Reintentar", color = Color.White) }
    }
}

@Composable
fun LoadingView() = Centered {
    CircularProgressIndicator(color = Accent)
    Spacer(Modifier.height(12.dp))
    Text("Conectando con el servidor…", color = Color.White, fontSize = 16.sp)
}

@Composable
fun ErrorView(reason: ErrorReason, onRetry: () -> Unit) = Centered {
    val message = when (reason) {
        ErrorReason.OFFLINE -> "Sin conexión. Revisa tu internet."
        ErrorReason.SERVER -> "El servidor no respondió. Intenta de nuevo."
    }
    Text(message, color = Color.White, fontSize = 18.sp, textAlign = TextAlign.Center)
    Spacer(Modifier.height(16.dp))
    Button(onClick = onRetry) { Text("Reintentar") }
}

@Composable
fun EmptyView(message: String) = Centered {
    Text(message, color = Color.White, fontSize = 18.sp, textAlign = TextAlign.Center)
}

/** The first letter of the name, instead of the profile photo (and-003 §2). */
@Composable
fun InitialAvatar(name: String, size: Dp = 36.dp) {
    Box(
        Modifier.size(size).background(Accent, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().take(1).uppercase().ifEmpty { "?" },
            color = ScreenBackground,
            fontSize = (size.value / 2).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) { content() }
}
