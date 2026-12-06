package com.example.fightec.services.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import com.example.fightec.entities.local.CachedFightEntity
import com.example.fightec.entities.local.PendingFightEntity
import kotlinx.coroutines.flow.Flow

/** The cached history and the fights still to be sent. */
@Dao
interface FightDao {

    @Query("SELECT * FROM cached_fights ORDER BY position")
    fun observeHistory(): Flow<List<CachedFightEntity>>

    @Query("DELETE FROM cached_fights")
    suspend fun clearHistory()

    @Insert
    suspend fun insertHistory(fights: List<CachedFightEntity>)

    @Transaction
    suspend fun replaceHistory(fights: List<CachedFightEntity>) {
        clearHistory()
        insertHistory(fights)
    }

    /** Newest first, as the history shows them. */
    @Query("SELECT * FROM pending_fights ORDER BY createdAtMillis DESC, localId DESC")
    fun observePending(): Flow<List<PendingFightEntity>>

    /** Oldest first, the order in which they are sent. */
    @Query("SELECT * FROM pending_fights ORDER BY createdAtMillis, localId")
    suspend fun pendingOldestFirst(): List<PendingFightEntity>

    @Insert
    suspend fun insertPending(fight: PendingFightEntity)

    @Query("DELETE FROM pending_fights WHERE localId = :localId")
    suspend fun deletePending(localId: Long)

    @Query("DELETE FROM pending_fights")
    suspend fun clearPending()

    @Transaction
    suspend fun clearAll() {
        clearHistory()
        clearPending()
    }
}
