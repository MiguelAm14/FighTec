package com.example.fightec.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fightec.appContainer
import com.example.fightec.entities.SubmissionState
import com.example.fightec.repositories.FightRepository
import kotlinx.coroutines.flow.StateFlow

class VictoryViewModel(fights: FightRepository) : ViewModel() {

    val submission: StateFlow<SubmissionState> = fights.lastSubmission

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { VictoryViewModel(appContainer().fightRepository) }
        }
    }
}
