package com.example.fightec.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fightec.appContainer
import com.example.fightec.entities.RankingEntry
import com.example.fightec.repositories.RankingRepository
import com.example.fightec.repositories.UserRepository
import com.example.fightec.services.ApiResult
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

data class RankingData(
    val entries: List<RankingEntry>,
    /** The signed-in user, to highlight their row; null if it could not be read. */
    val myUserId: Int?
)

class RankingViewModel(
    private val rankings: RankingRepository,
    private val users: UserRepository
) : ViewModel() {

    private val myUserId = MutableStateFlow<Int?>(null)

    private val content = CachedContent(
        scope = viewModelScope,
        cache = combine(rankings.ranking, myUserId, ::RankingData),
        isEmpty = { it.entries.isEmpty() },
        fetch = ::fetch
    )

    val state = content.state
    val isRefreshing = content.isRefreshing

    fun load() = content.refresh()

    private suspend fun fetch(): ApiResult<Unit> = coroutineScope {
        val me = async { users.me() }
        val result = rankings.refresh()
        (me.await() as? ApiResult.Success)?.let { myUserId.value = it.data.id }
        result
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { RankingViewModel(appContainer().rankingRepository, appContainer().userRepository) }
        }
    }
}
