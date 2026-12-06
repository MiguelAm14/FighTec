package com.example.fightec.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fightec.appContainer
import com.example.fightec.repositories.FightRepository

class MenuViewModel(private val fights: FightRepository) : ViewModel() {

    /** Called every time the menu appears (and-004, ROOM-07). */
    fun syncPending() = fights.syncPending()

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { MenuViewModel(appContainer().fightRepository) }
        }
    }
}
