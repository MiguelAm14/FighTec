package com.example.fightec.services.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import com.example.fightec.entities.local.RankingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RankingDao {

    @Query("SELECT * FROM ranking ORDER BY position")
    fun observe(): Flow<List<RankingEntity>>

    @Query("DELETE FROM ranking")
    suspend fun clear()

    @Insert
    suspend fun insert(entries: List<RankingEntity>)

    /** Positions move around, so the whole table is replaced at once. */
    @Transaction
    suspend fun replaceAll(entries: List<RankingEntity>) {
        clear()
        insert(entries)
    }
}
