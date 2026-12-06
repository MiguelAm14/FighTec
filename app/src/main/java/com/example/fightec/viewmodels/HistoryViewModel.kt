package com.example.fightec.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fightec.appContainer
import com.example.fightec.entities.FightSummary
import com.example.fightec.repositories.FightRepository
import kotlinx.coroutines.flow.combine

data class HistoryData(
    /** Fights still to be sent (and-004, ROOM-08). */
    val pending: List<FightSummary>,
    /** The 20 most recent fights on the server, newest first. */
    val fights: List<FightSummary>
)

class HistoryViewModel(fights: FightRepository) : ViewModel() {

    private val content = CachedContent(
        scope = viewModelScope,
        cache = combine(fights.pending, fights.history, ::HistoryData),
        isEmpty = { it.pending.isEmpty() && it.fights.isEmpty() },
        fetch = { fights.refresh() }
    )

    val state = content.state

    fun load() = content.refresh()

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { HistoryViewModel(appContainer().fightRepository) }
        }
    }
}
