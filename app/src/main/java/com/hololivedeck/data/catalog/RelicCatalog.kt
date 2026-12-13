package com.hololivedeck.data.catalog

import com.hololivedeck.data.models.Rarity
import com.hololivedeck.data.models.RelicDef

object RelicCatalog {

    val allRelics: List<RelicDef> = listOf(
        RelicDef(
            id = "sora_mic",
            name = "First Star Mic",
            description = "All deployed talents gain +12% ATK.",
            rarity = Rarity.RARE,
            emblem = "🎤",
            accentHex = 0xFF38BDF8
        ),
        RelicDef(
            id = "coco_asacoco",
            name = "Asacoco Plug-In",
            description = "Eternal Legends grant +10% extra global ATK & Attack Speed.",
            rarity = Rarity.LEGENDARY,
            emblem = "🐉",
            accentHex = 0xFFF97316
        ),
        RelicDef(
            id = "kronii_watch",
            name = "Warden's Hourglass",
            description = "Active skills & Cursor Powers recharge 20% faster.",
            rarity = Rarity.EPIC,
            emblem = "⏳",
            accentHex = 0xFF60A5FA
        ),
        RelicDef(
            id = "peko_carrot",
            name = "Pekoland TNT",
            description = "Splash attacks deal +25% bonus area damage.",
            rarity = Rarity.RARE,
            emblem = "🥕",
            accentHex = 0xFFFB923C
        ),
        RelicDef(
            id = "rushia_brooch",
            name = "Necromancer Brooch",
            description = "Summoned tokens & revived units gain +35% HP & ATK.",
            rarity = Rarity.EPIC,
            emblem = "🦋",
            accentHex = 0xFF34D399
        ),
        RelicDef(
            id = "baelz_dice",
            name = "Loaded Chaos Dice",
            description = "All units gain +15% Crit chance (1.6x damage).",
            rarity = Rarity.EPIC,
            emblem = "🎲",
            accentHex = 0xFFEF4444
        ),
        RelicDef(
            id = "kaela_anvil",
            name = "No-Sleep Anvil",
            description = "Every new wave grants all deployed units +4 permanent ATK.",
            rarity = Rarity.LEGENDARY,
            emblem = "🔨",
            accentHex = 0xFFFACC15
        ),
        RelicDef(
            id = "ina_tome",
            name = "Ancient Void Tome",
            description = "Backline units gain +0.8 attack range.",
            rarity = Rarity.RARE,
            emblem = "📖",
            accentHex = 0xFFA78BFA
        ),
        RelicDef(
            id = "marine_compass",
            name = "Captain's Compass",
            description = "Gain +2 bonus Souls for each enemy defeated.",
            rarity = Rarity.COMMON,
            emblem = "🧭",
            accentHex = 0xFFF43F5E
        ),
        RelicDef(
            id = "suisei_axe",
            name = "Stellar Comet Axe",
            description = "Frontline units gain +22% ATK and +15% Max HP.",
            rarity = Rarity.EPIC,
            emblem = "☄",
            accentHex = 0xFF2563EB
        ),
        RelicDef(
            id = "fauna_sapling",
            name = "World Tree Leaf",
            description = "Restore +8 Stage HP after clearing each wave.",
            rarity = Rarity.RARE,
            emblem = "🌿",
            accentHex = 0xFF10B981
        ),
        RelicDef(
            id = "achan_specs",
            name = "Director's Specs",
            description = "Gain +15% Attack Speed when 6+ units are on the stage.",
            rarity = Rarity.LEGENDARY,
            emblem = "👓",
            accentHex = 0xFFFFD166
        )
    )

    private val relicMap = allRelics.associateBy { it.id }

    fun getRelic(id: String): RelicDef? = relicMap[id]
}
