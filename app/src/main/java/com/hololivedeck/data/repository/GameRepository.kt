package com.hololivedeck.data.repository

import com.hololivedeck.data.catalog.TalentCatalog
import com.hololivedeck.data.database.AppDatabase
import com.hololivedeck.data.database.PlayerProfileEntity
import com.hololivedeck.data.database.RunHistoryEntity
import com.hololivedeck.data.database.SavedDeckEntity
import com.hololivedeck.data.database.TalentProgressEntity
import com.hololivedeck.data.models.CharacterDef
import com.hololivedeck.data.models.CursorPowerType
import com.hololivedeck.data.models.Rarity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class MetaUpgradeStat(
    val title: String,
    val description: String,
    val maxTier: Int,
    val baseCost: Int
) {
    ATK("Idol Stage Power", "+6% base ATK for all deployed units per tier.", 8, 25),
    HP("Stage Endurance", "+8% base Max HP for all deployed units per tier.", 8, 25),
    ASPD("Encore Tempo", "+5% base Attack Speed per tier.", 6, 30),
    STARTING_SOULS("Opening Fanfare", "+5 starting Souls per run per tier.", 5, 30)
}

@Serializable
data class SaveExportPayload(
    val metaSouls: Int,
    val atkUpgradeTier: Int,
    val hpUpgradeTier: Int,
    val aspdUpgradeTier: Int,
    val startingSoulsTier: Int,
    val unlockedCursorPowers: List<String>,
    val unlockedTalentsCount: Int,
    val totalRunsPlayed: Int,
    val totalWins: Int,
    val bestWaveReached: Int,
    val savedDeckNames: List<String>
)

class GameRepository(
    private val db: AppDatabase,
    private val settingsStore: SettingsDataStore
) {
    private val profileDao = db.playerProfileDao()
    private val talentDao = db.talentProgressDao()
    private val deckDao = db.savedDeckDao()
    private val historyDao = db.runHistoryDao()

    private val defaultUnlockedIds: Set<String> = setOf(
        // Starter deck + iconic representatives across JP, EN, ID, DEV_IS & Alumnae
        "tokino_sora", "roboco_san", "sakura_miko", "hoshimachi_suisei",
        "shirakami_fubuki", "natsuiro_matsuri", "akai_haato",
        "minato_aqua", "oozora_subaru", "ookami_mio", "inugami_korone",
        "usada_pekora", "uruha_rushia", "houshou_marine",
        "kiryu_coco", "tsunomaki_watame", "shishiro_botan", "sakamata_chloe",
        "mori_calliope", "takanashi_kiara", "ninomae_inanis", "gawr_gura", "watson_amelia",
        "irys", "ouro_kronii", "hakos_baelz", "fuwawa_abyssgard", "mococo_abyssgard",
        "ayunda_risu", "kureiji_ollie", "kobo_kanaeru",
        "hiodoshi_ao", "otonose_kanade", "isaki_riona",
        "achichi_mela", "ankimo_mascot", "takodachi_mascot", "deadbeat_mascot"
    )

    val profileFlow: Flow<PlayerProfileEntity> = profileDao.observeProfile().map {
        it ?: PlayerProfileEntity()
    }

    val talentProgressMapFlow: Flow<Map<String, TalentProgressEntity>> = talentDao.observeAll().map { list ->
        list.associateBy { it.talentId }
    }

    val savedDecksFlow: Flow<List<SavedDeckEntity>> = deckDao.observeAll()

    val runHistoryFlow: Flow<List<RunHistoryEntity>> = historyDao.observeRecentRuns()

    suspend fun ensureSeeded() {
        if (profileDao.getProfile() == null) {
            profileDao.upsertProfile(PlayerProfileEntity())
        }

        val existingTalents = talentDao.getAll().associateBy { it.talentId }
        val missingTalents = TalentCatalog.allCharacters
            .filter { it.id !in existingTalents }
            .map { def ->
                TalentProgressEntity(
                    talentId = def.id,
                    unlocked = def.id in defaultUnlockedIds,
                    permanentLevel = 1
                )
            }
        if (missingTalents.isNotEmpty()) {
            talentDao.upsertAll(missingTalents)
        }

        val existingDecks = deckDao.getAll()
        if (existingDecks.isEmpty()) {
            val insertedId = deckDao.upsert(
                SavedDeckEntity(
                    name = "Starter Encore Deck",
                    cardIdsSerialized = TalentCatalog.starterDeckIds.joinToString(","),
                    isActive = true
                )
            )
            settingsStore.setActiveDeckId(insertedId)
        }
    }

    fun unlockCostFor(def: CharacterDef): Int = when (def.rarity) {
        Rarity.COMMON -> 20
        Rarity.RARE -> 30
        Rarity.EPIC -> 45
        Rarity.LEGENDARY -> 65
    }

    fun permanentLevelUpCost(currentLevel: Int): Int = 35 + (currentLevel - 1) * 25

    fun metaUpgradeCost(stat: MetaUpgradeStat, currentTier: Int): Int =
        stat.baseCost + currentTier * 20

    fun cursorPowerUnlockCost(power: CursorPowerType): Int = when (power) {
        CursorPowerType.MANAGERS_COMMAND -> 0
        CursorPowerType.IDOLS_INSPIRATION -> 0
        CursorPowerType.TIMEKEEPERS_CONTROL -> 45
        CursorPowerType.CHAOS_OVERRIDE -> 60
        CursorPowerType.HOLOLIVE_FESTIVAL -> 85
    }

    suspend fun purchaseMetaStatUpgrade(stat: MetaUpgradeStat): Boolean {
        val profile = profileDao.getProfile() ?: PlayerProfileEntity()
        val currentTier = when (stat) {
            MetaUpgradeStat.ATK -> profile.atkUpgradeTier
            MetaUpgradeStat.HP -> profile.hpUpgradeTier
            MetaUpgradeStat.ASPD -> profile.aspdUpgradeTier
            MetaUpgradeStat.STARTING_SOULS -> profile.startingSoulsTier
        }
        if (currentTier >= stat.maxTier) return false
        val cost = metaUpgradeCost(stat, currentTier)
        if (profile.metaSouls < cost) return false

        val updated = when (stat) {
            MetaUpgradeStat.ATK -> profile.copy(metaSouls = profile.metaSouls - cost, atkUpgradeTier = currentTier + 1)
            MetaUpgradeStat.HP -> profile.copy(metaSouls = profile.metaSouls - cost, hpUpgradeTier = currentTier + 1)
            MetaUpgradeStat.ASPD -> profile.copy(metaSouls = profile.metaSouls - cost, aspdUpgradeTier = currentTier + 1)
            MetaUpgradeStat.STARTING_SOULS -> profile.copy(metaSouls = profile.metaSouls - cost, startingSoulsTier = currentTier + 1)
        }
        profileDao.upsertProfile(updated)
        return true
    }

    suspend fun unlockCursorPowerPermanently(power: CursorPowerType): Boolean {
        val profile = profileDao.getProfile() ?: PlayerProfileEntity()
        val unlockedSet = parseUnlockedPowers(profile.unlockedCursorPowers).toMutableSet()
        if (power in unlockedSet) return false
        val cost = cursorPowerUnlockCost(power)
        if (profile.metaSouls < cost) return false

        unlockedSet.add(power)
        profileDao.upsertProfile(
            profile.copy(
                metaSouls = profile.metaSouls - cost,
                unlockedCursorPowers = unlockedSet.joinToString(",") { it.name }
            )
        )
        return true
    }

    suspend fun unlockTalent(talentId: String): Boolean {
        val def = TalentCatalog.getCharacter(talentId) ?: return false
        val profile = profileDao.getProfile() ?: PlayerProfileEntity()
        val existing = talentDao.getById(talentId) ?: TalentProgressEntity(talentId, unlocked = false)
        if (existing.unlocked) return true

        val cost = unlockCostFor(def)
        if (profile.metaSouls < cost) return false

        profileDao.upsertProfile(profile.copy(metaSouls = profile.metaSouls - cost))
        talentDao.upsert(existing.copy(unlocked = true))
        return true
    }

    suspend fun upgradeTalentPermanent(talentId: String): Boolean {
        val profile = profileDao.getProfile() ?: PlayerProfileEntity()
        val existing = talentDao.getById(talentId) ?: return false
        if (!existing.unlocked || existing.permanentLevel >= 5) return false

        val cost = permanentLevelUpCost(existing.permanentLevel)
        if (profile.metaSouls < cost) return false

        profileDao.upsertProfile(profile.copy(metaSouls = profile.metaSouls - cost))
        talentDao.upsert(existing.copy(permanentLevel = existing.permanentLevel + 1))
        return true
    }

    suspend fun saveDeck(name: String, cardIds: List<String>, existingId: Long? = null): Long {
        val cleanName = name.trim().ifBlank { "Custom Stage Deck" }
        val serialized = cardIds.joinToString(",")
        deckDao.clearActiveFlags()
        val id = deckDao.upsert(
            SavedDeckEntity(
                id = existingId ?: 0L,
                name = cleanName,
                cardIdsSerialized = serialized,
                isActive = true,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        settingsStore.setActiveDeckId(id)
        return id
    }

    suspend fun selectActiveDeck(deckId: Long) {
        deckDao.clearActiveFlags()
        deckDao.markActive(deckId)
        settingsStore.setActiveDeckId(deckId)
    }

    suspend fun deleteDeck(deckId: Long) {
        val all = deckDao.getAll()
        if (all.size <= 1) return
        deckDao.deleteById(deckId)
        val remaining = deckDao.getAll()
        if (remaining.none { it.isActive } && remaining.isNotEmpty()) {
            selectActiveDeck(remaining.first().id)
        }
    }

    suspend fun recordRunCompleted(
        victory: Boolean,
        waveReached: Int,
        totalKills: Int,
        soulsEarned: Int,
        deckName: String,
        relicsSummary: String,
        seed: Long,
        deployedDefIds: Set<String>
    ): Int {
        val metaAwarded = (waveReached * 8) + (totalKills / 3) + (soulsEarned / 4) + if (victory) 60 else 10
        val profile = profileDao.getProfile() ?: PlayerProfileEntity()

        profileDao.upsertProfile(
            profile.copy(
                metaSouls = profile.metaSouls + metaAwarded,
                totalRunsPlayed = profile.totalRunsPlayed + 1,
                totalWins = profile.totalWins + if (victory) 1 else 0,
                bestWaveReached = maxOf(profile.bestWaveReached, waveReached)
            )
        )

        val progressMap = talentDao.getAll().associateBy { it.talentId }.toMutableMap()
        deployedDefIds.forEach { defId ->
            val current = progressMap[defId]
            if (current != null) {
                progressMap[defId] = current.copy(timesDeployed = current.timesDeployed + 1)
            }
        }
        talentDao.upsertAll(progressMap.values.toList())

        historyDao.insert(
            RunHistoryEntity(
                timestampMillis = System.currentTimeMillis(),
                victory = victory,
                waveReached = waveReached,
                totalKills = totalKills,
                metaSoulsAwarded = metaAwarded,
                deckName = deckName,
                relicsSummary = relicsSummary.ifBlank { "No Relics" },
                seed = seed
            )
        )
        return metaAwarded
    }

    suspend fun exportSaveJson(): String {
        val profile = profileDao.getProfile() ?: PlayerProfileEntity()
        val talents = talentDao.getAll()
        val decks = deckDao.getAll()
        val payload = SaveExportPayload(
            metaSouls = profile.metaSouls,
            atkUpgradeTier = profile.atkUpgradeTier,
            hpUpgradeTier = profile.hpUpgradeTier,
            aspdUpgradeTier = profile.aspdUpgradeTier,
            startingSoulsTier = profile.startingSoulsTier,
            unlockedCursorPowers = parseUnlockedPowers(profile.unlockedCursorPowers).map { it.name },
            unlockedTalentsCount = talents.count { it.unlocked },
            totalRunsPlayed = profile.totalRunsPlayed,
            totalWins = profile.totalWins,
            bestWaveReached = profile.bestWaveReached,
            savedDeckNames = decks.map { it.name }
        )
        return Json { prettyPrint = true }.encodeToString(payload)
    }

    suspend fun resetAllProgress() {
        profileDao.upsertProfile(PlayerProfileEntity())
        talentDao.clearAll()
        deckDao.clearAll()
        historyDao.clearAll()
        settingsStore.resetSettings()
        ensureSeeded()
    }

    companion object {
        fun parseUnlockedPowers(raw: String): Set<CursorPowerType> {
            return raw.split(",")
                .mapNotNull { token ->
                    val trimmed = token.trim()
                    CursorPowerType.entries.firstOrNull { it.name == trimmed }
                }
                .toSet()
        }

        fun parseCardIds(serialized: String): List<String> {
            return serialized.split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() && TalentCatalog.getCharacter(it) != null }
        }
    }
}
