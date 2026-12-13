package com.hololivedeck.data.models

import kotlinx.serialization.Serializable

@Serializable
enum class Branch(val displayName: String, val accentHex: Long) {
    JP("Hololive JP", 0xFF27C7FF),
    EN("Hololive EN", 0xFFFF5C93),
    ID("Hololive ID", 0xFFFF8C42),
    DEV_IS("Hololive DEV_IS", 0xFFA66CFF)
}

@Serializable
enum class Rarity(val displayName: String, val borderHex: Long) {
    COMMON("Common", 0xFF94A3B8),
    RARE("Rare", 0xFF38BDF8),
    EPIC("Epic", 0xFFC084FC),
    LEGENDARY("Legendary", 0xFFFFD166)
}

@Serializable
enum class TargetingRule {
    NEAREST,
    LOWEST_HP,
    HIGHEST_HP,
    FRONTLINE_FIRST,
    BACKLINE_FIRST,
    LANE_PRIORITY,
    RANDOM
}

@Serializable
enum class PlacementPreference {
    ANY,
    CORNERS,
    EDGES,
    CENTER,
    BACKLINE,
    FRONTLINE
}

@Serializable
enum class TileType {
    STANDARD,
    BUFF_ATK,
    BUFF_ASPD,
    HAZARD,
    LOCKED,
    DESTROYED
}

@Serializable
enum class EnemyArchetype {
    GLITCHLING,
    CORRUPTED_MASCOT,
    SHADOW_AVATAR,
    DIGITAL_PHANTOM,
    CORRUPTED_BOSS
}

@Serializable
enum class CursorPowerType(
    val displayName: String,
    val shortLabel: String,
    val description: String,
    val cooldownTicks: Int,
    val durationTicks: Int,
    val requiresCellTarget: Boolean
) {
    MANAGERS_COMMAND(
        displayName = "Manager's Command",
        shortLabel = "Lock",
        description = "Touch & hold any cell to lock/unlock its unit across shuffles.",
        cooldownTicks = 30,
        durationTicks = 0,
        requiresCellTarget = true
    ),
    IDOLS_INSPIRATION(
        displayName = "Idol's Inspiration",
        shortLabel = "Inspire",
        description = "Tap a cell to grant +30% ATK & +25% ASPD aura to 8-way neighbors for 7s.",
        cooldownTicks = 200,
        durationTicks = 140,
        requiresCellTarget = true
    ),
    TIMEKEEPERS_CONTROL(
        displayName = "Timekeeper's Control",
        shortLabel = "Slow",
        description = "Slows all enemies' movement & attack speed by 50% for 6s.",
        cooldownTicks = 240,
        durationTicks = 120,
        requiresCellTarget = false
    ),
    CHAOS_OVERRIDE(
        displayName = "Chaos Override",
        shortLabel = "Shuffle",
        description = "Shuffles unlocked units and triggers a beneficial board anomaly.",
        cooldownTicks = 260,
        durationTicks = 40,
        requiresCellTarget = false
    ),
    HOLOLIVE_FESTIVAL(
        displayName = "Hololive Festival",
        shortLabel = "Festival",
        description = "Ultimate overdrive: +40% ATK/ASPD to all units & resets active skills for 8s.",
        cooldownTicks = 360,
        durationTicks = 160,
        requiresCellTarget = false
    )
}

@Serializable
data class PortraitStyle(
    val primaryHex: Long,
    val secondaryHex: Long,
    val accentHex: Long,
    val emblem: String
)

@Serializable
data class AbilitySpec(
    val id: String,
    val name: String,
    val description: String,
    val cooldownTicks: Int = 0,
    val powerMultiplier: Float = 1.0f,
    val rangeBonus: Float = 0f
)

@Serializable
data class DevourRule(
    val enabled: Boolean = false,
    val targetTag: String? = null,
    val statInheritRatio: Float = 0.5f
)

@Serializable
data class SacrificeRule(
    val enabled: Boolean = false,
    val burstMultiplier: Float = 1.5f,
    val grantSouls: Int = 5
)

@Serializable
data class SummonRule(
    val enabled: Boolean = false,
    val tokenName: String = "",
    val tokenHp: Int = 70,
    val tokenAtk: Int = 14,
    val tokenColorHex: Long = 0xFF38BDF8,
    val tokenEmblem: String = "✦"
)

@Serializable
data class ReviveRule(
    val enabled: Boolean = false,
    val restoreHpRatio: Float = 0.6f,
    val maxRevivesPerRound: Int = 1
)

@Serializable
data class EvolutionRule(
    val enabled: Boolean = false,
    val evolvedTitle: String = "",
    val triggerKills: Int = 4,
    val atkMultiplier: Float = 1.35f,
    val hpMultiplier: Float = 1.30f,
    val rangeBonus: Float = 0.4f
)

@Serializable
data class UpgradeScaling(
    val hpPerLevel: Float = 0.18f,
    val atkPerLevel: Float = 0.16f,
    val aspdPerLevel: Float = 0.04f
)

@Serializable
data class CharacterDef(
    val id: String,
    val name: String,
    val title: String,
    val branch: Branch,
    val generation: String,
    val isAlumna: Boolean,
    val rarity: Rarity,
    val baseHp: Int,
    val baseAtk: Int,
    val attackSpeed: Float,
    val range: Float,
    val targetingRule: TargetingRule,
    val placementPreference: PlacementPreference,
    val synergyTags: List<String>,
    val passiveAbility: AbilitySpec,
    val activeAbility: AbilitySpec,
    val devourRule: DevourRule = DevourRule(),
    val sacrificeRule: SacrificeRule = SacrificeRule(),
    val summonRule: SummonRule = SummonRule(),
    val reviveRule: ReviveRule = ReviveRule(),
    val evolutionRule: EvolutionRule = EvolutionRule(),
    val upgradeScaling: UpgradeScaling = UpgradeScaling(),
    val portraitStyle: PortraitStyle
)

@Serializable
data class EnemyDef(
    val id: String,
    val name: String,
    val archetype: EnemyArchetype,
    val baseHp: Int,
    val baseAtk: Int,
    val moveSpeed: Float,
    val attackSpeed: Float,
    val attackRange: Float,
    val armor: Int,
    val baseShield: Int = 0,
    val rewardSouls: Int,
    val primaryHex: Long,
    val accentHex: Long,
    val emblem: String
)

@Serializable
data class RelicDef(
    val id: String,
    val name: String,
    val description: String,
    val rarity: Rarity,
    val emblem: String,
    val accentHex: Long
)

@Serializable
enum class GraphicsQuality(val displayName: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High")
}

@Serializable
data class AppSettingsState(
    val use8WayAdjacency: Boolean = true,
    val defaultSpeedMultiplier: Float = 1f,
    val breachCap: Int = 100,
    val soundEnabled: Boolean = true,
    val musicVolume: Float = 0.45f,
    val sfxVolume: Float = 0.80f,
    val hapticsEnabled: Boolean = true,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH
)
