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

        if (allCoords.size >= 3) {
            val atkCoord = allCoords[0]
            val aspdCoord = allCoords[1]
            val hazardCoord = allCoords[2]
            cellGrid[atkCoord.col][atkCoord.row] =
                cellGrid[atkCoord.col][atkCoord.row].copy(tileType = TileType.BUFF_ATK)
            cellGrid[aspdCoord.col][aspdCoord.row] =
                cellGrid[aspdCoord.col][aspdCoord.row].copy(tileType = TileType.BUFF_ASPD)
            cellGrid[hazardCoord.col][hazardCoord.row] =
                cellGrid[hazardCoord.col][hazardCoord.row].copy(tileType = TileType.HAZARD)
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
        // Grant one tactical buff tile in the newly unlocked 5th frontline column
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
        if (current.tileType == TileType.LOCKED) return false
        val nextLock = !current.isPositionLocked
        cellGrid[col][row] = current.copy(isPositionLocked = nextLock)
        return nextLock
    }

    fun getEligibleEmptyCells(): List<GridCell> = buildList {
        for (c in 0 until cols) {
            for (r in 0 until rows) {
                val cell = cellGrid[c][r]
                if (cell.occupantId == null && cell.tileType != TileType.LOCKED) {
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
        return deltas.mapNotNull { (dc, dr) -> getCell(col + dc, row + dr) }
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
