package com.hololivedeck.game

class WaveManager(
    val maxWaves: Int = 8
) {
    data class WaveBlueprint(
        val waveNumber: Int,
        val spawnQueue: List<String>,
        val spawnIntervalTicks: Int,
        val isBossWave: Boolean
    )

    private var activeBlueprint: WaveBlueprint? = null
    private var nextSpawnIndex = 0
    private var spawnTimerTicks = 0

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
            isBossWave = isBossWave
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
        battlefieldCols: Int,
        enemies: MutableList<EnemyInstance>
    ): WaveInfo {
        val blueprint = activeBlueprint ?: return waveInfo
        if (nextSpawnIndex >= blueprint.spawnQueue.size) return waveInfo

        spawnTimerTicks--
        return if (spawnTimerTicks <= 0) {
            val defId = blueprint.spawnQueue[nextSpawnIndex]
            val lane = enemyManager.pickRandomLane()
            val spawned = enemyManager.spawnEnemy(
                defId = defId,
                waveNumber = blueprint.waveNumber,
                laneRow = lane,
                battlefieldCols = battlefieldCols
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
