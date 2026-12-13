package com.hololivedeck.data.catalog

import com.hololivedeck.data.models.CharacterDef
import com.hololivedeck.data.models.EnemyDef

object StarterCatalog {
    val starterCharacters: List<CharacterDef>
        get() = TalentCatalog.allCharacters

    val featuredShowcase: List<CharacterDef>
        get() = listOfNotNull(
            TalentCatalog.getCharacter("tokino_sora"),
            TalentCatalog.getCharacter("shirakami_fubuki"),
            TalentCatalog.getCharacter("gawr_gura"),
            TalentCatalog.getCharacter("mori_calliope"),
            TalentCatalog.getCharacter("kiryu_coco"),
            TalentCatalog.getCharacter("uruha_rushia")
        )

    val starterEnemies: List<EnemyDef>
        get() = TalentCatalog.allEnemies

    val starterDeckIds: List<String>
        get() = TalentCatalog.starterDeckIds

    fun getCharacter(id: String): CharacterDef? = TalentCatalog.getCharacter(id)

    fun getEnemy(id: String): EnemyDef? = TalentCatalog.getEnemy(id)
}
