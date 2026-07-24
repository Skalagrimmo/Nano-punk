package com.example.spatial

import com.example.engine.Line3D
import com.example.engine.Vector3D
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

data class ChunkKey(val x: Int, val z: Int)

class TerrainChunk(
    val key: ChunkKey,
    val bounds: AABB3D,
    val lines: List<Line3D>
)

/**
 * Open-World Chunk-based Streaming Engine.
 * Dynamically streams 32x32 unit chunks around the player to enable infinite/huge scale
 * multi-tier open-world exploration with zero memory bloat.
 */
class ChunkManager(
    val chunkSize: Float = 32f,
    val streamRadiusChunks: Int = 2
) {
    private val loadedChunks = mutableMapOf<ChunkKey, TerrainChunk>()
    var activeChunkCount: Int = 0
    private var lastCenterKey: ChunkKey? = null
    private var cachedActiveLines: List<Line3D>? = null

    fun clear() {
        loadedChunks.clear()
        activeChunkCount = 0
        lastCenterKey = null
        cachedActiveLines = null
    }

    /**
     * Converts world X, Z coordinates to chunk grid coordinates.
     */
    fun worldToChunkKey(worldX: Float, worldZ: Float): ChunkKey {
        val cx = floor(worldX / chunkSize).toInt()
        val cz = floor(worldZ / chunkSize).toInt()
        return ChunkKey(cx, cz)
    }

    /**
     * Updates active chunks based on camera position and returns all visible lines
     * across active chunks within the streaming radius.
     */
    fun updateAndStreamChunks(playerX: Float, playerZ: Float): List<Line3D> {
        val centerKey = worldToChunkKey(playerX, playerZ)
        if (centerKey == lastCenterKey && cachedActiveLines != null) {
            return cachedActiveLines!!
        }

        val neededKeys = mutableSetOf<ChunkKey>()

        for (dx in -streamRadiusChunks..streamRadiusChunks) {
            for (dz in -streamRadiusChunks..streamRadiusChunks) {
                neededKeys.add(ChunkKey(centerKey.x + dx, centerKey.z + dz))
            }
        }

        // Evict chunks outside stream radius
        loadedChunks.keys.retainAll(neededKeys)

        // Generate missing active chunks
        for (key in neededKeys) {
            if (!loadedChunks.containsKey(key)) {
                loadedChunks[key] = generateProceduralChunk(key)
            }
        }

        activeChunkCount = loadedChunks.size

        val activeLines = ArrayList<Line3D>(loadedChunks.size * 128)
        for (chunk in loadedChunks.values) {
            activeLines.addAll(chunk.lines)
        }

        lastCenterKey = centerKey
        cachedActiveLines = activeLines
        return activeLines
    }

    /**
     * Generates a procedural 3D multi-height wireframe chunk with skybridges, roads,
     * building towers, and subterranean energy conduits.
     */
    private fun generateProceduralChunk(key: ChunkKey): TerrainChunk {
        val lines = mutableListOf<Line3D>()

        val minX = key.x * chunkSize
        val minZ = key.z * chunkSize
        val maxX = minX + chunkSize
        val maxZ = minZ + chunkSize
        val bounds = AABB3D(minX, -10f, minZ, maxX, 60f, maxZ)

        val hash = (key.x * 73856093L) xor (key.z * 19349663L)
        val seed = kotlin.math.abs(hash.toInt())

        // 1. Base Multi-height Ground Grid
        val gridStep = 8f
        val stepCount = (chunkSize / gridStep).toInt()

        for (i in 0..stepCount) {
            val offset = i * gridStep
            val x = minX + offset
            val z = minZ + offset

            // Ground level Y = 0
            lines.add(Line3D(Vector3D(x, 0f, minZ), Vector3D(x, 0f, maxZ), 0, key.x, key.z))
            lines.add(Line3D(Vector3D(minX, 0f, z), Vector3D(maxX, 0f, z), 0, key.x, key.z))

            // Subterranean conduit Y = -6f
            if ((i + seed) % 2 == 0) {
                lines.add(Line3D(Vector3D(x, -6f, minZ), Vector3D(x, -6f, maxZ), 1, key.x, key.z))
            }
        }

        // 2. High-Altitude Skybridge Highways (Y = 12f)
        if ((key.x + key.z) % 2 == 0) {
            val midZ = minZ + chunkSize / 2f
            lines.add(Line3D(Vector3D(minX, 12f, midZ - 3f), Vector3D(maxX, 12f, midZ - 3f), 3, key.x, key.z))
            lines.add(Line3D(Vector3D(minX, 12f, midZ + 3f), Vector3D(maxX, 12f, midZ + 3f), 3, key.x, key.z))

            // Vertical Skybridge Support Pillars
            lines.add(Line3D(Vector3D(minX + 8f, 0f, midZ), Vector3D(minX + 8f, 12f, midZ), 2, key.x, key.z))
            lines.add(Line3D(Vector3D(maxX - 8f, 0f, midZ), Vector3D(maxX - 8f, 12f, midZ), 2, key.x, key.z))
        }

        if ((key.x - key.z) % 3 == 0) {
            val midX = minX + chunkSize / 2f
            lines.add(Line3D(Vector3D(midX - 3f, 12f, minZ), Vector3D(midX - 3f, 12f, maxZ), 3, key.x, key.z))
            lines.add(Line3D(Vector3D(midX + 3f, 12f, minZ), Vector3D(midX + 3f, 12f, maxZ), 3, key.x, key.z))
        }

        // 3. Sprawl Monolith / Tower Structure in Chunk Center
        if ((seed % 3) == 0) {
            val cx = minX + chunkSize / 2f
            val cz = minZ + chunkSize / 2f
            val towerRadius = 6f
            val heightSteps = 3 + (seed % 3)

            for (h in 0..heightSteps) {
                val y = h * 10f
                val r = towerRadius * (1f - h * 0.15f)

                // Wireframe square ring
                lines.add(Line3D(Vector3D(cx - r, y, cz - r), Vector3D(cx + r, y, cz - r), 1, key.x, key.z))
                lines.add(Line3D(Vector3D(cx + r, y, cz - r), Vector3D(cx + r, y, cz + r), 1, key.x, key.z))
                lines.add(Line3D(Vector3D(cx + r, y, cz + r), Vector3D(cx - r, y, cz + r), 1, key.x, key.z))
                lines.add(Line3D(Vector3D(cx - r, y, cz + r), Vector3D(cx - r, y, cz - r), 1, key.x, key.z))

                // Vertical corner posts
                if (h < heightSteps) {
                    lines.add(Line3D(Vector3D(cx - r, y, cz - r), Vector3D(cx - r, y + 10f, cz - r), 2, key.x, key.z))
                    lines.add(Line3D(Vector3D(cx + r, y, cz - r), Vector3D(cx + r, y + 10f, cz - r), 2, key.x, key.z))
                    lines.add(Line3D(Vector3D(cx + r, y, cz + r), Vector3D(cx + r, y + 10f, cz + r), 2, key.x, key.z))
                    lines.add(Line3D(Vector3D(cx - r, y, cz + r), Vector3D(cx - r, y + 10f, cz + r), 2, key.x, key.z))
                }
            }
        }

        return TerrainChunk(key, bounds, lines)
    }
}
