package com.hololivedeck.game

import com.hololivedeck.data.models.CursorPowerType
import com.hololivedeck.data.models.TileType
import kotlin.math.abs
import kotlin.random.Random

class CursorPowerManager(
    private val random: Random
) {
    private val cooldowns = mutableMapOf<CursorPowerType, Int>()
    private val activeDurations = mutableMapOf<CursorPowerType, Int>()
    private var inspirationTarget: GridCoord? = null
    private var fxCounter = 1
    private var permanentUnlocks: Set<CursorPowerType> = setOf(
        CursorPowerType.MANAGERS_COMMAND,
        CursorPowerType.IDOLS_INSPIRATION
    )

    fun reset() {
        CursorPowerType.entries.forEach {
            cooldowns[it] = 0
            activeDurations[it] = 0
        }
        inspirationTarget = null
        fxCounter = 1
    }

    fun setPermanentUnlocks(unlocked: Set<CursorPowerType>) {
        permanentUnlocks = unlocked + setOf(
            CursorPowerType.MANAGERS_COMMAND,
            CursorPowerType.IDOLS_INSPIRATION
        )
    }

    fun stepTimers(cooldownReductionActive: Boolean) {
        val cdStep = if (cooldownReductionActive) 1 else 1
        CursorPowerType.entries.forEach { type ->
            val curCd = cooldowns[type] ?: 0
            if (curCd > 0) {
                val extra = if (cooldownReductionActive && curCd > 1 && random.nextFloat() < 0.20f) 1 else 0
                cooldowns[type] = (curCd - cdStep - extra).coerceAtLeast(0)
            }
            val curDur = activeDurations[type] ?: 0
            if (curDur > 0) {
                val nextDur = curDur - 1
                activeDurations[type] = nextDur
                if (nextDur == 0 && type == CursorPowerType.IDOLS_INSPIRATION) {
                    inspirationTarget = null
                }
            }
        }
    }

    fun isUnlocked(type: CursorPowerType, waveNumber: Int, totalKills: Int, alumnaCount: Int): Boolean {
        if (type in permanentUnlocks) return true
        return when (type) {
            CursorPowerType.MANAGERS_COMMAND -> true
            CursorPowerType.IDOLS_INSPIRATION -> true
            CursorPowerType.TIMEKEEPERS_CONTROL -> waveNumber >= 2 || totalKills >= 12
            CursorPowerType.CHAOS_OVERRIDE -> waveNumber >= 3 || totalKills >= 24
            CursorPowerType.HOLOLIVE_FESTIVAL -> waveNumber >= 4 || alumnaCount >= 2 || totalKills >= 40
        }
    }

    private fun unlockHint(type: CursorPowerType): String {
        if (type in permanentUnlocks) return "Unlocked"
        return when (type) {
            CursorPowerType.MANAGERS_COMMAND -> "Unlocked"
            CursorPowerType.IDOLS_INSPIRATION -> "Unlocked"
            CursorPowerType.TIMEKEEPERS_CONTROL -> "Wave 2 or Upgrade"
            CursorPowerType.CHAOS_OVERRIDE -> "Wave 3 or Upgrade"
            CursorPowerType.HOLOLIVE_FESTIVAL -> "Wave 4 or Upgrade"
        }
    }

    fun isEnemySlowActive(): Boolean = (activeDurations[CursorPowerType.TIMEKEEPERS_CONTROL] ?: 0) > 0

    fun isFestivalActive(): Boolean = (activeDurations[CursorPowerType.HOLOLIVE_FESTIVAL] ?: 0) > 0

    fun isCellInspired(col: Int, row: Int, use8Way: Boolean): Boolean {
        if ((activeDurations[CursorPowerType.IDOLS_INSPIRATION] ?: 0) <= 0) return false
        val target = inspirationTarget ?: return false
        return if (use8Way) {
            abs(col - target.col) <= 1 && abs(row - target.row) <= 1
        } else {
            abs(col - target.col) + abs(row - target.row) <= 1
        }
    }

    data class PowerActivationResult(
        val success: Boolean,
        val banner: String,
        val soulsBonus: Int = 0
    )

    fun activatePower(
        type: CursorPowerType,
        targetCoord: GridCoord?,
        waveNumber: Int,
        totalKills: Int,
        alumnaCount: Int,
        battlefield: Battlefield,
        units: MutableList<UnitInstance>,
        slashEffects: MutableList<SlashEffect>,
        damageNumbers: MutableList<DamageNumber>
    ): PowerActivationResult {
        if (!isUnlocked(type, waveNumber, totalKills, alumnaCount)) {
            return PowerActivationResult(false, "${type.displayName} unlocks at ${unlockHint(type)}.")
        }
        val cd = cooldowns[type] ?: 0
        if (cd > 0) {
            return PowerActivationResult(false, "${type.displayName} recharging (${cd / 20}s).")
        }

        return when (type) {
            CursorPowerType.MANAGERS_COMMAND -> {
                val coord = targetCoord ?: return PowerActivationResult(false, "Long-press or select a cell to lock.")
                val locked = battlefield.toggleLock(coord.col, coord.row)
                cooldowns[type] = type.cooldownTicks
                PowerActivationResult(
                    true,
                    if (locked) "Manager's Command: Locked (${coord.col + 1},${coord.row + 1})!"
                    else "Manager's Command: Unlocked (${coord.col + 1},${coord.row + 1})."
                )
            }

            CursorPowerType.IDOLS_INSPIRATION -> {
                val coord = targetCoord ?: return PowerActivationResult(false, "Tap a grid cell to inspire!")
                inspirationTarget = coord
                activeDurations[type] = type.durationTicks
                cooldowns[type] = type.cooldownTicks
                slashEffects.add(
                    SlashEffect(
                        id = "inspire_${fxCounter++}",
                        x = coord.col + 0.5f,
                        y = coord.row + 0.5f,
                        radius = 1.6f,
                        colorHex = 0xFFFFD166,
                        maxAgeTicks = 16
                    )
                )
                PowerActivationResult(
                    true,
                    "Idol's Inspiration active around (${coord.col + 1},${coord.row + 1})!"
                )
            }

            CursorPowerType.TIMEKEEPERS_CONTROL -> {
                activeDurations[type] = type.durationTicks
                cooldowns[type] = type.cooldownTicks
                PowerActivationResult(
                    true,
                    "Timekeeper's Control! All enemies slowed by 50% for 6s."
                )
            }

            CursorPowerType.CHAOS_OVERRIDE -> {
                cooldowns[type] = type.cooldownTicks
                activeDurations[type] = type.durationTicks

                // Shuffle all unlocked units on the stage
                val unlockedUnitsIndices = units.indices.filter { idx ->
                    val u = units[idx]
                    battlefield.getCell(u.col, u.row)?.isPositionLocked != true
                }
                val unlockedCoords = unlockedUnitsIndices.map { GridCoord(units[it].col, units[it].row) }
                val freeCells = battlefield.getEligibleEmptyCells().map { GridCoord(it.col, it.row) }
                val pool = (unlockedCoords + freeCells).shuffled(random)

                // Clear old unlocked occupants
                unlockedUnitsIndices.forEach { idx ->
                    battlefield.setOccupant(units[idx].col, units[idx].row, null)
                }

                // Assign shuffled positions
                unlockedUnitsIndices.forEachIndexed { pos, unitIdx ->
                    val dest = pool[pos]
                    val u = units[unitIdx]
                    battlefield.setOccupant(dest.col, dest.row, u.instanceId)
                    units[unitIdx] = u.copy(col = dest.col, row = dest.row)
                    slashEffects.add(
                        SlashEffect(
                            id = "chaos_${fxCounter++}",
                            x = dest.col + 0.5f,
                            y = dest.row + 0.5f,
                            radius = 0.7f,
                            colorHex = 0xFFFF4D8D,
                            maxAgeTicks = 12
                        )
                    )
                }

                // Trigger a random beneficial anomaly
                val anomalyRoll = random.nextInt(3)
                var soulsBonus = 0
                val anomalyText = when (anomalyRoll) {
                    0 -> {
                        soulsBonus = 16
                        "+16 Souls Surge!"
                    }
                    1 -> {
                        for (i in units.indices) {
                            val u = units[i]
                            val heal = 35
                            units[i] = u.copy(hp = (u.hp + heal).coerceAtMost(u.maxHp))
                            damageNumbers.add(
                                DamageNumber(
                                    id = "chaos_heal_${fxCounter++}",
                                    x = u.col + 0.5f,
                                    y = u.row + 0.25f,
                                    amount = heal,
                                    isHeal = true
                                )
                            )
                        }
                        "All allies healed +35 HP!"
                    }
                    else -> {
                        battlefield.upgradeStandardTiles(1, random)
                        "Spawned a new Stage Buff Tile!"
                    }
                }

                PowerActivationResult(
                    success = true,
                    banner = "Chaos Override! Units shuffled — $anomalyText",
                    soulsBonus = soulsBonus
                )
            }

            CursorPowerType.HOLOLIVE_FESTIVAL -> {
                activeDurations[type] = type.durationTicks
                cooldowns[type] = type.cooldownTicks
                // Reset active cooldowns and heal units slightly
                for (i in units.indices) {
                    val u = units[i]
                    units[i] = u.copy(
                        activeCooldownTicks = 0,
                        hp = (u.hp + 20).coerceAtMost(u.maxHp)
                    )
                    slashEffects.add(
                        SlashEffect(
                            id = "fest_${fxCounter++}",
                            x = u.col + 0.5f,
                            y = u.row + 0.5f,
                            radius = 0.9f,
                            colorHex = 0xFF27C7FF,
                            maxAgeTicks = 14
                        )
                    )
                }
                PowerActivationResult(
                    true,
                    "HOLOLIVE FESTIVAL! Team Overdrive & All Active Skills Triggered!"
                )
            }
        }
    }

    fun snapshotStatuses(waveNumber: Int, totalKills: Int, alumnaCount: Int): List<CursorPowerStatus> {
        return CursorPowerType.entries.map { type ->
            CursorPowerStatus(
                type = type,
                unlocked = isUnlocked(type, waveNumber, totalKills, alumnaCount),
                unlockHint = unlockHint(type),
                cooldownRemainingTicks = cooldowns[type] ?: 0,
                maxCooldownTicks = type.cooldownTicks,
                activeRemainingTicks = activeDurations[type] ?: 0,
                targetCoord = if (type == CursorPowerType.IDOLS_INSPIRATION) inspirationTarget else null
            )
        }
    }
}
