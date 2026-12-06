package com.example.fightec.repositories

import com.example.fightec.entities.PlayerStats
import com.example.fightec.entities.User
import com.example.fightec.entities.dto.toPlayerStats
import com.example.fightec.entities.dto.toUser
import com.example.fightec.services.ApiResult
import com.example.fightec.services.ApiService
import com.example.fightec.services.map
import com.example.fightec.services.safeApiCall

class UserRepository(private val api: ApiService) {

    suspend fun me(): ApiResult<User> = safeApiCall { api.me() }.map { it.toUser() }

    suspend fun stats(): ApiResult<PlayerStats> = safeApiCall { api.myStats() }.map { it.toPlayerStats() }
}
