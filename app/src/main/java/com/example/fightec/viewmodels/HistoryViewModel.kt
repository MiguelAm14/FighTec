package com.example.fightec.viewmodels

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fightec.appContainer
import com.example.fightec.entities.FightSummary
import com.example.fightec.repositories.FightRepository
import com.example.fightec.services.ApiResult

class HistoryViewModel(private val fights: FightRepository) : LoadingViewModel<List<FightSummary>>() {

    init {
        load()
    }

    /** The 20 most recent fights, newest first (the server sorts them). */
    override suspend fun fetch(): ApiResult<List<FightSummary>> = fights.history()

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { HistoryViewModel(appContainer().fightRepository) }
        }
    }
}
