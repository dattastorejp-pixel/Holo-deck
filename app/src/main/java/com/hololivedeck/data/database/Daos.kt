package com.hololivedeck.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayerProfileDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfile(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)
}

@Dao
interface TalentProgressDao {
    @Query("SELECT * FROM talent_progress")
    fun observeAll(): Flow<List<TalentProgressEntity>>

    @Query("SELECT * FROM talent_progress")
    suspend fun getAll(): List<TalentProgressEntity>

    @Query("SELECT * FROM talent_progress WHERE talentId = :talentId")
    suspend fun getById(talentId: String): TalentProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TalentProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<TalentProgressEntity>)

    @Query("DELETE FROM talent_progress")
    suspend fun clearAll()
}

@Dao
interface SavedDeckDao {
    @Query("SELECT * FROM saved_decks ORDER BY isActive DESC, updatedAtMillis DESC")
    fun observeAll(): Flow<List<SavedDeckEntity>>

    @Query("SELECT * FROM saved_decks ORDER BY isActive DESC, updatedAtMillis DESC")
    suspend fun getAll(): List<SavedDeckEntity>

    @Query("SELECT * FROM saved_decks WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveDeck(): SavedDeckEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(deck: SavedDeckEntity): Long

    @Query("UPDATE saved_decks SET isActive = 0")
    suspend fun clearActiveFlags()

    @Query("UPDATE saved_decks SET isActive = 1 WHERE id = :deckId")
    suspend fun markActive(deckId: Long)

    @Query("DELETE FROM saved_decks WHERE id = :deckId")
    suspend fun deleteById(deckId: Long)

    @Query("DELETE FROM saved_decks")
    suspend fun clearAll()
}

@Dao
interface RunHistoryDao {
    @Query("SELECT * FROM run_history ORDER BY timestampMillis DESC LIMIT 30")
    fun observeRecentRuns(): Flow<List<RunHistoryEntity>>

    @Query("SELECT * FROM run_history ORDER BY timestampMillis DESC LIMIT 30")
    suspend fun getRecentRuns(): List<RunHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(run: RunHistoryEntity)

    @Query("DELETE FROM run_history")
    suspend fun clearAll()
}
