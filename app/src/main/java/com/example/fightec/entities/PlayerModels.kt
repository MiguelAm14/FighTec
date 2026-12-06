package com.example.fightec.entities

// App models returned by the repositories. The UI and the ViewModels never see the network DTOs.

data class User(
    val id: Int,
    val email: String,
    val name: String,
    val avatarUrl: String?
)

data class PlayerStats(
    val totalFights: Int,
    val wins: Int,
    val losses: Int,
    /** Fraction between 0 and 1. */
    val winRate: Double,
    val totals: FightStats,
    val averageDurationSec: Double,
    val favoriteCharacterId: Int?
)

/** A saved fight, as shown in the history. */
data class FightSummary(
    val id: String,
    val playerCharId: Int,
    val enemyCharId: Int,
    val arenaId: Int,
    val playerWon: Boolean,
    val durationSec: Int,
    val hpLeft: Int,
    /** ISO-8601 in UTC, e.g. "2026-12-01T18:42:10Z"; it may carry a fraction of a second. */
    val createdAt: String
)

data class RankingEntry(
    val position: Int,
    val userId: Int,
    val name: String,
    val avatarUrl: String?,
    val wins: Int,
    val losses: Int,
    val totalFights: Int,
    /** Fraction between 0 and 1. */
    val winRate: Double
)

/** The player's counters in one fight (and-002). */
data class FightStats(
    val punches: Int = 0,
    val kicks: Int = 0,
    val specials: Int = 0,
    val blocks: Int = 0
)

/** What the app sends when a fight ends (contract §5.4). */
data class FightResult(
    val playerCharId: Int,
    val enemyCharId: Int,
    val arenaId: Int,
    val playerWon: Boolean,
    val durationSec: Int,
    val hpLeft: Int,
    val stats: FightStats
)
