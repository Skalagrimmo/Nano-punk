package com.example.engine

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sqrt

class TouchInputTest {
    @Test fun deadZoneAndDirection() {
        assertEquals(TouchInput.Move(0f, 0f), TouchInput.movement(1f, 1f, 40f))
        val move = TouchInput.movement(20f, -20f, 40f)
        assertTrue(move.forward > 0f)
        assertTrue(move.strafe > 0f)
        assertEquals(move.forward, move.strafe, 0.001f)
    }

    @Test fun diagonalStickIsBounded() {
        val move = TouchInput.movement(100f, 100f, 40f)
        assertEquals(1f, sqrt(move.forward * move.forward + move.strafe * move.strafe), 0.001f)
        assertEquals(TouchInput.Move(0f, 0f), TouchInput.movement(1f, 1f, 0f))
    }

    @Test fun lookIsDensityIndependentAndUsesBothAxes() {
        val mdpi = TouchInput.look(40f, -25f, 1f)
        val xhdpi = TouchInput.look(80f, -50f, 2f)
        assertEquals(mdpi, xhdpi)
        assertTrue(mdpi.yaw > 0f)
        assertTrue(mdpi.pitch > 0f)
        val reverse = TouchInput.look(-40f, 25f, 1f)
        assertEquals(-mdpi.yaw, reverse.yaw, 0.001f)
        assertEquals(-mdpi.pitch, reverse.pitch, 0.001f)
    }
}
