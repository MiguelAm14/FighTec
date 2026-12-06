package com.example.fightec.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fightec.entities.PlayerStats
import com.example.fightec.entities.User
import com.example.fightec.ui.components.CardBackground
import com.example.fightec.ui.components.InitialAvatar
import com.example.fightec.ui.components.MutedText
import com.example.fightec.ui.components.ScreenFrame
import com.example.fightec.ui.components.StateContent
import com.example.fightec.ui.components.characterName
import com.example.fightec.ui.components.formatDuration
import com.example.fightec.ui.components.formatPercent
import com.example.fightec.viewmodels.ProfileViewModel
import kotlin.math.roundToInt

@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    vm: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory)
) {
    val state by vm.state.collectAsState()
    val signingOut by vm.signingOut.collectAsState()

    // "Cerrar sesión" lives in the header so it also works while loading or without connection.
    ScreenFrame(
        title = "PERFIL",
        onBack = onBack,
        action = { Button(onClick = vm::logout, enabled = !signingOut) { Text("Cerrar sesión") } }
    ) {
        StateContent(state, onRetry = vm::load) { data ->
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                UserColumn(data.user, Modifier.weight(1f).fillMaxHeight())
                StatsColumn(data.stats, Modifier.weight(2f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun UserColumn(user: User, modifier: Modifier) {
    Column(
        modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(16.dp))
        InitialAvatar(user.name, size = 88.dp)
        Spacer(Modifier.height(12.dp))
        Text(user.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(user.email, color = MutedText, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun StatsColumn(stats: PlayerStats, modifier: Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatsRow(
            "Peleas" to "${stats.totalFights}",
            "Victorias" to "${stats.wins}",
            "Derrotas" to "${stats.losses}",
            "Ganadas" to formatPercent(stats.winRate)
        )
        StatsRow(
            "Golpes" to "${stats.totals.punches}",
            "Patadas" to "${stats.totals.kicks}",
            "Especiales" to "${stats.totals.specials}",
            "Bloqueos" to "${stats.totals.blocks}"
        )
        StatsRow(
            "Duración promedio" to formatDuration(stats.averageDurationSec.roundToInt()),
            "Personaje favorito" to (stats.favoriteCharacterId?.let(::characterName) ?: "—")
        )
    }
}

@Composable
private fun StatsRow(vararg figures: Pair<String, String>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        figures.forEach { (label, value) ->
            Column(
                Modifier
                    .weight(1f)
                    .background(CardBackground, RoundedCornerShape(8.dp))
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(label, color = MutedText, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
    }
}
