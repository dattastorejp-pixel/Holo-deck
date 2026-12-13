package com.hololivedeck.game

import com.hololivedeck.data.models.TileType
import kotlin.random.Random

class WaveManager(
    val maxWaves: Int = 8
) {
    data class WaveBlueprint(
        val waveNumber: Int,
        val spawnQueue: List<String>,
        val spawnIntervalTicks: Int,
        val isBossWave: Boolean,
        val modifierType: WaveModifierType
    )

    private var activeBlueprint: WaveBlueprint? = null
    private var nextSpawnIndex = 0
    private var spawnTimerTicks = 0

    fun modifierForWave(waveNumber: Int): WaveModifierType = when (waveNumber) {
        3, 4 -> WaveModifierType.THE_PACIFIST
        7, 8 -> WaveModifierType.THE_DESTROYER
        else -> WaveModifierType.NONE
    }

    fun prepareWave(waveNumber: Int): WaveInfo {
        val isBossWave = waveNumber == 4 || waveNumber == 8
        val queue = buildList {
            when (waveNumber) {
                1 -> repeat(5) { add("glitchling") }
                2 -> {
                    repeat(5) { add("glitchling") }
                    repeat(2) { add("corrupted_mascot") }
                }
                3 -> {
                    repeat(6) { add("glitchling") }
                    repeat(2) { add("corrupted_mascot") }
                    repeat(2) { add("shadow_avatar") }
                }
                4 -> {
                    repeat(5) { add("glitchling") }
                    repeat(2) { add("shadow_avatar") }
                    add("null_idol_chimera")
                }
                5 -> {
                    repeat(4) { add("glitchling") }
                    repeat(3) { add("corrupted_mascot") }
                    repeat(3) { add("digital_phantom") }
                    repeat(2) { add("shadow_avatar") }
                }
                6 -> {
                    repeat(5) { add("glitchling") }
                    repeat(4) { add("digital_phantom") }
                    repeat(3) { add("shadow_avatar") }
                    repeat(2) { add("corrupted_mascot") }
                }
                7 -> {
                    repeat(6) { add("glitchling") }
                    repeat(4) { add("corrupted_mascot") }
                    repeat(4) { add("digital_phantom") }
                    repeat(4) { add("shadow_avatar") }
                }
                else -> {
                    repeat(6) { add("glitchling") }
                    repeat(3) { add("corrupted_mascot") }
                    repeat(3) { add("digital_phantom") }
                    repeat(3) { add("shadow_avatar") }
                    add("void_conductor_omega")
                }
            }
        }

        val interval = (36 - waveNumber * 2).coerceAtLeast(18)
        activeBlueprint = WaveBlueprint(
            waveNumber = waveNumber,
            spawnQueue = queue,
            spawnIntervalTicks = interval,
            isBossWave = isBossWave,
            modifierType = modifierForWave(waveNumber)
        )
        nextSpawnIndex = 0
        spawnTimerTicks = 10

        return WaveInfo(
            waveNumber = waveNumber,
            maxWaves = maxWaves,
            totalEnemies = queue.size,
            spawnedEnemies = 0,
            defeatedEnemies = 0,
            deployCountdownTicks = 50,
            waveClearCountdownTicks = 0,
            isBossWave = isBossWave
        )
    }

    fun stepSpawning(
        waveInfo: WaveInfo,
        enemyManager: EnemyManager,
        battlefield: Battlefield,
        random: Random,
        enemies: MutableList<EnemyInstance>
    ): WaveInfo {
        val blueprint = activeBlueprint ?: return waveInfo
        if (nextSpawnIndex >= blueprint.spawnQueue.size) return waveInfo

        spawnTimerTicks--
        return if (spawnTimerTicks <= 0) {
            val defId = blueprint.spawnQueue[nextSpawnIndex]
            var lane = enemyManager.pickRandomLane()
            var nativeCol: Int? = null

            // Allow Shadow Avatars, Digital Phantoms, or every 3rd wave invader to materialize directly on grid cells
            val eligibleNative = defId == "shadow_avatar" ||
                defId == "digital_phantom" ||
                (blueprint.waveNumber >= 2 && defId != "null_idol_chimera" && defId != "void_conductor_omega" && nextSpawnIndex % 3 == 2)

            if (eligibleNative && random.nextFloat() < 0.65f) {
                val minNativeCol = (battlefield.cols - 2).coerceAtLeast(1)
                val openCells = buildList {
                    for (c in minNativeCol until battlefield.cols) {
                        for (r in 0 until battlefield.rows) {
                            val cell = battlefield.getCell(c, r)
                            if (cell != null &&
                                cell.occupantId == null &&
                                cell.tileType != TileType.DESTROYED &&
                                cell.tileType != TileType.LOCKED &&
                                enemies.none { it.gridCol == c && it.laneRow == r }
                            ) {
                                add(cell)
                            }
                        }
                    }
                }
                val chosen = openCells.randomOrNull(random)
                if (chosen != null) {
                    nativeCol = chosen.col
                    lane = chosen.row
                }
            }

            val spawned = enemyManager.spawnEnemy(
                defId = defId,
                waveNumber = blueprint.waveNumber,
                laneRow = lane,
                battlefieldCols = battlefield.cols,
                gridNativeCol = nativeCol
            )
            if (spawned != null) {
                enemies.add(spawned)
            }
            nextSpawnIndex++
            spawnTimerTicks = blueprint.spawnIntervalTicks
            waveInfo.copy(spawnedEnemies = nextSpawnIndex)
        } else {
            waveInfo
        }
    }

    fun isWaveFinished(waveInfo: WaveInfo, activeEnemiesCount: Int): Boolean {
        val blueprint = activeBlueprint ?: return false
        return nextSpawnIndex >= blueprint.spawnQueue.size && activeEnemiesCount == 0
    }
}
