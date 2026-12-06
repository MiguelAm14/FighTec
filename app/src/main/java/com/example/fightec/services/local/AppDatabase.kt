package com.example.fightec.services.local

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.example.fightec.entities.local.CachedFightEntity
import com.example.fightec.entities.local.PendingFightEntity
import com.example.fightec.entities.local.RankingEntity

/** The offline cache (and-004, ROOM-01). Version 1: there is nothing to migrate yet. */
@Database(
    entities = [RankingEntity::class, CachedFightEntity::class, PendingFightEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun rankingDao(): RankingDao
    abstract fun fightDao(): FightDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder<AppDatabase>(context.applicationContext, "fightec.db")
                .setDriver(AndroidSQLiteDriver())
                .build()
    }
}
