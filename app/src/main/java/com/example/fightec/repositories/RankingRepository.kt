package com.example.fightec.repositories

import com.example.fightec.entities.RankingEntry
import com.example.fightec.entities.dto.toRankingEntry
import com.example.fightec.entities.local.toEntity
import com.example.fightec.entities.local.toRankingEntry
import com.example.fightec.services.ApiResult
import com.example.fightec.services.ApiService
import com.example.fightec.services.local.RankingDao
import com.example.fightec.services.map
import com.example.fightec.services.safeApiCall
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RankingRepository(
    private val api: ApiService,
    private val dao: RankingDao
) {
    /** The last ranking downloaded; empty until the first successful [refresh]. */
    val ranking: Flow<List<RankingEntry>> = dao.observe().map { rows -> rows.map { it.toRankingEntry() } }

    /** GET /ranking (public). On success it replaces the cache (and-004, ROOM-02). */
    suspend fun refresh(limit: Int = 20): ApiResult<Unit> =
        safeApiCall { api.ranking(limit) }.map { list ->
            dao.replaceAll(list.map { it.toRankingEntry().toEntity() })
        }
}
