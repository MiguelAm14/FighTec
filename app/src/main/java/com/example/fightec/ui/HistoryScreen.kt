package com.example.fightec.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fightec.R
import com.example.fightec.entities.FightSummary
import com.example.fightec.ui.components.Accent
import com.example.fightec.ui.components.EmptyView
import com.example.fightec.ui.components.MutedText
import com.example.fightec.ui.components.ScreenFrame
import com.example.fightec.ui.components.StateContent
import com.example.fightec.ui.components.listCard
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

    ScreenFrame(title = stringResource(R.string.history_title), onBack = onBack) {
        StateContent(state, onRetry = vm::load) { data ->
            if (data.pending.isEmpty() && data.fights.isEmpty()) {
                EmptyView(stringResource(R.string.history_empty))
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
            .listCard()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            stringResource(if (fight.playerWon) R.string.history_win else R.string.history_lose),
            style = pixelTextStyle(11.sp, if (fight.playerWon) PixelGreen else Color(0xFFFF6B5E)),
            modifier = Modifier.width(110.dp)
        )
        Text(
            stringResource(
                R.string.history_versus, characterName(fight.playerCharId), characterName(fight.enemyCharId)
            ),
            style = pixelTextStyle(10.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(formatDuration(fight.durationSec), style = pixelTextStyle(10.sp))
        Text(stringResource(R.string.history_hp, fight.hpLeft), style = pixelTextStyle(10.sp), modifier = Modifier.width(96.dp))
        Text(
            if (isPending) stringResource(R.string.history_pending) else formatLocalDate(fight.createdAt),
            style = pixelTextStyle(8.sp, if (isPending) Accent else MutedText),
            textAlign = TextAlign.End,
            modifier = Modifier.width(170.dp)
        )
    }
}
