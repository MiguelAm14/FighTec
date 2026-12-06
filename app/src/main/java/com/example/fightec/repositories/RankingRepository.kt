package com.example.fightec.repositories

import com.example.fightec.entities.RankingEntry
import com.example.fightec.entities.dto.toRankingEntry
import com.example.fightec.services.ApiResult
import com.example.fightec.services.ApiService
import com.example.fightec.services.map
import com.example.fightec.services.safeApiCall

class RankingRepository(private val api: ApiService) {

    /** GET /ranking (public). */
    suspend fun ranking(limit: Int = 20): ApiResult<List<RankingEntry>> =
        safeApiCall { api.ranking(limit) }.map { list -> list.map { it.toRankingEntry() } }
}
