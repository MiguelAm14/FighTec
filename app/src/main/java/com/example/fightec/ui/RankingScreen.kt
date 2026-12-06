package com.example.fightec.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fightec.entities.RankingEntry
import com.example.fightec.ui.components.Accent
import com.example.fightec.ui.components.EmptyView
import com.example.fightec.ui.components.InitialAvatar
import com.example.fightec.ui.components.MutedText
import com.example.fightec.ui.components.ScreenFrame
import com.example.fightec.ui.components.SmallButtonPadding
import com.example.fightec.ui.components.StateContent
import com.example.fightec.ui.components.listCard
import com.example.fightec.ui.components.formatPercent
import com.example.fightec.viewmodels.RankingViewModel

@Composable
fun RankingScreen(
    onBack: () -> Unit,
    vm: RankingViewModel = viewModel(factory = RankingViewModel.Factory)
) {
    val state by vm.state.collectAsState()
    val refreshing by vm.isRefreshing.collectAsState()

    ScreenFrame(
        title = "RANKING",
        onBack = onBack,
        action = {
            PixelButton(
                if (refreshing) "Actualizando…" else "Actualizar",
                onClick = vm::load,
                enabled = !refreshing,
                contentPadding = SmallButtonPadding
            )
        }
    ) {
        StateContent(state, onRetry = vm::load) { data ->
            if (data.entries.isEmpty()) {
                EmptyView("Aún no hay peleas registradas")
            } else {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(data.entries, key = { it.userId }) { entry ->
                        RankingRow(entry, isMe = entry.userId == data.myUserId)
                    }
                }
            }
        }
    }
}

@Composable
private fun RankingRow(entry: RankingEntry, isMe: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .listCard(highlight = isMe)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("${entry.position}", style = pixelTextStyle(16.sp, Accent), modifier = Modifier.width(48.dp))
        InitialAvatar(entry.name)
        Spacer(Modifier.width(12.dp))
        Text(
            if (isMe) "${entry.name} (tú)" else entry.name,
            style = pixelTextStyle(12.sp, if (isMe) Accent else Color.White),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Figure("${entry.wins}", "victorias")
        Figure("${entry.losses}", "derrotas")
        Figure(formatPercent(entry.winRate), "ganadas")
    }
}

@Composable
private fun Figure(value: String, label: String) {
    Text(value, style = pixelTextStyle(12.sp), textAlign = TextAlign.End, modifier = Modifier.width(56.dp))
    Spacer(Modifier.width(8.dp))
    Text(label, style = pixelTextStyle(8.sp, MutedText), modifier = Modifier.width(80.dp))
}
