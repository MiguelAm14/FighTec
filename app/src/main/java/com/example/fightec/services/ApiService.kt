package com.example.fightec.services

import com.example.fightec.entities.dto.AuthResponse
import com.example.fightec.entities.dto.FightAcceptedDto
import com.example.fightec.entities.dto.FightDto
import com.example.fightec.entities.dto.FightRequest
import com.example.fightec.entities.dto.GoogleLoginRequest
import com.example.fightec.entities.dto.HealthDto
import com.example.fightec.entities.dto.RankingEntryDto
import com.example.fightec.entities.dto.StatsDto
import com.example.fightec.entities.dto.UserDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * The 7 endpoints of docs/API_CONTRACT.md (and-001, NET-04).
 * Paths have no leading "/" because BASE_URL ends with "/".
 */
interface ApiService {

    @POST("auth/google")
    suspend fun loginWithGoogle(@Body body: GoogleLoginRequest): Response<AuthResponse>

    @GET("users/me")
    suspend fun me(): Response<UserDto>

    @GET("users/me/stats")
    suspend fun myStats(): Response<StatsDto>

    @POST("fights")
    suspend fun submitFight(@Body body: FightRequest): Response<FightAcceptedDto>

    @GET("fights/me")
    suspend fun myFights(
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0
    ): Response<List<FightDto>>

    @GET("ranking")
    suspend fun ranking(@Query("limit") limit: Int = 20): Response<List<RankingEntryDto>>

    @GET("health")
    suspend fun health(): Response<HealthDto>
}
