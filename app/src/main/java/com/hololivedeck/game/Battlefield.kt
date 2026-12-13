package com.hololivedeck.game

import com.hololivedeck.data.models.TileType
import kotlin.math.hypot
import kotlin.random.Random

class Battlefield(
    cols: Int = 4,
    val rows: Int = 4,
    var use8WayAdjacency: Boolean = true
) {
    var cols: Int = cols
        private set

    private var cellGrid: Array<Array<GridCell>> = Array(cols) { c ->
        Array(rows) { r ->
            GridCell(col = c, row = r, tileType = TileType.STANDARD)
        }
    }

    fun initializeSpecialTiles(random: Random) {
        for (c in 0 until cols) {
            for (r in 0 until rows) {
                cellGrid[c][r] = GridCell(col = c, row = r, tileType = TileType.STANDARD)
            }
        }
        val allCoords = buildList {
            for (c in 0 until cols) {
                for (r in 0 until rows) {
                    add(GridCoord(c, r))
                }
            }
        }.shuffled(random)

        if (allCoords.size >= 4) {
            val atkCoord = allCoords[0]
            val aspdCoord = allCoords[1]
            val hazardCoord = allCoords[2]
            val fleshCoord = allCoords[3]
            cellGrid[atkCoord.col][atkCoord.row] =
                cellGrid[atkCoord.col][atkCoord.row].copy(tileType = TileType.BUFF_ATK)
            cellGrid[aspdCoord.col][aspdCoord.row] =
                cellGrid[aspdCoord.col][aspdCoord.row].copy(tileType = TileType.BUFF_ASPD)
            cellGrid[hazardCoord.col][hazardCoord.row] =
                cellGrid[hazardCoord.col][hazardCoord.row].copy(tileType = TileType.HAZARD)
            cellGrid[fleshCoord.col][fleshCoord.row] =
                cellGrid[fleshCoord.col][fleshCoord.row].copy(fleshAtkValue = 10)
        }
    }

    fun expandToFiveByFour(random: Random): Boolean {
        if (cols >= 5) return false
        val newCols = 5
        val newGrid = Array(newCols) { c ->
            Array(rows) { r ->
                if (c < cols) {
                    cellGrid[c][r]
                } else {
                    GridCell(col = c, row = r, tileType = TileType.STANDARD)
                }
            }
        }
        val buffRow = random.nextInt(0, rows)
        newGrid[4][buffRow] = newGrid[4][buffRow].copy(tileType = TileType.BUFF_ATK)

        cols = newCols
        cellGrid = newGrid
        return true
    }

    fun upgradeStandardTiles(count: Int, random: Random): Int {
        val candidates = buildList {
            for (c in 0 until cols) {
                for (r in 0 until rows) {
                    val cell = cellGrid[c][r]
                    if (cell.tileType == TileType.STANDARD || cell.tileType == TileType.HAZARD) {
                        add(cell)
                    }
                }
            }
        }.shuffled(random)

        var upgraded = 0
        for (cell in candidates.take(count)) {
            val nextType = if (upgraded % 2 == 0) TileType.BUFF_ATK else TileType.BUFF_ASPD
            cellGrid[cell.col][cell.row] = cell.copy(tileType = nextType)
            upgraded++
        }
        return upgraded
    }

    fun spawnHazardTile(random: Random): GridCoord? {
        val standardCells = buildList {
            for (c in 0 until cols) {
                for (r in 0 until rows) {
                    if (cellGrid[c][r].tileType == TileType.STANDARD) {
                        add(cellGrid[c][r])
                    }
                }
            }
        }
        val target = standardCells.randomOrNull(random) ?: return null
        cellGrid[target.col][target.row] = target.copy(tileType = TileType.HAZARD)
        return GridCoord(target.col, target.row)
    }

    fun placeFlesh(col: Int, row: Int, atkValue: Int): Boolean {
        if (!inBounds(col, row) || atkValue <= 0) return false
        val cell = cellGrid[col][row]
        if (cell.tileType == TileType.LOCKED || cell.tileType == TileType.DESTROYED) return false
        val nextValue = (cell.fleshAtkValue + atkValue).coerceAtMost(48)
        cellGrid[col][row] = cell.copy(fleshAtkValue = nextValue)
        return true
    }

    fun placeFleshNear(col: Int, row: Int, atkValue: Int, random: Random): GridCoord? {
        val clampedCol = col.coerceIn(0, cols - 1)
        val clampedRow = row.coerceIn(0, rows - 1)
        if (placeFlesh(clampedCol, clampedRow, atkValue)) {
            return GridCoord(clampedCol, clampedRow)
        }
        val fallback = getEligibleEmptyCells().shuffled(random).firstOrNull()
            ?: buildList {
                for (c in 0 until cols) {
                    for (r in 0 until rows) {
                        val cell = cellGrid[c][r]
                        if (cell.tileType != TileType.LOCKED && cell.tileType != TileType.DESTROYED) {
                            add(cell)
                        }
                    }
                }
            }.shuffled(random).firstOrNull()
            ?: return null
        placeFlesh(fallback.col, fallback.row, atkValue)
        return GridCoord(fallback.col, fallback.row)
    }

    fun consumeFlesh(col: Int, row: Int): Int {
        if (!inBounds(col, row)) return 0
        val cell = cellGrid[col][row]
        val value = cell.fleshAtkValue
        if (value <= 0) return 0
        cellGrid[col][row] = cell.copy(fleshAtkValue = 0)
        return value
    }

    fun destroyRandomTiles(
        count: Int,
        random: Random,
        units: MutableList<UnitInstance>
    ): Pair<List<GridCoord>, Int> {
        val candidates = buildList {
            for (c in 0 until cols) {
                for (r in 0 until rows) {
                    val cell = cellGrid[c][r]
                    if (cell.tileType != TileType.DESTROYED && cell.tileType != TileType.LOCKED) {
                        add(cell)
                    }
                }
            }
        }.shuffled(random).take(count)

        if (candidates.isEmpty()) return emptyList<GridCoord>() to 0

        val destroyedCoords = mutableListOf<GridCoord>()
        var soulsRefund = 0

        // First mark chosen cells as DESTROYED so relocation skips all newly destroyed tiles
        for (cell in candidates) {
            cellGrid[cell.col][cell.row] = cell.copy(
                previousTileType = cell.tileType,
                tileType = TileType.DESTROYED,
                occupantId = null,
                isPositionLocked = false,
                fleshAtkValue = 0
            )
            destroyedCoords.add(GridCoord(cell.col, cell.row))
        }

        // Safely relocate any units that were standing on destroyed tiles
        val destroyedSet = destroyedCoords.toSet()
        val iterator = units.listIterator()
        while (iterator.hasNext()) {
            val unit = iterator.next()
            if (GridCoord(unit.col, unit.row) in destroyedSet) {
                val safeCell = getEligibleEmptyCells().firstOrNull()
                if (safeCell != null) {
                    setOccupant(safeCell.col, safeCell.row, unit.instanceId)
                    iterator.set(unit.copy(col = safeCell.col, row = safeCell.row))
                } else {
                    iterator.remove()
                    soulsRefund += 10
                }
            }
        }

        return destroyedCoords to soulsRefund
    }

    fun restoreDestroyedTiles(): List<GridCoord> {
        val restored = mutableListOf<GridCoord>()
        for (c in 0 until cols) {
            for (r in 0 until rows) {
                val cell = cellGrid[c][r]
                if (cell.tileType == TileType.DESTROYED) {
                    val targetType = if (cell.previousTileType == TileType.DESTROYED) {
                        TileType.STANDARD
                    } else {
                        cell.previousTileType
                    }
                    cellGrid[c][r] = cell.copy(
                        tileType = targetType,
                        previousTileType = TileType.STANDARD
                    )
                    restored.add(GridCoord(c, r))
                }
            }
        }
        return restored
    }

    fun cleanseBetweenWaves(random: Random) {
        // Restore any leftover destroyed tiles if modifier ended, clear stale excess flesh, keep 1 fresh flesh
        restoreDestroyedTiles()
        var hazardCount = 0
        for (c in 0 until cols) {
            for (r in 0 until rows) {
                val cell = cellGrid[c][r]
                val nextType = if (cell.tileType == TileType.HAZARD) {
                    hazardCount++
                    if (hazardCount > 1) TileType.STANDARD else TileType.HAZARD
                } else {
                    cell.tileType
                }
                cellGrid[c][r] = cell.copy(
                    tileType = nextType,
                    fleshAtkValue = 0
                )
            }
        }
        val spawnTarget = getEligibleEmptyCells().shuffled(random).firstOrNull()
        if (spawnTarget != null) {
            placeFlesh(spawnTarget.col, spawnTarget.row, 10)
        }
    }

    fun inBounds(col: Int, row: Int): Boolean = col in 0 until cols && row in 0 until rows

    fun getCell(col: Int, row: Int): GridCell? =
        if (inBounds(col, row)) cellGrid[col][row] else null

    fun setOccupant(col: Int, row: Int, occupantId: String?) {
        if (inBounds(col, row)) {
            cellGrid[col][row] = cellGrid[col][row].copy(occupantId = occupantId)
        }
    }

    fun toggleLock(col: Int, row: Int): Boolean {
        if (!inBounds(col, row)) return false
        val current = cellGrid[col][row]
        if (current.tileType == TileType.LOCKED || current.tileType == TileType.DESTROYED) return false
        val nextLock = !current.isPositionLocked
        cellGrid[col][row] = current.copy(isPositionLocked = nextLock)
        return nextLock
    }

    fun getEligibleEmptyCells(): List<GridCell> = buildList {
        for (c in 0 until cols) {
            for (r in 0 until rows) {
                val cell = cellGrid[c][r]
                if (cell.occupantId == null &&
                    cell.tileType != TileType.LOCKED &&
                    cell.tileType != TileType.DESTROYED
                ) {
                    add(cell)
                }
            }
        }
    }

    fun getAdjacentCells(col: Int, row: Int): List<GridCell> {
        val deltas = if (use8WayAdjacency) {
            listOf(
                -1 to -1, 0 to -1, 1 to -1,
                -1 to 0,           1 to 0,
                -1 to 1,  0 to 1,  1 to 1
            )
        } else {
            listOf(0 to -1, -1 to 0, 1 to 0, 0 to 1)
        }
        return deltas.mapNotNull { (dc, dr) ->
            getCell(col + dc, row + dr)?.takeIf { it.tileType != TileType.DESTROYED }
        }
    }

    fun getSelfAndAdjacentCells(col: Int, row: Int): List<GridCell> {
        val self = getCell(col, row)?.takeIf { it.tileType != TileType.DESTROYED }
        return listOfNotNull(self) + getAdjacentCells(col, row)
    }

    fun distanceBetweenUnitAndPoint(col: Int, row: Int, targetX: Float, targetY: Float): Float {
        val ux = col + 0.5f
        val uy = row + 0.5f
        return hypot(targetX - ux, targetY - uy)
    }

    fun snapshotCells(): List<GridCell> = buildList(cols * rows) {
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                add(cellGrid[c][r])
            }
        }
    }
}
