package com.example.fightec.entities.local

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import com.example.fightec.entities.FightSummary

/** One fight of the last history downloaded (and-004, ROOM-03). */
@Entity(tableName = "cached_fights")
data class CachedFightEntity(
    /** The server's UUID. */
    @PrimaryKey val id: String,
    /** Place in the server's answer, which comes newest first. */
    val position: Int,
    val playerCharId: Int,
    val enemyCharId: Int,
    val arenaId: Int,
    val playerWon: Boolean,
    val durationSec: Int,
    val hpLeft: Int,
    val createdAt: String
)

fun FightSummary.toEntity(position: Int) = CachedFightEntity(
    id, position, playerCharId, enemyCharId, arenaId, playerWon, durationSec, hpLeft, createdAt
)

fun CachedFightEntity.toFightSummary() = FightSummary(
    id, playerCharId, enemyCharId, arenaId, playerWon, durationSec, hpLeft, createdAt
)
