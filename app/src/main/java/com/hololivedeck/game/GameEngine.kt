package com.hololivedeck.game

import com.hololivedeck.data.catalog.TalentCatalog
import com.hololivedeck.data.models.CursorPowerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.random.Random

class GameEngine(
    private val externalScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) {
    private sealed interface EngineCommand {
        data class StartNewRun(
            val deckIds: List<String>,
            val deckName: String,
            val seed: Long,
            val use8WayAdjacency: Boolean,
            val breachCap: Int,
            val initialSpeed: Float,
            val metaAtkBonus: Float,
            val metaHpBonus: Float,
            val metaAspdBonus: Float,
            val startingSoulsBonus: Int,
            val permanentlyUnlockedPowers: Set<CursorPowerType>,
            val talentPermanentLevels: Map<String, Int>
        ) : EngineCommand

        data object TogglePause : EngineCommand
        data object PauseFromLifecycle : EngineCommand
        data object ResumeFromLifecycle : EngineCommand
        data class SetSpeedMultiplier(val multiplier: Float) : EngineCommand
        data class SelectCell(val coord: GridCoord?) : EngineCommand
        data class LongPressCell(val coord: GridCoord) : EngineCommand
        data class ToggleCellLock(val coord: GridCoord) : EngineCommand
        data object DeployNextCard : EngineCommand
        data object SkipDeployCountdown : EngineCommand
        data class UpdateAdjacencyRule(val use8Way: Boolean) : EngineCommand
        data class TriggerCursorPower(val type: CursorPowerType, val coord: GridCoord? = null) : EngineCommand
        data class SelectRewardOption(val optionId: String) : EngineCommand
    }

    private val commandQueue = ConcurrentLinkedQueue<EngineCommand>()

    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state.asStateFlow()

    private var loopJob: Job? = null

    private var simRandom = Random(20250101L)
    private var battlefield = Battlefield(cols = 4, rows = 4, use8WayAdjacency = true)
    private var deckManager = DeckManager(TalentCatalog.starterDeckIds, simRandom)
    private var placementManager = PlacementManager(simRandom)
    private var enemyManager = EnemyManager(simRandom)
    private val synergyManager = SynergyManager()
    private var combatManager = CombatManager(simRandom, synergyManager)
    private var waveManager = WaveManager(maxWaves = 8)
    private var cursorPowerManager = CursorPowerManager(simRandom)
    private var upgradeManager = UpgradeManager(simRandom)
    private val interactionQueue = InteractionQueue()

    private val units = mutableListOf<UnitInstance>()
    private val enemies = mutableListOf<EnemyInstance>()
    private val projectiles = mutableListOf<ProjectileInstance>()
    private val slashEffects = mutableListOf<SlashEffect>()
    private val damageNumbers = mutableListOf<DamageNumber>()
    private val equippedRelicIds = mutableListOf<String>()
    private val deployedDefIds = mutableSetOf<String>()

    private var rushiaStacks = 0
    private var pausedByLifecycle = false

    fun ensureLoopRunning() {
        if (loopJob?.isActive == true) return
        loopJob = externalScope.launch {
            val tickDurationMs = 50L
            while (isActive) {
                val frameStart = System.currentTimeMillis()
                processCommands()
                stepSimulation()
                val elapsed = System.currentTimeMillis() - frameStart
                val remaining = (tickDurationMs - elapsed).coerceAtLeast(5L)
                delay(remaining)
            }
        }
    }

    fun stopLoop() {
        loopJob?.cancel()
        loopJob = null
    }

    fun startNewRun(
        deckIds: List<String> = TalentCatalog.starterDeckIds,
        deckName: String = "Starter Encore Deck",
        seed: Long = System.currentTimeMillis(),
        use8WayAdjacency: Boolean = true,
        breachCap: Int = 100,
        initialSpeed: Float = 1f,
        metaAtkBonus: Float = 0f,
        metaHpBonus: Float = 0f,
        metaAspdBonus: Float = 0f,
        startingSoulsBonus: Int = 0,
        permanentlyUnlockedPowers: Set<CursorPowerType> = setOf(
            CursorPowerType.MANAGERS_COMMAND,
            CursorPowerType.IDOLS_INSPIRATION
        ),
        talentPermanentLevels: Map<String, Int> = emptyMap()
    ) {
        ensureLoopRunning()
        commandQueue.add(
            EngineCommand.StartNewRun(
                deckIds = if (deckIds.isEmpty()) TalentCatalog.starterDeckIds else deckIds,
                deckName = deckName,
                seed = seed,
                use8WayAdjacency = use8WayAdjacency,
                breachCap = breachCap,
                initialSpeed = initialSpeed,
                metaAtkBonus = metaAtkBonus,
                metaHpBonus = metaHpBonus,
                metaAspdBonus = metaAspdBonus,
                startingSoulsBonus = startingSoulsBonus,
                permanentlyUnlockedPowers = permanentlyUnlockedPowers,
                talentPermanentLevels = talentPermanentLevels
            )
        )
    }

    fun togglePause() {
        commandQueue.add(EngineCommand.TogglePause)
    }

    fun pauseFromLifecycle() {
        commandQueue.add(EngineCommand.PauseFromLifecycle)
    }

    fun resumeFromLifecycle() {
        commandQueue.add(EngineCommand.ResumeFromLifecycle)
    }

    fun setSpeedMultiplier(multiplier: Float) {
        commandQueue.add(EngineCommand.SetSpeedMultiplier(multiplier))
    }

    fun selectCell(coord: GridCoord?) {
        commandQueue.add(EngineCommand.SelectCell(coord))
    }

    fun longPressCell(coord: GridCoord) {
        commandQueue.add(EngineCommand.LongPressCell(coord))
    }

    fun toggleCellLock(coord: GridCoord) {
        commandQueue.add(EngineCommand.ToggleCellLock(coord))
    }

    fun deployNextCard() {
        commandQueue.add(EngineCommand.DeployNextCard)
    }

    fun skipDeployCountdown() {
        commandQueue.add(EngineCommand.SkipDeployCountdown)
    }

    fun updateAdjacencyRule(use8Way: Boolean) {
        commandQueue.add(EngineCommand.UpdateAdjacencyRule(use8Way))
    }

    fun triggerCursorPower(type: CursorPowerType, coord: GridCoord? = null) {
        commandQueue.add(EngineCommand.TriggerCursorPower(type, coord))
    }

    fun selectRewardOption(optionId: String) {
        commandQueue.add(EngineCommand.SelectRewardOption(optionId))
    }

    private fun processCommands() {
        while (true) {
            val cmd = commandQueue.poll() ?: break
            when (cmd) {
                is EngineCommand.StartNewRun -> initializeRun(cmd)
                is EngineCommand.TogglePause -> handleTogglePause()
                is EngineCommand.PauseFromLifecycle -> handleLifecyclePause()
                is EngineCommand.ResumeFromLifecycle -> handleLifecycleResume()
                is EngineCommand.SetSpeedMultiplier -> {
                    _state.value = _state.value.copy(
                        speedMultiplier = cmd.multiplier.coerceIn(1f, 2f)
                    )
                }
                is EngineCommand.SelectCell -> handleSelectCell(cmd.coord)
                is EngineCommand.LongPressCell -> handleLongPressCell(cmd.coord)
                is EngineCommand.ToggleCellLock -> {
                    val locked = battlefield.toggleLock(cmd.coord.col, cmd.coord.row)
                    _state.value = _state.value.copy(
                        cells = battlefield.snapshotCells(),
                        lastEventBanner = if (locked) {
                            "Cell (${cmd.coord.col + 1},${cmd.coord.row + 1}) locked."
                        } else {
                            "Cell (${cmd.coord.col + 1},${cmd.coord.row + 1}) unlocked."
                        }
                    )
                }
                is EngineCommand.DeployNextCard -> {
                    val current = _state.value
                    if (current.phase == GamePhase.DEPLOYING || current.phase == GamePhase.COMBAT) {
                        performDeployment(costSouls = if (current.phase == GamePhase.COMBAT) 4 else 0)
                    }
                }
                is EngineCommand.SkipDeployCountdown -> {
                    val current = _state.value
                    if (current.phase == GamePhase.DEPLOYING) {
                        performDeployment(costSouls = 0)
                        enterCombatPhase(_state.value.tick)
                    }
                }
                is EngineCommand.UpdateAdjacencyRule -> {
                    battlefield.use8WayAdjacency = cmd.use8Way
                    _state.value = _state.value.copy(use8WayAdjacency = cmd.use8Way)
                }
                is EngineCommand.TriggerCursorPower -> handleCursorPowerCommand(cmd.type, cmd.coord)
                is EngineCommand.SelectRewardOption -> handleRewardSelection(cmd.optionId)
            }
        }
    }

    private fun handleSelectCell(coord: GridCoord?) {
        val current = _state.value
        val armed = current.armedCursorPower
        if (armed != null && coord != null) {
            handleCursorPowerCommand(armed, coord)
            return
        }
        _state.value = current.copy(selectedCell = coord)
    }

    private fun handleLongPressCell(coord: GridCoord) {
        handleCursorPowerCommand(CursorPowerType.MANAGERS_COMMAND, coord)
    }

    private fun handleCursorPowerCommand(type: CursorPowerType, coord: GridCoord?) {
        val current = _state.value
        if (current.phase != GamePhase.COMBAT && current.phase != GamePhase.DEPLOYING) return

        val alumnaCount = units.count { it.isAlumna }
        if (type == CursorPowerType.IDOLS_INSPIRATION && coord == null && current.armedCursorPower != type) {
            // Arm Idol's Inspiration so next cell tap applies it
            if (!cursorPowerManager.isUnlocked(type, current.waveInfo.waveNumber, current.totalKills, alumnaCount)) {
                _state.value = current.copy(lastEventBanner = "${type.displayName} is still locked.")
                return
            }
            _state.value = current.copy(
                armedCursorPower = type,
                lastEventBanner = "Tap any stage cell to cast Idol's Inspiration!"
            )
            return
        }

        val targetCoord = coord ?: current.selectedCell
        val result = cursorPowerManager.activatePower(
            type = type,
            targetCoord = targetCoord,
            waveNumber = current.waveInfo.waveNumber,
            totalKills = current.totalKills,
            alumnaCount = alumnaCount,
            battlefield = battlefield,
            units = units,
            slashEffects = slashEffects,
            damageNumbers = damageNumbers
        )

        val synergyEval = synergyManager.evaluate(units)
        _state.value = current.copy(
            cells = battlefield.snapshotCells(),
            units = units.toList(),
            slashEffects = slashEffects.toList(),
            damageNumbers = damageNumbers.toList(),
            souls = current.souls + result.soulsBonus,
            armedCursorPower = null,
            lastEventBanner = result.banner,
            activeSynergies = synergyEval.activeSynergies,
            cursorPowers = cursorPowerManager.snapshotStatuses(
                current.waveInfo.waveNumber,
                current.totalKills,
                alumnaCount
            )
        )
    }

    private fun handleRewardSelection(optionId: String) {
        val current = _state.value
        if (current.phase != GamePhase.REWARD_DRAFT) return
        val chosen = current.pendingRewards.firstOrNull { it.id == optionId } ?: return

        val (soulsGained, nextStageHp, banner) = upgradeManager.applyReward(
            option = chosen,
            battlefield = battlefield,
            deckManager = deckManager,
            units = units,
            equippedRelicIds = equippedRelicIds,
            currentStageHp = current.stageHp,
            maxStageHp = current.maxStageHp
        )

        // Kaela's Anvil relic: +4 permanent ATK on wave advance
        if ("kaela_anvil" in equippedRelicIds) {
            for (i in units.indices) {
                val u = units[i]
                units[i] = u.copy(baseAtk = u.baseAtk + 4, effectiveAtk = u.effectiveAtk + 4)
            }
        }

        interactionQueue.resetForNewRound()
        val nextWaveNum = current.waveInfo.waveNumber + 1
        val prepared = waveManager.prepareWave(nextWaveNum)
        val previewModType = waveManager.modifierForWave(nextWaveNum)
        val synergyEval = synergyManager.evaluate(units)

        _state.value = current.copy(
            phase = GamePhase.DEPLOYING,
            gridCols = battlefield.cols,
            gridRows = battlefield.rows,
            cells = battlefield.snapshotCells(),
            units = units.toList(),
            activeTargetLinks = emptyList(),
            activeWaveModifier = ActiveWaveModifier(type = previewModType),
            boardClearSweepProgress = 0f,
            drawPileIds = deckManager.snapshotDrawPile(),
            discardPileIds = deckManager.snapshotDiscardPile(),
            nextDrawCardId = deckManager.peekNextCardId(),
            waveInfo = prepared,
            stageHp = nextStageHp,
            souls = current.souls + soulsGained,
            equippedRelicIds = equippedRelicIds.toList(),
            pendingRewards = emptyList(),
            activeSynergies = synergyEval.activeSynergies,
            lastEventBanner = "$banner — Wave $nextWaveNum Incoming!",
            cursorPowers = cursorPowerManager.snapshotStatuses(
                nextWaveNum,
                current.totalKills,
                units.count { it.isAlumna }
            )
        )
    }

    private fun initializeRun(cmd: EngineCommand.StartNewRun) {
        pausedByLifecycle = false
        simRandom = Random(cmd.seed)
        battlefield = Battlefield(cols = 4, rows = 4, use8WayAdjacency = cmd.use8WayAdjacency)
        battlefield.initializeSpecialTiles(simRandom)

        deckManager = DeckManager(cmd.deckIds, simRandom)
        placementManager = PlacementManager(simRandom).apply {
            configureMetaBonuses(
                atkBonus = cmd.metaAtkBonus,
                hpBonus = cmd.metaHpBonus,
                aspdBonus = cmd.metaAspdBonus,
                talentLevels = cmd.talentPermanentLevels
            )
        }
        enemyManager = EnemyManager(simRandom)
        combatManager = CombatManager(simRandom, synergyManager)
        waveManager = WaveManager(maxWaves = 8)
        cursorPowerManager = CursorPowerManager(simRandom).apply {
            reset()
            setPermanentUnlocks(cmd.permanentlyUnlockedPowers)
        }
        upgradeManager = UpgradeManager(simRandom)
        interactionQueue.resetAll()

        units.clear()
        enemies.clear()
        projectiles.clear()
        slashEffects.clear()
        damageNumbers.clear()
        equippedRelicIds.clear()
        deployedDefIds.clear()
        rushiaStacks = 0

        var initialSouls = 12 + cmd.startingSoulsBonus
        var initialDeployments = 0
        var banner = "Wave 1 Preparing — Concert Stage Live!"

        repeat(2) {
            when (val outcome = placementManager.deployNextCard(deckManager, battlefield, units, interactionQueue)) {
                is PlacementOutcome.Deployed -> {
                    initialDeployments++
                    deployedDefIds.add(outcome.unit.defId)
                    banner = outcome.banner
                }
                is PlacementOutcome.UpgradedExisting -> {
                    initialDeployments++
                    deployedDefIds.add(outcome.unit.defId)
                    banner = outcome.banner
                }
                is PlacementOutcome.ConvertedToSouls -> {
                    initialSouls += outcome.soulsGained
                }
                PlacementOutcome.NoCardAvailable -> Unit
            }
        }

        val queueResult = interactionQueue.processQueue(
            tick = 0L,
            battlefield = battlefield,
            units = units,
            enemies = enemies,
            slashEffects = slashEffects,
            damageNumbers = damageNumbers
        )
        if (queueResult.bannerMessage != null) {
            banner = queueResult.bannerMessage
        }

        val synergyEval = synergyManager.evaluate(units)
        val wave1Info = waveManager.prepareWave(1)
        val alumnaCount = units.count { it.isAlumna }

        _state.value = GameState(
            tick = 0L,
            phase = GamePhase.DEPLOYING,
            phaseBeforePause = GamePhase.DEPLOYING,
            gridCols = battlefield.cols,
            gridRows = battlefield.rows,
            use8WayAdjacency = battlefield.use8WayAdjacency,
            cells = battlefield.snapshotCells(),
            units = units.toList(),
            enemies = emptyList(),
            activeTargetLinks = emptyList(),
            projectiles = emptyList(),
            slashEffects = emptyList(),
            damageNumbers = emptyList(),
            drawPileIds = deckManager.snapshotDrawPile(),
            discardPileIds = deckManager.snapshotDiscardPile(),
            nextDrawCardId = deckManager.peekNextCardId(),
            waveInfo = wave1Info,
            activeWaveModifier = ActiveWaveModifier(),
            boardClearSweepProgress = 0f,
            stageHp = 100,
            maxStageHp = 100,
            souls = initialSouls + queueResult.soulsGained,
            breachCap = cmd.breachCap,
            speedMultiplier = cmd.initialSpeed,
            selectedCell = null,
            lastEventBanner = banner,
            seed = cmd.seed,
            totalKills = 0,
            totalDeployments = initialDeployments,
            eternalLegendCount = alumnaCount,
            activeSynergies = synergyEval.activeSynergies,
            interactionEventsProcessed = queueResult.eventsProcessed,
            equippedRelicIds = emptyList(),
            cursorPowers = cursorPowerManager.snapshotStatuses(1, 0, alumnaCount),
            armedCursorPower = null,
            pendingRewards = emptyList(),
            deployedDefIds = deployedDefIds.toSet(),
            activeDeckName = cmd.deckName
        )
    }

    private fun handleTogglePause() {
        val current = _state.value
        if (current.phase == GamePhase.VICTORY ||
            current.phase == GamePhase.DEFEAT ||
            current.phase == GamePhase.REWARD_DRAFT
        ) {
            return
        }
        pausedByLifecycle = false
        _state.value = if (current.phase == GamePhase.PAUSED) {
            current.copy(phase = current.phaseBeforePause)
        } else {
            current.copy(phase = GamePhase.PAUSED, phaseBeforePause = current.phase)
        }
    }

    private fun handleLifecyclePause() {
        val current = _state.value
        if (current.phase != GamePhase.PAUSED &&
            current.phase != GamePhase.VICTORY &&
            current.phase != GamePhase.DEFEAT &&
            current.phase != GamePhase.REWARD_DRAFT
        ) {
            pausedByLifecycle = true
            _state.value = current.copy(phase = GamePhase.PAUSED, phaseBeforePause = current.phase)
        }
    }

    private fun handleLifecycleResume() {
        val current = _state.value
        if (pausedByLifecycle && current.phase == GamePhase.PAUSED) {
            pausedByLifecycle = false
            _state.value = current.copy(phase = current.phaseBeforePause)
        }
    }

    private fun performDeployment(costSouls: Int) {
        val current = _state.value
        if (costSouls > 0 && current.souls < costSouls) {
            _state.value = current.copy(
                lastEventBanner = "Need $costSouls Souls to emergency-deploy mid-wave!"
            )
            return
        }

        val outcome = placementManager.deployNextCard(deckManager, battlefield, units, interactionQueue)
        var soulsDelta = -costSouls
        var banner = current.lastEventBanner
        var deployInc = 0

        when (outcome) {
            is PlacementOutcome.Deployed -> {
                banner = outcome.banner
                deployedDefIds.add(outcome.unit.defId)
                deployInc = 1
            }
            is PlacementOutcome.UpgradedExisting -> {
                banner = outcome.banner
                deployedDefIds.add(outcome.unit.defId)
                deployInc = 1
            }
            is PlacementOutcome.ConvertedToSouls -> {
                soulsDelta += outcome.soulsGained
                banner = outcome.banner
            }
            PlacementOutcome.NoCardAvailable -> {
                soulsDelta = 0
                banner = "Deck is empty!"
            }
        }

        val queueResult = interactionQueue.processQueue(
            tick = current.tick,
            battlefield = battlefield,
            units = units,
            enemies = enemies,
            slashEffects = slashEffects,
            damageNumbers = damageNumbers
        )
        if (queueResult.bannerMessage != null) {
            banner = queueResult.bannerMessage
        }

        val synergyEval = synergyManager.evaluate(units)
        val alumnaCount = units.count { it.isAlumna }

        _state.value = current.copy(
            cells = battlefield.snapshotCells(),
            units = units.toList(),
            enemies = enemies.toList(),
            slashEffects = slashEffects.toList(),
            damageNumbers = damageNumbers.toList(),
            drawPileIds = deckManager.snapshotDrawPile(),
            discardPileIds = deckManager.snapshotDiscardPile(),
            nextDrawCardId = deckManager.peekNextCardId(),
            souls = (current.souls + soulsDelta + queueResult.soulsGained).coerceAtLeast(0),
            totalDeployments = current.totalDeployments + deployInc,
            lastEventBanner = banner,
            eternalLegendCount = alumnaCount,
            activeSynergies = synergyEval.activeSynergies,
            interactionEventsProcessed = current.interactionEventsProcessed + queueResult.eventsProcessed,
            deployedDefIds = deployedDefIds.toSet(),
            cursorPowers = cursorPowerManager.snapshotStatuses(
                current.waveInfo.waveNumber,
                current.totalKills,
                alumnaCount
            )
        )
    }

    private fun stepSimulation() {
        val initial = _state.value
        if (initial.phase == GamePhase.PAUSED ||
            initial.phase == GamePhase.VICTORY ||
            initial.phase == GamePhase.DEFEAT ||
            initial.phase == GamePhase.REWARD_DRAFT
        ) {
            return
        }

        val steps = if (initial.speedMultiplier >= 2f) 2 else 1
        repeat(steps) {
            val current = _state.value
            if (current.phase == GamePhase.VICTORY ||
                current.phase == GamePhase.DEFEAT ||
                current.phase == GamePhase.PAUSED ||
                current.phase == GamePhase.REWARD_DRAFT
            ) {
                return
            }

            val nextTick = current.tick + 1L
            cursorPowerManager.stepTimers("kronii_watch" in equippedRelicIds)

            when (current.phase) {
                GamePhase.DEPLOYING -> {
                    val remaining = (current.waveInfo.deployCountdownTicks - 1).coerceAtLeast(0)
                    if (remaining == 0) {
                        performDeployment(costSouls = 0)
                        enterCombatPhase(nextTick)
                    } else {
                        _state.value = current.copy(
                            tick = nextTick,
                            waveInfo = current.waveInfo.copy(deployCountdownTicks = remaining),
                            cursorPowers = cursorPowerManager.snapshotStatuses(
                                current.waveInfo.waveNumber,
                                current.totalKills,
                                units.count { it.isAlumna }
                            )
                        )
                    }
                }

                GamePhase.COMBAT -> {
                    val updatedWave = waveManager.stepSpawning(
                        waveInfo = current.waveInfo,
                        enemyManager = enemyManager,
                        battlefield = battlefield,
                        random = simRandom,
                        enemies = enemies
                    )

                    val enemyStep = enemyManager.updateEnemies(
                        tick = nextTick,
                        waveNumber = updatedWave.waveNumber,
                        isTimeSlowed = cursorPowerManager.isEnemySlowActive(),
                        battlefield = battlefield,
                        units = units,
                        enemies = enemies,
                        projectiles = projectiles,
                        damageNumbers = damageNumbers,
                        slashEffects = slashEffects
                    )

                    if (enemyStep.defeatedUnits.isNotEmpty()) {
                        rushiaStacks += enemyStep.defeatedUnits.size
                        for (fallen in enemyStep.defeatedUnits) {
                            val def = TalentCatalog.getCharacter(fallen.defId)
                            if (def != null && def.reviveRule.enabled && !fallen.hasRevivedThisRound) {
                                interactionQueue.enqueue(
                                    InteractionEvent.ReviveUnit(
                                        unitSnapshot = fallen,
                                        restoreHpRatio = def.reviveRule.restoreHpRatio,
                                        depth = 0
                                    )
                                )
                            } else if (fallen.isAlumna) {
                                interactionQueue.enqueue(
                                    InteractionEvent.StatInheritance(
                                        fallenUnit = fallen,
                                        ratio = 0.20f,
                                        depth = 0
                                    )
                                )
                            }
                        }
                    }

                    val combatStep = combatManager.updateCombat(
                        tick = nextTick,
                        battlefield = battlefield,
                        units = units,
                        enemies = enemies,
                        projectiles = projectiles,
                        slashEffects = slashEffects,
                        damageNumbers = damageNumbers,
                        interactionQueue = interactionQueue,
                        cursorPowerManager = cursorPowerManager,
                        equippedRelicIds = equippedRelicIds,
                        rushiaStacks = rushiaStacks,
                        allowCombatActions = true
                    )
                    rushiaStacks += combatStep.rushiaBonusStacksGained

                    val queueResult = interactionQueue.processQueue(
                        tick = nextTick,
                        battlefield = battlefield,
                        units = units,
                        enemies = enemies,
                        slashEffects = slashEffects,
                        damageNumbers = damageNumbers
                    )

                    var nextModifier = current.activeWaveModifier
                    var modifierBanner: String? = null

                    // Bind spawned Destroyer boss ID if active
                    val liveBoss = enemies.firstOrNull { it.isBoss }
                    if (liveBoss != null &&
                        nextModifier.type == WaveModifierType.THE_DESTROYER &&
                        nextModifier.sourceBossId == null
                    ) {
                        nextModifier = nextModifier.copy(sourceBossId = liveBoss.instanceId)
                    }

                    // Restore destroyed tiles immediately when The Destroyer boss falls
                    if (nextModifier.type == WaveModifierType.THE_DESTROYER &&
                        nextModifier.destroyedCoords.isNotEmpty() &&
                        combatStep.defeatedBossIds.isNotEmpty()
                    ) {
                        val restored = battlefield.restoreDestroyedTiles()
                        for (coord in restored) {
                            slashEffects.add(
                                SlashEffect(
                                    id = "restore_${coord.col}_${coord.row}_$nextTick",
                                    x = coord.col + 0.5f,
                                    y = coord.row + 0.5f,
                                    radius = 0.9f,
                                    colorHex = 0xFF34D399,
                                    maxAgeTicks = 14
                                )
                            )
                        }
                        nextModifier = nextModifier.copy(destroyedCoords = emptyList())
                        modifierBanner = "The Destroyer defeated — ${restored.size} destroyed tiles restored!"
                    }

                    val nextStageHp = (current.stageHp - enemyStep.breachDamage).coerceAtLeast(0)
                    val totalDefeatedWave = updatedWave.defeatedEnemies + combatStep.killsThisTick
                    val swarmBreached = enemies.size > current.breachCap

                    val nextPhase = when {
                        nextStageHp <= 0 || swarmBreached -> GamePhase.DEFEAT
                        waveManager.isWaveFinished(updatedWave, enemies.size) -> {
                            if (updatedWave.waveNumber >= updatedWave.maxWaves) {
                                GamePhase.VICTORY
                            } else {
                                GamePhase.WAVE_CLEAR
                            }
                        }
                        else -> GamePhase.COMBAT
                    }

                    val nextWaveInfo = if (nextPhase == GamePhase.WAVE_CLEAR) {
                        updatedWave.copy(
                            defeatedEnemies = totalDefeatedWave,
                            waveClearCountdownTicks = 28
                        )
                    } else {
                        updatedWave.copy(defeatedEnemies = totalDefeatedWave)
                    }

                    val faunaHeal = if (nextPhase == GamePhase.WAVE_CLEAR && "fauna_sapling" in equippedRelicIds) 8 else 0
                    val healedStageHp = (nextStageHp + faunaHeal).coerceAtMost(current.maxStageHp)

                    val banner = when {
                        nextPhase == GamePhase.DEFEAT -> "Stage Breached! Defeat on Wave ${updatedWave.waveNumber}."
                        nextPhase == GamePhase.VICTORY -> "All ${updatedWave.maxWaves} Waves Cleared! Concert Encore Victory!"
                        modifierBanner != null -> modifierBanner
                        nextPhase == GamePhase.WAVE_CLEAR -> "Wave ${updatedWave.waveNumber} Cleared! +10 Souls"
                        queueResult.bannerMessage != null -> queueResult.bannerMessage
                        enemyStep.bannerMessage != null -> enemyStep.bannerMessage
                        else -> current.lastEventBanner
                    }

                    val clearBonusSouls = if (nextPhase == GamePhase.WAVE_CLEAR) 10 else 0
                    val totalKillsUpdated = current.totalKills + combatStep.killsThisTick
                    val alumnaCount = units.count { it.isAlumna }

                    _state.value = current.copy(
                        tick = nextTick,
                        phase = nextPhase,
                        cells = battlefield.snapshotCells(),
                        units = units.toList(),
                        enemies = enemies.toList(),
                        activeTargetLinks = if (nextPhase == GamePhase.COMBAT) combatStep.activeTargetLinks else emptyList(),
                        projectiles = projectiles.toList(),
                        slashEffects = slashEffects.toList(),
                        damageNumbers = damageNumbers.toList(),
                        waveInfo = nextWaveInfo,
                        activeWaveModifier = nextModifier,
                        boardClearSweepProgress = if (nextPhase == GamePhase.WAVE_CLEAR) 0.05f else 0f,
                        stageHp = healedStageHp,
                        souls = current.souls + combatStep.soulsGained + queueResult.soulsGained + clearBonusSouls,
                        totalKills = totalKillsUpdated,
                        lastEventBanner = banner,
                        eternalLegendCount = alumnaCount,
                        activeSynergies = combatStep.activeSynergies,
                        interactionEventsProcessed = current.interactionEventsProcessed + queueResult.eventsProcessed,
                        cursorPowers = cursorPowerManager.snapshotStatuses(
                            nextWaveInfo.waveNumber,
                            totalKillsUpdated,
                            alumnaCount
                        )
                    )
                }

                GamePhase.WAVE_CLEAR -> {
                    val remaining = (current.waveInfo.waveClearCountdownTicks - 1).coerceAtLeast(0)
                    val sweepProgress = (1f - (remaining.toFloat() / 28f)).coerceIn(0f, 1f)
                    val combatStep = combatManager.updateCombat(
                        tick = nextTick,
                        battlefield = battlefield,
                        units = units,
                        enemies = enemies,
                        projectiles = projectiles,
                        slashEffects = slashEffects,
                        damageNumbers = damageNumbers,
                        interactionQueue = interactionQueue,
                        cursorPowerManager = cursorPowerManager,
                        equippedRelicIds = equippedRelicIds,
                        rushiaStacks = rushiaStacks,
                        allowCombatActions = false
                    )
                    if (remaining == 0) {
                        projectiles.clear()
                        battlefield.cleanseBetweenWaves(simRandom)
                        for (i in units.indices) {
                            val u = units[i]
                            val heal = (u.maxHp * 0.15f).toInt().coerceAtLeast(12)
                            units[i] = u.copy(
                                hp = (u.hp + heal).coerceAtMost(u.maxHp),
                                pacifiedForWave = false,
                                debuffTicks = 0,
                                currentTargetX = null,
                                currentTargetY = null
                            )
                        }
                        val draftOptions = upgradeManager.generateBetweenWaveRewards(
                            waveCleared = current.waveInfo.waveNumber,
                            battlefield = battlefield,
                            units = units,
                            equippedRelicIds = equippedRelicIds
                        )
                        _state.value = current.copy(
                            tick = nextTick,
                            phase = GamePhase.REWARD_DRAFT,
                            cells = battlefield.snapshotCells(),
                            units = units.toList(),
                            activeTargetLinks = emptyList(),
                            activeWaveModifier = ActiveWaveModifier(),
                            boardClearSweepProgress = 0f,
                            pendingRewards = draftOptions,
                            projectiles = emptyList(),
                            slashEffects = slashEffects.toList(),
                            damageNumbers = damageNumbers.toList(),
                            activeSynergies = combatStep.activeSynergies,
                            lastEventBanner = "Stage cleansed! Choose 1 of 3 Encore Upgrades!"
                        )
                    } else {
                        _state.value = current.copy(
                            tick = nextTick,
                            waveInfo = current.waveInfo.copy(waveClearCountdownTicks = remaining),
                            boardClearSweepProgress = sweepProgress,
                            activeTargetLinks = emptyList(),
                            projectiles = projectiles.toList(),
                            slashEffects = slashEffects.toList(),
                            damageNumbers = damageNumbers.toList(),
                            activeSynergies = combatStep.activeSynergies
                        )
                    }
                }

                GamePhase.PAUSED, GamePhase.VICTORY, GamePhase.DEFEAT, GamePhase.REWARD_DRAFT -> Unit
            }
        }
    }

    private fun enterCombatPhase(tick: Long) {
        val current = _state.value
        val waveNum = current.waveInfo.waveNumber
        val modType = waveManager.modifierForWave(waveNum)

        // Reset wave-scoped statuses on all active units
        for (i in units.indices) {
            if (units[i].pacifiedForWave) {
                units[i] = units[i].copy(pacifiedForWave = false)
            }
        }

        var modifier = ActiveWaveModifier(type = modType)
        var extraSouls = 0
        var modBanner: String? = null

        when (modType) {
            WaveModifierType.THE_PACIFIST -> {
                val eligibleIndices = units.indices.filter { !units[it].isToken }
                    .ifEmpty { units.indices.toList() }
                if (eligibleIndices.isNotEmpty()) {
                    val chosenIdx = eligibleIndices[simRandom.nextInt(eligibleIndices.size)]
                    val chosen = units[chosenIdx].copy(pacifiedForWave = true)
                    units[chosenIdx] = chosen
                    modifier = ActiveWaveModifier(
                        type = WaveModifierType.THE_PACIFIST,
                        affectedUnitId = chosen.instanceId
                    )
                    modBanner = "The Pacifist! ${chosen.name} is forced to heal enemies this wave!"
                }
            }

            WaveModifierType.THE_DESTROYER -> {
                val (destroyedCoords, refund) = battlefield.destroyRandomTiles(2, simRandom, units)
                extraSouls = refund
                for (coord in destroyedCoords) {
                    slashEffects.add(
                        SlashEffect(
                            id = "destroy_${coord.col}_${coord.row}_$tick",
                            x = coord.col + 0.5f,
                            y = coord.row + 0.5f,
                            radius = 0.9f,
                            colorHex = 0xFFF43F5E,
                            maxAgeTicks = 14
                        )
                    )
                }
                modifier = ActiveWaveModifier(
                    type = WaveModifierType.THE_DESTROYER,
                    destroyedCoords = destroyedCoords
                )
                modBanner = "The Destroyer shattered ${destroyedCoords.size} tiles!"
            }

            WaveModifierType.NONE -> Unit
        }

        val defaultBanner = if (current.waveInfo.isBossWave) {
            "BOSS WAVE $waveNum ENGAGED!"
        } else {
            "Wave $waveNum Engaged!"
        }

        _state.value = current.copy(
            tick = tick,
            phase = GamePhase.COMBAT,
            cells = battlefield.snapshotCells(),
            units = units.toList(),
            slashEffects = slashEffects.toList(),
            souls = current.souls + extraSouls,
            waveInfo = current.waveInfo.copy(deployCountdownTicks = 0),
            activeWaveModifier = modifier,
            boardClearSweepProgress = 0f,
            lastEventBanner = modBanner ?: defaultBanner
        )
    }
}
