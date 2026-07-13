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
    var rotationAngle: Float = 0f
)

enum class EntityType {
    DRONE,      // Insane floating patrol bot (Spiked procedural octahedron)
    TERMINAL,   // Security hacking terminal / faction communication point (Cube)
    FORCEFIELD, // Laser gate blocking access (Amber/red vector mesh lines)
    ELEVATOR,   // Vertical wireframe platform moving between levels
    UPGRADE,    // Memory core or Willpower node player can absorb
    DOOR        // Mechanical wireframe doors sliding open when hacked
}

class ProceduralLevel {
    val lines = mutableListOf<Line3D>()
    val entities = mutableListOf<GameEntity>()
    
    // Map bounds
    var minX = -30f
    var maxX = 30f
    var minZ = -30f
    var maxZ = 30f
    
    // Total vertical levels
    val floorHeights = listOf(0f, 6f, 12f) // Multi-story vertical hub!

    fun generate(seed: Long) {
        lines.clear()
        entities.clear()
        
        val rand = SeededRandom(seed)

        // Generate Floors & Grid (Vector lines)
        for (fIndex in floorHeights.indices) {
            val y = floorHeights[fIndex]
            
            // Draw floor/ceiling outer grid lines
            for (x in -20..20 step 4) {
                lines.add(Line3D(Vector3D(x.toFloat(), y, -20f), Vector3D(x.toFloat(), y, 20f), 0)) // Green grids
            }
            for (z in -20..20 step 4) {
                lines.add(Line3D(Vector3D(-20f, y, z.toFloat()), Vector3D(20f, y, z.toFloat()), 0))
            }

            // Outer wireframe wall structures
            // Pillars at corners
            lines.add(Line3D(Vector3D(-20f, y, -20f), Vector3D(-20f, y + 6f, -20f), 3)) // Cyan pillars
            lines.add(Line3D(Vector3D(20f, y, -20f), Vector3D(20f, y + 6f, -20f), 3))
            lines.add(Line3D(Vector3D(-20f, y, 20f), Vector3D(-20f, y + 6f, 20f), 3))
            lines.add(Line3D(Vector3D(20f, y, 20f), Vector3D(20f, y + 6f, 20f), 3))
            
            // Level ceiling perimeter
            lines.add(Line3D(Vector3D(-20f, y + 6f, -20f), Vector3D(20f, y + 6f, -20f), 0))
            lines.add(Line3D(Vector3D(20f, y + 6f, -20f), Vector3D(20f, y + 6f, 20f), 0))
            lines.add(Line3D(Vector3D(20f, y + 6f, 20f), Vector3D(-20f, y + 6f, 20f), 0))
            lines.add(Line3D(Vector3D(-20f, y + 6f, 20f), Vector3D(-20f, y + 6f, -20f), 0))
        }

        // Generate vertical support shafts
        for (i in -15..15 step 10) {
            if (i == 5) continue // Skip center shaft for elevator
            // Main structure pillars
            lines.add(Line3D(Vector3D(i.toFloat(), 0f, -15f), Vector3D(i.toFloat(), 18f, -15f), 3))
            lines.add(Line3D(Vector3D(i.toFloat(), 0f, 15f), Vector3D(i.toFloat(), 18f, 15f), 3))
        }

        // --- ROOM CODES & WALLS (Vertical Hub layout reminiscent of Deus Ex) ---
        // Let's create complex partitions/corridors on each floor
        // Floor 0: Desert Entrance, Terminal Room, Security Grid
        generateRoomPartitions(floorY = 0f, mapSize = 20f, rand = rand)
        // Floor 1: Central Reactor core, power lines
        generateRoomPartitions(floorY = 6f, mapSize = 20f, rand = rand)
        // Floor 2: Collective Hivemind Server Chamber
        generateRoomPartitions(floorY = 12f, mapSize = 20f, rand = rand)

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

    private fun generateRoomPartitions(floorY: Float, mapSize: Float, rand: SeededRandom) {
        // Create 2 major vector rooms per level
        // Left side lab / Server pod
        val y1 = floorY
        val y2 = floorY + 6f
        
        // Left Lab (X: -16 to -8)
        lines.add(Line3D(Vector3D(-16f, y1, -16f), Vector3D(-16f, y1, -4f), 0))
        lines.add(Line3D(Vector3D(-16f, y1, -4f), Vector3D(-8f, y1, -4f), 0))
        lines.add(Line3D(Vector3D(-8f, y1, -4f), Vector3D(-8f, y1, -16f), 0))
        
        lines.add(Line3D(Vector3D(-16f, y2, -16f), Vector3D(-16f, y2, -4f), 0))
        lines.add(Line3D(Vector3D(-16f, y2, -4f), Vector3D(-8f, y2, -4f), 0))
        lines.add(Line3D(Vector3D(-8f, y2, -4f), Vector3D(-8f, y2, -16f), 0))

        lines.add(Line3D(Vector3D(-16f, y1, -4f), Vector3D(-16f, y2, -4f), 3))
        lines.add(Line3D(Vector3D(-8f, y1, -4f), Vector3D(-8f, y2, -4f), 3))

        // Right Vault (X: 8 to 16, Z: 8 to 16)
        lines.add(Line3D(Vector3D(8f, y1, 8f), Vector3D(16f, y1, 8f), 0))
        lines.add(Line3D(Vector3D(16f, y1, 8f), Vector3D(16f, y1, 16f), 0))
        lines.add(Line3D(Vector3D(16f, y1, 16f), Vector3D(8f, y1, 16f), 0))

        lines.add(Line3D(Vector3D(8f, y2, 8f), Vector3D(16f, y2, 8f), 0))
        lines.add(Line3D(Vector3D(16f, y2, 8f), Vector3D(16f, y2, 16f), 0))
        lines.add(Line3D(Vector3D(16f, y2, 16f), Vector3D(8f, y2, 16f), 0))

        lines.add(Line3D(Vector3D(8f, y1, 8f), Vector3D(8f, y2, 8f), 3))
        lines.add(Line3D(Vector3D(16f, y1, 8f), Vector3D(16f, y2, 8f), 3))
    }
}
