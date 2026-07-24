package com.example.spatial

import com.example.engine.Line3D
import com.example.engine.Vector3D
import kotlin.math.abs

/**
 * 2D/3D Hyperplane defining a splitting boundary in space.
 * Equation: dot(normal, Point) - d = 0
 */
data class BSPPlane(
    val normal: Vector3D,
    val distance: Float
) {
    fun classifyPoint(p: Vector3D, epsilon: Float = 1e-3f): PlaneClassification {
        val dist = (normal.x * p.x + normal.y * p.y + normal.z * p.z) - distance
        return when {
            dist > epsilon -> PlaneClassification.FRONT
            dist < -epsilon -> PlaneClassification.BACK
            else -> PlaneClassification.COPLANAR
        }
    }

    fun distanceToPoint(p: Vector3D): Float {
        return (normal.x * p.x + normal.y * p.y + normal.z * p.z) - distance
    }

    companion object {
        /**
         * Creates a vertical splitting plane from a line segment (Line3D) in 2D XZ plane.
         */
        fun fromLine2D(line: Line3D): BSPPlane {
            val dx = line.end.x - line.start.x
            val dz = line.end.z - line.start.z
            val len = kotlin.math.sqrt(dx * dx + dz * dz)

            val nx = if (len > 1e-5f) -dz / len else 0f
            val nz = if (len > 1e-5f) dx / len else 1f
            val normal = Vector3D(nx, 0f, nz)

            val dist = normal.x * line.start.x + normal.z * line.start.z
            return BSPPlane(normal, dist)
        }
    }
}

enum class PlaneClassification {
    FRONT,
    BACK,
    COPLANAR,
    SPANNING
}

/**
 * Node in the Binary Space Partitioning Tree.
 */
class BSPNode(
    val plane: BSPPlane? = null,
    val coplanarLines: MutableList<Line3D> = mutableListOf(),
    var front: BSPNode? = null,
    var back: BSPNode? = null
) {
    val isLeaf: Boolean
        get() = plane == null && front == null && back == null
}

/**
 * Binary Space Partitioning (BSP) Tree Engine for order-independent
 * front-to-back rendering and fast ray-casting visibility culling.
 */
class BSPTree {
    var root: BSPNode? = null
    var totalNodes: Int = 0
    var treeDepth: Int = 0

    fun clear() {
        root = null
        totalNodes = 0
        treeDepth = 0
    }

    /**
     * Builds the BSP Tree recursively from world lines.
     */
    fun build(lines: List<Line3D>, maxDepth: Int = 12) {
        clear()
        if (lines.isEmpty()) return
        root = buildRecursive(lines, 0, maxDepth)
    }

    private fun buildRecursive(lines: List<Line3D>, currentDepth: Int, maxDepth: Int): BSPNode {
        totalNodes++
        if (currentDepth > treeDepth) {
            treeDepth = currentDepth
        }

        if (lines.isEmpty()) {
            return BSPNode()
        }

        if (lines.size <= 2 || currentDepth >= maxDepth) {
            return BSPNode(coplanarLines = lines.toMutableList())
        }

        // Select optimal splitting plane heuristic
        val bestLine = selectBestSplittingLine(lines)
        val plane = BSPPlane.fromLine2D(bestLine)

        val frontList = mutableListOf<Line3D>()
        val backList = mutableListOf<Line3D>()
        val coplanarList = mutableListOf<Line3D>()

        for (line in lines) {
            val classStart = plane.classifyPoint(line.start)
            val classEnd = plane.classifyPoint(line.end)

            when {
                classStart == PlaneClassification.COPLANAR && classEnd == PlaneClassification.COPLANAR -> {
                    coplanarList.add(line)
                }
                (classStart == PlaneClassification.FRONT || classStart == PlaneClassification.COPLANAR) &&
                (classEnd == PlaneClassification.FRONT || classEnd == PlaneClassification.COPLANAR) -> {
                    frontList.add(line)
                }
                (classStart == PlaneClassification.BACK || classStart == PlaneClassification.COPLANAR) &&
                (classEnd == PlaneClassification.BACK || classEnd == PlaneClassification.COPLANAR) -> {
                    backList.add(line)
                }
                else -> {
                    // Line spans splitting plane: Split line at intersection point
                    val splitPt = calculatePlaneIntersection(line, plane)
                    if (splitPt != null) {
                        val line1 = Line3D(line.start, splitPt, line.colorType, line.chunkX, line.chunkZ)
                        val line2 = Line3D(splitPt, line.end, line.colorType, line.chunkX, line.chunkZ)

                        if (classStart == PlaneClassification.FRONT) {
                            frontList.add(line1)
                            backList.add(line2)
                        } else {
                            backList.add(line1)
                            frontList.add(line2)
                        }
                    } else {
                        frontList.add(line)
                    }
                }
            }
        }

        val node = BSPNode(plane = plane, coplanarLines = coplanarList)
        if (frontList.isNotEmpty()) {
            node.front = buildRecursive(frontList, currentDepth + 1, maxDepth)
        }
        if (backList.isNotEmpty()) {
            node.back = buildRecursive(backList, currentDepth + 1, maxDepth)
        }
        return node
    }

    /**
     * Traverses the BSP Tree front-to-back relative to camera position.
     * Guarantees correct depth sorting without Z-buffer sorting overhead.
     */
    fun traverseFrontToBack(
        cameraPos: Vector3D,
        nodeVisitor: (List<Line3D>) -> Unit
    ) {
        val startNode = root ?: return
        traverseRecursive(startNode, cameraPos, nodeVisitor)
    }

    private fun traverseRecursive(
        node: BSPNode,
        cameraPos: Vector3D,
        visitor: (List<Line3D>) -> Unit
    ) {
        val plane = node.plane
        if (plane == null) {
            if (node.coplanarLines.isNotEmpty()) {
                visitor(node.coplanarLines)
            }
            return
        }

        val side = plane.classifyPoint(cameraPos)
        val nearChild = if (side == PlaneClassification.FRONT || side == PlaneClassification.COPLANAR) node.front else node.back
        val farChild = if (side == PlaneClassification.FRONT || side == PlaneClassification.COPLANAR) node.back else node.front

        nearChild?.let { traverseRecursive(it, cameraPos, visitor) }

        if (node.coplanarLines.isNotEmpty()) {
            visitor(node.coplanarLines)
        }

        farChild?.let { traverseRecursive(it, cameraPos, visitor) }
    }

    private fun selectBestSplittingLine(lines: List<Line3D>): Line3D {
        var bestLine = lines[0]
        var minScore = Float.MAX_VALUE

        // Sample subset of candidate lines for fast O(K*N) selection
        val step = maxOf(1, lines.size / 10)
        for (i in lines.indices step step) {
            val candidate = lines[i]
            val plane = BSPPlane.fromLine2D(candidate)

            var frontCount = 0
            var backCount = 0
            var splits = 0

            for (line in lines) {
                val s1 = plane.classifyPoint(line.start)
                val s2 = plane.classifyPoint(line.end)
                if ((s1 == PlaneClassification.FRONT && s2 == PlaneClassification.BACK) ||
                    (s1 == PlaneClassification.BACK && s2 == PlaneClassification.FRONT)) {
                    splits++
                } else if (s1 == PlaneClassification.FRONT || s2 == PlaneClassification.FRONT) {
                    frontCount++
                } else if (s1 == PlaneClassification.BACK || s2 == PlaneClassification.BACK) {
                    backCount++
                }
            }

            // Score balancing formula: minimize splits and imbalance
            val score = abs(frontCount - backCount) * 1.0f + splits * 4.0f
            if (score < minScore) {
                minScore = score
                bestLine = candidate
            }
        }
        return bestLine
    }

    private fun calculatePlaneIntersection(line: Line3D, plane: BSPPlane): Vector3D? {
        val dStart = plane.distanceToPoint(line.start)
        val dEnd = plane.distanceToPoint(line.end)
        val denom = dStart - dEnd

        if (abs(denom) < 1e-6f) return null

        val t = (dStart / denom).coerceIn(0f, 1f)
        return Vector3D(
            line.start.x + t * (line.end.x - line.start.x),
            line.start.y + t * (line.end.y - line.start.y),
            line.start.z + t * (line.end.z - line.start.z)
        )
    }
}
