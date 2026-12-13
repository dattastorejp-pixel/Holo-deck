package com.hololivedeck.game

import com.hololivedeck.data.catalog.TalentCatalog
import com.hololivedeck.data.models.CharacterDef
import com.hololivedeck.data.models.PlacementPreference
import com.hololivedeck.data.models.TileType
import kotlin.random.Random

sealed class PlacementOutcome {
    data class Deployed(val unit: UnitInstance, val banner: String) : PlacementOutcome()
    data class UpgradedExisting(val unit: UnitInstance, val banner: String) : PlacementOutcome()
    data class ConvertedToSouls(val soulsGained: Int, val banner: String) : PlacementOutcome()
    data object NoCardAvailable : PlacementOutcome()
}

class PlacementManager(
    private val random: Random
) {
    private var nextUnitCounter = 1
    private var metaAtkBonus: Float = 0f
    private var metaHpBonus: Float = 0f
    private var metaAspdBonus: Float = 0f
    private var talentPermanentLevels: Map<String, Int> = emptyMap()

    fun configureMetaBonuses(
        atkBonus: Float,
        hpBonus: Float,
        aspdBonus: Float,
        talentLevels: Map<String, Int>
    ) {
        metaAtkBonus = atkBonus
        metaHpBonus = hpBonus
        metaAspdBonus = aspdBonus
        talentPermanentLevels = talentLevels
    }

    fun deployNextCard(
        deckManager: DeckManager,
        battlefield: Battlefield,
        units: MutableList<UnitInstance>,
        interactionQueue: InteractionQueue? = null
    ): PlacementOutcome {
        val cardId = deckManager.drawNextCardId() ?: return PlacementOutcome.NoCardAvailable
        val def = TalentCatalog.getCharacter(cardId) ?: return PlacementOutcome.NoCardAvailable

        val eligibleCells = battlefield.getEligibleEmptyCells()
        if (eligibleCells.isEmpty()) {
            val existingIdx = units.indexOfFirst { it.defId == def.id }
            return if (existingIdx >= 0) {
                val existing = units[existingIdx]
                val nextLevel = existing.level + 1
                val scaledMaxHp = (def.baseHp * (1f + def.upgradeScaling.hpPerLevel * (nextLevel - 1)) * (1f + metaHpBonus)).toInt() +
                    existing.inheritedHpBonus
                val scaledAtk = (def.baseAtk * (1f + def.upgradeScaling.atkPerLevel * (nextLevel - 1)) * (1f + metaAtkBonus)).toInt() +
                    existing.inheritedAtkBonus
                val scaledAspd = def.attackSpeed * (1f + def.upgradeScaling.aspdPerLevel * (nextLevel - 1)) * (1f + metaAspdBonus)
                val upgraded = existing.copy(
                    level = nextLevel,
                    maxHp = scaledMaxHp,
                    hp = (existing.hp + (scaledMaxHp - existing.maxHp) + 30).coerceAtMost(scaledMaxHp),
                    baseAtk = scaledAtk,
                    effectiveAtk = scaledAtk,
                    baseAttackSpeed = scaledAspd,
                    effectiveAttackSpeed = scaledAspd
                )
                units[existingIdx] = upgraded
                deckManager.discard(cardId)
                PlacementOutcome.UpgradedExisting(
                    unit = upgraded,
                    banner = "${def.name} leveled up to Lv.$nextLevel!"
                )
            } else {
                deckManager.discard(cardId)
                PlacementOutcome.ConvertedToSouls(
                    soulsGained = 6,
                    banner = "Stage full! ${def.name} converted into +6 Souls."
                )
            }
        }

        val chosenCell = selectBestCell(def, eligibleCells, battlefield)
        val newUnit = createUnitInstance(def, chosenCell)
        battlefield.setOccupant(chosenCell.col, chosenCell.row, newUnit.instanceId)
        units.add(newUnit)
        deckManager.discard(cardId)

        val onPlaceMessage = resolveOnPlaceAndQueue(def, newUnit, battlefield, units, interactionQueue)
        return PlacementOutcome.Deployed(
            unit = newUnit,
            banner = onPlaceMessage
        )
    }

    private fun selectBestCell(
        def: CharacterDef,
        eligibleCells: List<GridCell>,
        battlefield: Battlefield
    ): GridCell {
        val scored = eligibleCells.map { cell ->
            var score = 0f
            val cols = battlefield.cols
            val rows = battlefield.rows

            score += when (def.placementPreference) {
                PlacementPreference.CORNERS -> {
                    val isCorner = (cell.col == 0 || cell.col == cols - 1) &&
                        (cell.row == 0 || cell.row == rows - 1)
                    if (isCorner) 50f else 0f
                }
                PlacementPreference.EDGES -> {
                    val isEdge = cell.col == 0 || cell.col == cols - 1 ||
                        cell.row == 0 || cell.row == rows - 1
                    if (isEdge) 40f else 0f
                }
                PlacementPreference.CENTER -> {
                    val isCenter = cell.col in 1..(cols - 2) && cell.row in 1..(rows - 2)
                    if (isCenter) 45f else 5f
                }
                PlacementPreference.BACKLINE -> (cols - 1 - cell.col) * 18f
                PlacementPreference.FRONTLINE -> cell.col * 18f
                PlacementPreference.ANY -> 15f
            }

            score += when (cell.tileType) {
                TileType.BUFF_ATK -> 14f
                TileType.BUFF_ASPD -> 14f
                TileType.HAZARD -> -12f
                TileType.DESTROYED -> -999f
                else -> 0f
            }

            if (cell.hasFlesh) {
                score += if (def.devourRule.enabled) 34f else 18f
            }

            score += random.nextFloat() * 4f
            cell to score
        }

        return scored.maxBy { it.second }.first
    }

    private fun createUnitInstance(def: CharacterDef, cell: GridCell): UnitInstance {
        val id = "unit_${nextUnitCounter++}"
        val permLevel = (talentPermanentLevels[def.id] ?: 1).coerceAtLeast(1)
        val hpScale = (1f + def.upgradeScaling.hpPerLevel * (permLevel - 1)) * (1f + metaHpBonus)
        val atkScale = (1f + def.upgradeScaling.atkPerLevel * (permLevel - 1)) * (1f + metaAtkBonus)
        val aspdScale = (1f + def.upgradeScaling.aspdPerLevel * (permLevel - 1)) * (1f + metaAspdBonus)

        val baseHpScaled = (def.baseHp * hpScale).toInt().coerceAtLeast(1)
        val baseAtkScaled = (def.baseAtk * atkScale).toInt().coerceAtLeast(1)
        val baseAspdScaled = def.attackSpeed * aspdScale

        val tileAtkMult = if (cell.tileType == TileType.BUFF_ATK) 1.25f else 1f
        val tileAspdMult = if (cell.tileType == TileType.BUFF_ASPD) 1.25f else 1f
        val startingAtk = (baseAtkScaled * tileAtkMult).toInt()
        val startingAspd = baseAspdScaled * tileAspdMult

        return UnitInstance(
            instanceId = id,
            defId = def.id,
            name = def.name,
            title = def.title,
            branch = def.branch,
            generation = def.generation,
            isAlumna = def.isAlumna,
            rarity = def.rarity,
            col = cell.col,
            row = cell.row,
            hp = baseHpScaled,
            maxHp = baseHpScaled,
            baseAtk = baseAtkScaled,
            effectiveAtk = startingAtk,
            baseAttackSpeed = baseAspdScaled,
            effectiveAttackSpeed = startingAspd,
            range = def.range,
            targetingRule = def.targetingRule,
            synergyTags = def.synergyTags,
            passiveName = def.passiveAbility.name,
            passiveDescription = def.passiveAbility.description,
            activeName = def.activeAbility.name,
            activeDescription = def.activeAbility.description,
            attackCooldownTicks = 6,
            activeCooldownTicks = def.activeAbility.cooldownTicks,
            activeMaxCooldownTicks = def.activeAbility.cooldownTicks,
            level = permLevel,
            portraitStyle = def.portraitStyle
        )
    }

    private fun resolveOnPlaceAndQueue(
        def: CharacterDef,
        placedUnit: UnitInstance,
        battlefield: Battlefield,
        units: MutableList<UnitInstance>,
        interactionQueue: InteractionQueue?
    ): String {
        val adjacentCells = battlefield.getAdjacentCells(placedUnit.col, placedUnit.row)
        val adjacentUnitIds = adjacentCells.mapNotNull { it.occupantId }.toSet()

        // Healing on enter for support idols
        if ((placedUnit.defId == "tokino_sora" || placedUnit.defId == "yuzuki_choco") && adjacentUnitIds.isNotEmpty()) {
            for (i in units.indices) {
                if (units[i].instanceId in adjacentUnitIds) {
                    val healed = (units[i].hp + 25).coerceAtMost(units[i].maxHp)
                    units[i] = units[i].copy(hp = healed)
                }
            }
        }

        // Enqueue Summon Token on placement
        if (def.summonRule.enabled && interactionQueue != null) {
            interactionQueue.enqueue(
                InteractionEvent.SummonToken(
                    summonerId = placedUnit.instanceId,
                    summonerBranch = placedUnit.branch,
                    summonerGeneration = placedUnit.generation,
                    summonRule = def.summonRule,
                    preferredCoord = GridCoord(placedUnit.col, placedUnit.row),
                    depth = 0
                )
            )
        }

        // Always consume Flesh item if deployed directly onto a cell holding Flesh
        val selfCell = battlefield.getCell(placedUnit.col, placedUnit.row)
        if (selfCell != null && selfCell.hasFlesh && interactionQueue != null) {
            interactionQueue.enqueue(
                InteractionEvent.ConsumeFlesh(
                    predatorId = placedUnit.instanceId,
                    col = selfCell.col,
                    row = selfCell.row,
                    depth = 0
                )
            )
        }

        // Devour/Gluttony predators also immediately consume any adjacent Flesh items
        if (def.devourRule.enabled && interactionQueue != null) {
            for (adjCell in adjacentCells) {
                if (adjCell.hasFlesh) {
                    interactionQueue.enqueue(
                        InteractionEvent.ConsumeFlesh(
                            predatorId = placedUnit.instanceId,
                            col = adjCell.col,
                            row = adjCell.row,
                            depth = 0
                        )
                    )
                }
            }
        }

        // Enqueue Devour if an eligible unlocked adjacent target exists
        if (def.devourRule.enabled && interactionQueue != null && adjacentUnitIds.isNotEmpty()) {
            val victim = units.firstOrNull { candidate ->
                candidate.instanceId in adjacentUnitIds &&
                    candidate.instanceId != placedUnit.instanceId &&
                    battlefield.getCell(candidate.col, candidate.row)?.isPositionLocked != true &&
                    (def.devourRule.targetTag == null ||
                        def.devourRule.targetTag in candidate.synergyTags ||
                        candidate.isToken)
            }
            if (victim != null) {
                interactionQueue.enqueue(
                    InteractionEvent.Devour(
                        predatorId = placedUnit.instanceId,
                        victimId = victim.instanceId,
                        inheritRatio = def.devourRule.statInheritRatio,
                        depth = 0
                    )
                )
            }
        }

        // Enqueue Sacrifice if unit has sacrifice rule & an adjacent mascot/sacrifice-tag ally exists
        if (def.sacrificeRule.enabled && interactionQueue != null && adjacentUnitIds.isNotEmpty()) {
            val target = units.firstOrNull { candidate ->
                candidate.instanceId in adjacentUnitIds &&
                    (candidate.isToken || "Mascot" in candidate.synergyTags || "Sacrifice" in candidate.synergyTags)
            }
            if (target != null) {
                interactionQueue.enqueue(
                    InteractionEvent.Sacrifice(
                        sourceId = placedUnit.instanceId,
                        targetId = target.instanceId,
                        burstMultiplier = def.sacrificeRule.burstMultiplier,
                        grantSouls = def.sacrificeRule.grantSouls,
                        depth = 0
                    )
                )
            }
        }

        if (placedUnit.isAlumna) {
            return "${placedUnit.name} [Eternal Legend] deployed at (${placedUnit.col + 1}, ${placedUnit.row + 1})!"
        }
        return "${placedUnit.name} deployed at (${placedUnit.col + 1}, ${placedUnit.row + 1})."
    }
}
