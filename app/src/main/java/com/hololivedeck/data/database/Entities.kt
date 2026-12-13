package com.hololivedeck.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val metaSouls: Int = 120,
    val atkUpgradeTier: Int = 0,
    val hpUpgradeTier: Int = 0,
    val aspdUpgradeTier: Int = 0,
    val startingSoulsTier: Int = 0,
    val unlockedCursorPowers: String = "MANAGERS_COMMAND,IDOLS_INSPIRATION",
    val totalRunsPlayed: Int = 0,
    val totalWins: Int = 0,
    val bestWaveReached: Int = 0
)

@Entity(tableName = "talent_progress")
data class TalentProgressEntity(
    @PrimaryKey val talentId: String,
    val unlocked: Boolean,
    val permanentLevel: Int = 1,
    val timesDeployed: Int = 0,
    val totalKills: Int = 0
)

@Entity(tableName = "saved_decks")
data class SavedDeckEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val cardIdsSerialized: String,
    val isActive: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "run_history")
data class RunHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMillis: Long,
    val victory: Boolean,
    val waveReached: Int,
    val totalKills: Int,
    val metaSoulsAwarded: Int,
    val deckName: String,
    val relicsSummary: String,
    val seed: Long
)
