package com.example.engine

import kotlin.math.cos
import kotlin.math.sin

class DijkstraPathfinder(private val level: ProceduralLevel, private val floorY: Float) {
    // Keep the verified legacy Recovery grid; Genesis delegates its expanded
    // rectangular topology to a separately tested A* navigator.
    private val districtNavigator=if(level.genesisMode) DistrictNavigator(DistrictPlan.floorAtHeight(floorY)) else null
    private val bound = if(level.genesisMode) 0f else level.gridBound
    private val size = if(level.genesisMode) 0 else (bound * 2).toInt() + 1
    private val isWalkable = Array(size) { BooleanArray(size) }

    init {
        // Never derive navigation from display glyphs (emoji may span UTF-16 code units).
        for (x in 0 until size) {
            for (z in 0 until size) {
                val wx = x - bound
                val wz = z - bound
                isWalkable[x][z] = !level.isBlocked(wx, wz, floorY)
            }
        }
    }

    fun isTileWalkable(x: Int, z: Int): Boolean {
        districtNavigator?.let { return it.walkable(x,z) }
        if (x !in 0 until size || z !in 0 until size) return false
        return isWalkable[x][z]
    }

    data class Node(val x: Int, val z: Int, val dist: Float, val parent: Node?) : Comparable<Node> {
        override fun compareTo(other: Node): Int = this.dist.compareTo(other.dist)
    }

    fun findPath(start: Vector3D, target: Vector3D): List<Vector3D> {
        districtNavigator?.let { navigator ->
            val route=navigator.route(start.x,start.z,target.x,target.z)
            return List(route.size/2) { i -> Vector3D(route[i*2].toFloat(),floorY+1.5f,route[i*2+1].toFloat()) }
        }
        val startX = ((start.x + bound).coerceIn(0f, bound * 2f).toInt())
        val startZ = ((start.z + bound).coerceIn(0f, bound * 2f).toInt())
        val targetX = ((target.x + bound).coerceIn(0f, bound * 2f).toInt())
        val targetZ = ((target.z + bound).coerceIn(0f, bound * 2f).toInt())

        // If either is not walkable, find closest walkable tile
        var sX = startX
        var sZ = startZ
        if (!isTileWalkable(sX, sZ)) {
            val closest = findClosestWalkable(sX, sZ)
            sX = closest.first
            sZ = closest.second
        }

        var tX = targetX
        var tZ = targetZ
        if (!isTileWalkable(tX, tZ)) {
            val closest = findClosestWalkable(tX, tZ)
            tX = closest.first
            tZ = closest.second
        }

        val minDists = Array(size) { FloatArray(size) { Float.MAX_VALUE } }
        val pq = java.util.PriorityQueue<Node>()
        
        minDists[sX][sZ] = 0f
        pq.add(Node(sX, sZ, 0f, null))

        val dirs = arrayOf(
            Pair(1, 0), Pair(-1, 0), Pair(0, 1), Pair(0, -1),
            Pair(1, 1), Pair(1, -1), Pair(-1, 1), Pair(-1, -1)
        )

        var destinationNode: Node? = null

        while (pq.isNotEmpty()) {
            val curr = pq.poll() ?: continue
            if (curr.dist > minDists[curr.x][curr.z]) continue

            if (curr.x == tX && curr.z == tZ) {
                destinationNode = curr
                break
            }

            for (dir in dirs) {
                val nx = curr.x + dir.first
                val nz = curr.z + dir.second
                if (isTileWalkable(nx, nz)) {
                    // No diagonal corner-cutting through solid walls.
                    if (dir.first != 0 && dir.second != 0 &&
                        (!isTileWalkable(curr.x + dir.first, curr.z) ||
                            !isTileWalkable(curr.x, curr.z + dir.second))) continue
                    // Orthogonal = 1.0, Diagonal = 1.414
                    val stepCost = if (dir.first != 0 && dir.second != 0) 1.4142f else 1.0f
                    val nextDist = curr.dist + stepCost
                    if (nextDist < minDists[nx][nz]) {
                        minDists[nx][nz] = nextDist
                        pq.add(Node(nx, nz, nextDist, curr))
                    }
                }
            }
        }

        val path = mutableListOf<Vector3D>()
        var temp = destinationNode
        while (temp != null) {
            path.add(0, Vector3D(temp.x.toFloat() - bound, floorY + 1.5f, temp.z.toFloat() - bound))
            temp = temp.parent
        }

        return path
    }

    private fun findClosestWalkable(gridX: Int, gridZ: Int): Pair<Int, Int> {
        var bestX = gridX
        var bestZ = gridZ
        var minDist = Float.MAX_VALUE
        for (x in 0 until size) {
            for (z in 0 until size) {
                if (isWalkable[x][z]) {
                    val d = (x - gridX) * (x - gridX) + (z - gridZ) * (z - gridZ)
                    if (d < minDist) {
                        minDist = d.toFloat()
                        bestX = x
                        bestZ = z
                    }
                }
            }
        }
        return Pair(bestX, bestZ)
    }
}
