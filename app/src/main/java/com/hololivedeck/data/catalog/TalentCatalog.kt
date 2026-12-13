package com.hololivedeck.data.catalog

import com.hololivedeck.data.models.Branch
import com.hololivedeck.data.models.CharacterDef
import com.hololivedeck.data.models.EnemyArchetype
import com.hololivedeck.data.models.EnemyDef

object TalentCatalog {

    val allCharacters: List<CharacterDef> = JpTalents.all + EnIdDevisTalents.all

    val allEnemies: List<EnemyDef> = listOf(
        EnemyDef(
            id = "glitchling",
            name = "Glitchling",
            archetype = EnemyArchetype.GLITCHLING,
            baseHp = 62,
            baseAtk = 11,
            moveSpeed = 0.72f,
            attackSpeed = 1.15f,
            attackRange = 0.58f,
            armor = 0,
            rewardSouls = 3,
            primaryHex = 0xFFEC4899,
            accentHex = 0xFF22D3EE,
            emblem = "◈"
        ),
        EnemyDef(
            id = "corrupted_mascot",
            name = "Corrupted Mascot",
            archetype = EnemyArchetype.CORRUPTED_MASCOT,
            baseHp = 155,
            baseAtk = 19,
            moveSpeed = 0.42f,
            attackSpeed = 0.85f,
            attackRange = 0.62f,
            armor = 6,
            baseShield = 0,
            rewardSouls = 7,
            primaryHex = 0xFF8B5CF6,
            accentHex = 0xFFF43F5E,
            emblem = "❖"
        ),
        EnemyDef(
            id = "shadow_avatar",
            name = "Shadow Avatar",
            archetype = EnemyArchetype.SHADOW_AVATAR,
            baseHp = 115,
            baseAtk = 15,
            moveSpeed = 0.48f,
            attackSpeed = 0.95f,
            attackRange = 2.45f,
            armor = 2,
            baseShield = 0,
            rewardSouls = 6,
            primaryHex = 0xFF312E81,
            accentHex = 0xFFC084FC,
            emblem = "👁"
        ),
        EnemyDef(
            id = "digital_phantom",
            name = "Digital Phantom",
            archetype = EnemyArchetype.DIGITAL_PHANTOM,
            baseHp = 110,
            baseAtk = 16,
            moveSpeed = 0.62f,
            attackSpeed = 1.10f,
            attackRange = 0.65f,
            armor = 2,
            baseShield = 85,
            rewardSouls = 8,
            primaryHex = 0xFF06B6D4,
            accentHex = 0xFFE0F2FE,
            emblem = "👻"
        ),
        EnemyDef(
            id = "null_idol_chimera",
            name = "Null Idol Chimera",
            archetype = EnemyArchetype.CORRUPTED_BOSS,
            baseHp = 820,
            baseAtk = 28,
            moveSpeed = 0.28f,
            attackSpeed = 0.85f,
            attackRange = 1.25f,
            armor = 8,
            baseShield = 180,
            rewardSouls = 30,
            primaryHex = 0xFF9F1239,
            accentHex = 0xFFFFD166,
            emblem = "♛"
        ),
        EnemyDef(
            id = "void_conductor_omega",
            name = "Void Conductor Ω",
            archetype = EnemyArchetype.CORRUPTED_BOSS,
            baseHp = 1480,
            baseAtk = 36,
            moveSpeed = 0.24f,
            attackSpeed = 0.95f,
            attackRange = 1.65f,
            armor = 10,
            baseShield = 320,
            rewardSouls = 50,
            primaryHex = 0xFF581C87,
            accentHex = 0xFFF43F5E,
            emblem = "Ω"
        )
    )

    val starterDeckIds: List<String> = listOf(
        "tokino_sora",
        "shirakami_fubuki",
        "gawr_gura",
        "mori_calliope",
        "kiryu_coco",
        "uruha_rushia",
        "hoshimachi_suisei",
        "takanashi_kiara",
        "akai_haato",
        "sakamata_chloe"
    )

    private val characterMap: Map<String, CharacterDef> =
        allCharacters.associateBy { it.id }

    private val enemyMap: Map<String, EnemyDef> =
        allEnemies.associateBy { it.id }

    fun getCharacter(id: String): CharacterDef? = characterMap[id]

    fun getEnemy(id: String): EnemyDef? = enemyMap[id]

    fun generationsForBranch(branch: Branch?): List<String> {
        val source = if (branch == null) allCharacters else allCharacters.filter { it.branch == branch }
        return source.map { it.generation }.distinct()
    }
}
