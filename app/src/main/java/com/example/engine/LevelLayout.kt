package com.example.engine

/** Shared physical layout: each room has the same three walls as the wireframe scene.
 * The lab is open toward negative Z; the vault is open toward negative X.
 */
object LevelLayout {
    private data class Wall(val x1: Float, val z1: Float, val x2: Float, val z2: Float)
    private val walls = listOf(
        Wall(-16f, -16f, -16f, -4f),
        Wall(-16f, -4f, -8f, -4f),
        Wall(-8f, -16f, -8f, -4f),
        Wall(8f, 8f, 16f, 8f),
        Wall(16f, 8f, 16f, 16f),
        Wall(8f, 16f, 16f, 16f)
    )

    fun isBlocked(x: Float, z: Float, radius: Float = 0.25f): Boolean {
        if (x !in (-20f + radius)..(20f - radius) || z !in (-20f + radius)..(20f - radius)) return true
        return walls.any { w ->
            val nearestX = x.coerceIn(w.x1, w.x2)
            val nearestZ = z.coerceIn(w.z1, w.z2)
            val dx = x - nearestX
            val dz = z - nearestZ
            dx * dx + dz * dz <= radius * radius
        }
    }

    fun isOnFloor(y: Float, floorY: Float): Boolean = y >= floorY && y < floorY + 6f
}
