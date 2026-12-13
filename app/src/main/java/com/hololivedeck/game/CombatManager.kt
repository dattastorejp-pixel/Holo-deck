package com.hololivedeck.game

import com.hololivedeck.data.catalog.TalentCatalog
import com.hololivedeck.data.models.TargetingRule
import com.hololivedeck.data.models.TileType
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

class CombatManager(
    private val random: Random,
    private val synergyManager: SynergyManager = SynergyManager()
) {
    private var nextFxCounter = 1

    data class CombatStepResult(
        val killsThisTick: Int,
        val soulsGained: Int,
        val rushiaBonusStacksGained: Int,
        val activeSynergies: List<ActiveSynergy>
    )

    fun updateCombat(
        tick: Long,
        battlefield: Battlefield,
        units: MutableList<UnitInstance>,
        enemies: MutableList<EnemyInstance>,
        projectiles: MutableList<ProjectileInstance>,
        slashEffects: MutableList<SlashEffect>,
        damageNumbers: MutableList<DamageNumber>,
        interactionQueue: InteractionQueue,
        cursorPowerManager: CursorPowerManager,
        equippedRelicIds: List<String>,
        rushiaStacks: Int
    ): CombatStepResult {
        updateEffects(projectiles, slashEffects, damageNumbers)

        val synergyBonuses = synergyManager.evaluate(units)
        val hasSoraMic = "sora_mic" in equippedRelicIds
        val hasCocoAsacoco = "coco_asacoco" in equippedRelicIds
        val hasKroniiWatch = "kronii_watch" in equippedRelicIds
        val hasPekoCarrot = "peko_carrot" in equippedRelicIds
        val hasRushiaBrooch = "rushia_brooch" in equippedRelicIds
        val hasBaelzDice = "baelz_dice" in equippedRelicIds
        val hasInaTome = "ina_tome" in equippedRelicIds
        val hasMarineCompass = "marine_compass" in equippedRelicIds
        val hasSuiseiAxe = "suisei_axe" in equippedRelicIds
        val hasAchanSpecs = "achan_specs" in equippedRelicIds

        val alumnaPresent = units.any { it.isAlumna }
        val festivalActive = cursorPowerManager.isFestivalActive()

        val soraCells = units.filter {
            it.defId == "tokino_sora" || it.defId == "ceres_fauna" || it.defId == "yuzuki_choco"
        }.map { it.col to it.row }
        val rowAuraRows = units.filter {
            it.defId == "kiryu_coco" || it.defId == "isaki_riona"
        }.map { it.row }.toSet()

        val hasFuwawa = units.any { it.defId == "fuwawa_abyssgard" }
        val hasMococo = units.any { it.defId == "mococo_abyssgard" }

        for (i in units.indices) {
            val u = units[i]
            val def = TalentCatalog.getCharacter(u.defId)
            val cell = battlefield.getCell(u.col, u.row)

            var atkMult = 1f + synergyBonuses.globalAtkBonus
            var aspdMult = 1f + synergyBonuses.globalAspdBonus

            for (tag in u.synergyTags) {
                atkMult += synergyBonuses.tagAtkBonuses[tag] ?: 0f
                aspdMult += synergyBonuses.tagAspdBonuses[tag] ?: 0f
            }

            if (cell?.tileType == TileType.BUFF_ATK) atkMult += 0.25f
            if (cell?.tileType == TileType.BUFF_ASPD) aspdMult += 0.25f

            // Cursor powers
            if (cursorPowerManager.isCellInspired(u.col, u.row, battlefield.use8WayAdjacency)) {
                atkMult += 0.30f
                aspdMult += 0.25f
            }
            if (festivalActive) {
                atkMult += 0.40f
                aspdMult += 0.40f
            }

            // Relics
            if (hasSoraMic) atkMult += 0.12f
            if (hasCocoAsacoco && alumnaPresent) {
                atkMult += 0.10f
                aspdMult += 0.10f
            }
            if (hasRushiaBrooch && (u.isToken || u.hasRevivedThisRound)) {
                atkMult += 0.35f
            }
            if (hasSuiseiAxe && u.col >= battlefield.cols - 2) {
                atkMult += 0.22f
            }
            if (hasAchanSpecs && units.size >= 6) {
                aspdMult += 0.15f
            }

            val adjacentToSupport = soraCells.any { (sc, sr) ->
                if (battlefield.use8WayAdjacency) {
                    abs(u.col - sc) <= 1 && abs(u.row - sr) <= 1 && !(u.col == sc && u.row == sr)
                } else {
                    abs(u.col - sc) + abs(u.row - sr) == 1
                }
            }
            if (adjacentToSupport) atkMult += 0.12f
            if (u.row in rowAuraRows) atkMult += 0.15f

            if ((u.defId == "fuwawa_abyssgard" && hasMococo) ||
                (u.defId == "mococo_abyssgard" && hasFuwawa)
            ) {
                atkMult += 0.25f
                aspdMult += 0.25f
            }

            if (u.defId == "gawr_gura") {
                aspdMult += (u.kills * 0.06f).coerceAtMost(0.48f)
            }
            if (u.defId == "uruha_rushia" || u.defId == "nanashi_mumei") {
                atkMult += (rushiaStacks * 0.08f).coerceAtMost(0.96f)
            }

            // Shadow Avatar debuff
            val nextDebuff = (u.debuffTicks - 1).coerceAtLeast(0)
            if (u.debuffTicks > 0) {
                atkMult = (atkMult - 0.20f).coerceAtLeast(0.55f)
            }

            var updatedHp = u.hp
            if (tick % 40L == 0L && adjacentToSupport && updatedHp < u.maxHp) {
                updatedHp = (updatedHp + 5).coerceAtMost(u.maxHp)
                damageNumbers.add(
                    DamageNumber(
                        id = "heal_${nextFxCounter++}",
                        x = u.col + 0.5f,
                        y = u.row + 0.25f,
                        amount = 5,
                        isHeal = true
                    )
                )
            }

            val baseRange = (def?.range ?: u.range) + (if (u.isEvolved) (def?.evolutionRule?.rangeBonus ?: 0.4f) else 0f)
            val effectiveRange = if (hasInaTome && u.col <= 1) baseRange + 0.8f else baseRange

            units[i] = u.copy(
                hp = updatedHp,
                range = effectiveRange,
                debuffTicks = nextDebuff,
                effectiveAtk = (u.baseAtk * atkMult).roundToInt(),
                effectiveAttackSpeed = u.baseAttackSpeed * aspdMult
            )
        }

        if (enemies.isEmpty()) {
            return CombatStepResult(
                killsThisTick = 0,
                soulsGained = 0,
                rushiaBonusStacksGained = 0,
                activeSynergies = synergyBonuses.activeSynergies
            )
        }

        var kills = 0
        var soulsGained = 0

        for (i in units.indices) {
            var unit = units[i]
            val def = TalentCatalog.getCharacter(unit.defId)

            val cdExtra = if (hasKroniiWatch && unit.activeCooldownTicks > 1 && random.nextFloat() < 0.20f) 1 else 0
            val nextBasicCd = (unit.attackCooldownTicks - 1).coerceAtLeast(0)
            val nextActiveCd = (unit.activeCooldownTicks - 1 - cdExtra).coerceAtLeast(0)
            unit = unit.copy(attackCooldownTicks = nextBasicCd, activeCooldownTicks = nextActiveCd)

            if (def != null && def.evolutionRule.enabled && !unit.isEvolved &&
                unit.kills >= def.evolutionRule.triggerKills
            ) {
                interactionQueue.enqueue(
                    InteractionEvent.EvolveUnit(
                        unitId = unit.instanceId,
                        evolvedTitle = def.evolutionRule.evolvedTitle,
                        atkMultiplier = def.evolutionRule.atkMultiplier,
                        hpMultiplier = def.evolutionRule.hpMultiplier,
                        rangeBonus = def.evolutionRule.rangeBonus,
                        depth = 0
                    )
                )
            }

            if (enemies.isEmpty()) {
                units[i] = unit
                continue
            }

            val inRangeEnemies = enemies.filter { enemy ->
                battlefield.distanceBetweenUnitAndPoint(
                    unit.col,
                    unit.row,
                    enemy.xPosition,
                    enemy.laneRow + 0.5f
                ) <= unit.range
            }

            if (inRangeEnemies.isEmpty()) {
                units[i] = unit
                continue
            }

            val target = selectTarget(unit, inRangeEnemies, battlefield) ?: continue
            val isActiveTrigger = unit.activeCooldownTicks == 0
            val shouldAttack = unit.attackCooldownTicks == 0 || isActiveTrigger

            if (!shouldAttack) {
                units[i] = unit
                continue
            }

            val nextAttackCount = unit.attackCount + 1
            var multiplier = if (isActiveTrigger) {
                def?.activeAbility?.powerMultiplier ?: 1.65f
            } else {
                1.0f
            }

            var isCrit = isActiveTrigger
            if (!isActiveTrigger &&
                (unit.defId == "shirakami_fubuki" || unit.defId == "koganei_niko") &&
                nextAttackCount % 4 == 0
            ) {
                multiplier = 1.45f
                isCrit = true
            } else if (!isCrit && hasBaelzDice && random.nextFloat() < 0.15f) {
                multiplier *= 1.60f
                isCrit = true
            }

            val startX = unit.col + 0.5f
            val startY = unit.row + 0.5f
            val targetX = target.xPosition
            val targetY = target.laneRow + 0.5f

            if (unit.range <= 2.4f) {
                slashEffects.add(
                    SlashEffect(
                        id = "slash_${nextFxCounter++}",
                        x = targetX,
                        y = targetY,
                        radius = if (unit.defId == "mori_calliope") 0.85f else 0.55f,
                        colorHex = unit.portraitStyle.accentHex
                    )
                )
            } else {
                projectiles.add(
                    ProjectileInstance(
                        id = "proj_${nextFxCounter++}",
                        startX = startX,
                        startY = startY,
                        targetX = targetX,
                        targetY = targetY,
                        progress = 0.25f,
                        colorHex = unit.portraitStyle.accentHex,
                        isCrit = isCrit
                    )
                )
            }

            val rawDamage = (unit.effectiveAtk * multiplier).roundToInt()
            val ignoreArmor = unit.defId in setOf("anya_melfissa", "amane_kanata", "kurokami_fubuki")
            val hitResult = applyDamageToEnemy(
                tick = tick,
                enemyId = target.instanceId,
                rawDamage = rawDamage,
                ignoreArmor = ignoreArmor,
                isCrit = isCrit,
                hasMarineCompass = hasMarineCompass,
                enemies = enemies,
                damageNumbers = damageNumbers
            )
            kills += hitResult.killed
            soulsGained += hitResult.souls
            if (hitResult.killed > 0 && unit.defId == "houshou_marine") {
                soulsGained += hitResult.killed
            }

            val isSplashUnit = unit.defId in setOf(
                "mori_calliope", "usada_pekora", "shirogane_noel", "houshou_marine",
                "takanashi_kiara", "tsukumo_sana", "shishiro_botan", "kobo_kanaeru",
                "kaela_kovalskia", "elizabeth_bloodflame", "haachama_god", "achichi_mela"
            )
            if (isSplashUnit || isActiveTrigger) {
                val baseSplash = if (isActiveTrigger) 0.65f else 0.45f
                val splashRatio = if (hasPekoCarrot) baseSplash + 0.25f else baseSplash
                val splashRadius = 1.25f
                val nearbyIds = enemies
                    .filter { it.instanceId != target.instanceId }
                    .filter { hypot(it.xPosition - targetX, (it.laneRow + 0.5f) - targetY) <= splashRadius }
                    .map { it.instanceId }
                for (nid in nearbyIds) {
                    val splashRes = applyDamageToEnemy(
                        tick = tick,
                        enemyId = nid,
                        rawDamage = (rawDamage * splashRatio).roundToInt(),
                        ignoreArmor = ignoreArmor,
                        isCrit = false,
                        hasMarineCompass = hasMarineCompass,
                        enemies = enemies,
                        damageNumbers = damageNumbers
                    )
                    kills += splashRes.killed
                    soulsGained += splashRes.souls
                }
            }

            if (isActiveTrigger && def != null) {
                if (def.summonRule.enabled) {
                    interactionQueue.enqueue(
                        InteractionEvent.SummonToken(
                            summonerId = unit.instanceId,
                            summonerBranch = unit.branch,
                            summonerGeneration = unit.generation,
                            summonRule = def.summonRule,
                            preferredCoord = GridCoord(unit.col, unit.row),
                            depth = 0
                        )
                    )
                }

                if (unit.defId in setOf("tokino_sora", "yuzuki_choco", "ceres_fauna", "harusaki_nodoka", "kikirara_vivi") &&
                    units.isNotEmpty()
                ) {
                    val lowestIdx = units.indices.minByOrNull { units[it].hp.toFloat() / units[it].maxHp }
                    if (lowestIdx != null) {
                        val ally = units[lowestIdx]
                        val healAmount = 22
                        units[lowestIdx] = ally.copy(hp = (ally.hp + healAmount).coerceAtMost(ally.maxHp))
                        damageNumbers.add(
                            DamageNumber(
                                id = "heal_${nextFxCounter++}",
                                x = ally.col + 0.5f,
                                y = ally.row + 0.25f,
                                amount = healAmount,
                                isHeal = true
                            )
                        )
                    }
                }
            }

            val resetBasic = (20f / unit.effectiveAttackSpeed).roundToInt().coerceAtLeast(4)
            units[i] = unit.copy(
                attackCooldownTicks = if (!isActiveTrigger) resetBasic else unit.attackCooldownTicks,
                activeCooldownTicks = if (isActiveTrigger) unit.activeMaxCooldownTicks else unit.activeCooldownTicks,
                attackCount = nextAttackCount,
                kills = unit.kills + hitResult.killed,
                lastAttackTick = tick
            )
        }

        return CombatStepResult(
            killsThisTick = kills,
            soulsGained = soulsGained,
            rushiaBonusStacksGained = kills,
            activeSynergies = synergyBonuses.activeSynergies
        )
    }

    private data class HitOutcome(val killed: Int, val souls: Int)

    private fun applyDamageToEnemy(
        tick: Long,
        enemyId: String,
        rawDamage: Int,
        ignoreArmor: Boolean,
        isCrit: Boolean,
        hasMarineCompass: Boolean,
        enemies: MutableList<EnemyInstance>,
        damageNumbers: MutableList<DamageNumber>
    ): HitOutcome {
        val idx = enemies.indexOfFirst { it.instanceId == enemyId }
        if (idx < 0) return HitOutcome(0, 0)

        val enemy = enemies[idx]
        val effectiveArmor = if (ignoreArmor) 0 else enemy.armor
        var finalDmg = (rawDamage - effectiveArmor).coerceAtLeast(1)

        // Digital Phantom phasing damage reduction
        if (enemy.phaseShimmerTicks > 0) {
            finalDmg = (finalDmg * 0.65f).roundToInt().coerceAtLeast(1)
        }

        // Shield absorption before HP
        val shieldAbsorbed = minOf(enemy.shield, finalDmg)
        val newShield = enemy.shield - shieldAbsorbed
        val hpDamage = finalDmg - shieldAbsorbed
        val remainingHp = enemy.hp - hpDamage

        damageNumbers.add(
            DamageNumber(
                id = "dmg_${nextFxCounter++}",
                x = enemy.xPosition,
                y = enemy.laneRow + 0.35f,
                amount = finalDmg,
                isCrit = isCrit
            )
        )

        return if (remainingHp <= 0) {
            enemies.removeAt(idx)
            val soulDrop = enemy.rewardSouls + if (hasMarineCompass) 2 else 0
            HitOutcome(killed = 1, souls = soulDrop)
        } else {
            enemies[idx] = enemy.copy(
                shield = newShield,
                hp = remainingHp,
                lastHitTick = tick
            )
            HitOutcome(killed = 0, souls = 0)
        }
    }

    private fun selectTarget(
        unit: UnitInstance,
        candidates: List<EnemyInstance>,
        battlefield: Battlefield
    ): EnemyInstance? {
        if (candidates.isEmpty()) return null
        return when (unit.targetingRule) {
            TargetingRule.NEAREST -> candidates.minByOrNull {
                battlefield.distanceBetweenUnitAndPoint(unit.col, unit.row, it.xPosition, it.laneRow + 0.5f)
            }
            TargetingRule.LOWEST_HP -> candidates.minByOrNull { it.hp }
            TargetingRule.HIGHEST_HP -> candidates.maxByOrNull { it.hp }
            TargetingRule.FRONTLINE_FIRST -> candidates.minByOrNull { it.xPosition }
            TargetingRule.BACKLINE_FIRST -> candidates.maxByOrNull { it.xPosition }
            TargetingRule.LANE_PRIORITY -> candidates
                .sortedWith(
                    compareBy<EnemyInstance> { if (it.laneRow == unit.row) 0 else 1 }
                        .thenBy { it.xPosition }
                )
                .firstOrNull()
            TargetingRule.RANDOM -> candidates[random.nextInt(candidates.size)]
        }
    }

    private fun updateEffects(
        projectiles: MutableList<ProjectileInstance>,
        slashEffects: MutableList<SlashEffect>,
        damageNumbers: MutableList<DamageNumber>
    ) {
        val projIt = projectiles.listIterator()
        while (projIt.hasNext()) {
            val p = projIt.next()
            val nextProgress = p.progress + 0.34f
            if (nextProgress >= 1f) {
                projIt.remove()
            } else {
                projIt.set(p.copy(progress = nextProgress))
            }
        }

        val slashIt = slashEffects.listIterator()
        while (slashIt.hasNext()) {
            val s = slashIt.next()
            val nextAge = s.ageTicks + 1
            if (nextAge >= s.maxAgeTicks) {
                slashIt.remove()
            } else {
                slashIt.set(s.copy(ageTicks = nextAge))
            }
        }

        val dmgIt = damageNumbers.listIterator()
        while (dmgIt.hasNext()) {
            val d = dmgIt.next()
            val nextAge = d.ageTicks + 1
            if (nextAge >= 14) {
                dmgIt.remove()
            } else {
                dmgIt.set(d.copy(ageTicks = nextAge, y = d.y - 0.025f))
            }
        }
    }
}
