package com.example.spatial

import com.example.engine.Line3D
import com.example.engine.Vector3D

enum class VoxelType {
    AIR,
    SOLID_WALL,
    FORCEFIELD_GLASS,
    STEEL_BEAM,
    PLATFORM_DECK,
    ENERGY_CORE
}

data class VoxelCoord(val x: Int, val y: Int, val z: Int)

data class VoxelBlock(
    val type: VoxelType,
    val colorType: Int = 1
)

/**
 * 3D Volumetric Voxel Grid Engine.
 * Handles complicated multi-height 3D structures, multi-level platforms, subterranean ducts,
 * and stacked voxel architecture. Uses surface mesh extraction to cull internal voxel faces.
 */
class VoxelGrid(val voxelSize: Float = 2.0f) {
    val voxels = mutableMapOf<VoxelCoord, VoxelBlock>()
    var totalVoxelBlocksCount: Int = 0
    private var cachedWireframeLines: List<Line3D>? = null

    fun clear() {
        voxels.clear()
        totalVoxelBlocksCount = 0
        cachedWireframeLines = null
    }

    fun setVoxel(x: Int, y: Int, z: Int, type: VoxelType, colorType: Int = 1) {
        val coord = VoxelCoord(x, y, z)
        if (type == VoxelType.AIR) {
            voxels.remove(coord)
        } else {
            voxels[coord] = VoxelBlock(type, colorType)
        }
        totalVoxelBlocksCount = voxels.size
        cachedWireframeLines = null
    }

    fun getVoxel(x: Int, y: Int, z: Int): VoxelType {
        return voxels[VoxelCoord(x, y, z)]?.type ?: VoxelType.AIR
    }

    /**
     * Builds multi-tiered complex structures with varied height floors (0..20)
     */
    fun populateOpenWorldVoxelStructure(centerX: Float, centerZ: Float) {
        val baseVx = (centerX / voxelSize).toInt()
        val baseVz = (centerZ / voxelSize).toInt()

        // 1. Lower ground perimeter foundation
        for (vx in -6..6) {
            for (vz in -6..6) {
                setVoxel(baseVx + vx, 0, baseVz + vz, VoxelType.PLATFORM_DECK, 0)
            }
        }

        // 2. Multi-tier stacked voxel columns and sky platforms
        val levels = listOf(0, 4, 8, 12, 16)
        for (lvl in levels) {
            val radius = 5 - (lvl / 4)
            for (vx in -radius..radius) {
                for (vz in -radius..radius) {
                    if (kotlin.math.abs(vx) == radius || kotlin.math.abs(vz) == radius) {
                        // Outer wall pillars
                        setVoxel(baseVx + vx, lvl, baseVz + vz, VoxelType.STEEL_BEAM, 3)
                        setVoxel(baseVx + vx, lvl + 1, baseVz + vz, VoxelType.SOLID_WALL, 1)
                    }
                }
            }
        }

        // 3. Central Energy Core voxel spire
        for (vy in 0..20) {
            setVoxel(baseVx, vy, baseVz, VoxelType.ENERGY_CORE, 2)
        }
    }

    /**
     * Surface Mesh Extraction Algorithm.
     * Iterates through active voxels, evaluates 6-way neighbor occlusion,
     * and generates wireframe lines ONLY for exposed outer faces.
     */
    fun extractExposedWireframeLines(): List<Line3D> {
        cachedWireframeLines?.let { return it }

        val lines = mutableListOf<Line3D>()

        for ((coord, block) in voxels) {
            if (block.type == VoxelType.AIR) continue

            val worldX = coord.x * voxelSize
            val worldY = coord.y * voxelSize
            val worldZ = coord.z * voxelSize

            val color = block.colorType

            // 8 Box Corners
            val p000 = Vector3D(worldX, worldY, worldZ)
            val p100 = Vector3D(worldX + voxelSize, worldY, worldZ)
            val p110 = Vector3D(worldX + voxelSize, worldY + voxelSize, worldZ)
            val p010 = Vector3D(worldX, worldY + voxelSize, worldZ)

            val p001 = Vector3D(worldX, worldY, worldZ + voxelSize)
            val p101 = Vector3D(worldX + voxelSize, worldY, worldZ + voxelSize)
            val p111 = Vector3D(worldX + voxelSize, worldY + voxelSize, worldZ + voxelSize)
            val p011 = Vector3D(worldX, worldY + voxelSize, worldZ + voxelSize)

            // Check 6 Neighboring Voxels to cull internal hidden faces
            val hasFront = getVoxel(coord.x, coord.y, coord.z + 1) != VoxelType.AIR
            val hasBack = getVoxel(coord.x, coord.y, coord.z - 1) != VoxelType.AIR
            val hasLeft = getVoxel(coord.x - 1, coord.y, coord.z) != VoxelType.AIR
            val hasRight = getVoxel(coord.x + 1, coord.y, coord.z) != VoxelType.AIR
            val hasTop = getVoxel(coord.x, coord.y + 1, coord.z) != VoxelType.AIR
            val hasBottom = getVoxel(coord.x, coord.y - 1, coord.z) != VoxelType.AIR

            // Front Face (+Z)
            if (!hasFront) {
                lines.add(Line3D(p001, p101, color))
                lines.add(Line3D(p101, p111, color))
                lines.add(Line3D(p111, p011, color))
                lines.add(Line3D(p011, p001, color))
            }

            // Back Face (-Z)
            if (!hasBack) {
                lines.add(Line3D(p000, p100, color))
                lines.add(Line3D(p100, p110, color))
                lines.add(Line3D(p110, p010, color))
                lines.add(Line3D(p010, p000, color))
            }

            // Top Face (+Y)
            if (!hasTop) {
                lines.add(Line3D(p010, p110, color))
                lines.add(Line3D(p110, p111, color))
                lines.add(Line3D(p111, p011, color))
                lines.add(Line3D(p011, p010, color))
            }

            // Bottom Face (-Y)
            if (!hasBottom) {
                lines.add(Line3D(p000, p100, color))
                lines.add(Line3D(p100, p101, color))
                lines.add(Line3D(p101, p001, color))
                lines.add(Line3D(p001, p000, color))
            }

            // Left Face (-X)
            if (!hasLeft) {
                lines.add(Line3D(p000, p010, color))
                lines.add(Line3D(p010, p011, color))
                lines.add(Line3D(p011, p001, color))
                lines.add(Line3D(p001, p000, color))
            }

            // Right Face (+X)
            if (!hasRight) {
                lines.add(Line3D(p100, p110, color))
                lines.add(Line3D(p110, p111, color))
                lines.add(Line3D(p111, p101, color))
                lines.add(Line3D(p101, p100, color))
            }
        }

        cachedWireframeLines = lines
        return lines
    }
}
