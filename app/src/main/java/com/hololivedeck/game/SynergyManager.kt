package com.hololivedeck.game

data class SynergyRuleDef(
    val tag: String,
    val threshold: Int,
    val atkBonus: Float,
    val aspdBonus: Float,
    val description: String,
    val isEternalLegend: Boolean = false
)

data class SynergyBonuses(
    val activeSynergies: List<ActiveSynergy>,
    val globalAtkBonus: Float,
    val globalAspdBonus: Float,
    val tagAtkBonuses: Map<String, Float>,
    val tagAspdBonuses: Map<String, Float>
)

class SynergyManager {

    private val synergyRules: List<SynergyRuleDef> = listOf(
        // Hololive JP
        SynergyRuleDef("Gen 0", 2, 0.14f, 0.08f, "Gen 0 Pioneers: +14% ATK & +8% ASPD to Gen 0."),
        SynergyRuleDef("Gen 1", 2, 0.12f, 0.12f, "Gen 1 Vanguard: +12% ATK & +12% ASPD to Gen 1."),
        SynergyRuleDef("Gen 2", 2, 0.16f, 0.08f, "Gen 2 Chaos: +16% ATK & +8% ASPD to Gen 2."),
        SynergyRuleDef("GAMERS", 2, 0.08f, 0.22f, "GAMERS Combo: +8% ATK & +22% ASPD to GAMERS."),
        SynergyRuleDef("Gen 3", 2, 0.18f, 0.10f, "Fantasy Guild: +18% ATK & +10% ASPD to Gen 3."),
        SynergyRuleDef("Gen 4", 2, 0.18f, 0.08f, "Holoforce: +18% ATK & +8% ASPD to Gen 4."),
        SynergyRuleDef("Gen 5", 2, 0.14f, 0.14f, "NePoLaBo: +14% ATK & +14% ASPD to Gen 5."),
        SynergyRuleDef("HoloX", 2, 0.16f, 0.14f, "Secret Society HoloX: +16% ATK & +14% ASPD to HoloX."),
        SynergyRuleDef("ASOBI★MAWARI-TAI!", 2, 0.15f, 0.16f, "ASOBI★MAWARI-TAI!: +15% ATK & +16% ASPD to unit."),
        // Hololive EN
        SynergyRuleDef("Myth", 2, 0.16f, 0.14f, "HoloMyth: +16% ATK & +14% ASPD to Myth."),
        SynergyRuleDef("Promise", 2, 0.15f, 0.15f, "Council / Promise: +15% ATK & +15% ASPD to Promise."),
        SynergyRuleDef("Advent", 2, 0.20f, 0.10f, "Advent Jailbreak: +20% ATK & +10% ASPD to Advent."),
        SynergyRuleDef("Justice", 2, 0.15f, 0.16f, "HoloJustice: +15% ATK & +16% ASPD to Justice."),
        // Hololive ID
        SynergyRuleDef("ID Gen 1", 2, 0.16f, 0.12f, "Area 15: +16% ATK & +12% ASPD to ID Gen 1."),
        SynergyRuleDef("ID Gen 2", 2, 0.15f, 0.15f, "Holoro: +15% ATK & +15% ASPD to ID Gen 2."),
        SynergyRuleDef("ID Gen 3", 2, 0.18f, 0.12f, "HoloH3ro: +18% ATK & +12% ASPD to ID Gen 3."),
        // Hololive DEV_IS
        SynergyRuleDef("ReGLOSS", 2, 0.14f, 0.16f, "ReGLOSS Studio: +14% ATK & +16% ASPD to ReGLOSS."),
        SynergyRuleDef("FLOW GLOW", 2, 0.16f, 0.14f, "FLOW GLOW Groove: +16% ATK & +14% ASPD to FLOW GLOW."),
        // Special Alumnae & Staff
        SynergyRuleDef("Eternal Legend", 2, 0.12f, 0.12f, "Eternal Legend (2+ Alumnae): Team +12% ATK/ASPD & Inheritance.", isEternalLegend = true),
        SynergyRuleDef("Staff", 1, 0.08f, 0.08f, "Cover Staff Support: Team +8% ATK & +8% ASPD."),
        SynergyRuleDef("Mascot", 2, 0.10f, 0.15f, "Mascot Swarm: +10% ATK & +15% ASPD to Mascots.")
    )

    fun evaluate(units: List<UnitInstance>): SynergyBonuses {
        // Count unique talent definitions per tag so duplicates don't double-count unfairly (except Mascot tokens)
        val tagUnitSets = mutableMapOf<String, MutableSet<String>>()
        var alumnaDistinctCount = 0
        val alumnaSeen = HashSet<String>()

        for (unit in units) {
            if (unit.isAlumna && alumnaSeen.add(unit.defId)) {
                alumnaDistinctCount++
            }
            for (tag in unit.synergyTags) {
                val key = if (unit.isToken) unit.instanceId else unit.defId
                tagUnitSets.getOrPut(tag) { HashSet() }.add(key)
            }
        }

        val activeList = mutableListOf<ActiveSynergy>()
        var globalAtk = 0f
        var globalAspd = 0f
        val tagAtkMap = mutableMapOf<String, Float>()
        val tagAspdMap = mutableMapOf<String, Float>()

        for (rule in synergyRules) {
            val count = if (rule.isEternalLegend) {
                maxOf(alumnaDistinctCount, tagUnitSets[rule.tag]?.size ?: 0)
            } else {
                tagUnitSets[rule.tag]?.size ?: 0
            }
            if (count == 0) continue

            val isActive = count >= rule.threshold
            if (isActive) {
                // Tier 2 scaling when 4+ units of a synergy are fielded
                val tierMultiplier = if (count >= 4) 1.6f else 1.0f
                if (rule.isEternalLegend || rule.tag == "Staff") {
                    globalAtk += rule.atkBonus * tierMultiplier
                    globalAspd += rule.aspdBonus * tierMultiplier
                } else {
                    tagAtkMap[rule.tag] = (tagAtkMap[rule.tag] ?: 0f) + rule.atkBonus * tierMultiplier
                    tagAspdMap[rule.tag] = (tagAspdMap[rule.tag] ?: 0f) + rule.aspdBonus * tierMultiplier
                }
            }

            activeList.add(
                ActiveSynergy(
                    tag = rule.tag,
                    count = count,
                    threshold = rule.threshold,
                    isActive = isActive,
                    description = rule.description,
                    isEternalLegend = rule.isEternalLegend
                )
            )
        }

        val sorted = activeList.sortedWith(
            compareByDescending<ActiveSynergy> { it.isActive }
                .thenByDescending { it.isEternalLegend }
                .thenByDescending { it.count }
        )

        return SynergyBonuses(
            activeSynergies = sorted,
            globalAtkBonus = globalAtk,
            globalAspdBonus = globalAspd,
            tagAtkBonuses = tagAtkMap,
            tagAspdBonuses = tagAspdMap
        )
    }
}
