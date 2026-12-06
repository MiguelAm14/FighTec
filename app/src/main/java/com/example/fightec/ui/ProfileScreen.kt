package com.example.fightec.ui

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fightec.R
import com.example.fightec.entities.PlayerStats
import com.example.fightec.entities.User
import com.example.fightec.ui.components.Accent
import com.example.fightec.ui.components.InitialAvatar
import com.example.fightec.ui.components.MutedText
import com.example.fightec.ui.components.ScreenFrame
import com.example.fightec.ui.components.SmallButtonPadding
import com.example.fightec.ui.components.StateContent
import com.example.fightec.ui.components.listCard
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
        title = stringResource(R.string.profile_title),
        onBack = onBack,
        action = {
            PixelButton(
                stringResource(R.string.profile_logout), vm::logout, enabled = !signingOut, face = PixelRed,
                contentPadding = SmallButtonPadding
            )
        }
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
        Text(user.name, style = pixelTextStyle(13.sp), textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(user.email, style = pixelTextStyle(8.sp, MutedText), textAlign = TextAlign.Center)
    }
}

@Composable
private fun StatsColumn(stats: PlayerStats, modifier: Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatsRow(
            stringResource(R.string.stats_fights) to "${stats.totalFights}",
            stringResource(R.string.stats_wins) to "${stats.wins}",
            stringResource(R.string.stats_losses) to "${stats.losses}",
            stringResource(R.string.stats_win_rate) to formatPercent(stats.winRate)
        )
        StatsRow(
            stringResource(R.string.stats_punches) to "${stats.totals.punches}",
            stringResource(R.string.stats_kicks) to "${stats.totals.kicks}",
            stringResource(R.string.stats_specials) to "${stats.totals.specials}",
            stringResource(R.string.stats_blocks) to "${stats.totals.blocks}"
        )
        StatsRow(
            stringResource(R.string.stats_average_duration) to formatDuration(stats.averageDurationSec.roundToInt()),
            stringResource(R.string.stats_favorite_character) to (stats.favoriteCharacterId?.let { characterName(it) } ?: "—")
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
                    .listCard()
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(value, style = pixelTextStyle(15.sp, Accent), textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(label, style = pixelTextStyle(8.sp, MutedText), textAlign = TextAlign.Center)
            }
        }
    }
}
