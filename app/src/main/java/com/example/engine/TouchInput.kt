package com.example.engine

import kotlin.math.sqrt

/** Density-independent, relative FPS camera and normalized two-axis movement. */
object TouchInput {
    data class Move(val forward: Float, val strafe: Float)
    data class Look(val yaw: Float, val pitch: Float)

    fun movement(dx: Float, dy: Float, radius: Float): Move {
        if (radius <= 0f || !radius.isFinite() || !dx.isFinite() || !dy.isFinite()) return Move(0f, 0f)
        val x = dx / radius
        val y = dy / radius
        val magnitude = sqrt(x * x + y * y)
        if (magnitude < 0.10f) return Move(0f, 0f)
        val scale = ((magnitude - 0.10f) / 0.90f).coerceIn(0f, 1f) / magnitude
        return Move(-y * scale, x * scale)
    }

    // GameEngine applies 0.005 rad per unit. 200dp of drag ~= 114 degrees.
    fun look(dxPixels: Float, dyPixels: Float, density: Float, sensitivity: Float = 2f): Look {
        if (density <= 0f || !density.isFinite() || !dxPixels.isFinite() || !dyPixels.isFinite() ||
            !sensitivity.isFinite()) return Look(0f, 0f)
        return Look(dxPixels / density * sensitivity, -dyPixels / density * sensitivity)
    }
}
