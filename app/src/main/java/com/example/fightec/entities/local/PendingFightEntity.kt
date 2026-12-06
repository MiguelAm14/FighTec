package com.example.fightec.entities.local

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import com.example.fightec.entities.FightResult
import com.example.fightec.entities.FightStats
import com.example.fightec.entities.FightSummary
import java.time.Instant

/**
 * A fight that still has to be sent (and-004, ROOM-05). It holds neither the token nor the
 * user: it is sent with whatever session is open then, so signing out deletes it (ROOM-09).
 */
@Entity(tableName = "pending_fights")
data class PendingFightEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val playerCharId: Int,
    val enemyCharId: Int,
    val arenaId: Int,
    val playerWon: Boolean,
    val durationSec: Int,
    val hpLeft: Int,
    val punches: Int,
    val kicks: Int,
    val specials: Int,
    val blocks: Int,
    val createdAtMillis: Long
)

fun FightResult.toPendingEntity(createdAtMillis: Long) = PendingFightEntity(
    playerCharId = playerCharId,
    enemyCharId = enemyCharId,
    arenaId = arenaId,
    playerWon = playerWon,
    durationSec = durationSec,
    hpLeft = hpLeft,
    punches = stats.punches,
    kicks = stats.kicks,
    specials = stats.specials,
    blocks = stats.blocks,
    createdAtMillis = createdAtMillis
)

fun PendingFightEntity.toFightResult() = FightResult(
    playerCharId, enemyCharId, arenaId, playerWon, durationSec, hpLeft,
    FightStats(punches, kicks, specials, blocks)
)

/** For the history, which shows pending fights next to the saved ones (ROOM-08). */
fun PendingFightEntity.toFightSummary() = FightSummary(
    "pending-$localId", playerCharId, enemyCharId, arenaId, playerWon, durationSec, hpLeft,
    Instant.ofEpochMilli(createdAtMillis).toString()
)
