package com.example.engine

import org.junit.Assert.*
import org.junit.Test

class RecoveryLayoutTest {
    @Test fun roomEntrancesAndWallsAgreeWithWireframe() {
        assertFalse(LevelLayout.isBlocked(-12f, -16f))
        assertFalse(LevelLayout.isBlocked(8f, 12f))
        assertTrue(LevelLayout.isBlocked(-8f, -10f))
        assertTrue(LevelLayout.isBlocked(12f, 8f))
        assertTrue(LevelLayout.isBlocked(20f, 0f))
    }

    @Test fun pathfinderCanReachBothRooms() {
        val level = ProceduralLevel().apply { generate(1337L) }
        val path = DijkstraPathfinder(level, 0f)
        val start = Vector3D(0f, 1.5f, -12f)
        for (target in listOf(Vector3D(-12f, 1.5f, -8f), Vector3D(12f, 1.5f, 12f))) {
            val result = path.findPath(start, target)
            assertTrue(result.isNotEmpty())
            assertEquals(target, result.last())
            assertTrue(result.none { LevelLayout.isBlocked(it.x, it.z) })
        }
    }

    @Test fun mapAlwaysHas41CellsEvenWithInteractables() {
        val level = ProceduralLevel().apply { generate(1337L) }
        for (floor in level.floorHeights) {
            val map = level.generate_unicode_map(floor)
            assertEquals(41, map.size)
            assertTrue(map.all { it.length == 41 })
        }
    }

    @Test fun forcefieldBelongsToItsOwnFloor() {
        assertTrue(LevelLayout.isOnFloor(3f, 0f))
        assertTrue(LevelLayout.isOnFloor(9f, 6f))
        assertFalse(LevelLayout.isOnFloor(9f, 0f))
    }
}
