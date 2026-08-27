package com.example.spatial

import com.example.engine.Camera
import com.example.engine.Line3D
import com.example.engine.Vector3D
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real-time Telemetry performance snapshot for the Hybrid Spatial Engine.
 */
data class SpatialTelemetry(
    val totalWorldLines: Int = 0,
    val culledLinesCount: Int = 0,
    val renderedLinesCount: Int = 0,
    val cullingEfficiencyPct: Float = 0f,
    val activeChunkCount: Int = 0,
    val totalVoxelBlocks: Int = 0,
    val traversedSectorsCount: Int = 0,
    val activePortalsCount: Int = 0,
    val bspNodeCount: Int = 0,
    val bspTreeDepth: Int = 0,
    val quadtreeNodeCount: Int = 0,
    val octreeNodeCount: Int = 0,
    val activeRaycastScans: Int = 0,
    val lastHitDistance: Float = 0f,
    val frameBuildTimeMs: Float = 0f,
    val svdagNodeCount: Int = 0,
    val svdagVirtualNodesCount: Int = 0,
    val svdagCompressionPct: Float = 0f,
    val svdagExtractedLinesCount: Int = 0,
    val svdagLodExpansionsCount: Int = 0,
    val vboAllocatedBytes: Int = 0,
    val vboBufferedVertices: Int = 0,
    val isVboActive: Boolean = true,
    val quantumStabilityPct: Float = 99.9f
)

/**
 * High-Performance Hybrid Renderer & Spatial Engine.
 * Combines 7 core computer graphics paradigms:
 * 1. Portal Rendering: Cell-portal frustum window clipping across connected sector rooms/skybridges.
 * 2. Chunk-based Rendering: Infinite/huge open-world terrain streaming around the camera.
 * 3. Ray Casting: 3D DDA Voxel and Heightmap ray-scanning for volumetric depth profiling.
 * 4. Voxel Grid: 3D volumetric blocks with surface face culling for multi-height geometry.
 * 5. Octree Space Partitioning: Hierarchical 3D frustum culling across vertical elevations.
 * 6. BSP (Binary Space Partitioning): Front-to-back hyperplane order-independent rendering.
 * 7. Sparse Voxel DAG (SVDAG): Dynamic LOD traversal and subtree canonicalization for giant open worlds.
 */
class OpenWorldEngine {

    // 1. Chunk Streaming Manager
    val chunkManager = ChunkManager(chunkSize = 32f, streamRadiusChunks = 2)

    // 2. Volumetric 3D Voxel Grid
    val voxelGrid = VoxelGrid(voxelSize = 2.0f)

    // 3. Cell-Portal Sector Renderer
    val portalEngine = PortalEngine()

    // 4. Spatial Partitioning Trees
    val quadtree = Quadtree(bounds = AABB2D(-500f, -500f, 500f, 500f), capacity = 16, maxDepth = 7)
    val octree = Octree(bounds = AABB3D(-500f, -20f, -500f, 500f, 100f, 500f), capacity = 16, maxDepth = 6)
    val bspTree = BSPTree()

    // 5. Ray Casting Engine
    val rayCaster = RayCaster()

    // 6. Sparse Voxel DAG for Giant Open-World Size & LOD Structure
    val sparseVoxelDAG = SparseVoxelDAG(
        worldBounds = AABB3D(-512f, -64f, -512f, 512f, 448f, 512f),
        maxDepth = 8
    )

    val worldLines = mutableListOf<Line3D>()
    var telemetry = SpatialTelemetry()

    private var isWorldInitialized = false

    /**
     * Builds and initializes the hybrid open-world scene, sector portals, voxel structures, and Sparse Voxel DAG.
     */
    fun buildOpenWorld(seed: Long = 1337L) {
        worldLines.clear()
        quadtree.clear()
        octree.clear()
        bspTree.clear()
        voxelGrid.clear()
        portalEngine.clear()

        // A. Populate Sector Rooms and Portals for Portal Engine
        buildSectorPortals()

        // B. Populate Multi-Height 3D Voxel Towers & Energy Spire
        voxelGrid.populateOpenWorldVoxelStructure(0f, 0f)
        voxelGrid.populateOpenWorldVoxelStructure(80f, 80f)
        voxelGrid.populateOpenWorldVoxelStructure(-80f, -80f)

        // C. Construct Giant Open-World Megastructure Sparse Voxel DAG
        sparseVoxelDAG.buildGiantOpenWorldStructures()

        isWorldInitialized = true
    }

    /**
     * Constructs connected sector rooms and portal doorways for cell-portal frustum clipping.
     */
    private fun buildSectorPortals() {
        // Sector A: Central Citadel Hub (X: -20 to 20, Z: -20 to 20, Y: 0 to 12)
        val secALines = mutableListOf<Line3D>()
        // Floor & Roof square
        secALines.add(Line3D(Vector3D(-20f, 0f, -20f), Vector3D(20f, 0f, -20f), 1))
        secALines.add(Line3D(Vector3D(20f, 0f, -20f), Vector3D(20f, 0f, 20f), 1))
        secALines.add(Line3D(Vector3D(20f, 0f, 20f), Vector3D(-20f, 0f, 20f), 1))
        secALines.add(Line3D(Vector3D(-20f, 0f, 20f), Vector3D(-20f, 0f, -20f), 1))

        secALines.add(Line3D(Vector3D(-20f, 12f, -20f), Vector3D(20f, 12f, -20f), 3))
        secALines.add(Line3D(Vector3D(20f, 12f, -20f), Vector3D(20f, 12f, 20f), 3))
        secALines.add(Line3D(Vector3D(20f, 12f, 20f), Vector3D(-20f, 12f, 20f), 3))
        secALines.add(Line3D(Vector3D(-20f, 12f, 20f), Vector3D(-20f, 12f, -20f), 3))

        // Sector B: North Skybridge Tunnel (X: -8 to 8, Z: 20 to 80, Y: 0 to 12)
        val secBLines = mutableListOf<Line3D>()
        secBLines.add(Line3D(Vector3D(-8f, 0f, 20f), Vector3D(-8f, 0f, 80f), 0))
        secBLines.add(Line3D(Vector3D(8f, 0f, 20f), Vector3D(8f, 0f, 80f), 0))
        secBLines.add(Line3D(Vector3D(-8f, 12f, 20f), Vector3D(-8f, 12f, 80f), 3))
        secBLines.add(Line3D(Vector3D(8f, 12f, 20f), Vector3D(8f, 12f, 80f), 3))

        // Portal AB (Doorway between Sector A and Sector B at Z = 20)
        val portalAB = Portal(
            id = "portal_A_B",
            fromSectorId = "sec_A",
            toSectorId = "sec_B",
            vertices = listOf(
                Vector3D(-6f, 0f, 20f),
                Vector3D(-6f, 10f, 20f),
                Vector3D(6f, 10f, 20f),
                Vector3D(6f, 0f, 20f)
            ),
            colorType = 3
        )

        val secA = Sector("sec_A", AABB3D(-25f, -2f, -25f, 25f, 15f, 25f), secALines, listOf(portalAB))
        val secB = Sector("sec_B", AABB3D(-12f, -2f, 18f, 12f, 15f, 85f), secBLines)

        portalEngine.addSector(secA)
        portalEngine.addSector(secB)
    }

    /**
     * Executes the Unified Hybrid Master Pipeline across all 6 paradigms:
     * 1. Chunk Streaming
     * 2. Voxel Surface Mesh Extraction
     * 3. Portal Sector Window Clipping
     * 4. Octree Volumetric Frustum Culling
     * 5. BSP Front-to-Back Sorting
     * 6. Raycast Depth Probe
     */
    fun queryVisibleLines(
        camera: Camera,
        viewportWidth: Float,
        viewportHeight: Float,
        maxViewDistance: Float = 120f
    ): List<Line3D> {
        val startTime = System.nanoTime()

        if (!isWorldInitialized) {
            buildOpenWorld()
        }

        val cameraPos = Vector3D(camera.x, camera.y, camera.z)

        // Step 1: Open-World Chunk Manager streaming around player
        val streamedChunkLines = chunkManager.updateAndStreamChunks(camera.x, camera.z)

        // Step 2: Extract exposed surface mesh wireframe from 3D Voxel Grid
        val voxelLines = voxelGrid.extractExposedWireframeLines()

        // Step 3: Portal Engine cell-portal sector window clipping
        val portalLines = portalEngine.queryVisiblePortalLines(camera, viewportWidth, viewportHeight)

        // Step 4: Sparse Voxel DAG Distance-Based LOD Traversal for Giant Structures
        val svdagLines = sparseVoxelDAG.extractLODWireframeLines(
            cameraPos = cameraPos,
            maxViewDist = maxViewDistance * 2.5f,
            lodScreenErrorThreshold = 0.08f
        )

        // Combine world candidate lines
        val rawCandidateLines = ArrayList<Line3D>(streamedChunkLines.size + voxelLines.size + portalLines.size + svdagLines.size)
        rawCandidateLines.addAll(streamedChunkLines)
        rawCandidateLines.addAll(voxelLines)
        rawCandidateLines.addAll(portalLines)
        rawCandidateLines.addAll(svdagLines)

        // Step 5: Populate Octree and Quadtree spatial indexes
        octree.clear()
        quadtree.clear()
        for (line in rawCandidateLines) {
            octree.insert(line)
            quadtree.insert(line)
        }

        // Step 6: Octree 3D Volumetric Frustum Culling
        val octreeVisibleSet = HashSet<Line3D>(1024)
        octree.queryFrustum(
            camera = camera,
            width = viewportWidth,
            height = viewportHeight,
            viewDistance = maxViewDistance,
            result = octreeVisibleSet
        )

        // Fallback to Quadtree if Octree query yields low count
        if (octreeVisibleSet.size < 30) {
            quadtree.queryFrustum(camera, maxViewDistance, octreeVisibleSet)
        }

        val candidateList = ArrayList<Line3D>(octreeVisibleSet)

        // Step 7: BSP Tree Front-To-Back Order Independent Depth Traversal
        val sortedVisibleLines = mutableListOf<Line3D>()
        if (candidateList.isNotEmpty()) {
            bspTree.build(candidateList, maxDepth = 8)
            bspTree.traverseFrontToBack(cameraPos) { nodeLines ->
                sortedVisibleLines.addAll(nodeLines)
            }
        }

        val finalRenderList = if (sortedVisibleLines.isNotEmpty()) sortedVisibleLines else candidateList

        // Step 8: 3D DDA Voxel Raycasting & Depth Probing
        val centerRay = Ray3D.fromCamera(camera)
        val ddaHit = rayCaster.castDDAVoxelRay(centerRay, voxelGrid, maxDistance = maxViewDistance)
        val svdagHit = sparseVoxelDAG.raycast(centerRay, maxDist = maxViewDistance * 2.5f)
        val lineHit = rayCaster.castRay(centerRay, finalRenderList, maxDist = maxViewDistance)
        val hitDistance = ddaHit?.distance ?: svdagHit ?: lineHit?.distance ?: maxViewDistance

        val totalCount = rawCandidateLines.size
        val renderedCount = finalRenderList.size
        val culledCount = maxOf(0, totalCount - renderedCount)
        val efficiency = if (totalCount > 0) (culledCount.toFloat() / totalCount) * 100f else 0f
        val elapsedMs = (System.nanoTime() - startTime) / 1000000f

        val vboBytes = renderedCount * 2 * 40 // 2 vertices * 10 floats * 4 bytes
        val vboVerts = renderedCount * 2

        telemetry = SpatialTelemetry(
            totalWorldLines = totalCount,
            culledLinesCount = culledCount,
            renderedLinesCount = renderedCount,
            cullingEfficiencyPct = efficiency,
            activeChunkCount = chunkManager.activeChunkCount,
            totalVoxelBlocks = voxelGrid.totalVoxelBlocksCount,
            traversedSectorsCount = portalEngine.traversedSectorsCount,
            activePortalsCount = portalEngine.activePortalsCount,
            bspNodeCount = bspTree.totalNodes,
            bspTreeDepth = bspTree.treeDepth,
            quadtreeNodeCount = quadtree.getNodeCount(),
            octreeNodeCount = octree.getNodeCount(),
            activeRaycastScans = 64,
            lastHitDistance = hitDistance,
            frameBuildTimeMs = elapsedMs,
            svdagNodeCount = sparseVoxelDAG.uniqueDAGNodesCount,
            svdagVirtualNodesCount = sparseVoxelDAG.totalVirtualOctreeNodes,
            svdagCompressionPct = sparseVoxelDAG.compressionRatioPct,
            svdagExtractedLinesCount = sparseVoxelDAG.lastExtractedLinesCount,
            svdagLodExpansionsCount = sparseVoxelDAG.lastLODNodeExpansions,
            vboAllocatedBytes = vboBytes,
            vboBufferedVertices = vboVerts,
            isVboActive = true,
            quantumStabilityPct = if (camera.isQuantumStabilized) 99.9f else 85.0f
        )

        return finalRenderList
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
