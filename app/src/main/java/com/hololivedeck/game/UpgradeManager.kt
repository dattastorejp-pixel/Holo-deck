package com.hololivedeck.game

import com.hololivedeck.data.catalog.RelicCatalog
import com.hololivedeck.data.catalog.TalentCatalog
import kotlin.math.roundToInt
import kotlin.random.Random

class UpgradeManager(
    private val random: Random
) {
    fun generateBetweenWaveRewards(
        waveCleared: Int,
        battlefield: Battlefield,
        units: List<UnitInstance>,
        equippedRelicIds: List<String>
    ): List<RewardOption> {
        val options = mutableListOf<RewardOption>()

        // Slot 1: 5x4 Grid Expansion (guaranteed appearance at Wave 3 or 4 if still 4x4) OR New Talent Draft
        if (battlefield.cols < 5 && waveCleared >= 3) {
            options.add(
                RewardOption.ExpandBattlefield(
                    id = "expand_5x4",
                    title = "Expand Stage to 5×4",
                    subtitle = "Unlock a 5th frontline column (+4 cells & Buff tile).",
                    badge = "STAGE UPGRADE",
                    accentHex = 0xFF27C7FF
                )
            )
        } else {
            options.add(createRandomTalentDraftOption("draft_1"))
        }

        // Slot 2: Relic (if < 4 equipped) OR Talent Level-Up
        val availableRelics = RelicCatalog.allRelics.filter { it.id !in equippedRelicIds }
        if (equippedRelicIds.size < 4 && availableRelics.isNotEmpty()) {
            val relic = availableRelics[random.nextInt(availableRelics.size)]
            options.add(
                RewardOption.EquipRelic(
                    id = "relic_${relic.id}",
                    relicId = relic.id,
                    title = relic.name,
                    subtitle = relic.description,
                    badge = "RELIC (${relic.rarity.displayName.uppercase()})",
                    accentHex = relic.accentHex
                )
            )
        } else {
            val levelCandidate = createLevelUpOption(units)
            options.add(levelCandidate ?: createRandomTalentDraftOption("draft_2"))
        }

        // Slot 3: Alternate between Talent Level-Up, Tile Upgrade, and Bonus Souls/Heal
        val slot3Roll = (waveCleared + random.nextInt(3)) % 3
        val slot3 = when (slot3Roll) {
            0 -> createLevelUpOption(units) ?: createTileUpgradeOption()
            1 -> createTileUpgradeOption()
            else -> RewardOption.BonusSouls(
                id = "souls_cache_$waveCleared",
                amount = 24,
                healStageHp = 15,
                title = "Encore Fan Support",
                subtitle = "Gain +24 Souls and restore +15 Stage HP.",
                badge = "SUPPLY DROP",
                accentHex = 0xFFFFD166
            )
        }
        options.add(slot3)

        return options
    }

    private fun createRandomTalentDraftOption(optionId: String): RewardOption.DraftTalent {
        val candidates = TalentCatalog.allCharacters
        val picked = candidates[random.nextInt(candidates.size)]
        val legendLabel = if (picked.isAlumna) " • Eternal Legend" else ""
        return RewardOption.DraftTalent(
            id = "${optionId}_${picked.id}",
            characterId = picked.id,
            title = "Draft ${picked.name}",
            subtitle = "${picked.branch.name} (${picked.generation}$legendLabel) — ${picked.activeAbility.name}",
            badge = "NEW TALENT",
            accentHex = picked.portraitStyle.primaryHex
        )
    }

    private fun createLevelUpOption(units: List<UnitInstance>): RewardOption.LevelUpTalent? {
        val nonTokens = units.filter { !it.isToken }
        if (nonTokens.isEmpty()) return null
        val chosen = nonTokens[random.nextInt(nonTokens.size)]
        return RewardOption.LevelUpTalent(
            id = "lvl_${chosen.instanceId}",
            unitInstanceId = chosen.instanceId,
            currentLevel = chosen.level,
            title = "Promote ${chosen.name} -> Lv.${chosen.level + 1}",
            subtitle = "+18% Max HP, +16% ATK, +4% ASPD & full heal.",
            badge = "LEVEL UP",
            accentHex = 0xFF34D399
        )
    }

    private fun createTileUpgradeOption(): RewardOption.UpgradeTiles {
        return RewardOption.UpgradeTiles(
            id = "tile_upgrade_${random.nextInt(10000)}",
            title = "Stage Lighting Upgrade",
            subtitle = "Convert 2 tiles into ATK+ / SPD+ Buffs & heal +10 Stage HP.",
            badge = "TILE UPGRADE",
            accentHex = 0xFFA78BFA
        )
    }

    fun applyReward(
        option: RewardOption,
        battlefield: Battlefield,
        deckManager: DeckManager,
        units: MutableList<UnitInstance>,
        equippedRelicIds: MutableList<String>,
        currentStageHp: Int,
        maxStageHp: Int
    ): Triple<Int, Int, String> {
        var soulsGained = 0
        var nextStageHp = currentStageHp

        val banner = when (option) {
            is RewardOption.DraftTalent -> {
                deckManager.addCardToDeck(option.characterId)
                "Drafted ${option.title.removePrefix("Draft ")} into your deck!"
            }

            is RewardOption.LevelUpTalent -> {
                val idx = units.indexOfFirst { it.instanceId == option.unitInstanceId }
                if (idx >= 0) {
                    val u = units[idx]
                    val def = TalentCatalog.getCharacter(u.defId)
                    val hpMult = 1f + (def?.upgradeScaling?.hpPerLevel ?: 0.18f)
                    val atkMult = 1f + (def?.upgradeScaling?.atkPerLevel ?: 0.16f)
                    val aspdMult = 1f + (def?.upgradeScaling?.aspdPerLevel ?: 0.04f)
                    val nextMaxHp = (u.maxHp * hpMult).roundToInt()
                    val nextAtk = (u.baseAtk * atkMult).roundToInt()
                    units[idx] = u.copy(
                        level = u.level + 1,
                        maxHp = nextMaxHp,
                        hp = nextMaxHp,
                        baseAtk = nextAtk,
                        effectiveAtk = nextAtk,
                        baseAttackSpeed = u.baseAttackSpeed * aspdMult,
                        effectiveAttackSpeed = u.effectiveAttackSpeed * aspdMult
                    )
                    "${u.name} promoted to Lv.${u.level + 1}!"
                } else {
                    soulsGained = 15
                    "Target left the board — converted into +15 Souls."
                }
            }

            is RewardOption.EquipRelic -> {
                if (equippedRelicIds.size < 4 && option.relicId !in equippedRelicIds) {
                    equippedRelicIds.add(option.relicId)
                }
                "Equipped Relic: ${option.title}!"
            }

            is RewardOption.ExpandBattlefield -> {
                battlefield.expandToFiveByFour(random)
                "Stage expanded to 5×4! Frontline column unlocked!"
            }

            is RewardOption.UpgradeTiles -> {
                val changed = battlefield.upgradeStandardTiles(2, random)
                nextStageHp = (currentStageHp + 10).coerceAtMost(maxStageHp)
                "Upgraded $changed Stage tiles & restored +10 Stage HP!"
            }

            is RewardOption.BonusSouls -> {
                soulsGained = option.amount
                nextStageHp = (currentStageHp + option.healStageHp).coerceAtMost(maxStageHp)
                "Fan Support: +${option.amount} Souls & +${option.healStageHp} Stage HP!"
            }
        }

        return Triple(soulsGained, nextStageHp, banner)
    }
}
