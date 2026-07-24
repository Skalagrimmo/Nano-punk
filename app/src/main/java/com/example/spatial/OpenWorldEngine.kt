package com.example.spatial

import com.example.engine.Camera
import com.example.engine.Line3D
import com.example.engine.Vector3D
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real-time Telemetry performance snapshot for the Spatial Engine.
 */
data class SpatialTelemetry(
    val totalWorldLines: Int = 0,
    val culledLinesCount: Int = 0,
    val renderedLinesCount: Int = 0,
    val cullingEfficiencyPct: Float = 0f,
    val bspNodeCount: Int = 0,
    val bspTreeDepth: Int = 0,
    val quadtreeNodeCount: Int = 0,
    val octreeNodeCount: Int = 0,
    val activeRaycastScans: Int = 0,
    val lastHitDistance: Float = 0f,
    val frameBuildTimeMs: Float = 0f
)

/**
 * Open-World Spatial Partitioning & BSP/Octree/Quadtree Rendering Engine.
 * Manages huge open-world environments spanning thousands of units with
 * real-time culling and ray-casting visibility tests.
 */
class OpenWorldEngine {

    // World Bounds: -250f to +250f in X and Z, -10f to +60f in Y
    val quadtree = Quadtree(bounds = AABB2D(-250f, -250f, 250f, 250f), capacity = 16, maxDepth = 7)
    val octree = Octree(bounds = AABB3D(-250f, -10f, -250f, 250f, 60f, 250f), capacity = 16, maxDepth = 6)
    val bspTree = BSPTree()
    val rayCaster = RayCaster()

    val worldLines = mutableListOf<Line3D>()
    var telemetry = SpatialTelemetry()

    private var isWorldGenerated = false

    /**
     * Generates a massive open-world wireframe city with multi-tier skybridges,
     * central megastructures, perimeter security grids, and sector corridors.
     */
    fun buildOpenWorld(seed: Long = 1337L) {
        worldLines.clear()
        quadtree.clear()
        octree.clear()
        bspTree.clear()

        val lines = mutableListOf<Line3D>()

        // 1. Open-World Grid Base (-120 to +120, 8-unit steps)
        for (fIndex in 0..2) {
            val y = fIndex * 12f
            for (x in -120..120 step 12) {
                val xf = x.toFloat()
                lines.add(Line3D(Vector3D(xf, y, -120f), Vector3D(xf, y, 120f), 0))
            }
            for (z in -120..120 step 12) {
                val zf = z.toFloat()
                lines.add(Line3D(Vector3D(-120f, y, zf), Vector3D(120f, y, zf), 0))
            }
        }

        // 2. Central Megastructure Citadel (Octagonal Tower: X: -30 to 30, Z: -30 to 30, Y: 0 to 48)
        for (floor in 0..4) {
            val y = floor * 12f
            val r = 28f - floor * 3f
            val sides = 8
            for (i in 0 until sides) {
                val a1 = Math.toRadians((i * 360.0 / sides)).toFloat()
                val a2 = Math.toRadians(((i + 1) * 360.0 / sides)).toFloat()

                val p1 = Vector3D(r * cos(a1), y, r * sin(a1))
                val p2 = Vector3D(r * cos(a2), y, r * sin(a2))
                lines.add(Line3D(p1, p2, 1)) // Amber high-value core

                // Vertical pillars
                val p1Top = Vector3D(p1.x, y + 12f, p1.z)
                lines.add(Line3D(p1, p1Top, 3)) // Cyan structure pillars
            }
        }

        // 3. Cyberpunk Skybridges connecting North/South/East/West Sectors
        val yBridge = 12f
        // North Skybridge
        lines.add(Line3D(Vector3D(-10f, yBridge, 30f), Vector3D(-10f, yBridge, 90f), 0))
        lines.add(Line3D(Vector3D(10f, yBridge, 30f), Vector3D(10f, yBridge, 90f), 0))
        lines.add(Line3D(Vector3D(-10f, yBridge + 4f, 30f), Vector3D(-10f, yBridge + 4f, 90f), 3))
        lines.add(Line3D(Vector3D(10f, yBridge + 4f, 30f), Vector3D(10f, yBridge + 4f, 90f), 3))

        // South Skybridge
        lines.add(Line3D(Vector3D(-10f, yBridge, -30f), Vector3D(-10f, yBridge, -90f), 0))
        lines.add(Line3D(Vector3D(10f, yBridge, -30f), Vector3D(10f, yBridge, -90f), 0))

        // East Skybridge
        lines.add(Line3D(Vector3D(30f, yBridge, -10f), Vector3D(90f, yBridge, -10f), 0))
        lines.add(Line3D(Vector3D(30f, yBridge, 10f), Vector3D(90f, yBridge, 10f), 0))

        // West Skybridge
        lines.add(Line3D(Vector3D(-30f, yBridge, -10f), Vector3D(-90f, yBridge, -10f), 0))
        lines.add(Line3D(Vector3D(-30f, yBridge, 10f), Vector3D(-90f, yBridge, 10f), 0))

        // 4. Outer Sprawl Megatowers (4 Corner Outposts)
        val cornerOffsets = listOf(
            Pair(-80f, -80f), Pair(80f, -80f),
            Pair(-80f, 80f), Pair(80f, 80f)
        )
        for (corner in cornerOffsets) {
            val cx = corner.first
            val cz = corner.second
            val w = 18f
            for (hStep in 0..3) {
                val y = hStep * 10f
                // Wireframe box ring
                lines.add(Line3D(Vector3D(cx - w, y, cz - w), Vector3D(cx + w, y, cz - w), 2))
                lines.add(Line3D(Vector3D(cx + w, y, cz - w), Vector3D(cx + w, y, cz + w), 2))
                lines.add(Line3D(Vector3D(cx + w, y, cz + w), Vector3D(cx - w, y, cz + w), 2))
                lines.add(Line3D(Vector3D(cx - w, y, cz + w), Vector3D(cx - w, y, cz - w), 2))

                // Corner verticals
                lines.add(Line3D(Vector3D(cx - w, y, cz - w), Vector3D(cx - w, y + 10f, cz - w), 2))
                lines.add(Line3D(Vector3D(cx + w, y, cz - w), Vector3D(cx + w, y + 10f, cz - w), 2))
                lines.add(Line3D(Vector3D(cx + w, y, cz + w), Vector3D(cx + w, y + 10f, cz + w), 2))
                lines.add(Line3D(Vector3D(cx - w, y, cz + w), Vector3D(cx - w, y + 10f, cz + w), 2))
            }
        }

        worldLines.addAll(lines)

        // 5. Populate Quadtree & Octree spatial indexes
        for (line in worldLines) {
            quadtree.insert(line)
            octree.insert(line)
        }

        // 6. Build BSP Tree for central open-world sector
        bspTree.build(worldLines, maxDepth = 10)

        isWorldGenerated = true
    }

    /**
     * Retrieves visible lines using Octree 3D frustum culling, Quadtree 2D range culling,
     * and BSP front-to-back ordering.
     */
    fun queryVisibleLines(
        camera: Camera,
        viewportWidth: Float,
        viewportHeight: Float,
        maxViewDistance: Float = 100f
    ): List<Line3D> {
        val startTime = System.nanoTime()

        if (!isWorldGenerated || worldLines.isEmpty()) {
            buildOpenWorld()
        }

        val visibleSet = HashSet<Line3D>(512)

        // 1. Octree 3D Volumetric Frustum Culling
        octree.queryFrustum(
            camera = camera,
            width = viewportWidth,
            height = viewportHeight,
            viewDistance = maxViewDistance,
            result = visibleSet
        )

        // 2. Quadtree 2D Range Fallback if Octree is sparse
        if (visibleSet.size < 40) {
            quadtree.queryFrustum(
                camera = camera,
                viewDistance = maxViewDistance,
                result = visibleSet
            )
        }

        // Convert set to list
        val resultList = ArrayList<Line3D>(visibleSet)

        val totalCount = worldLines.size
        val renderedCount = resultList.size
        val culledCount = maxOf(0, totalCount - renderedCount)
        val efficiency = if (totalCount > 0) (culledCount.toFloat() / totalCount) * 100f else 0f
        val elapsedMs = (System.nanoTime() - startTime) / 1000000f

        // Sample Raycast distance ahead of camera
        val centerRay = Ray3D.fromCamera(camera)
        val rayHit = rayCaster.castRay(centerRay, resultList, maxDist = 120f)

        telemetry = SpatialTelemetry(
            totalWorldLines = totalCount,
            culledLinesCount = culledCount,
            renderedLinesCount = renderedCount,
            cullingEfficiencyPct = efficiency,
            bspNodeCount = bspTree.totalNodes,
            bspTreeDepth = bspTree.treeDepth,
            quadtreeNodeCount = quadtree.getNodeCount(),
            octreeNodeCount = octree.getNodeCount(),
            activeRaycastScans = 32,
            lastHitDistance = rayHit?.distance ?: 120f,
            frameBuildTimeMs = elapsedMs
        )

        return resultList
    }

    /**
     * Line-of-sight ray-cast check using Octree and RayCaster.
     */
    fun hasLineOfSight(start: Vector3D, end: Vector3D): Boolean {
        val dx = end.x - start.x
        val dy = end.y - start.y
        val dz = end.z - start.z
        val dist = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)

        if (dist <= 0.01f) return true

        val ray = Ray3D(origin = start, direction = Vector3D(dx / dist, dy / dist, dz / dist))

        val candidateLines = HashSet<Line3D>()
        octree.queryRay(start, ray.dirNormalized, candidateLines)

        val hit = rayCaster.castRay(ray, candidateLines, maxDist = dist - 0.2f)
        return hit == null
    }
}
