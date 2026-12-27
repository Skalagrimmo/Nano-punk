package com.example.ui.render

import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import com.example.engine.Vector3D

/**
 * Pre-allocated caches and object pools to achieve zero-allocation 60 FPS rendering
 * without triggering GC pauses or micro-stutters.
 */
class RenderBuffers {
    internal val genesisPhotonics = GenesisPhotonics()
    internal val genesisMorph = GenesisMorphRenderer()
    internal val genesisSurfaces by lazy { GenesisSurfaceRenderer() }
    // Reusable Path instances
    val path1 = Path()
    val path2 = Path()
    val path3 = Path()
    val dronePath = Path()
    val elevatorPath = Path()
    val ringPath = Path()

    // Pre-allocated Native Paints
    val wpTextPaintGreen = Paint().apply {
        color = AndroidColor.GREEN
        textSize = 18f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
    }

    val wpTextPaintRed = Paint().apply {
        color = AndroidColor.RED
        textSize = 18f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
    }

    val labelPaintGreen = Paint().apply {
        color = AndroidColor.GREEN
        textSize = 11f
        typeface = Typeface.MONOSPACE
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
    }

    val labelPaintRed = Paint().apply {
        color = AndroidColor.RED
        textSize = 11f
        typeface = Typeface.MONOSPACE
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
    }

    val stTextPaintCyan = Paint().apply {
        color = AndroidColor.CYAN
        textSize = 18f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
    }

    val stTextPaintRed = Paint().apply {
        color = AndroidColor.RED
        textSize = 18f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
    }

    val labelPaintCyan = Paint().apply {
        color = AndroidColor.CYAN
        textSize = 11f
        typeface = Typeface.MONOSPACE
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
    }

    val objNamePaint = Paint().apply {
        color = AndroidColor.CYAN
        textSize = 20f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        isAntiAlias = true
    }

    val objDistPaint = Paint().apply {
        color = AndroidColor.CYAN
        textSize = 16f
        typeface = Typeface.MONOSPACE
        isAntiAlias = true
    }

    val scanCoordPaint = Paint().apply {
        color = AndroidColor.GREEN
        textSize = 12f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        isAntiAlias = true
    }

    val scanCoordSubPaint = Paint().apply {
        color = AndroidColor.CYAN
        textSize = 10f
        typeface = Typeface.MONOSPACE
        isAntiAlias = true
    }

    val tagTextPaint = Paint().apply {
        textSize = 11f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
    }

    // Pre-allocated Dash Path Effects
    val dashEffectShort = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
    val dashEffectMedium = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
    val dashEffectLong = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

    // Reusable Vector3D calculation pool
    val tempVec1 = Vector3D(0f, 0f, 0f)
    val tempVec2 = Vector3D(0f, 0f, 0f)
    val tempVec3 = Vector3D(0f, 0f, 0f)
    val tempVec4 = Vector3D(0f, 0f, 0f)

    companion object {
        val instance = RenderBuffers()
    }
}
