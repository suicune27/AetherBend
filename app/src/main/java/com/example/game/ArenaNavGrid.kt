package com.example.game

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Lightweight zero-GC grid NavMesh with dynamic obstacle carving (TileCache equivalent)
 * so the Solo AI Master Bot actively flanks around player-raised Barrier Walls and climbs ramps.
 */
class ArenaNavGrid(
    private val arenaTheme: ArenaTheme = ArenaTheme.SKY_TEMPLE,
    private val gridSize: Int = 33,
    private val worldExtent: Float = 17.6f,
) {
    private val totalCells = gridSize * gridSize
    private val cellSize = (worldExtent * 2f) / gridSize
    private val staticBlocked = BooleanArray(totalCells)
    private val dynamicBlocked = BooleanArray(totalCells)
    private val elevationBonus = FloatArray(totalCells)

    // Pre-allocated A* scratch buffers for zero per-frame garbage collection
    private val gScore = FloatArray(totalCells)
    private val fScore = FloatArray(totalCells)
    private val cameFrom = IntArray(totalCells)
    private val closed = BooleanArray(totalCells)
    private val inOpen = BooleanArray(totalCells)
    private val openList = IntArray(totalCells)

    private val neighborDx = intArrayOf(-1, 1, 0, 0, -1, 1, -1, 1)
    private val neighborDz = intArrayOf(0, 0, -1, 1, -1, -1, 1, 1)
    private val neighborCost = floatArrayOf(1f, 1f, 1f, 1f, 1.414f, 1.414f, 1.414f, 1.414f)

    init {
        bakeStaticNavMesh()
    }

    private fun bakeStaticNavMesh() {
        for (gz in 0 until gridSize) {
            for (gx in 0 until gridSize) {
                val idx = gz * gridSize + gx
                val wx = cellToWorldX(gx)
                val wz = cellToWorldZ(gz)
                staticBlocked[idx] = ArenaGeometry.isStaticBlocked(wx, wz, margin = 0.78f, theme = arenaTheme)
                val h = ArenaGeometry.getArenaHeight(wx, wz, theme = arenaTheme)
                // Prefer high-ground sanctuary slightly when flanking
                elevationBonus[idx] = if (h > 0.3f) 0.85f else 1.0f
            }
        }
    }

    fun clearDynamicObstacles() {
        for (i in 0 until totalCells) dynamicBlocked[i] = false
    }

    /** Carves an oriented Barrier Wall rectangle into the dynamic NavMesh obstacle layer. */
    fun addWallObstacle(
        cx: Float,
        cz: Float,
        dirX: Float,
        dirZ: Float,
        halfWidth: Float,
        halfDepth: Float,
    ) {
        val reach = halfWidth + 1.05f
        val minGx = max(0, worldToCellX(cx - reach))
        val maxGx = min(gridSize - 1, worldToCellX(cx + reach))
        val minGz = max(0, worldToCellZ(cz - reach))
        val maxGz = min(gridSize - 1, worldToCellZ(cz + reach))

        // Wall normal = (dirX, dirZ); tangent = (-dirZ, dirX)
        for (gz in minGz..maxGz) {
            for (gx in minGx..maxGx) {
                val wx = cellToWorldX(gx)
                val wz = cellToWorldZ(gz)
                val dx = wx - cx
                val dz = wz - cz
                val localNormal = abs(dx * dirX + dz * dirZ)
                val localTangent = abs(dx * (-dirZ) + dz * dirX)
                if (localNormal <= halfDepth + 0.85f && localTangent <= halfWidth + 0.8f) {
                    dynamicBlocked[gz * gridSize + gx] = true
                }
            }
        }
    }

    /**
     * Computes the next steering waypoint towards (goalX, goalZ), writing (outX, outZ) into [outWaypoint].
     * Uses pre-allocated A* buffers with zero heap allocation.
     */
    fun findNextWaypoint(
        startX: Float,
        startZ: Float,
        goalX: Float,
        goalZ: Float,
        outWaypoint: FloatArray,
    ): Boolean {
        val startGx = worldToCellX(startX).coerceIn(0, gridSize - 1)
        val startGz = worldToCellZ(startZ).coerceIn(0, gridSize - 1)
        val goalGx = worldToCellX(goalX).coerceIn(0, gridSize - 1)
        val goalGz = worldToCellZ(goalZ).coerceIn(0, gridSize - 1)

        val startIdx = startGz * gridSize + startGx
        var targetIdx = goalGz * gridSize + goalGx
        if (staticBlocked[targetIdx] || dynamicBlocked[targetIdx]) {
            targetIdx = findNearestOpenCell(goalGx, goalGz)
            if (targetIdx < 0) {
                outWaypoint[0] = goalX
                outWaypoint[1] = goalZ
                return false
            }
        }
        if (startIdx == targetIdx) {
            outWaypoint[0] = goalX
            outWaypoint[1] = goalZ
            return true
        }

        val targetGx = targetIdx % gridSize
        val targetGz = targetIdx / gridSize

        for (i in 0 until totalCells) {
            gScore[i] = Float.MAX_VALUE
            fScore[i] = Float.MAX_VALUE
            cameFrom[i] = -1
            closed[i] = false
            inOpen[i] = false
        }

        var openCount = 1
        openList[0] = startIdx
        inOpen[startIdx] = true
        gScore[startIdx] = 0f
        fScore[startIdx] = hypot((targetGx - startGx).toFloat(), (targetGz - startGz).toFloat())

        var bestIdx = startIdx
        var bestDist = fScore[startIdx]
        var expansions = 0

        while (openCount > 0 && expansions < 260) {
            expansions++
            // Pick lowest fScore in openList
            var bestPos = 0
            var current = openList[0]
            var lowestF = fScore[current]
            for (i in 1 until openCount) {
                val cand = openList[i]
                if (fScore[cand] < lowestF) {
                    lowestF = fScore[cand]
                    current = cand
                    bestPos = i
                }
            }

            if (current == targetIdx) {
                bestIdx = current
                break
            }

            openCount--
            openList[bestPos] = openList[openCount]
            inOpen[current] = false
            closed[current] = true

            val cx = current % gridSize
            val cz = current / gridSize
            val remH = hypot((targetGx - cx).toFloat(), (targetGz - cz).toFloat())
            if (remH < bestDist) {
                bestDist = remH
                bestIdx = current
            }

            for (d in 0 until 8) {
                val nx = cx + neighborDx[d]
                val nz = cz + neighborDz[d]
                if (nx !in 0 until gridSize || nz !in 0 until gridSize) continue
                val nIdx = nz * gridSize + nx
                if (closed[nIdx] || staticBlocked[nIdx] || dynamicBlocked[nIdx]) continue

                val stepCost = neighborCost[d] * elevationBonus[nIdx]
                val tentativeG = gScore[current] + stepCost
                if (tentativeG < gScore[nIdx]) {
                    cameFrom[nIdx] = current
                    gScore[nIdx] = tentativeG
                    val h = hypot((targetGx - nx).toFloat(), (targetGz - nz).toFloat())
                    fScore[nIdx] = tentativeG + h
                    if (!inOpen[nIdx]) {
                        openList[openCount++] = nIdx
                        inOpen[nIdx] = true
                    }
                }
            }
        }

        // Backtrack to the 2nd step along path for smooth corner steering
        var step = bestIdx
        var prev = cameFrom[step]
        var safety = 0
        while (prev != -1 && prev != startIdx && safety < 64) {
            step = prev
            prev = cameFrom[step]
            safety++
        }
        val stepGx = step % gridSize
        val stepGz = step / gridSize
        outWaypoint[0] = cellToWorldX(stepGx)
        outWaypoint[1] = cellToWorldZ(stepGz)
        return true
    }

    private fun findNearestOpenCell(gx: Int, gz: Int): Int {
        for (radius in 1..4) {
            for (dz in -radius..radius) {
                for (dx in -radius..radius) {
                    val nx = gx + dx
                    val nz = gz + dz
                    if (nx !in 0 until gridSize || nz !in 0 until gridSize) continue
                    val idx = nz * gridSize + nx
                    if (!staticBlocked[idx] && !dynamicBlocked[idx]) return idx
                }
            }
        }
        return -1
    }

    private fun worldToCellX(wx: Float): Int =
        floor((wx + worldExtent) / cellSize).toInt().coerceIn(0, gridSize - 1)

    private fun worldToCellZ(wz: Float): Int =
        floor((wz + worldExtent) / cellSize).toInt().coerceIn(0, gridSize - 1)

    private fun cellToWorldX(gx: Int): Float =
        -worldExtent + (gx + 0.5f) * cellSize

    private fun cellToWorldZ(gz: Int): Float =
        -worldExtent + (gz + 0.5f) * cellSize
}
