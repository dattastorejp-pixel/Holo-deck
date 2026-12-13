package com.hololivedeck.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PlayerProfileEntity::class,
        TalentProgressEntity::class,
        SavedDeckEntity::class,
        RunHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun playerProfileDao(): PlayerProfileDao
    abstract fun talentProgressDao(): TalentProgressDao
    abstract fun savedDeckDao(): SavedDeckDao
    abstract fun runHistoryDao(): RunHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "hololive_deck.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
