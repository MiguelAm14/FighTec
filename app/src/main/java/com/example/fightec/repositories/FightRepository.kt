package com.example.fightec.repositories

import com.example.fightec.entities.FightResult
import com.example.fightec.entities.FightSummary
import com.example.fightec.entities.dto.toFightSummary
import com.example.fightec.entities.dto.toRequest
import com.example.fightec.services.ApiResult
import com.example.fightec.services.ApiService
import com.example.fightec.services.map
import com.example.fightec.services.safeApiCall

class FightRepository(private val api: ApiService) {

    /** POST /fights. A 202 with "queued" or "processed" is a success (contract §5.4). */
    suspend fun submit(result: FightResult): ApiResult<String> =
        safeApiCall { api.submitFight(result.toRequest()) }.map { it.fightId }

    /** GET /fights/me, newest first. */
    suspend fun history(limit: Int = 20, offset: Int = 0): ApiResult<List<FightSummary>> =
        safeApiCall { api.myFights(limit, offset) }.map { list -> list.map { it.toFightSummary() } }
}
