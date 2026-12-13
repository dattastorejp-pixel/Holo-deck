package com.hololivedeck.game

import com.hololivedeck.data.catalog.TalentCatalog
import com.hololivedeck.data.models.EnemyArchetype
import com.hololivedeck.data.models.TileType
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

class EnemyManager(
    private val random: Random
) {
    private var nextEnemyCounter = 1
    private var nextFxCounter = 1

    fun spawnEnemy(
        defId: String,
        waveNumber: Int,
        laneRow: Int,
        battlefieldCols: Int,
        customX: Float? = null,
        gridNativeCol: Int? = null
    ): EnemyInstance? {
        val def = TalentCatalog.getEnemy(defId) ?: return null
        val waveScale = 1f + (waveNumber - 1) * 0.16f
        val scaledHp = (def.baseHp * waveScale).roundToInt()
        val scaledAtk = (def.baseAtk * (1f + (waveNumber - 1) * 0.10f)).roundToInt()
        val scaledShield = (def.baseShield * (1f + (waveNumber - 1) * 0.12f)).roundToInt()
        val isBoss = def.archetype == EnemyArchetype.CORRUPTED_BOSS

        val clampedNativeCol = gridNativeCol?.coerceIn(0, (battlefieldCols - 1).coerceAtLeast(0))
        val initialX = clampedNativeCol?.let { it + 0.5f } ?: customX ?: (battlefieldCols + 0.95f)
        val initialCol = clampedNativeCol ?: initialX.toInt().takeIf { it in 0 until battlefieldCols }

        return EnemyInstance(
            instanceId = "enemy_${nextEnemyCounter++}",
            defId = def.id,
            name = def.name,
            archetype = def.archetype,
            laneRow = laneRow.coerceIn(0, 3),
            xPosition = initialX,
            gridCol = initialCol,
            isGridNative = clampedNativeCol != null,
            hp = scaledHp,
            maxHp = scaledHp,
            shield = scaledShield,
            maxShield = scaledShield,
            atk = scaledAtk,
            moveSpeed = def.moveSpeed,
            attackSpeed = def.attackSpeed,
            attackRange = def.attackRange,
            armor = def.armor + (waveNumber - 1) / 3,
            rewardSouls = def.rewardSouls,
            attackCooldownTicks = if (clampedNativeCol != null) 8 else 0,
            primaryHex = def.primaryHex,
            accentHex = def.accentHex,
            emblem = def.emblem,
            isBoss = isBoss,
            bossPhase = 1
        )
    }

    data class EnemyStepResult(
        val breachDamage: Int,
        val defeatedUnits: List<UnitInstance>,
        val bannerMessage: String?
    )

    fun updateEnemies(
        tick: Long,
        waveNumber: Int,
        isTimeSlowed: Boolean,
        battlefield: Battlefield,
        units: MutableList<UnitInstance>,
        enemies: MutableList<EnemyInstance>,
        projectiles: MutableList<ProjectileInstance>,
        damageNumbers: MutableList<DamageNumber>,
        slashEffects: MutableList<SlashEffect>
    ): EnemyStepResult {
        val dt = if (isTimeSlowed) 0.025f else 0.05f
        val speedFactor = if (isTimeSlowed) 0.5f else 1.0f

        var totalBreachDamage = 0
        val defeatedUnits = mutableListOf<UnitInstance>()
        var bannerMessage: String? = null
        val newlySpawnedAdds = mutableListOf<EnemyInstance>()

        val enemyIterator = enemies.listIterator()
        while (enemyIterator.hasNext()) {
            var enemy = enemyIterator.next()

            // Boss Phase 2 transition at 50% HP
            if (enemy.isBoss && enemy.bossPhase == 1 && enemy.hp <= enemy.maxHp / 2) {
                enemy = enemy.copy(
                    bossPhase = 2,
                    moveSpeed = enemy.moveSpeed * 1.30f,
                    attackSpeed = enemy.attackSpeed * 1.25f,
                    shield = enemy.maxShield / 2
                )
                battlefield.spawnHazardTile(random)
                val addLane1 = (enemy.laneRow + 1) % 4
                val addLane2 = (enemy.laneRow + 3) % 4
                val nativeCol = (battlefield.cols - 1).coerceAtLeast(1)
                spawnEnemy("glitchling", waveNumber, addLane1, battlefield.cols, enemy.xPosition + 0.35f)
                    ?.let { newlySpawnedAdds.add(it) }
                spawnEnemy(
                    defId = "shadow_avatar",
                    waveNumber = waveNumber,
                    laneRow = addLane2,
                    battlefieldCols = battlefield.cols,
                    gridNativeCol = if (battlefield.getCell(nativeCol, addLane2)?.occupantId == null) nativeCol else null
                )?.let { newlySpawnedAdds.add(it) }
                bannerMessage = "${enemy.name} entered PHASE 2! Hazard tile & adds spawned!"
            }

            // Digital Phantom phasing mechanic
            if (enemy.archetype == EnemyArchetype.DIGITAL_PHANTOM) {
                val nextPhaseCd = (enemy.phaseCooldownTicks - 1).coerceAtLeast(0)
                val nextShimmer = (enemy.phaseShimmerTicks - 1).coerceAtLeast(0)
                if (nextPhaseCd == 0 && enemy.xPosition > 0.7f) {
                    val blinkDist = if (isTimeSlowed) 0.25f else 0.50f
                    val nextBlinkX = (enemy.xPosition - blinkDist).coerceAtLeast(0.2f)
                    val blinkCol = nextBlinkX.toInt().takeIf { it in 0 until battlefield.cols }
                    enemy = enemy.copy(
                        xPosition = nextBlinkX,
                        gridCol = blinkCol,
                        phaseCooldownTicks = 65,
                        phaseShimmerTicks = 10
                    )
                    slashEffects.add(
                        SlashEffect(
                            id = "phase_${nextFxCounter++}",
                            x = enemy.xPosition,
                            y = enemy.laneRow + 0.5f,
                            radius = 0.45f,
                            colorHex = 0xFF06B6D4
                        )
                    )
                } else {
                    enemy = enemy.copy(phaseCooldownTicks = nextPhaseCd, phaseShimmerTicks = nextShimmer)
                }
            }

            // Hazard / Destroyed tile effect if enemy walks inside the grid
            val colUnder = enemy.xPosition.toInt()
            var tileSpeedMult = 1.0f
            if (colUnder in 0 until battlefield.cols) {
                val cell = battlefield.getCell(colUnder, enemy.laneRow)
                if (cell?.tileType == TileType.DESTROYED) {
                    tileSpeedMult = 0.78f
                }
                if (cell?.tileType == TileType.HAZARD && tick % 20L == 0L) {
                    val hazardDmg = 8
                    val remHp = (enemy.hp - hazardDmg).coerceAtLeast(0)
                    enemy = enemy.copy(hp = remHp, lastHitTick = tick)
                    damageNumbers.add(
                        DamageNumber(
                            id = "dmg_${nextFxCounter++}",
                            x = enemy.xPosition,
                            y = enemy.laneRow + 0.35f,
                            amount = hazardDmg
                        )
                    )
                    if (enemy.hp <= 0) {
                        battlefield.placeFleshNear(colUnder, enemy.laneRow, 6, random)
                        enemyIterator.remove()
                        continue
                    }
                }
            }

            // Find target unit in lane within enemy.attackRange
            val targetUnitIdx = units.indices
                .filter { idx ->
                    val u = units[idx]
                    u.row == enemy.laneRow &&
                        enemy.xPosition >= u.col + 0.05f &&
                        abs(enemy.xPosition - (u.col + 0.5f)) <= enemy.attackRange
                }
                .maxByOrNull { units[it].col }

            if (targetUnitIdx != null) {
                val nextCooldown = (enemy.attackCooldownTicks - 1).coerceAtLeast(0)
                if (nextCooldown == 0) {
                    val targetUnit = units[targetUnitIdx]
                    val newHp = (targetUnit.hp - enemy.atk).coerceAtLeast(0)
                    val applyDebuff = enemy.archetype == EnemyArchetype.SHADOW_AVATAR || enemy.isBoss

                    if (enemy.attackRange > 1.0f) {
                        projectiles.add(
                            ProjectileInstance(
                                id = "eproj_${nextFxCounter++}",
                                startX = enemy.xPosition,
                                startY = enemy.laneRow + 0.5f,
                                targetX = targetUnit.col + 0.5f,
                                targetY = targetUnit.row + 0.5f,
                                progress = 0.25f,
                                colorHex = enemy.accentHex,
                                isEnemy = true
                            )
                        )
                    } else {
                        slashEffects.add(
                            SlashEffect(
                                id = "slash_${nextFxCounter++}",
                                x = targetUnit.col + 0.5f,
                                y = targetUnit.row + 0.5f,
                                radius = 0.42f,
                                colorHex = enemy.accentHex
                            )
                        )
                    }

                    damageNumbers.add(
                        DamageNumber(
                            id = "dmg_${nextFxCounter++}",
                            x = targetUnit.col + 0.5f,
                            y = targetUnit.row + 0.3f,
                            amount = enemy.atk
                        )
                    )

                    if (newHp <= 0) {
                        battlefield.setOccupant(targetUnit.col, targetUnit.row, null)
                        defeatedUnits.add(targetUnit)
                        units.removeAt(targetUnitIdx)
                        bannerMessage = "${targetUnit.name} was overwhelmed by ${enemy.name}!"
                    } else {
                        units[targetUnitIdx] = targetUnit.copy(
                            hp = newHp,
                            lastHitTick = tick,
                            debuffTicks = if (applyDebuff) 50 else targetUnit.debuffTicks
                        )
                    }
                    val baseCd = (20f / (enemy.attackSpeed * speedFactor)).roundToInt().coerceAtLeast(6)
                    enemy = enemy.copy(attackCooldownTicks = baseCd)
                } else {
                    enemy = enemy.copy(attackCooldownTicks = nextCooldown)
                }
                enemyIterator.set(enemy.copy(gridCol = colUnder.takeIf { it in 0 until battlefield.cols }))
            } else {
                // Advance leftward
                val nextX = enemy.xPosition - enemy.moveSpeed * tileSpeedMult * dt
                if (nextX <= 0.08f) {
                    val breach = when (enemy.archetype) {
                        EnemyArchetype.CORRUPTED_MASCOT -> 18
                        EnemyArchetype.SHADOW_AVATAR -> 14
                        EnemyArchetype.DIGITAL_PHANTOM -> 16
                        EnemyArchetype.CORRUPTED_BOSS -> 45
                        EnemyArchetype.GLITCHLING -> 10
                    }
                    totalBreachDamage += breach
                    damageNumbers.add(
                        DamageNumber(
                            id = "dmg_${nextFxCounter++}",
                            x = 0.15f,
                            y = enemy.laneRow + 0.5f,
                            amount = breach,
                            isCrit = true
                        )
                    )
                    bannerMessage = "${enemy.name} breached Lane ${enemy.laneRow + 1} (-$breach Stage HP)!"
                    enemyIterator.remove()
                } else {
                    val nextCol = nextX.toInt().takeIf { it in 0 until battlefield.cols }
                    enemyIterator.set(
                        enemy.copy(
                            xPosition = nextX,
                            gridCol = nextCol,
                            attackCooldownTicks = (enemy.attackCooldownTicks - 1).coerceAtLeast(0)
                        )
                    )
                }
            }
        }

        if (newlySpawnedAdds.isNotEmpty()) {
            enemies.addAll(newlySpawnedAdds)
        }

        return EnemyStepResult(
            breachDamage = totalBreachDamage,
            defeatedUnits = defeatedUnits,
            bannerMessage = bannerMessage
        )
    }

    fun pickRandomLane(): Int = random.nextInt(0, 4)
}
