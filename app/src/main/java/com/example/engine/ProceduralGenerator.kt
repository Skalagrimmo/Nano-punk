package com.example.engine

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// Seeded simple pseudo-random noise generator
class SeededRandom(var seed: Long) {
    fun nextFloat(): Float {
        seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
        return seed.toFloat() / 0x7fffffffL
    }
    fun nextRange(min: Float, max: Float): Float {
        return min + nextFloat() * (max - min)
    }
}

// 2D/3D Simple Coherent Noise for Technogenic World Generation
object NoiseGenerator {
    private val permutation = IntArray(512)
    private val p = intArrayOf(
        151,160,137,91,90,15,131,13,201,95,96,53,194,233,7,225,140,36,103,30,69,142,8,99,37,240,21,10,
        23,190, 6,148,247,120,234,75,0,26,197,62,94,252,219,203,117,35,11,32,57,177,33,88,237,149,56,
        87,174,20,125,136,171,168, 68,175,74,165,71,134,139,48,27,166,77,146,158,231,83,111,229,122,
        60,211,133,230,220,105,92,41,55,46,245,40,244,102,143,54, 65,25,63,161, 1,216,80,73,209,76,
        132,187,208, 89,18,169,200,196,135,130,116,188,159,86,164,100,109,198,173,186, 3,64,52,217,226,
        250,124,123,5,202,38,147,118,126,255,82,85,212,207,206,59,227,47,162,119,171,112,44,156,22,
        40,179,224,155,108,122,171,180,120,4,195,114,93,9,141,124,115,12,31,228,72,246,110,97,128,252,
        127,129,24,150,221,59,79,252,56,43,30,81,100,138,200,110,21,93,58,204,110,134,220,147,214,196,
        183,162,135,21,124,203,110,98,128,144,252,80,219,101,163,85,121,128,244,91,209,102,125,12,222
    )

    init {
        for (i in 0..255) {
            permutation[i] = p[i]
            permutation[256 + i] = p[i]
        }
    }

    private fun fade(t: Float): Float = t * t * t * (t * (t * 6f - 15f) + 10f)
    private fun lerp(t: Float, a: Float, b: Float): Float = a + t * (b - a)
    private fun grad(hash: Int, x: Float, y: Float, z: Float): Float {
        val h = hash and 15
        val u = if (h < 8) x else y
        val v = if (h < 4) y else if (h == 12 || h == 14) x else z
        return (if ((h and 1) == 0) u else -u) + (if ((h and 2) == 0) v else -v)
    }

    fun perlin(x: Float, y: Float, z: Float): Float {
        val X = (kotlin.math.floor(x).toInt()) and 255
        val Y = (kotlin.math.floor(y).toInt()) and 255
        val Z = (kotlin.math.floor(z).toInt()) and 255

        val xf = x - kotlin.math.floor(x)
        val yf = y - kotlin.math.floor(y)
        val zf = z - kotlin.math.floor(z)

        val u = fade(xf)
        val v = fade(yf)
        val w = fade(zf)

        val A = permutation[X] + Y
        val AA = permutation[A] + Z
        val AB = permutation[A + 1] + Z
        val B = permutation[X + 1] + Y
        val BA = permutation[B] + Z
        val BB = permutation[B + 1] + Z

        return lerp(w, lerp(v, lerp(u, grad(permutation[AA], xf, yf, zf),
                                       grad(permutation[BA], xf - 1f, yf, zf)),
                               lerp(u, grad(permutation[AB], xf, yf - 1f, zf),
                                       grad(permutation[BB], xf - 1f, yf - 1f, zf))),
                       lerp(v, lerp(u, grad(permutation[AA + 1], xf, yf, zf - 1f),
                                       grad(permutation[BA + 1], xf - 1f, yf, zf - 1f)),
                               lerp(u, grad(permutation[AB + 1], xf, yf - 1f, zf - 1f),
                                       grad(permutation[BB + 1], xf - 1f, yf - 1f, zf - 1f))))
    }
}

// Custom data types representing our entities
data class GameEntity(
    val id: String,
    val type: EntityType,
    var position: Vector3D,
    var range: Float = 2.0f,
    var active: Boolean = true,
    var value: String = "",
    var name: String = "",
    var movementRange: Float = 0f,
    var startPos: Vector3D = position,
    var patrolDir: Int = 1,
    var rotationAngle: Float = 0f,
    var isAlert: Boolean = false,
    var stunTimer: Float = 0f,
    var slowTimer: Float = 0f,
    val morphVariant: Int = -1,
    var isInvestigating: Boolean = false
) {
    // Only Genesis drones allocate a pose. Legacy entities keep their old renderer.
    private var morph: Morphogenesis.State? = null
    fun morphState(): Morphogenesis.State {
        morph?.let { return it }
        val variant=if(morphVariant>=0) morphVariant else Math.floorMod(id.hashCode(),3)
        return Morphogenesis.State(variant,id.hashCode()).also { morph=it }
    }
}

enum class EntityType {
    DRONE,      // Insane floating patrol bot (Spiked procedural octahedron)
    TERMINAL,   // Security hacking terminal / faction communication point (Cube)
    FORCEFIELD, // Laser gate blocking access (Amber/red vector mesh lines)
    ELEVATOR,   // Vertical wireframe platform moving between levels
    UPGRADE,    // Memory core or Willpower node player can absorb
    DOOR        // Mechanical wireframe doors sliding open when hacked
}

class ProceduralLevel(val genesisMode: Boolean = false) {
    val gridBound: Float get() = if (genesisMode) GenesisLayout.bound else 20f
    fun isBlocked(x: Float, z: Float, floorY: Float, radius: Float = 0.25f): Boolean =
        if (genesisMode) GenesisLayout.isBlocked(x,z,DistrictPlan.floorAtHeight(floorY),radius)
        else LevelLayout.isBlocked(x,z,radius)

    val lines = mutableListOf<Line3D>()
    val entities = mutableListOf<GameEntity>()
    
    // Map bounds
    var minX = -30f
    var maxX = 30f
    var minZ = -30f
    var maxZ = 30f
    
    // Total vertical levels
    val floorHeights = if(genesisMode) (0 until DistrictPlan.FLOORS).map { DistrictPlan.height(it) } else listOf(0f, 6f, 12f) // Multi-story vertical hub!

    fun generate(seed: Long) {
        if (genesisMode) { GenesisLayout.populate(this); return }
        lines.clear()
        entities.clear()
        
        val rand = SeededRandom(seed)

        // Generate vertical support shafts (permanent core structure)
        for (i in -15..15 step 10) {
            if (i == 5) continue // Skip center shaft for elevator
            // Main structure pillars
            lines.add(Line3D(Vector3D(i.toFloat(), 0f, -15f), Vector3D(i.toFloat(), 18f, -15f), 3))
            lines.add(Line3D(Vector3D(i.toFloat(), 0f, 15f), Vector3D(i.toFloat(), 18f, 15f), 3))
        }

        // --- ELEVATOR ---
        // Generates an elevator shaft in the center of the hub (0, 0)
        entities.add(GameEntity(
            id = "elevator_center",
            type = EntityType.ELEVATOR,
            position = Vector3D(0f, 0f, 0f),
            range = 3.0f,
            name = "NANO-LIFT ELEVATOR SHAFT",
            value = "0" // tracks floor index (0, 1, 2)
        ))
        
        // Wireframe cage for elevator
        lines.add(Line3D(Vector3D(-2.5f, 0f, -2.5f), Vector3D(-2.5f, 18f, -2.5f), 2)) // Amber elevator structural lines
        lines.add(Line3D(Vector3D(2.5f, 0f, -2.5f), Vector3D(2.5f, 18f, -2.5f), 2))
        lines.add(Line3D(Vector3D(-2.5f, 0f, 2.5f), Vector3D(-2.5f, 18f, 2.5f), 2))
        lines.add(Line3D(Vector3D(2.5f, 0f, 2.5f), Vector3D(2.5f, 18f, 2.5f), 2))

        // --- PLACING INTERACTIVE ENTITIES (Consoles, Drones, Forcefields) ---
        
        // Floor 0 Entities
        entities.add(GameEntity(
            id = "terminal_f0_power",
            type = EntityType.TERMINAL,
            position = Vector3D(-12f, 0.5f, -8f),
            name = "F0: SUBGRID CONTROL TERMINAL",
            value = "DECRYPT REQUIRED: Tap to start override"
        ))
        entities.add(GameEntity(
            id = "field_f0_lasers",
            type = EntityType.FORCEFIELD,
            position = Vector3D(8f, 3f, -5f), // Block access to upgrade
            range = 2.5f,
            name = "FORCEFIELD SEC-GRID 01"
        ))
        entities.add(GameEntity(
            id = "upgrade_f0_will",
            type = EntityType.UPGRADE,
            position = Vector3D(12f, 1f, -12f),
            range = 1.5f,
            name = "WILLPOWER AMPLIFIER CORE"
        ))
        entities.add(GameEntity(
            id = "drone_f0_patrol1",
            type = EntityType.DRONE,
            position = Vector3D(-10f, 1.5f, 10f),
            range = 3.0f,
            movementRange = 8f,
            patrolDir = 1,
            name = "HIVE-DEFENDER ALPHA"
        ))

        // Floor 1 Entities
        entities.add(GameEntity(
            id = "terminal_f1_reactor",
            type = EntityType.TERMINAL,
            position = Vector3D(12f, 6.5f, 8f),
            name = "F1: NANO-REACTOR CONSOLE",
            value = "WARNING: CORE INJECTORS UNSTABLE"
        ))
        entities.add(GameEntity(
            id = "field_f1_lasers",
            type = EntityType.FORCEFIELD,
            position = Vector3D(-8f, 9f, 6f),
            range = 2.5f,
            name = "FORCEFIELD SEC-GRID 02"
        ))
        entities.add(GameEntity(
            id = "drone_f1_patrol",
            type = EntityType.DRONE,
            position = Vector3D(0f, 7.5f, -12f),
            range = 3.0f,
            movementRange = 10f,
            patrolDir = 1,
            name = "HIVE-DEFENDER BETA"
        ))

        // Floor 2 Entities (Server Node, Faction Core dialogues)
        entities.add(GameEntity(
            id = "terminal_f2_hivecore",
            type = EntityType.TERMINAL,
            position = Vector3D(0f, 12.5f, 14f),
            name = "F2: COLLECTIVE HIVEMIND MOTHER-NODE",
            value = "ACTIVE NEURAL UPLINK DETECTED: WILLPOWER COUPLING STABLE"
        ))
        entities.add(GameEntity(
            id = "drone_f2_guardian",
            type = EntityType.DRONE,
            position = Vector3D(8f, 13.5f, 8f),
            range = 3.5f,
            movementRange = 6f,
            patrolDir = 1,
            name = "HIVE-ELITE REAPER"
        ))
    }

    fun generate_unicode_map(floorY: Float, playerPos: Vector3D? = null): List<String> {
        val size = 41 // -20 to 20 inclusive
        val grid = Array(size) { Array(size) { "·" } }

        // 1. Set outer boundary walls
        for (i in 0 until size) {
            grid[0][i] = "▓"
            grid[size - 1][i] = "▓"
            grid[i][0] = "▓"
            grid[i][size - 1] = "▓"
        }

        // Helper to convert world coordinate to grid index (0 to 40)
        fun toGrid(world: Float): Int {
            return (world + 20f).coerceIn(0f, 40f).toInt()
        }

        // 2. Set Room areas and walls
        // Left Lab (X: -16 to -8, Z: -16 to -4)
        val leftX1 = toGrid(-16f)
        val leftX2 = toGrid(-8f)
        val leftZ1 = toGrid(-16f)
        val leftZ2 = toGrid(-4f)
        for (x in leftX1..leftX2) {
            for (z in leftZ1..leftZ2) {
                if (x == leftX1 || x == leftX2 || z == leftZ2) {
                    grid[x][z] = "▓" // Room walls
                } else {
                    grid[x][z] = "◼" // Room floor
                }
            }
        }

        // Right Vault (X: 8 to 16, Z: 8 to 16)
        val rightX1 = toGrid(8f)
        val rightX2 = toGrid(16f)
        val rightZ1 = toGrid(8f)
        val rightZ2 = toGrid(16f)
        for (x in rightX1..rightX2) {
            for (z in rightZ1..rightZ2) {
                if (x == rightX2 || z == rightZ1 || z == rightZ2) {
                    grid[x][z] = "▓" // Room walls
                } else {
                    grid[x][z] = "◼" // Room floor
                }
            }
        }

        // 3. Mark corridors (paths leading to rooms and center elevator)
        for (i in 5..35) {
            // Horizontal corridor at Z=0 (grid index 20)
            if (grid[i][20] == "·") grid[i][20] = "░"
            // Vertical corridor at X=0 (grid index 20)
            if (grid[20][i] == "·") grid[20][i] = "░"
        }
        
        // Also add paths to room doors
        // Path from (12, 20) to (12, 10)
        for (z in 10..20) {
            if (grid[12][z] == "·") grid[12][z] = "░"
        }
        // Path from (28, 20) to (28, 32)
        for (z in 20..32) {
            if (grid[28][z] == "·") grid[28][z] = "░"
        }

        // 4. Place elevator
        val elevatorGridX = toGrid(0f)
        val elevatorGridZ = toGrid(0f)
        grid[elevatorGridX][elevatorGridZ] = "⛶"

        // 5. Place interactive entities on this floor
        entities.forEach { entity ->
            if (entity.active && LevelLayout.isOnFloor(entity.position.y, floorY)) {
                val gx = toGrid(entity.position.x)
                val gz = toGrid(entity.position.z)
                if (gx in 1 until size - 1 && gz in 1 until size - 1) {
                    when (entity.type) {
                        EntityType.DRONE -> grid[gx][gz] = "▲"
                        EntityType.TERMINAL -> grid[gx][gz] = "▣"
                        EntityType.FORCEFIELD -> {
                            grid[gx][gz] = "⚡"
                            if (grid[gx - 1][gz] == "·" || grid[gx - 1][gz] == "░") grid[gx - 1][gz] = "⚡"
                            if (grid[gx + 1][gz] == "·" || grid[gx + 1][gz] == "░") grid[gx + 1][gz] = "⚡"
                        }
                        EntityType.UPGRADE -> grid[gx][gz] = "★"
                        else -> {}
                    }
                }
            }
        }

        // 6. Place player icon if provided
        if (playerPos != null && kotlin.math.abs(playerPos.y - floorY) < 2.0f) {
            val px = toGrid(playerPos.x)
            val pz = toGrid(playerPos.z)
            if (px in 1 until size - 1 && pz in 1 until size - 1) {
                grid[px][pz] = "웃" // Player avatar symbol
            }
        }

        // Convert the grid to List of Strings
        return grid.map { row -> row.joinToString("") }
    }
}
