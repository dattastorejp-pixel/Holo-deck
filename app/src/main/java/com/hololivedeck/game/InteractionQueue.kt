package com.hololivedeck.game

import com.hololivedeck.data.models.Branch
import com.hololivedeck.data.models.PortraitStyle
import com.hololivedeck.data.models.Rarity
import com.hololivedeck.data.models.SummonRule
import com.hololivedeck.data.models.TargetingRule
import com.hololivedeck.data.models.TileType
import kotlin.math.hypot
import kotlin.math.roundToInt

sealed interface InteractionEvent {
    val depth: Int
    val dedupKey: String

    data class Devour(
        val predatorId: String,
        val victimId: String,
        val inheritRatio: Float,
        override val depth: Int = 0
    ) : InteractionEvent {
        override val dedupKey: String = "DEVOUR:$predatorId:$victimId"
    }

    data class ConsumeFlesh(
        val predatorId: String,
        val col: Int,
        val row: Int,
        override val depth: Int = 0
    ) : InteractionEvent {
        override val dedupKey: String = "FLESH:$predatorId:$col:$row"
    }

    data class AbsorbStat(
        val predatorId: String,
        val atkGain: Int,
        val hpGain: Int,
        val sourceKey: String,
        val fxX: Float,
        val fxY: Float,
        override val depth: Int = 0
    ) : InteractionEvent {
        override val dedupKey: String = "ABSORB:$predatorId:$sourceKey"
    }

    data class Sacrifice(
        val sourceId: String,
        val targetId: String,
        val burstMultiplier: Float,
        val grantSouls: Int,
        override val depth: Int = 0
    ) : InteractionEvent {
        override val dedupKey: String = "SACRIFICE:$sourceId:$targetId"
    }

    data class SummonToken(
        val summonerId: String,
        val summonerBranch: Branch,
        val summonerGeneration: String,
        val summonRule: SummonRule,
        val preferredCoord: GridCoord?,
        override val depth: Int = 0
    ) : InteractionEvent {
        override val dedupKey: String = "SUMMON:$summonerId:${summonRule.tokenName}"
    }

    data class ReviveUnit(
        val unitSnapshot: UnitInstance,
        val restoreHpRatio: Float,
        override val depth: Int = 0
    ) : InteractionEvent {
        override val dedupKey: String = "REVIVE:${unitSnapshot.instanceId}"
    }

    data class StatInheritance(
        val fallenUnit: UnitInstance,
        val ratio: Float,
        override val depth: Int = 0
    ) : InteractionEvent {
        override val dedupKey: String = "INHERIT:${fallenUnit.instanceId}"
    }

    data class EvolveUnit(
        val unitId: String,
        val evolvedTitle: String,
        val atkMultiplier: Float,
        val hpMultiplier: Float,
        val rangeBonus: Float,
        override val depth: Int = 0
    ) : InteractionEvent {
        override val dedupKey: String = "EVOLVE:$unitId"
    }
}

data class InteractionProcessResult(
    val eventsProcessed: Int,
    val soulsGained: Int,
    val bannerMessage: String?
)

class InteractionQueue {

    companion object {
        const val MAX_EVENTS_PER_TICK = 32
        const val MAX_CHAIN_DEPTH = 6
    }

    private val queue = ArrayDeque<InteractionEvent>()
    private val processedKeysThisTick = HashSet<String>()
    private val removedIdsThisRound = HashSet<String>()
    private val revivedIdsThisRound = HashSet<String>()
    private val evolvedIds = HashSet<String>()

    private var tokenCounter = 1
    private var fxCounter = 1

    fun resetAll() {
        queue.clear()
        processedKeysThisTick.clear()
        removedIdsThisRound.clear()
        revivedIdsThisRound.clear()
        evolvedIds.clear()
        tokenCounter = 1
        fxCounter = 1
    }

    fun resetForNewRound() {
        removedIdsThisRound.clear()
        revivedIdsThisRound.clear()
    }

    fun enqueue(event: InteractionEvent) {
        if (event.depth > MAX_CHAIN_DEPTH) return
        if (event.dedupKey in processedKeysThisTick) return
        queue.addLast(event)
    }

    fun processQueue(
        tick: Long,
        battlefield: Battlefield,
        units: MutableList<UnitInstance>,
        enemies: MutableList<EnemyInstance>,
        slashEffects: MutableList<SlashEffect>,
        damageNumbers: MutableList<DamageNumber>
    ): InteractionProcessResult {
        processedKeysThisTick.clear()

        var processed = 0
        var totalSoulsGained = 0
        var latestBanner: String? = null

        while (queue.isNotEmpty() && processed < MAX_EVENTS_PER_TICK) {
            val event = queue.removeFirst()
            if (event.depth > MAX_CHAIN_DEPTH) continue
            if (!processedKeysThisTick.add(event.dedupKey)) continue

            processed++
            when (event) {
                is InteractionEvent.Devour -> {
                    val outcome = handleDevour(event, battlefield, units, slashEffects, damageNumbers)
                    if (outcome != null) latestBanner = outcome
                }
                is InteractionEvent.ConsumeFlesh -> {
                    val outcome = handleConsumeFlesh(event, battlefield, units, slashEffects, damageNumbers)
                    if (outcome != null) latestBanner = outcome
                }
                is InteractionEvent.AbsorbStat -> {
                    val outcome = handleAbsorbStat(event, units, slashEffects, damageNumbers)
                    if (outcome != null) latestBanner = outcome
                }
                is InteractionEvent.Sacrifice -> {
                    val (souls, banner) = handleSacrifice(
                        event,
                        battlefield,
                        units,
                        enemies,
                        slashEffects,
                        damageNumbers,
                        tick
                    )
                    totalSoulsGained += souls
                    if (banner != null) latestBanner = banner
                }
                is InteractionEvent.SummonToken -> {
                    val banner = handleSummonToken(event, battlefield, units)
                    if (banner != null) latestBanner = banner
                }
                is InteractionEvent.ReviveUnit -> {
                    val banner = handleRevive(event, battlefield, units, damageNumbers)
                    if (banner != null) latestBanner = banner
                }
                is InteractionEvent.StatInheritance -> {
                    val banner = handleInheritance(event, units, damageNumbers)
                    if (banner != null) latestBanner = banner
                }
                is InteractionEvent.EvolveUnit -> {
                    val banner = handleEvolution(event, units, slashEffects)
                    if (banner != null) latestBanner = banner
                }
            }
        }

        if (queue.size > MAX_EVENTS_PER_TICK) {
            queue.clear()
        }

        return InteractionProcessResult(
            eventsProcessed = processed,
            soulsGained = totalSoulsGained,
            bannerMessage = latestBanner
        )
    }

    private fun handleDevour(
        event: InteractionEvent.Devour,
        battlefield: Battlefield,
        units: MutableList<UnitInstance>,
        slashEffects: MutableList<SlashEffect>,
        damageNumbers: MutableList<DamageNumber>
    ): String? {
        if (event.predatorId == event.victimId) return null
        if (event.victimId in removedIdsThisRound) return null

        val predatorIdx = units.indexOfFirst { it.instanceId == event.predatorId }
        val victimIdx = units.indexOfFirst { it.instanceId == event.victimId }
        if (predatorIdx < 0 || victimIdx < 0) return null

        val victim = units[victimIdx]
        val victimCell = battlefield.getCell(victim.col, victim.row)
        if (victimCell?.isPositionLocked == true) return null

        removedIdsThisRound.add(victim.instanceId)
        battlefield.setOccupant(victim.col, victim.row, null)
        units.removeAt(victimIdx)

        val updatedPredIdx = units.indexOfFirst { it.instanceId == event.predatorId }
        if (updatedPredIdx < 0) return null
        val predator = units[updatedPredIdx]

        val gainedHp = (victim.maxHp * event.inheritRatio).roundToInt().coerceAtLeast(10)
        val gainedAtk = (victim.effectiveAtk * event.inheritRatio).roundToInt().coerceAtLeast(3)

        units[updatedPredIdx] = predator.copy(
            maxHp = predator.maxHp + gainedHp,
            hp = (predator.hp + gainedHp).coerceAtMost(predator.maxHp + gainedHp),
            baseAtk = predator.baseAtk + gainedAtk,
            effectiveAtk = predator.effectiveAtk + gainedAtk,
            inheritedHpBonus = predator.inheritedHpBonus + gainedHp,
            inheritedAtkBonus = predator.inheritedAtkBonus + gainedAtk,
            gluttonyStacks = predator.gluttonyStacks + 1
        )

        slashEffects.add(
            SlashEffect(
                id = "devour_${fxCounter++}",
                x = victim.col + 0.5f,
                y = victim.row + 0.5f,
                radius = 0.72f,
                colorHex = 0xFFFF4D8D,
                maxAgeTicks = 12
            )
        )
        damageNumbers.add(
            DamageNumber(
                id = "devour_atk_${fxCounter++}",
                x = predator.col + 0.5f,
                y = predator.row + 0.22f,
                amount = gainedAtk,
                isStatGain = true,
                labelOverride = "+$gainedAtk ATK"
            )
        )

        if (victim.isAlumna) {
            enqueue(
                InteractionEvent.StatInheritance(
                    fallenUnit = victim,
                    ratio = 0.20f,
                    depth = event.depth + 1
                )
            )
        }

        return "${predator.name} devoured ${victim.name} (+$gainedAtk ATK, +$gainedHp HP)!"
    }

    private fun handleConsumeFlesh(
        event: InteractionEvent.ConsumeFlesh,
        battlefield: Battlefield,
        units: MutableList<UnitInstance>,
        slashEffects: MutableList<SlashEffect>,
        damageNumbers: MutableList<DamageNumber>
    ): String? {
        val predIdx = units.indexOfFirst { it.instanceId == event.predatorId }
        if (predIdx < 0) return null

        val fleshAtk = battlefield.consumeFlesh(event.col, event.row)
        if (fleshAtk <= 0) return null

        val predator = units[predIdx]
        val gainedHp = fleshAtk * 2
        val nextMaxHp = predator.maxHp + gainedHp
        val nextStacks = predator.gluttonyStacks + 1

        units[predIdx] = predator.copy(
            maxHp = nextMaxHp,
            hp = (predator.hp + gainedHp).coerceAtMost(nextMaxHp),
            baseAtk = predator.baseAtk + fleshAtk,
            effectiveAtk = predator.effectiveAtk + fleshAtk,
            inheritedAtkBonus = predator.inheritedAtkBonus + fleshAtk,
            inheritedHpBonus = predator.inheritedHpBonus + gainedHp,
            gluttonyStacks = nextStacks
        )

        // Red consumption pulse on both the Flesh tile and the predator tile
        slashEffects.add(
            SlashEffect(
                id = "flesh_eat_${fxCounter++}",
                x = event.col + 0.5f,
                y = event.row + 0.5f,
                radius = 0.75f,
                colorHex = 0xFFF43F5E,
                maxAgeTicks = 12
            )
        )
        if (event.col != predator.col || event.row != predator.row) {
            slashEffects.add(
                SlashEffect(
                    id = "flesh_pred_${fxCounter++}",
                    x = predator.col + 0.5f,
                    y = predator.row + 0.5f,
                    radius = 0.62f,
                    colorHex = 0xFFFFD166,
                    maxAgeTicks = 10
                )
            )
        }
        damageNumbers.add(
            DamageNumber(
                id = "flesh_popup_${fxCounter++}",
                x = predator.col + 0.5f,
                y = predator.row + 0.22f,
                amount = fleshAtk,
                isStatGain = true,
                labelOverride = "+$fleshAtk ATK"
            )
        )

        // Follow-up FIFO chain: every 3rd Gluttony feast shares +3 ATK / heal pulse with adjacent allies
        if (nextStacks % 3 == 0) {
            val adjIds = battlefield.getAdjacentCells(predator.col, predator.row)
                .mapNotNull { it.occupantId }
                .toSet()
            for (i in units.indices) {
                if (units[i].instanceId in adjIds) {
                    val ally = units[i]
                    units[i] = ally.copy(
                        hp = (ally.hp + 20).coerceAtMost(ally.maxHp),
                        baseAtk = ally.baseAtk + 3,
                        effectiveAtk = ally.effectiveAtk + 3,
                        inheritedAtkBonus = ally.inheritedAtkBonus + 3
                    )
                    damageNumbers.add(
                        DamageNumber(
                            id = "feast_share_${fxCounter++}",
                            x = ally.col + 0.5f,
                            y = ally.row + 0.25f,
                            amount = 3,
                            isStatGain = true,
                            labelOverride = "+3 ATK"
                        )
                    )
                }
            }
        }

        return "${predator.name} consumed Flesh (+$fleshAtk ATK, +$gainedHp HP)!"
    }

    private fun handleAbsorbStat(
        event: InteractionEvent.AbsorbStat,
        units: MutableList<UnitInstance>,
        slashEffects: MutableList<SlashEffect>,
        damageNumbers: MutableList<DamageNumber>
    ): String? {
        val predIdx = units.indexOfFirst { it.instanceId == event.predatorId }
        if (predIdx < 0 || (event.atkGain <= 0 && event.hpGain <= 0)) return null

        val predator = units[predIdx]
        val nextMaxHp = predator.maxHp + event.hpGain
        units[predIdx] = predator.copy(
            maxHp = nextMaxHp,
            hp = (predator.hp + event.hpGain).coerceAtMost(nextMaxHp),
            baseAtk = predator.baseAtk + event.atkGain,
            effectiveAtk = predator.effectiveAtk + event.atkGain,
            inheritedAtkBonus = predator.inheritedAtkBonus + event.atkGain,
            inheritedHpBonus = predator.inheritedHpBonus + event.hpGain,
            gluttonyStacks = predator.gluttonyStacks + 1
        )

        slashEffects.add(
            SlashEffect(
                id = "abs_${fxCounter++}",
                x = event.fxX,
                y = event.fxY,
                radius = 0.55f,
                colorHex = 0xFFFFD166,
                maxAgeTicks = 10
            )
        )
        damageNumbers.add(
            DamageNumber(
                id = "abs_num_${fxCounter++}",
                x = predator.col + 0.5f,
                y = predator.row + 0.22f,
                amount = event.atkGain,
                isStatGain = true,
                labelOverride = "+${event.atkGain} ATK"
            )
        )
        return "${predator.name} [Gluttony] absorbed +${event.atkGain} ATK!"
    }

    private fun handleSacrifice(
        event: InteractionEvent.Sacrifice,
        battlefield: Battlefield,
        units: MutableList<UnitInstance>,
        enemies: MutableList<EnemyInstance>,
        slashEffects: MutableList<SlashEffect>,
        damageNumbers: MutableList<DamageNumber>,
        tick: Long
    ): Pair<Int, String?> {
        if (event.targetId in removedIdsThisRound) return 0 to null
        val targetIdx = units.indexOfFirst { it.instanceId == event.targetId }
        if (targetIdx < 0) return 0 to null

        val sacrificed = units[targetIdx]
        val cell = battlefield.getCell(sacrificed.col, sacrificed.row)
        if (cell?.isPositionLocked == true && event.sourceId != event.targetId) {
            return 0 to null
        }

        removedIdsThisRound.add(sacrificed.instanceId)
        battlefield.setOccupant(sacrificed.col, sacrificed.row, null)
        units.removeAt(targetIdx)

        val sx = sacrificed.col + 0.5f
        val sy = sacrificed.row + 0.5f
        val burstDmg = (sacrificed.effectiveAtk * event.burstMultiplier).roundToInt().coerceAtLeast(18)

        slashEffects.add(
            SlashEffect(
                id = "sac_${fxCounter++}",
                x = sx,
                y = sy,
                radius = 1.65f,
                colorHex = 0xFFFF4D8D
            )
        )

        val enemyIt = enemies.listIterator()
        var killsFromBurst = 0
        while (enemyIt.hasNext()) {
            val e = enemyIt.next()
            if (hypot(e.xPosition - sx, (e.laneRow + 0.5f) - sy) <= 2.4f) {
                val dmg = (burstDmg - e.armor).coerceAtLeast(1)
                damageNumbers.add(
                    DamageNumber(
                        id = "sac_dmg_${fxCounter++}",
                        x = e.xPosition,
                        y = e.laneRow + 0.35f,
                        amount = dmg,
                        isCrit = true
                    )
                )
                val rem = e.hp - dmg
                if (rem <= 0) {
                    killsFromBurst++
                    enemyIt.remove()
                } else {
                    enemyIt.set(e.copy(hp = rem, lastHitTick = tick))
                }
            }
        }

        val srcIdx = units.indexOfFirst { it.instanceId == event.sourceId }
        if (srcIdx >= 0) {
            val src = units[srcIdx]
            val atkGain = (sacrificed.effectiveAtk * 0.25f).roundToInt().coerceAtLeast(3)
            units[srcIdx] = src.copy(
                baseAtk = src.baseAtk + atkGain,
                effectiveAtk = src.effectiveAtk + atkGain,
                inheritedAtkBonus = src.inheritedAtkBonus + atkGain,
                kills = src.kills + killsFromBurst
            )
        }

        // Leave a small Flesh remnant on the sacrificed tile for follow-up Gluttony consumption
        battlefield.placeFlesh(sacrificed.col, sacrificed.row, 6)

        if (sacrificed.isAlumna) {
            enqueue(
                InteractionEvent.StatInheritance(
                    fallenUnit = sacrificed,
                    ratio = 0.22f,
                    depth = event.depth + 1
                )
            )
        }

        return event.grantSouls to "${sacrificed.name} sacrificed for $burstDmg AoE burst (+${event.grantSouls} Souls)!"
    }

    private fun handleSummonToken(
        event: InteractionEvent.SummonToken,
        battlefield: Battlefield,
        units: MutableList<UnitInstance>
    ): String? {
        val rule = event.summonRule
        if (!rule.enabled || rule.tokenName.isBlank()) return null
        if (units.count { it.isToken } >= 5) return null

        val targetCell = if (event.preferredCoord != null) {
            val adj = battlefield.getAdjacentCells(event.preferredCoord.col, event.preferredCoord.row)
                .firstOrNull {
                    it.occupantId == null &&
                        it.tileType != TileType.LOCKED &&
                        it.tileType != TileType.DESTROYED
                }
            adj ?: battlefield.getEligibleEmptyCells().firstOrNull()
        } else {
            battlefield.getEligibleEmptyCells().firstOrNull()
        } ?: return null

        val tokenId = "token_${tokenCounter++}"
        val tokenUnit = UnitInstance(
            instanceId = tokenId,
            defId = "token_${rule.tokenName.lowercase().replace(" ", "_")}",
            name = rule.tokenName,
            title = "Mascot Token",
            branch = event.summonerBranch,
            generation = event.summonerGeneration,
            isAlumna = false,
            rarity = Rarity.COMMON,
            col = targetCell.col,
            row = targetCell.row,
            hp = rule.tokenHp,
            maxHp = rule.tokenHp,
            baseAtk = rule.tokenAtk,
            effectiveAtk = rule.tokenAtk,
            baseAttackSpeed = 1.20f,
            effectiveAttackSpeed = 1.20f,
            range = 2.4f,
            targetingRule = TargetingRule.NEAREST,
            synergyTags = listOf("Mascot", event.summonerGeneration),
            passiveName = "Mascot Cheer",
            passiveDescription = "Swarm token ready to fight, devour, or sacrifice.",
            activeName = "Cheer Tackle",
            activeDescription = "Deals basic attack damage.",
            attackCooldownTicks = 10,
            activeCooldownTicks = 120,
            activeMaxCooldownTicks = 120,
            portraitStyle = PortraitStyle(
                primaryHex = rule.tokenColorHex,
                secondaryHex = 0xFF1E293B,
                accentHex = 0xFFFFD166,
                emblem = rule.tokenEmblem
            ),
            isToken = true
        )

        battlefield.setOccupant(targetCell.col, targetCell.row, tokenUnit.instanceId)
        units.add(tokenUnit)
        return "Summoned ${rule.tokenName} at (${targetCell.col + 1}, ${targetCell.row + 1})!"
    }

    private fun handleRevive(
        event: InteractionEvent.ReviveUnit,
        battlefield: Battlefield,
        units: MutableList<UnitInstance>,
        damageNumbers: MutableList<DamageNumber>
    ): String? {
        val snap = event.unitSnapshot
        if (snap.hasRevivedThisRound || snap.instanceId in revivedIdsThisRound) return null
        if (units.any { it.instanceId == snap.instanceId }) return null

        val preferred = battlefield.getCell(snap.col, snap.row)
        val spawnCell = if (preferred != null &&
            preferred.occupantId == null &&
            preferred.tileType != TileType.DESTROYED &&
            preferred.tileType != TileType.LOCKED
        ) {
            preferred
        } else {
            battlefield.getEligibleEmptyCells().firstOrNull()
        } ?: return null

        revivedIdsThisRound.add(snap.instanceId)
        removedIdsThisRound.remove(snap.instanceId)

        val restoredHp = (snap.maxHp * event.restoreHpRatio).roundToInt().coerceAtLeast(25)
        val revived = snap.copy(
            col = spawnCell.col,
            row = spawnCell.row,
            hp = restoredHp,
            hasRevivedThisRound = true,
            attackCooldownTicks = 8
        )
        battlefield.setOccupant(spawnCell.col, spawnCell.row, revived.instanceId)
        units.add(revived)

        damageNumbers.add(
            DamageNumber(
                id = "rev_${fxCounter++}",
                x = spawnCell.col + 0.5f,
                y = spawnCell.row + 0.25f,
                amount = restoredHp,
                isHeal = true
            )
        )

        return "${snap.name} revived with $restoredHp HP!"
    }

    private fun handleInheritance(
        event: InteractionEvent.StatInheritance,
        units: MutableList<UnitInstance>,
        damageNumbers: MutableList<DamageNumber>
    ): String? {
        if (units.isEmpty()) return null
        val atkTransfer = (event.fallenUnit.effectiveAtk * event.ratio).roundToInt().coerceAtLeast(2)
        val hpTransfer = (event.fallenUnit.maxHp * event.ratio * 0.5f).roundToInt().coerceAtLeast(8)

        var recipients = 0
        for (i in units.indices) {
            val ally = units[i]
            val sharesTag = ally.generation == event.fallenUnit.generation || ally.isAlumna
            if (sharesTag) {
                recipients++
                val nextMaxHp = ally.maxHp + hpTransfer
                units[i] = ally.copy(
                    maxHp = nextMaxHp,
                    hp = (ally.hp + hpTransfer).coerceAtMost(nextMaxHp),
                    baseAtk = ally.baseAtk + atkTransfer,
                    effectiveAtk = ally.effectiveAtk + atkTransfer,
                    inheritedAtkBonus = ally.inheritedAtkBonus + atkTransfer,
                    inheritedHpBonus = ally.inheritedHpBonus + hpTransfer
                )
                damageNumbers.add(
                    DamageNumber(
                        id = "inh_${fxCounter++}",
                        x = ally.col + 0.5f,
                        y = ally.row + 0.25f,
                        amount = atkTransfer,
                        isStatGain = true,
                        labelOverride = "+$atkTransfer ATK"
                    )
                )
            }
        }
        return if (recipients > 0) {
            "Eternal Legend ${event.fallenUnit.name} passed +$atkTransfer ATK to $recipients allies!"
        } else {
            null
        }
    }

    private fun handleEvolution(
        event: InteractionEvent.EvolveUnit,
        units: MutableList<UnitInstance>,
        slashEffects: MutableList<SlashEffect>
    ): String? {
        if (event.unitId in evolvedIds) return null
        val idx = units.indexOfFirst { it.instanceId == event.unitId }
        if (idx < 0) return null

        val unit = units[idx]
        if (unit.isEvolved) return null
        evolvedIds.add(unit.instanceId)

        val newMaxHp = (unit.maxHp * event.hpMultiplier).roundToInt()
        val newBaseAtk = (unit.baseAtk * event.atkMultiplier).roundToInt()
        val evolved = unit.copy(
            title = event.evolvedTitle,
            maxHp = newMaxHp,
            hp = newMaxHp,
            baseAtk = newBaseAtk,
            effectiveAtk = newBaseAtk,
            range = unit.range + event.rangeBonus,
            isEvolved = true
        )
        units[idx] = evolved

        slashEffects.add(
            SlashEffect(
                id = "evo_${fxCounter++}",
                x = evolved.col + 0.5f,
                y = evolved.row + 0.5f,
                radius = 1.0f,
                colorHex = 0xFFFFD166
            )
        )

        return "${evolved.name} evolved into ${event.evolvedTitle}!"
    }
}
