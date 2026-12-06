package com.example.fightec.viewmodels

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fightec.appContainer
import com.example.fightec.entities.RankingEntry
import com.example.fightec.repositories.RankingRepository
import com.example.fightec.repositories.UserRepository
import com.example.fightec.services.ApiResult
import com.example.fightec.services.map
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class RankingData(
    val entries: List<RankingEntry>,
    /** The signed-in user, to highlight their row; null if it could not be read. */
    val myUserId: Int?
)

class RankingViewModel(
    private val rankings: RankingRepository,
    private val users: UserRepository
) : LoadingViewModel<RankingData>() {

    init {
        load()
    }

    override suspend fun fetch(): ApiResult<RankingData> = coroutineScope {
        val me = async { users.me() }
        rankings.ranking().map { entries ->
            RankingData(entries, (me.await() as? ApiResult.Success)?.data?.id)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { RankingViewModel(appContainer().rankingRepository, appContainer().userRepository) }
        }
    }
}
