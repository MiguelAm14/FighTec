package com.example.fightec.entities.local

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import com.example.fightec.entities.RankingEntry

/** The last ranking downloaded (and-004, ROOM-02). */
@Entity(tableName = "ranking")
data class RankingEntity(
    @PrimaryKey val position: Int,
    val userId: Int,
    val name: String,
    val avatarUrl: String?,
    val wins: Int,
    val losses: Int,
    val totalFights: Int,
    val winRate: Double
)

fun RankingEntry.toEntity() = RankingEntity(position, userId, name, avatarUrl, wins, losses, totalFights, winRate)

fun RankingEntity.toRankingEntry() =
    RankingEntry(position, userId, name, avatarUrl, wins, losses, totalFights, winRate)
