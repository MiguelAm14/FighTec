package com.example.fightec.entities.dto

import com.example.fightec.entities.FightResult
import com.example.fightec.entities.FightStats
import com.example.fightec.entities.FightSummary
import com.example.fightec.entities.PlayerStats
import com.example.fightec.entities.RankingEntry
import com.example.fightec.entities.User

fun UserDto.toUser() = User(id = id, email = email, name = name, avatarUrl = avatarUrl)

fun StatsDto.toPlayerStats() = PlayerStats(
    totalFights = totalFights,
    wins = wins,
    losses = losses,
    winRate = winRate,
    totals = FightStats(totals.punches, totals.kicks, totals.specials, totals.blocks),
    averageDurationSec = averages.durationSec,
    favoriteCharacterId = favoriteCharacterId
)

fun FightDto.toFightSummary() = FightSummary(
    id = id,
    playerCharId = playerCharId,
    enemyCharId = enemyCharId,
    arenaId = arenaId,
    playerWon = playerWon,
    durationSec = durationSec,
    hpLeft = hpLeft,
    createdAt = createdAt
)

fun RankingEntryDto.toRankingEntry() = RankingEntry(
    position = position,
    userId = userId,
    name = name,
    avatarUrl = avatarUrl,
    wins = wins,
    losses = losses,
    totalFights = totalFights,
    winRate = winRate
)

fun FightResult.toRequest() = FightRequest(
    playerCharId = playerCharId,
    enemyCharId = enemyCharId,
    arenaId = arenaId,
    playerWon = playerWon,
    durationSec = durationSec,
    hpLeft = hpLeft,
    punches = stats.punches,
    kicks = stats.kicks,
    specials = stats.specials,
    blocks = stats.blocks
)
