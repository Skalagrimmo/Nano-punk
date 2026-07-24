package com.example.engine

import kotlin.math.floor

class WorldGenerationPlugin(private val level: ProceduralLevel) {
    private val loadedChunks = mutableSetOf<Pair<Int, Int>>()
    private val chunkSize = 8f
    
    // Cache for already calculated chunk line definitions to avoid recomputing
    private val chunkCache = mutableMapOf<Pair<Int, Int>, List<Line3D>>()

    fun clear() {
        loadedChunks.clear()
        chunkCache.clear()
    }

    fun update(playerX: Float, playerZ: Float, engine: GameEngine? = null) {
        val currentChunkX = floor(playerX / chunkSize).toInt()
        val currentChunkZ = floor(playerZ / chunkSize).toInt()

        val desiredChunks = mutableSetOf<Pair<Int, Int>>()
        // Visible region of 2 chunks around the player
        val range = 2
        for (dx in -range..range) {
            for (dz in -range..range) {
                desiredChunks.add(Pair(currentChunkX + dx, currentChunkZ + dz))
            }
        }

        // 1. Unload chunks that are out of bounds or no longer desired
        val toUnload = loadedChunks.filter { it !in desiredChunks }
        toUnload.forEach { chunk ->
            unloadChunk(chunk.first, chunk.second)
        }
        loadedChunks.removeAll(toUnload.toSet())

        // 2. Load newly visible chunks
        desiredChunks.forEach { chunk ->
            if (chunk !in loadedChunks) {
                loadChunk(chunk.first, chunk.second, engine)
                loadedChunks.add(chunk)
            }
        }
    }

    private fun loadChunk(cx: Int, cz: Int, engine: GameEngine? = null) {
        // Retrieve from cache if available
        val cached = chunkCache[Pair(cx, cz)]
        if (cached != null) {
            level.lines.addAll(cached)
            return
        }

        if (engine != null) {
            engine.triggerChunkLoading()
        }

        val xStart = cx * chunkSize
        val xEnd = (cx + 1) * chunkSize
        val zStart = cz * chunkSize
        val zEnd = (cz + 1) * chunkSize

        // Map boundary check: Our grid spans -20f to 20f
        if (xStart > 20f || xEnd < -20f || zStart > 20f || zEnd < -20f) return

        val chunkLines = mutableListOf<Line3D>()

        // 1. Generate local grid segments for this chunk
        for (fIndex in level.floorHeights.indices) {
            val y = level.floorHeights[fIndex]
            
            // Generate vertical grid lines (constant X) within this chunk
            for (x in -20..20 step 4) {
                val xf = x.toFloat()
                if (xf in xStart..xEnd) {
                    val zMin = maxOf(-20f, zStart)
                    val zMax = minOf(20f, zEnd)
                    if (zMin < zMax) {
                        chunkLines.add(Line3D(Vector3D(xf, y, zMin), Vector3D(xf, y, zMax), 0, cx, cz))
                    }
                }
            }
            
            // Generate horizontal grid lines (constant Z) within this chunk
            for (z in -20..20 step 4) {
                val zf = z.toFloat()
                if (zf in zStart..zEnd) {
                    val xMin = maxOf(-20f, xStart)
                    val xMax = minOf(20f, xEnd)
                    if (xMin < xMax) {
                        chunkLines.add(Line3D(Vector3D(xMin, y, zf), Vector3D(xMax, y, zf), 0, cx, cz))
                    }
                }
            }

            // 2. Generate room partition lines that intersect this chunk
            generateRoomPartitionsForChunk(chunkLines, cx, cz, y, xStart, xEnd, zStart, zEnd)
        }

        // Save to cache to optimize future loads
        chunkCache[Pair(cx, cz)] = chunkLines
        level.lines.addAll(chunkLines)
    }

    private fun generateRoomPartitionsForChunk(
        chunkLines: MutableList<Line3D>,
        cx: Int,
        cz: Int,
        y: Float,
        xStart: Float,
        xEnd: Float,
        zStart: Float,
        zEnd: Float
    ) {
        val y2 = y + 6f

        fun addSegmentIfInChunk(p1: Vector3D, p2: Vector3D, colorType: Int) {
            val minX = minOf(p1.x, p2.x)
            val maxX = maxOf(p1.x, p2.x)
            val minZ = minOf(p1.z, p2.z)
            val maxZ = maxOf(p1.z, p2.z)
            
            if (maxX >= xStart && minX <= xEnd && maxZ >= zStart && minZ <= zEnd) {
                chunkLines.add(Line3D(p1, p2, colorType, cx, cz))
            }
        }

        // Left Lab (X: -16 to -8, Z: -16 to -4)
        addSegmentIfInChunk(Vector3D(-16f, y, -16f), Vector3D(-16f, y, -4f), 0)
        addSegmentIfInChunk(Vector3D(-16f, y, -4f), Vector3D(-8f, y, -4f), 0)
        addSegmentIfInChunk(Vector3D(-8f, y, -4f), Vector3D(-8f, y, -16f), 0)
        
        addSegmentIfInChunk(Vector3D(-16f, y2, -16f), Vector3D(-16f, y2, -4f), 0)
        addSegmentIfInChunk(Vector3D(-16f, y2, -4f), Vector3D(-8f, y2, -4f), 0)
        addSegmentIfInChunk(Vector3D(-8f, y2, -4f), Vector3D(-8f, y2, -16f), 0)

        addSegmentIfInChunk(Vector3D(-16f, y, -4f), Vector3D(-16f, y2, -4f), 3)
        addSegmentIfInChunk(Vector3D(-8f, y, -4f), Vector3D(-8f, y2, -4f), 3)

        // Right Vault (X: 8 to 16, Z: 8 to 16)
        addSegmentIfInChunk(Vector3D(8f, y, 8f), Vector3D(16f, y, 8f), 0)
        addSegmentIfInChunk(Vector3D(16f, y, 8f), Vector3D(16f, y, 16f), 0)
        addSegmentIfInChunk(Vector3D(16f, y, 16f), Vector3D(8f, y, 16f), 0)

        addSegmentIfInChunk(Vector3D(8f, y2, 8f), Vector3D(16f, y2, 8f), 0)
        addSegmentIfInChunk(Vector3D(16f, y2, 8f), Vector3D(16f, y2, 16f), 0)
        addSegmentIfInChunk(Vector3D(16f, y2, 16f), Vector3D(8f, y2, 16f), 0)

        addSegmentIfInChunk(Vector3D(8f, y, 8f), Vector3D(8f, y2, 8f), 3)
        addSegmentIfInChunk(Vector3D(16f, y, 8f), Vector3D(16f, y2, 8f), 3)
    }

    private fun unloadChunk(cx: Int, cz: Int) {
        level.lines.removeAll { it.chunkX == cx && it.chunkZ == cz }
    }
}
