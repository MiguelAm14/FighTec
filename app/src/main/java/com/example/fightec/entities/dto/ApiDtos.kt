package com.example.fightec.entities.dto

// Network DTOs (and-001, NET-05). Field names match docs/API_CONTRACT.md (camelCase).
// Gson can leave a non-null Kotlin field as null when the JSON lacks it, so the fields
// the contract allows to be null are declared nullable.

data class GoogleLoginRequest(val idToken: String)

data class AuthResponse(val token: String, val user: UserDto)

data class UserDto(
    val id: Int,
    val email: String,
    val name: String,
    val avatarUrl: String?,
    val createdAt: String
)

data class StatsDto(
    val totalFights: Int,
    val wins: Int,
    val losses: Int,
    val winRate: Double,
    val totals: StatTotalsDto,
    val averages: StatAveragesDto,
    val favoriteCharacterId: Int?
)

data class StatTotalsDto(val punches: Int, val kicks: Int, val specials: Int, val blocks: Int)

data class StatAveragesDto(
    val punches: Double,
    val kicks: Double,
    val specials: Double,
    val blocks: Double,
    val durationSec: Double
)

data class FightRequest(
    val playerCharId: Int,
    val enemyCharId: Int,
    val arenaId: Int,
    val playerWon: Boolean,
    val durationSec: Int,
    val hpLeft: Int,
    val punches: Int,
    val kicks: Int,
    val specials: Int,
    val blocks: Int
)

/** `status` is "queued" or "processed"; the app treats both as success (contract §5.4). */
data class FightAcceptedDto(val fightId: String, val status: String)

data class FightDto(
    val id: String,
    val playerCharId: Int,
    val enemyCharId: Int,
    val arenaId: Int,
    val playerWon: Boolean,
    val durationSec: Int,
    val hpLeft: Int,
    val createdAt: String
)

data class RankingEntryDto(
    val position: Int,
    val userId: Int,
    val name: String,
    val avatarUrl: String?,
    val wins: Int,
    val losses: Int,
    val totalFights: Int,
    val winRate: Double
)

data class HealthDto(val status: String, val version: String?, val checks: Map<String, String>?)
