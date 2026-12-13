package com.hololivedeck.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hololivedeck.data.models.AppSettingsState
import com.hololivedeck.data.models.GraphicsQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "hololive_deck_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val USE_8_WAY = booleanPreferencesKey("use_8_way_adjacency")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed_multiplier")
        val BREACH_CAP = intPreferencesKey("breach_cap")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
        val ACTIVE_DECK_ID = longPreferencesKey("active_deck_id")
    }

    val settingsFlow: Flow<AppSettingsState> = context.settingsDataStore.data.map { prefs ->
        val qualityName = prefs[Keys.GRAPHICS_QUALITY] ?: GraphicsQuality.HIGH.name
        val quality = GraphicsQuality.entries.firstOrNull { it.name == qualityName } ?: GraphicsQuality.HIGH
        AppSettingsState(
            use8WayAdjacency = prefs[Keys.USE_8_WAY] ?: true,
            defaultSpeedMultiplier = prefs[Keys.DEFAULT_SPEED] ?: 1f,
            breachCap = prefs[Keys.BREACH_CAP] ?: 100,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.45f,
            sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.80f,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            graphicsQuality = quality
        )
    }

    val activeDeckIdFlow: Flow<Long> = context.settingsDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_DECK_ID] ?: 1L
    }

    suspend fun setUse8WayAdjacency(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.USE_8_WAY] = enabled }
    }

    suspend fun setDefaultSpeedMultiplier(multiplier: Float) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_SPEED] = multiplier.coerceIn(1f, 2f) }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setMusicVolume(volume: Float) {
        context.settingsDataStore.edit { it[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setSfxVolume(volume: Float) {
        context.settingsDataStore.edit { it[Keys.SFX_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setGraphicsQuality(quality: GraphicsQuality) {
        context.settingsDataStore.edit { it[Keys.GRAPHICS_QUALITY] = quality.name }
    }

    suspend fun setActiveDeckId(deckId: Long) {
        context.settingsDataStore.edit { it[Keys.ACTIVE_DECK_ID] = deckId }
    }

    suspend fun resetSettings() {
        context.settingsDataStore.edit { it.clear() }
    }
}
