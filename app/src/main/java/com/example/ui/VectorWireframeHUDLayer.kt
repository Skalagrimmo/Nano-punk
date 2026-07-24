package com.example.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import com.example.engine.EntityType
import com.example.engine.GameEngine
import com.example.engine.GameEntity
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Custom Composable layer using Compose Canvas and DrawScope to render
 * a vector-style wireframe HUD with a 'Willpower' gauge, target lock indicator,
 * and nanobot-themed flickering/glitch effects.
 */
@Composable
fun VectorWireframeHUDLayer(
    engine: GameEngine,
    modifier: Modifier = Modifier
) {
    var time by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        val startTime = SystemClock.uptimeMillis()
        while (true) {
            time = (SystemClock.uptimeMillis() - startTime) / 1000f
            delay(16) // ~60 FPS
        }
    }

    // Pre-allocated Paint objects to avoid GC allocation during draw frame
    val wpValPaint = remember {
        Paint().apply {
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
    }

    val wpLabelPaint = remember {
        Paint().apply {
            color = android.graphics.Color.GREEN
            textSize = 13f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
    }

    val targetTextPaint = remember {
        Paint().apply {
            color = android.graphics.Color.CYAN
            textSize = 14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
    }

    val targetAlertTextPaint = remember {
        Paint().apply {
            color = android.graphics.Color.RED
            textSize = 14f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
    }

    val headerTextPaint = remember {
        Paint().apply {
            color = android.graphics.Color.GREEN
            textSize = 12f
            typeface = Typeface.MONOSPACE
            isAntiAlias = true
        }
    }

    val willpowerInsanity = (1.0f - engine.willpower / 100f).coerceIn(0.0f, 1.0f)
    val isDetected = engine.isDetected
    val nanobotFlicker = (sin(time * 42f) * 0.5f + cos(time * 77f) * 0.5f)
    val glitchOffset = if (isDetected || engine.willpower < 30) {
        (sin(time * 88f) * 6.5f + nanobotFlicker * 3f)
    } else {
        (sin(time * 24f) * 1.5f)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("vector_wireframe_hud_canvas")
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // ---------------------------------------------------------------------
        // 1. OUTER VECTOR FRAME & CORNER BRACKETS
        // ---------------------------------------------------------------------
        drawOuterVectorFrame(
            w = w,
            h = h,
            time = time,
            glitchOffset = glitchOffset,
            isDetected = isDetected,
            headerPaint = headerTextPaint,
            engine = engine
        )

        // ---------------------------------------------------------------------
        // 2. WILLPOWER GAUGE (VECTOR WIREFRAME ARC DIAL)
        // ---------------------------------------------------------------------
        drawWillpowerGauge(
            w = w,
            h = h,
            time = time,
            willpower = engine.willpower,
            willpowerInsanity = willpowerInsanity,
            glitchOffset = glitchOffset,
            valPaint = wpValPaint,
            labelPaint = wpLabelPaint
        )

        // ---------------------------------------------------------------------
        // 3. TARGET LOCK INDICATOR (FLICKERING NANOBOT RETICLE)
        // ---------------------------------------------------------------------
        drawTargetLockIndicator(
            w = w,
            h = h,
            time = time,
            engine = engine,
            glitchOffset = glitchOffset,
            textPaint = targetTextPaint,
            alertTextPaint = targetAlertTextPaint
        )

        // ---------------------------------------------------------------------
        // 4. STEALTH & NANOBOT TELEMETRY VECTOR BAR
        // ---------------------------------------------------------------------
        drawStealthTelemetry(
            w = w,
            h = h,
            time = time,
            stealthMeter = engine.stealthDetectionMeter,
            isDetected = isDetected
        )
    }
}

/**
 * Renders corner wireframe brackets and nanobot visor frame lines.
 */
private fun DrawScope.drawOuterVectorFrame(
    w: Float,
    h: Float,
    time: Float,
    glitchOffset: Float,
    isDetected: Boolean,
    headerPaint: Paint,
    engine: GameEngine
) {
    val margin = 16f
    val bracketLen = 32f
    val baseAlpha = if (isDetected) 0.9f else 0.65f
    val mainColor = if (isDetected) CyberRed.copy(alpha = baseAlpha) else CyberGreen.copy(alpha = baseAlpha)

    // Chromatic ghost offset layer when nanobot glitching occurs
    if (kotlin.math.abs(glitchOffset) > 2.0f) {
        val ghostColor = CyberCyan.copy(alpha = 0.35f)
        val pathGhost = Path().apply {
            // Top-Left
            moveTo(margin + glitchOffset + bracketLen, margin)
            lineTo(margin + glitchOffset, margin)
            lineTo(margin + glitchOffset, margin + bracketLen)
            // Top-Right
            moveTo(w - margin + glitchOffset - bracketLen, margin)
            lineTo(w - margin + glitchOffset, margin)
            lineTo(w - margin + glitchOffset, margin + bracketLen)
            // Bottom-Right
            moveTo(w - margin + glitchOffset - bracketLen, h - margin)
            lineTo(w - margin + glitchOffset, h - margin)
            lineTo(w - margin + glitchOffset, h - margin - bracketLen)
            // Bottom-Left
            moveTo(margin + glitchOffset + bracketLen, h - margin)
            lineTo(margin + glitchOffset, h - margin)
            lineTo(margin + glitchOffset, h - margin - bracketLen)
        }
        drawPath(pathGhost, ghostColor, style = Stroke(width = 2f))
    }

    val path = Path().apply {
        // Top-Left corner bracket
        moveTo(margin + bracketLen, margin)
        lineTo(margin, margin)
        lineTo(margin, margin + bracketLen)

        // Top-Right corner bracket
        moveTo(w - margin - bracketLen, margin)
        lineTo(w - margin, margin)
        lineTo(w - margin, margin + bracketLen)

        // Bottom-Right corner bracket
        moveTo(w - margin - bracketLen, h - margin)
        lineTo(w - margin, h - margin)
        lineTo(w - margin, h - margin - bracketLen)

        // Bottom-Left corner bracket
        moveTo(margin + bracketLen, h - margin)
        lineTo(margin, h - margin)
        lineTo(margin, h - margin - bracketLen)
    }

    drawPath(path, mainColor, style = Stroke(width = 2.5f, cap = StrokeCap.Square))

    // Corner dot grid accents
    val dotRadius = 2f
    drawCircle(mainColor, dotRadius, Offset(margin + 6f, margin + 6f))
    drawCircle(mainColor, dotRadius, Offset(w - margin - 6f, margin + 6f))
    drawCircle(mainColor, dotRadius, Offset(w - margin - 6f, h - margin - 6f))
    drawCircle(mainColor, dotRadius, Offset(margin + 6f, h - margin - 6f))

    // Top Header Banner line
    val topBannerY = margin + 14f
    drawLine(
        color = mainColor.copy(alpha = 0.4f),
        start = Offset(margin + bracketLen + 10f, topBannerY),
        end = Offset(w - margin - bracketLen - 10f, topBannerY),
        strokeWidth = 1f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
    )

    // Header Text
    headerPaint.color = if (isDetected) android.graphics.Color.RED else android.graphics.Color.GREEN
    val statusText = if (isDetected) "⚠️ NANOBOT ALERT: PURSUIT ACTIVE" else "NANOBOT VISOR HUD // LEVEL ${engine.currentFloorIndex + 1}"
    drawContext.canvas.nativeCanvas.drawText(
        statusText,
        margin + bracketLen + 16f,
        topBannerY - 3f,
        headerPaint
    )
}

/**
 * Draws a circular/segmented vector wireframe Willpower gauge.
 */
private fun DrawScope.drawWillpowerGauge(
    w: Float,
    h: Float,
    time: Float,
    willpower: Int,
    willpowerInsanity: Float,
    glitchOffset: Float,
    valPaint: Paint,
    labelPaint: Paint
) {
    // Gauge center position: bottom-left area of HUD canvas
    val radius = (h * 0.11f).coerceIn(40f, 75f)
    val cx = marginOffset(w) + radius + 12f
    val cy = h - marginOffset(h) - radius - 24f

    val startAngle = 140f
    val maxSweep = 260f
    val pct = (willpower / 100f).coerceIn(0f, 1f)
    val currentSweep = maxSweep * pct

    // Color based on Willpower status
    val gaugeColor = when {
        willpower < 30 -> CyberRed
        willpower < 70 -> CyberAmber
        else -> CyberGreen
    }

    val fillAlpha = 0.85f + 0.15f * sin(time * 12f)

    // 1. Outer background arc ring
    drawArc(
        color = CyberGreen.copy(alpha = 0.15f),
        startAngle = startAngle,
        sweepAngle = maxSweep,
        useCenter = false,
        topLeft = Offset(cx - radius, cy - radius),
        size = Size(radius * 2f, radius * 2f),
        style = Stroke(width = 8f, cap = StrokeCap.Round)
    )

    // 2. Radial wireframe tick marks around outer arc
    val tickCount = 13
    for (i in 0 until tickCount) {
        val fraction = i.toFloat() / (tickCount - 1)
        val angleDeg = startAngle + fraction * maxSweep
        val angleRad = Math.toRadians(angleDeg.toDouble())

        val innerR = radius - 12f
        val outerR = radius + 6f

        val x1 = (cx + innerR * cos(angleRad)).toFloat()
        val y1 = (cy + innerR * sin(angleRad)).toFloat()
        val x2 = (cx + outerR * cos(angleRad)).toFloat()
        val y2 = (cy + outerR * sin(angleRad)).toFloat()

        val isTickActive = fraction <= pct
        val tColor = if (isTickActive) gaugeColor.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.15f)

        drawLine(
            color = tColor,
            start = Offset(x1, y1),
            end = Offset(x2, y2),
            strokeWidth = if (i % 3 == 0) 2.5f else 1.2f
        )
    }

    // 3. Chromatic nanobot glitch shadow copy if critical
    if (willpower < 30 || kotlin.math.abs(glitchOffset) > 2.5f) {
        drawArc(
            color = CyberRed.copy(alpha = 0.4f),
            startAngle = startAngle,
            sweepAngle = currentSweep,
            useCenter = false,
            topLeft = Offset(cx - radius + glitchOffset, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 9f, cap = StrokeCap.Round)
        )
    }

    // 4. Main active willpower arc
    drawArc(
        color = gaugeColor.copy(alpha = fillAlpha),
        startAngle = startAngle,
        sweepAngle = currentSweep,
        useCenter = false,
        topLeft = Offset(cx - radius, cy - radius),
        size = Size(radius * 2f, radius * 2f),
        style = Stroke(width = 7f, cap = StrokeCap.Round)
    )

    // 5. Rotating inner wireframe ring
    rotate(degrees = time * 25f, pivot = Offset(cx, cy)) {
        drawArc(
            color = gaugeColor.copy(alpha = 0.35f),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - radius * 0.65f, cy - radius * 0.65f),
            size = Size(radius * 1.3f, radius * 1.3f),
            style = Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f))
        )
    }

    // 6. Central needle indicator radiating towards current value
    val needleRad = Math.toRadians((startAngle + currentSweep).toDouble())
    val needleLen = radius - 16f
    val needleX = (cx + needleLen * cos(needleRad)).toFloat()
    val needleY = (cy + needleLen * sin(needleRad)).toFloat()

    drawLine(
        color = gaugeColor,
        start = Offset(cx, cy),
        end = Offset(needleX, needleY),
        strokeWidth = 2.5f,
        cap = StrokeCap.Round
    )

    drawCircle(
        color = gaugeColor,
        radius = 4f,
        center = Offset(cx, cy)
    )

    // 7. Center readout text
    val textYOffset = 6f
    val nativeColor = when {
        willpower < 30 -> android.graphics.Color.RED
        willpower < 70 -> android.graphics.Color.YELLOW
        else -> android.graphics.Color.GREEN
    }
    val valTextX = cx + glitchOffset * 0.5f

    valPaint.color = nativeColor
    valPaint.textSize = (radius * 0.38f).coerceIn(16f, 26f)
    labelPaint.color = nativeColor
    labelPaint.textSize = (radius * 0.18f).coerceIn(9f, 13f)

    drawContext.canvas.nativeCanvas.drawText(
        "$willpower%",
        valTextX,
        cy + textYOffset,
        valPaint
    )

    drawContext.canvas.nativeCanvas.drawText(
        "WILLPOWER",
        cx,
        cy + radius * 0.62f,
        labelPaint
    )

    // 8. Nanobot noise spikes if insanity is high
    if (willpowerInsanity > 0.4f) {
        val spikeCount = (willpowerInsanity * 8).toInt()
        for (k in 0 until spikeCount) {
            val sAngle = Math.toRadians((startAngle + (k * 37f + time * 50f) % maxSweep).toDouble())
            val sLen = radius + (sin(time * 30f + k) * 12f)
            val sx = (cx + sLen * cos(sAngle)).toFloat()
            val sy = (cy + sLen * sin(sAngle)).toFloat()
            drawLine(
                color = CyberRed.copy(alpha = 0.5f),
                start = Offset(cx, cy),
                end = Offset(sx, sy),
                strokeWidth = 1f
            )
        }
    }
}

/**
 * Renders target lock reticle indicator with flickering nanobot theme effects.
 */
private fun DrawScope.drawTargetLockIndicator(
    w: Float,
    h: Float,
    time: Float,
    engine: GameEngine,
    glitchOffset: Float,
    textPaint: Paint,
    alertTextPaint: Paint
) {
    // 1. Search for nearest target entity in level
    val entities = engine.level.entities
    val camera = engine.camera

    var targetEntity: GameEntity? = entities.firstOrNull { it.active && it.isAlert }
    if (targetEntity == null) {
        targetEntity = entities.firstOrNull { it.active && (it.type == EntityType.DRONE || it.type == EntityType.TERMINAL) }
    }
    if (targetEntity == null) {
        targetEntity = entities.firstOrNull { it.active }
    }

    // 2. Compute 2D Screen Position for Target Lock
    val (targetX, targetY, dist, lockName, isAlert) = if (targetEntity != null) {
        val dx = targetEntity.position.x - camera.x
        val dz = targetEntity.position.z - camera.z
        val distance = sqrt(dx * dx + dz * dz)

        // Angle relative to camera yaw
        val angleToTarget = atan2(dx.toDouble(), dz.toDouble()).toFloat()
        val relYaw = angleToTarget - camera.yaw

        // Screen projection mapping
        val normX = (sin(relYaw) * 1.8f).coerceIn(-0.85f, 0.85f)
        val normY = (cos(relYaw) * 0.4f - 0.1f).coerceIn(-0.7f, 0.7f)

        val sx = (w / 2f) + (normX * (w * 0.38f))
        val sy = (h / 2f) - (normY * (h * 0.35f))

        val nameStr = if (targetEntity.name.isNotEmpty()) targetEntity.name else targetEntity.type.name
        Tuple5(sx, sy, distance, nameStr, targetEntity.isAlert || engine.isDetected)
    } else {
        // Fallback idle target lock search pattern in center-right
        val idleX = w * 0.6f + sin(time * 2f) * 40f
        val idleY = h * 0.45f + cos(time * 1.5f) * 30f
        Tuple5(idleX, idleY, 0f, "SEARCHING...", engine.isDetected)
    }

    val reticleSize = (36f + sin(time * 6f) * 4f).coerceIn(28f, 50f)

    // Flickering Nanobot Theme Alpha & Jitter
    val nanobotFlickerAlpha = (0.55f + 0.45f * sin(time * 48f)).coerceIn(0.2f, 1f)
    val mainColor = if (isAlert) CyberRed else CyberCyan
    val lockAlphaColor = mainColor.copy(alpha = nanobotFlickerAlpha)

    // 3. Draw Connecting Vector Line from Crosshair Center to Target Lock
    val centerScreen = Offset(w / 2f, h / 2f)
    drawLine(
        color = lockAlphaColor.copy(alpha = 0.3f),
        start = centerScreen,
        end = Offset(targetX, targetY),
        strokeWidth = 1.2f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), time * 20f)
    )

    // 4. Nanobot Ghost Glitch Copy (Chromatic Aberration) if alert / glitching
    if (isAlert || kotlin.math.abs(glitchOffset) > 2.0f) {
        val ghostX = targetX + glitchOffset * 1.2f
        val ghostY = targetY - glitchOffset * 0.8f
        val ghostPath = Path().apply {
            addRect(
                androidx.compose.ui.geometry.Rect(
                    ghostX - reticleSize * 0.6f,
                    ghostY - reticleSize * 0.6f,
                    ghostX + reticleSize * 0.6f,
                    ghostY + reticleSize * 0.6f
                )
            )
        }
        drawPath(
            path = ghostPath,
            color = CyberRed.copy(alpha = 0.4f),
            style = Stroke(width = 1.5f)
        )
    }

    // 5. Outer Target Lock Bracket Diamond / Box
    val lockBoxPath = Path().apply {
        val hs = reticleSize * 0.65f
        val gap = hs * 0.35f

        // Top-Left corner
        moveTo(targetX - hs, targetY - hs + gap)
        lineTo(targetX - hs, targetY - hs)
        lineTo(targetX - hs + gap, targetY - hs)

        // Top-Right corner
        moveTo(targetX + hs - gap, targetY - hs)
        lineTo(targetX + hs, targetY - hs)
        lineTo(targetX + hs, targetY - hs + gap)

        // Bottom-Right corner
        moveTo(targetX + hs, targetY + hs - gap)
        lineTo(targetX + hs, targetY + hs)
        lineTo(targetX + hs - gap, targetY + hs)

        // Bottom-Left corner
        moveTo(targetX - hs + gap, targetY + hs)
        lineTo(targetX - hs, targetY + hs)
        lineTo(targetX - hs, targetY + hs - gap)
    }

    drawPath(
        path = lockBoxPath,
        color = lockAlphaColor,
        style = Stroke(width = 2.5f)
    )

    // 6. Rotating inner wireframe targeting ring
    rotate(degrees = -time * 50f, pivot = Offset(targetX, targetY)) {
        drawCircle(
            color = lockAlphaColor.copy(alpha = 0.5f),
            radius = reticleSize * 0.45f,
            center = Offset(targetX, targetY),
            style = Stroke(width = 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f))
        )
    }

    // Center lock dot
    drawCircle(
        color = if (isAlert) CyberRed else CyberCyan,
        radius = 3f,
        center = Offset(targetX, targetY)
    )

    // 7. Target Lock Readout Text
    val textX = targetX + reticleSize * 0.75f + 6f
    var currentTextY = targetY - reticleSize * 0.4f

    val paintToUse = if (isAlert) alertTextPaint else textPaint

    drawContext.canvas.nativeCanvas.drawText(
        "LOCK: $lockName",
        textX,
        currentTextY,
        paintToUse
    )
    currentTextY += 15f

    if (dist > 0f) {
        drawContext.canvas.nativeCanvas.drawText(
            "DIST: ${String.format("%.1f", dist)}m",
            textX,
            currentTextY,
            paintToUse
        )
        currentTextY += 15f
    }

    val lockStatusStr = when {
        isAlert -> "🚨 PURSUIT LOCK"
        dist > 0f && dist < 6f -> "⚡ TARGET ACQUIRED"
        else -> "SEARCHING..."
    }
    drawContext.canvas.nativeCanvas.drawText(
        lockStatusStr,
        textX,
        currentTextY,
        paintToUse
    )
}

/**
 * Draws the Stealth Level vector bar and telemetry readout at the top-right.
 */
private fun DrawScope.drawStealthTelemetry(
    w: Float,
    h: Float,
    time: Float,
    stealthMeter: Float,
    isDetected: Boolean
) {
    val barWidth = (w * 0.22f).coerceIn(100f, 180f)
    val barHeight = 8f
    val barX = w - barWidth - 28f
    val barY = 38f

    val stealthPct = (1.0f - stealthMeter / 100f).coerceIn(0f, 1f)
    val barFillWidth = barWidth * stealthPct

    val stealthColor = when {
        isDetected -> CyberRed
        stealthPct < 0.3f -> CyberRed
        stealthPct < 0.7f -> CyberAmber
        else -> CyberCyan
    }

    // Frame box for stealth bar
    drawRect(
        color = Color.Black.copy(alpha = 0.5f),
        topLeft = Offset(barX, barY),
        size = Size(barWidth, barHeight)
    )

    drawRect(
        color = stealthColor.copy(alpha = 0.3f),
        topLeft = Offset(barX, barY),
        size = Size(barWidth, barHeight),
        style = Stroke(width = 1f)
    )

    // Filled stealth vector bar
    if (barFillWidth > 0f) {
        drawRect(
            color = stealthColor,
            topLeft = Offset(barX, barY),
            size = Size(barFillWidth, barHeight)
        )
    }

    // Segmented tick overlay
    val segments = 8
    val segW = barWidth / segments
    for (s in 1 until segments) {
        drawLine(
            color = Color.Black,
            start = Offset(barX + s * segW, barY),
            end = Offset(barX + s * segW, barY + barHeight),
            strokeWidth = 1f
        )
    }
}

private fun marginOffset(dim: Float): Float = (dim * 0.02f).coerceIn(12f, 24f)

private data class Tuple5<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)
