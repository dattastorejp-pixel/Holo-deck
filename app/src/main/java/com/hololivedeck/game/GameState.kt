package com.hololivedeck.game

import com.hololivedeck.data.models.Branch
import com.hololivedeck.data.models.CursorPowerType
import com.hololivedeck.data.models.EnemyArchetype
import com.hololivedeck.data.models.PortraitStyle
import com.hololivedeck.data.models.Rarity
import com.hololivedeck.data.models.TargetingRule
import com.hololivedeck.data.models.TileType

enum class GamePhase {
    DEPLOYING,
    COMBAT,
    WAVE_CLEAR,
    REWARD_DRAFT,
    PAUSED,
    VICTORY,
    DEFEAT
}

enum class WaveModifierType(val title: String, val description: String) {
    NONE("Standard Stage", "No corruption modifier active."),
    THE_PACIFIST(
        "The Pacifist",
        "Every wave, forces a unit on a tile to heal enemies for the duration of one wave."
    ),
    THE_DESTROYER(
        "The Destroyer",
        "Destroys 2 random tiles. The tiles are restored again upon death."
    )
}

data class ActiveWaveModifier(
    val type: WaveModifierType = WaveModifierType.NONE,
    val affectedUnitId: String? = null,
    val destroyedCoords: List<GridCoord> = emptyList(),
    val sourceBossId: String? = null
)

data class GridCoord(val col: Int, val row: Int)

data class GridCell(
    val col: Int,
    val row: Int,
    val tileType: TileType = TileType.STANDARD,
    val previousTileType: TileType = TileType.STANDARD,
    val occupantId: String? = null,
    val isPositionLocked: Boolean = false,
    val fleshAtkValue: Int = 0
) {
    val isDestroyed: Boolean get() = tileType == TileType.DESTROYED
    val hasFlesh: Boolean get() = fleshAtkValue > 0 && tileType != TileType.DESTROYED
}

data class ActiveSynergy(
    val tag: String,
    val count: Int,
    val threshold: Int,
    val isActive: Boolean,
    val description: String,
    val isEternalLegend: Boolean = false
)

data class CursorPowerStatus(
    val type: CursorPowerType,
    val unlocked: Boolean,
    val unlockHint: String,
    val cooldownRemainingTicks: Int,
    val maxCooldownTicks: Int,
    val activeRemainingTicks: Int,
    val targetCoord: GridCoord? = null
)

sealed interface RewardOption {
    val id: String
    val title: String
    val subtitle: String
    val badge: String
    val accentHex: Long

    data class DraftTalent(
        override val id: String,
        val characterId: String,
        override val title: String,
        override val subtitle: String,
        override val badge: String,
        override val accentHex: Long
    ) : RewardOption

    data class LevelUpTalent(
        override val id: String,
        val unitInstanceId: String,
        val currentLevel: Int,
        override val title: String,
        override val subtitle: String,
        override val badge: String,
        override val accentHex: Long
    ) : RewardOption

    data class EquipRelic(
        override val id: String,
        val relicId: String,
        override val title: String,
        override val subtitle: String,
        override val badge: String,
        override val accentHex: Long
    ) : RewardOption

    data class ExpandBattlefield(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        override val badge: String,
        override val accentHex: Long
    ) : RewardOption

    data class UpgradeTiles(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        override val badge: String,
        override val accentHex: Long
    ) : RewardOption

    data class BonusSouls(
        override val id: String,
        val amount: Int,
        val healStageHp: Int,
        override val title: String,
        override val subtitle: String,
        override val badge: String,
        override val accentHex: Long
    ) : RewardOption
}

data class UnitInstance(
    val instanceId: String,
    val defId: String,
    val name: String,
    val title: String,
    val branch: Branch,
    val generation: String,
    val isAlumna: Boolean,
    val rarity: Rarity,
    val col: Int,
    val row: Int,
    val hp: Int,
    val maxHp: Int,
    val baseAtk: Int,
    val effectiveAtk: Int,
    val baseAttackSpeed: Float,
    val effectiveAttackSpeed: Float,
    val range: Float,
    val targetingRule: TargetingRule,
    val synergyTags: List<String>,
    val passiveName: String,
    val passiveDescription: String,
    val activeName: String,
    val activeDescription: String,
    val attackCooldownTicks: Int,
    val activeCooldownTicks: Int,
    val activeMaxCooldownTicks: Int,
    val attackCount: Int = 0,
    val level: Int = 1,
    val kills: Int = 0,
    val portraitStyle: PortraitStyle,
    val lastAttackTick: Long = -100L,
    val lastHitTick: Long = -100L,
    val isToken: Boolean = false,
    val hasRevivedThisRound: Boolean = false,
    val isEvolved: Boolean = false,
    val inheritedAtkBonus: Int = 0,
    val inheritedHpBonus: Int = 0,
    val debuffTicks: Int = 0,
    val pacifiedForWave: Boolean = false,
    val eatCooldownTicks: Int = 0,
    val gluttonyStacks: Int = 0,
    val currentTargetX: Float? = null,
    val currentTargetY: Float? = null
)

data class EnemyInstance(
    val instanceId: String,
    val defId: String,
    val name: String,
    val archetype: EnemyArchetype,
    val laneRow: Int,
    val xPosition: Float,
    val gridCol: Int? = null,
    val isGridNative: Boolean = false,
    val hp: Int,
    val maxHp: Int,
    val shield: Int = 0,
    val maxShield: Int = 0,
    val atk: Int,
    val moveSpeed: Float,
    val attackSpeed: Float,
    val attackRange: Float,
    val armor: Int,
    val rewardSouls: Int,
    val attackCooldownTicks: Int = 0,
    val primaryHex: Long,
    val accentHex: Long,
    val emblem: String,
    val lastHitTick: Long = -100L,
    val phaseCooldownTicks: Int = 60,
    val phaseShimmerTicks: Int = 0,
    val isBoss: Boolean = false,
    val bossPhase: Int = 1
)

data class TargetLink(
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
    val colorHex: Long,
    val isPacifyHeal: Boolean = false
)

data class ProjectileInstance(
    val id: String,
    val startX: Float,
    val startY: Float,
    val targetX: Float,
    val targetY: Float,
    val progress: Float,
    val colorHex: Long,
    val isCrit: Boolean = false,
    val isEnemy: Boolean = false
)

data class SlashEffect(
    val id: String,
    val x: Float,
    val y: Float,
    val radius: Float,
    val colorHex: Long,
    val ageTicks: Int = 0,
    val maxAgeTicks: Int = 8
)

data class DamageNumber(
    val id: String,
    val x: Float,
    val y: Float,
    val amount: Int,
    val isCrit: Boolean = false,
    val isHeal: Boolean = false,
    val isStatGain: Boolean = false,
    val labelOverride: String? = null,
    val ageTicks: Int = 0
)

data class WaveInfo(
    val waveNumber: Int = 1,
    val maxWaves: Int = 8,
    val totalEnemies: Int = 0,
    val spawnedEnemies: Int = 0,
    val defeatedEnemies: Int = 0,
    val deployCountdownTicks: Int = 0,
    val waveClearCountdownTicks: Int = 0,
    val isBossWave: Boolean = false
)

data class GameState(
    val tick: Long = 0L,
    val phase: GamePhase = GamePhase.DEPLOYING,
    val phaseBeforePause: GamePhase = GamePhase.COMBAT,
    val gridCols: Int = 4,
    val gridRows: Int = 4,
    val use8WayAdjacency: Boolean = true,
    val cells: List<GridCell> = emptyList(),
    val units: List<UnitInstance> = emptyList(),
    val enemies: List<EnemyInstance> = emptyList(),
    val activeTargetLinks: List<TargetLink> = emptyList(),
    val projectiles: List<ProjectileInstance> = emptyList(),
    val slashEffects: List<SlashEffect> = emptyList(),
    val damageNumbers: List<DamageNumber> = emptyList(),
    val drawPileIds: List<String> = emptyList(),
    val discardPileIds: List<String> = emptyList(),
    val nextDrawCardId: String? = null,
    val waveInfo: WaveInfo = WaveInfo(),
    val activeWaveModifier: ActiveWaveModifier = ActiveWaveModifier(),
    val boardClearSweepProgress: Float = 0f,
    val stageHp: Int = 100,
    val maxStageHp: Int = 100,
    val souls: Int = 10,
    val breachCap: Int = 100,
    val speedMultiplier: Float = 1f,
    val selectedCell: GridCoord? = null,
    val lastEventBanner: String? = null,
    val seed: Long = 20250101L,
    val totalKills: Int = 0,
    val totalDeployments: Int = 0,
    val eternalLegendCount: Int = 0,
    val activeSynergies: List<ActiveSynergy> = emptyList(),
    val interactionEventsProcessed: Int = 0,
    val equippedRelicIds: List<String> = emptyList(),
    val cursorPowers: List<CursorPowerStatus> = emptyList(),
    val armedCursorPower: CursorPowerType? = null,
    val pendingRewards: List<RewardOption> = emptyList(),
    val deployedDefIds: Set<String> = emptySet(),
    val activeDeckName: String = "Starter Encore Deck"
)
