package com.hololivedeck.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hololivedeck.audio.SoundAndHapticManager
import com.hololivedeck.data.catalog.RelicCatalog
import com.hololivedeck.data.catalog.StarterCatalog
import com.hololivedeck.data.database.AppDatabase
import com.hololivedeck.data.database.PlayerProfileEntity
import com.hololivedeck.data.database.RunHistoryEntity
import com.hololivedeck.data.database.SavedDeckEntity
import com.hololivedeck.data.database.TalentProgressEntity
import com.hololivedeck.data.models.AppSettingsState
import com.hololivedeck.data.models.CursorPowerType
import com.hololivedeck.data.models.GraphicsQuality
import com.hololivedeck.data.repository.GameRepository
import com.hololivedeck.data.repository.MetaUpgradeStat
import com.hololivedeck.data.repository.SettingsDataStore
import com.hololivedeck.game.GameEngine
import com.hololivedeck.game.GamePhase
import com.hololivedeck.game.GameState
import com.hololivedeck.game.GridCoord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HololiveViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val settingsDataStore = SettingsDataStore(application)
    val repository = GameRepository(database, settingsDataStore)
    private val soundAndHaptic = SoundAndHapticManager(application)

    private val engine = GameEngine()
    val gameState: StateFlow<GameState> = engine.state

    val settings: StateFlow<AppSettingsState> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettingsState())

    val profile: StateFlow<PlayerProfileEntity> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerProfileEntity())

    val talentProgressMap: StateFlow<Map<String, TalentProgressEntity>> = repository.talentProgressMapFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val savedDecks: StateFlow<List<SavedDeckEntity>> = repository.savedDecksFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val runHistory: StateFlow<List<RunHistoryEntity>> = repository.runHistoryFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeDeck: StateFlow<SavedDeckEntity?> = combine(
        savedDecks,
        settingsDataStore.activeDeckIdFlow
    ) { decks, persistedActiveDeckId ->
        decks.firstOrNull { it.id == persistedActiveDeckId }
            ?: decks.firstOrNull { it.isActive }
            ?: decks.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val activeDeckIds: StateFlow<List<String>> = activeDeck
        .map { deck ->
            val parsed = deck?.let { GameRepository.parseCardIds(it.cardIdsSerialized) }.orEmpty()
            if (parsed.size >= 6) parsed else StarterCatalog.starterDeckIds
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, StarterCatalog.starterDeckIds)

    val activeDeckName: StateFlow<String> = activeDeck
        .map { it?.name ?: "Starter Encore Deck" }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "Starter Encore Deck")

    private val _exportedSaveJson = MutableStateFlow<String?>(null)
    val exportedSaveJson: StateFlow<String?> = _exportedSaveJson.asStateFlow()

    private val _lastAwardedMetaSouls = MutableStateFlow<Int?>(null)
    val lastAwardedMetaSouls: StateFlow<Int?> = _lastAwardedMetaSouls.asStateFlow()

    private var lastRecordedRunSeed: Long? = null
    private var prevPhase: GamePhase = GamePhase.DEPLOYING
    private var prevInteractionCount: Int = 0
    private var prevBossPresent: Boolean = false
    private var prevBossPhase: Int = 1
    private var prevProjectileCount: Int = 0
    private var prevDestroyedCount: Int = 0
    private var prevModifierActive: Boolean = false

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
        viewModelScope.launch {
            settings.collect { appSettings ->
                soundAndHaptic.updateSettings(appSettings)
            }
        }
        viewModelScope.launch {
            engine.state.collect { state ->
                handleSimulationFeedbackAndPersistence(state)
            }
        }
    }

    private suspend fun handleSimulationFeedbackAndPersistence(state: GameState) {
        val hasBoss = state.enemies.any { it.isBoss }
        val maxBossPhase = state.enemies.filter { it.isBoss }.maxOfOrNull { it.bossPhase } ?: 1

        val destroyedCount = state.activeWaveModifier.destroyedCoords.size
        val modifierActive = state.activeWaveModifier.type != com.hololivedeck.game.WaveModifierType.NONE &&
            state.phase == GamePhase.COMBAT

        if ((hasBoss && !prevBossPresent) ||
            (hasBoss && maxBossPhase > prevBossPhase) ||
            (destroyedCount > prevDestroyedCount) ||
            (modifierActive && !prevModifierActive)
        ) {
            soundAndHaptic.playBossAlert()
        }

        if (prevDestroyedCount > 0 && destroyedCount == 0 && state.phase == GamePhase.COMBAT) {
            soundAndHaptic.playWaveClear()
        }

        if (state.interactionEventsProcessed > prevInteractionCount && state.tick > 0L) {
            soundAndHaptic.playDevourOrSacrifice()
        }

        if (state.phase == GamePhase.WAVE_CLEAR && prevPhase != GamePhase.WAVE_CLEAR) {
            soundAndHaptic.playWaveClear()
        }

        if (state.phase == GamePhase.COMBAT && state.projectiles.size > prevProjectileCount) {
            val anyCrit = state.projectiles.any { it.isCrit && !it.isEnemy }
            soundAndHaptic.playAttack(anyCrit)
        }

        if ((state.phase == GamePhase.VICTORY || state.phase == GamePhase.DEFEAT) &&
            prevPhase != state.phase &&
            lastRecordedRunSeed != state.seed
        ) {
            lastRecordedRunSeed = state.seed
            val victory = state.phase == GamePhase.VICTORY
            soundAndHaptic.playRunEnd(victory)

            val relicsSummary = state.equippedRelicIds
                .mapNotNull { RelicCatalog.getRelic(it)?.name }
                .joinToString(", ")

            val awarded = repository.recordRunCompleted(
                victory = victory,
                waveReached = state.waveInfo.waveNumber,
                totalKills = state.totalKills,
                soulsEarned = state.souls,
                deckName = state.activeDeckName,
                relicsSummary = relicsSummary,
                seed = state.seed,
                deployedDefIds = state.deployedDefIds
            )
            _lastAwardedMetaSouls.value = awarded
        }

        prevPhase = state.phase
        prevInteractionCount = state.interactionEventsProcessed
        prevBossPresent = hasBoss
        prevBossPhase = maxBossPhase
        prevProjectileCount = state.projectiles.size
        prevDestroyedCount = destroyedCount
        prevModifierActive = modifierActive
    }

    fun playUiTap() {
        soundAndHaptic.playUiTap()
    }

    fun startNewBattle() {
        val currentSettings = settings.value
        val currentProfile = profile.value
        val talentLevels = talentProgressMap.value.mapValues { it.value.permanentLevel }
        val unlockedPowers = GameRepository.parseUnlockedPowers(currentProfile.unlockedCursorPowers)

        lastRecordedRunSeed = null
        _lastAwardedMetaSouls.value = null
        prevBossPresent = false
        prevBossPhase = 1
        prevInteractionCount = 0
        prevProjectileCount = 0
        prevDestroyedCount = 0
        prevModifierActive = false
        prevPhase = GamePhase.DEPLOYING

        soundAndHaptic.playDeploy()
        engine.startNewRun(
            deckIds = activeDeckIds.value,
            deckName = activeDeckName.value,
            seed = System.currentTimeMillis(),
            use8WayAdjacency = currentSettings.use8WayAdjacency,
            breachCap = currentSettings.breachCap,
            initialSpeed = currentSettings.defaultSpeedMultiplier,
            metaAtkBonus = currentProfile.atkUpgradeTier * 0.06f,
            metaHpBonus = currentProfile.hpUpgradeTier * 0.08f,
            metaAspdBonus = currentProfile.aspdUpgradeTier * 0.05f,
            startingSoulsBonus = currentProfile.startingSoulsTier * 5,
            permanentlyUnlockedPowers = unlockedPowers,
            talentPermanentLevels = talentLevels
        )
    }

    fun togglePause() {
        soundAndHaptic.playUiTap()
        engine.togglePause()
    }

    fun onAppBackgrounded() {
        soundAndHaptic.setAppForeground(false)
        engine.pauseFromLifecycle()
    }

    fun onAppForegrounded() {
        soundAndHaptic.setAppForeground(true)
        engine.resumeFromLifecycle()
    }

    fun toggleSpeed() {
        soundAndHaptic.playUiTap()
        val next = if (gameState.value.speedMultiplier >= 2f) 1f else 2f
        engine.setSpeedMultiplier(next)
    }

    fun onCellTapped(col: Int, row: Int) {
        soundAndHaptic.hapticTap()
        val currentState = gameState.value
        val tapped = GridCoord(col, row)
        if (currentState.armedCursorPower != null) {
            soundAndHaptic.playCursorPower()
            engine.selectCell(tapped)
            return
        }
        val currentSelected = currentState.selectedCell
        if (currentSelected == tapped) {
            engine.selectCell(null)
        } else {
            engine.selectCell(tapped)
        }
    }

    fun onCellLongPressed(col: Int, row: Int) {
        soundAndHaptic.playCursorPower()
        engine.longPressCell(GridCoord(col, row))
    }

    fun triggerCursorPower(type: CursorPowerType) {
        soundAndHaptic.playCursorPower()
        engine.triggerCursorPower(type)
    }

    fun selectRewardOption(optionId: String) {
        soundAndHaptic.playDeploy()
        engine.selectRewardOption(optionId)
    }

    fun toggleLockSelectedCell() {
        val coord = gameState.value.selectedCell ?: return
        soundAndHaptic.playCursorPower()
        engine.toggleCellLock(coord)
    }

    fun deployNextCard() {
        soundAndHaptic.playDeploy()
        engine.deployNextCard()
    }

    fun skipDeployCountdown() {
        soundAndHaptic.playDeploy()
        engine.skipDeployCountdown()
    }

    fun addCardToDeck(characterId: String) {
        val isUnlocked = talentProgressMap.value[characterId]?.unlocked ?: true
        if (!isUnlocked) return
        val current = activeDeckIds.value
        if (current.size >= 16) return
        val updated = current + characterId
        val currentDeck = activeDeck.value
        soundAndHaptic.playUiTap()
        viewModelScope.launch {
            repository.saveDeck(
                name = currentDeck?.name ?: "Starter Encore Deck",
                cardIds = updated,
                existingId = currentDeck?.id
            )
        }
    }

    fun removeCardFromDeck(characterId: String) {
        val current = activeDeckIds.value
        if (current.size <= 6) return
        val idx = current.indexOfFirst { it == characterId }
        if (idx < 0) return
        val updated = current.toMutableList().apply { removeAt(idx) }
        val currentDeck = activeDeck.value
        soundAndHaptic.playUiTap()
        viewModelScope.launch {
            repository.saveDeck(
                name = currentDeck?.name ?: "Starter Encore Deck",
                cardIds = updated,
                existingId = currentDeck?.id
            )
        }
    }

    fun resetStarterDeck() {
        val currentDeck = activeDeck.value
        soundAndHaptic.playUiTap()
        viewModelScope.launch {
            repository.saveDeck(
                name = currentDeck?.name ?: "Starter Encore Deck",
                cardIds = StarterCatalog.starterDeckIds,
                existingId = currentDeck?.id
            )
        }
    }

    fun createNewDeck(name: String) {
        soundAndHaptic.playDeploy()
        val baseCards = activeDeckIds.value
        viewModelScope.launch {
            repository.saveDeck(name = name, cardIds = baseCards, existingId = null)
        }
    }

    fun renameActiveDeck(newName: String) {
        val currentDeck = activeDeck.value ?: return
        soundAndHaptic.playUiTap()
        viewModelScope.launch {
            repository.saveDeck(
                name = newName,
                cardIds = activeDeckIds.value,
                existingId = currentDeck.id
            )
        }
    }

    fun selectActiveDeck(deckId: Long) {
        soundAndHaptic.playUiTap()
        viewModelScope.launch {
            repository.selectActiveDeck(deckId)
        }
    }

    fun deleteDeck(deckId: Long) {
        soundAndHaptic.playUiTap()
        viewModelScope.launch {
            repository.deleteDeck(deckId)
        }
    }

    fun purchaseMetaStatUpgrade(stat: MetaUpgradeStat) {
        viewModelScope.launch {
            if (repository.purchaseMetaStatUpgrade(stat)) {
                soundAndHaptic.playDeploy()
            } else {
                soundAndHaptic.hapticTap()
            }
        }
    }

    fun unlockCursorPowerPermanently(power: CursorPowerType) {
        viewModelScope.launch {
            if (repository.unlockCursorPowerPermanently(power)) {
                soundAndHaptic.playCursorPower()
            } else {
                soundAndHaptic.hapticTap()
            }
        }
    }

    fun unlockTalent(talentId: String) {
        viewModelScope.launch {
            if (repository.unlockTalent(talentId)) {
                soundAndHaptic.playDeploy()
            } else {
                soundAndHaptic.hapticTap()
            }
        }
    }

    fun upgradeTalentPermanent(talentId: String) {
        viewModelScope.launch {
            if (repository.upgradeTalentPermanent(talentId)) {
                soundAndHaptic.playWaveClear()
            } else {
                soundAndHaptic.hapticTap()
            }
        }
    }

    fun updateUse8WayAdjacency(enabled: Boolean) {
        soundAndHaptic.playUiTap()
        engine.updateAdjacencyRule(enabled)
        viewModelScope.launch { settingsDataStore.setUse8WayAdjacency(enabled) }
    }

    fun updateDefaultSpeed(multiplier: Float) {
        soundAndHaptic.playUiTap()
        viewModelScope.launch { settingsDataStore.setDefaultSpeedMultiplier(multiplier) }
    }

    fun updateSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setSoundEnabled(enabled) }
        if (enabled) soundAndHaptic.hapticTap()
    }

    fun updateHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setHapticsEnabled(enabled) }
    }

    fun updateMusicVolume(volume: Float) {
        viewModelScope.launch { settingsDataStore.setMusicVolume(volume) }
    }

    fun updateSfxVolume(volume: Float) {
        viewModelScope.launch { settingsDataStore.setSfxVolume(volume) }
    }

    fun updateGraphicsQuality(quality: GraphicsQuality) {
        soundAndHaptic.playUiTap()
        viewModelScope.launch { settingsDataStore.setGraphicsQuality(quality) }
    }

    fun exportSave() {
        soundAndHaptic.playUiTap()
        viewModelScope.launch {
            _exportedSaveJson.value = repository.exportSaveJson()
        }
    }

    fun clearExportedSave() {
        _exportedSaveJson.value = null
    }

    fun resetAllProgress() {
        soundAndHaptic.playBossAlert()
        viewModelScope.launch {
            repository.resetAllProgress()
        }
    }

    override fun onCleared() {
        engine.stopLoop()
        soundAndHaptic.release()
        super.onCleared()
    }
}
