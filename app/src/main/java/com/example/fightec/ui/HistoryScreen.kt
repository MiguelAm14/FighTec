package com.example.fightec.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fightec.entities.FightSummary
import com.example.fightec.ui.components.Accent
import com.example.fightec.ui.components.CardBackground
import com.example.fightec.ui.components.EmptyView
import com.example.fightec.ui.components.MutedText
import com.example.fightec.ui.components.ScreenFrame
import com.example.fightec.ui.components.StateContent
import com.example.fightec.ui.components.characterName
import com.example.fightec.ui.components.formatDuration
import com.example.fightec.ui.components.formatLocalDate
import com.example.fightec.viewmodels.HistoryViewModel

@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    vm: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory)
) {
    val state by vm.state.collectAsState()

    ScreenFrame(title = "HISTORIAL", onBack = onBack) {
        StateContent(state, onRetry = vm::load) { data ->
            if (data.pending.isEmpty() && data.fights.isEmpty()) {
                EmptyView("Todavía no has peleado. ¡Ve a jugar!")
            } else {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(data.pending, key = { it.id }) { FightRow(it, isPending = true) }
                    items(data.fights, key = { it.id }) { FightRow(it) }
                }
            }
        }
    }
}

@Composable
private fun FightRow(fight: FightSummary, isPending: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(CardBackground, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            if (fight.playerWon) "VICTORIA" else "DERROTA",
            color = if (fight.playerWon) Color(0xFF66BB6A) else Color(0xFFE53935),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(92.dp)
        )
        Text(
            "${characterName(fight.playerCharId)} vs ${characterName(fight.enemyCharId)}",
            color = Color.White,
            fontSize = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(formatDuration(fight.durationSec), color = Color.White, fontSize = 16.sp)
        Text("Vida ${fight.hpLeft}", color = Color.White, fontSize = 16.sp, modifier = Modifier.width(72.dp))
        Text(
            if (isPending) "Pendiente" else formatLocalDate(fight.createdAt),
            color = if (isPending) Accent else MutedText,
            fontSize = 13.sp,
            fontWeight = if (isPending) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.End,
            modifier = Modifier.width(150.dp)
        )
    }
}
