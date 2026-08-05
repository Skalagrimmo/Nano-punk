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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// 80s Classic Vector Cyberpunk Color Palette
val CyberMagenta = Color(0xFFFF00FF)
val CyberGridDark = Color(0xFF030E1A)

/**
 * Custom Composable standalone alias for the classic 80s wireframe HUD overlay,
 * displaying vital stats and current nanobot signal interference levels.
 */
@Composable
fun EightiesNanobotHUDOverlay(
    engine: GameEngine,
    isScanning: Boolean = false,
    scanProgress: Float = 0f,
    modifier: Modifier = Modifier
) {
    VectorWireframeHUDLayer(
        engine = engine,
        isScanning = isScanning,
        scanProgress = scanProgress,
        modifier = modifier.testTag("80s_nanobot_hud_overlay")
    )
}

/**
 * Custom Composable layer using Compose Canvas and DrawScope to render
 * a classic 80s vector-style wireframe HUD with a 'Willpower' gauge, target lock indicator,
 * vital stats diagnostic panel, and real-time nanobot signal interference oscilloscope.
 */
@Composable
fun VectorWireframeHUDLayer(
    engine: GameEngine,
    isScanning: Boolean = false,
    scanProgress: Float = 0f,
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
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
    }

    val targetTextPaint = remember {
        Paint().apply {
            color = android.graphics.Color.CYAN
            textSize = 13f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
    }

    val targetAlertTextPaint = remember {
        Paint().apply {
            color = android.graphics.Color.RED
            textSize = 13f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
    }

    val headerTextPaint = remember {
        Paint().apply {
            color = android.graphics.Color.GREEN
            textSize = 11.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
    }

    val oscilloscopeTextPaint = remember {
        Paint().apply {
            color = android.graphics.Color.CYAN
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
    }

    val vitalStatsTextPaint = remember {
        Paint().apply {
            color = android.graphics.Color.GREEN
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
    }

    val scanSweepTextPaint = remember {
        Paint().apply {
            color = android.graphics.Color.GREEN
            textSize = 13f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
    }

    val willpowerInsanity = (1.0f - engine.willpower / 100f).coerceIn(0.0f, 1.0f)
    val isDetected = engine.isDetected
    val interferencePct = engine.getNanobotSignalInterference()
    val signalDbm = engine.getNanobotSignalDbm()

    val nanobotFlicker = (sin(time * 42f) * 0.5f + cos(time * 77f) * 0.5f)
    val glitchOffset = if (isDetected || engine.willpower < 30 || interferencePct > 60f) {
        (sin(time * 88f) * 6.5f + nanobotFlicker * 3.5f)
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
        // 0. CRT SCANLINES & 80s VECTOR BACKGROUND AMBIENCE
        // ---------------------------------------------------------------------
        drawWillpowerNanobotEdgeTint(w = w, h = h, time = time, willpower = engine.willpower)
        draw80sWireframeCRTScanlines(w = w, h = h, time = time)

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
            engine = engine,
            interferencePct = interferencePct
        )

        // ---------------------------------------------------------------------
        // 2. WILLPOWER GAUGE (VITAL STATS ARC DIAL)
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
        // 4. STEALTH & SIGHT ENVELOPE VECTOR BAR
        // ---------------------------------------------------------------------
        drawStealthTelemetry(
            w = w,
            h = h,
            time = time,
            stealthMeter = engine.stealthDetectionMeter,
            isDetected = isDetected
        )

        // ---------------------------------------------------------------------
        // 5. 80s NANOBOT SIGNAL INTERFERENCE OSCILLOSCOPE & SPECTRUM ANALYZER
        // ---------------------------------------------------------------------
        drawNanobotSignalInterferenceOscilloscope(
            w = w,
            h = h,
            time = time,
            interferencePct = interferencePct,
            signalDbm = signalDbm,
            glitchOffset = glitchOffset,
            textPaint = oscilloscopeTextPaint,
            isDetected = isDetected,
            isSurgeActive = engine.isSurgeActive
        )

        // ---------------------------------------------------------------------
        // 6. VITAL STATS DIAGNOSTIC TELEMETRY PANEL
        // ---------------------------------------------------------------------
        drawVitalStatsDiagnosticPanel(
            w = w,
            h = h,
            time = time,
            engine = engine,
            glitchOffset = glitchOffset,
            textPaint = vitalStatsTextPaint
        )

        // ---------------------------------------------------------------------
        // 7. 80s SWEEPING RADAR SCAN LINE ANIMATION (NANOBOT SIGNAL SWEEP)
        // ---------------------------------------------------------------------
        draw80sRadarScanSweepAnimation(
            w = w,
            h = h,
            time = time,
            isScanning = isScanning,
            scanProgress = scanProgress,
            scanPaint = scanSweepTextPaint
        )
    }
}

/**
 * Draws CRT horizontal scanlines and subtle 80s raster grid lines.
 */
private fun DrawScope.draw80sWireframeCRTScanlines(
    w: Float,
    h: Float,
    time: Float
) {
    val scanlineStep = 6f
    val offset = (time * 40f) % scanlineStep
    var y = offset
    while (y < h) {
        drawLine(
            color = Color.Black.copy(alpha = 0.12f),
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = 1.2f
        )
        y += scanlineStep
    }
}

/**
 * Renders corner wireframe brackets and 80s cyberpunk header frame lines.
 */
private fun DrawScope.drawOuterVectorFrame(
    w: Float,
    h: Float,
    time: Float,
    glitchOffset: Float,
    isDetected: Boolean,
    headerPaint: Paint,
    engine: GameEngine,
    interferencePct: Float
) {
    val margin = 16f
    val bracketLen = 32f
    val baseAlpha = if (isDetected || interferencePct > 65f) 0.95f else 0.70f
    val mainColor = when {
        isDetected -> CyberRed.copy(alpha = baseAlpha)
        interferencePct > 65f -> CyberMagenta.copy(alpha = baseAlpha)
        else -> CyberGreen.copy(alpha = baseAlpha)
    }

    // Chromatic ghost offset layer when nanobot glitching occurs
    if (abs(glitchOffset) > 2.0f) {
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
    val dotRadius = 2.5f
    drawCircle(mainColor, dotRadius, Offset(margin + 6f, margin + 6f))
    drawCircle(mainColor, dotRadius, Offset(w - margin - 6f, margin + 6f))
    drawCircle(mainColor, dotRadius, Offset(w - margin - 6f, h - margin - 6f))
    drawCircle(mainColor, dotRadius, Offset(margin + 6f, h - margin - 6f))

    // Top Header Banner line
    val topBannerY = margin + 14f
    drawLine(
        color = mainColor.copy(alpha = 0.45f),
        start = Offset(margin + bracketLen + 10f, topBannerY),
        end = Offset(w - margin - bracketLen - 10f, topBannerY),
        strokeWidth = 1.2f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
    )

    // Header Text
    headerPaint.color = when {
        isDetected -> android.graphics.Color.RED
        interferencePct > 65f -> android.graphics.Color.MAGENTA
        else -> android.graphics.Color.GREEN
    }
    val statusText = when {
        isDetected -> "🚨 80s VECTOR HUD // NANOBOT PURSUIT LOCK ACTIVE"
        interferencePct > 60f -> "⚠️ 80s VECTOR HUD // HIGH NANOBOT SIGNAL INTERFERENCE (${String.format("%.0f", interferencePct)}%)"
        else -> "⚡ 80s VECTOR WIREFRAME HUD // SECTOR ${engine.currentFloorIndex + 1}"
    }
    drawContext.canvas.nativeCanvas.drawText(
        statusText,
        margin + bracketLen + 16f,
        topBannerY - 4f,
        headerPaint
    )
}

/**
 * Draws a circular/segmented vector wireframe Willpower gauge (Vital Stat).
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
    val radius = (h * 0.10f).coerceIn(38f, 70f)
    val cx = marginOffset(w) + radius + 10f
    val cy = h - marginOffset(h) - radius - 28f

    val startAngle = 140f
    val maxSweep = 260f
    val pct = (willpower / 100f).coerceIn(0f, 1f)
    val currentSweep = maxSweep * pct

    val gaugeColor = when {
        willpower < 30 -> CyberRed
        willpower < 70 -> CyberAmber
        else -> CyberGreen
    }

    val fillAlpha = 0.85f + 0.15f * sin(time * 12f)

    // Outer background arc ring
    drawArc(
        color = CyberGreen.copy(alpha = 0.15f),
        startAngle = startAngle,
        sweepAngle = maxSweep,
        useCenter = false,
        topLeft = Offset(cx - radius, cy - radius),
        size = Size(radius * 2f, radius * 2f),
        style = Stroke(width = 8f, cap = StrokeCap.Round)
    )

    // Radial wireframe tick marks around outer arc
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

    // Chromatic glitch shadow copy
    if (willpower < 30 || abs(glitchOffset) > 2.5f) {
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

    // Main active willpower arc
    drawArc(
        color = gaugeColor.copy(alpha = fillAlpha),
        startAngle = startAngle,
        sweepAngle = currentSweep,
        useCenter = false,
        topLeft = Offset(cx - radius, cy - radius),
        size = Size(radius * 2f, radius * 2f),
        style = Stroke(width = 7f, cap = StrokeCap.Round)
    )

    // Rotating inner wireframe ring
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

    // Needle indicator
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

    // Center readout text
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
    labelPaint.textSize = (radius * 0.18f).coerceIn(9f, 12f)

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
}

/**
 * Renders target lock reticle indicator with flickering 80s nanobot vector theme.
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
    val entities = engine.level.entities
    val camera = engine.camera

    var targetEntity: GameEntity? = entities.firstOrNull { it.active && it.isAlert }
    if (targetEntity == null) {
        targetEntity = entities.firstOrNull { it.active && (it.type == EntityType.DRONE || it.type == EntityType.TERMINAL) }
    }
    if (targetEntity == null) {
        targetEntity = entities.firstOrNull { it.active }
    }

    val (targetX, targetY, dist, lockName, isAlert) = if (targetEntity != null) {
        val dx = targetEntity.position.x - camera.x
        val dz = targetEntity.position.z - camera.z
        val distance = sqrt(dx * dx + dz * dz)

        val angleToTarget = atan2(dx.toDouble(), dz.toDouble()).toFloat()
        val relYaw = angleToTarget - camera.yaw

        val normX = (sin(relYaw) * 1.8f).coerceIn(-0.85f, 0.85f)
        val normY = (cos(relYaw) * 0.4f - 0.1f).coerceIn(-0.7f, 0.7f)

        val sx = (w / 2f) + (normX * (w * 0.38f))
        val sy = (h / 2f) - (normY * (h * 0.35f))

        val nameStr = if (targetEntity.name.isNotEmpty()) targetEntity.name else targetEntity.type.name
        Tuple5(sx, sy, distance, nameStr, targetEntity.isAlert || engine.isDetected)
    } else {
        val idleX = w * 0.5f + sin(time * 2f) * 40f
        val idleY = h * 0.45f + cos(time * 1.5f) * 30f
        Tuple5(idleX, idleY, 0f, "SCANNING...", engine.isDetected)
    }

    val reticleSize = (34f + sin(time * 6f) * 4f).coerceIn(26f, 48f)
    val nanobotFlickerAlpha = (0.55f + 0.45f * sin(time * 48f)).coerceIn(0.2f, 1f)
    val mainColor = if (isAlert) CyberRed else CyberCyan
    val lockAlphaColor = mainColor.copy(alpha = nanobotFlickerAlpha)

    // Connecting vector line
    val centerScreen = Offset(w / 2f, h / 2f)
    drawLine(
        color = lockAlphaColor.copy(alpha = 0.3f),
        start = centerScreen,
        end = Offset(targetX, targetY),
        strokeWidth = 1.2f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), time * 20f)
    )

    // Chromatic glitch copy
    if (isAlert || abs(glitchOffset) > 2.0f) {
        val ghostX = targetX + glitchOffset * 1.2f
        val ghostY = targetY - glitchOffset * 0.8f
        val ghostPath = Path().apply {
            addRect(
                Rect(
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

    // Lock Box
    val lockBoxPath = Path().apply {
        val hs = reticleSize * 0.65f
        val gap = hs * 0.35f

        moveTo(targetX - hs, targetY - hs + gap)
        lineTo(targetX - hs, targetY - hs)
        lineTo(targetX - hs + gap, targetY - hs)

        moveTo(targetX + hs - gap, targetY - hs)
        lineTo(targetX + hs, targetY - hs)
        lineTo(targetX + hs, targetY - hs + gap)

        moveTo(targetX + hs, targetY + hs - gap)
        lineTo(targetX + hs, targetY + hs)
        lineTo(targetX + hs - gap, targetY + hs)

        moveTo(targetX - hs + gap, targetY + hs)
        lineTo(targetX - hs, targetY + hs)
        lineTo(targetX - hs, targetY + hs - gap)
    }

    drawPath(path = lockBoxPath, color = lockAlphaColor, style = Stroke(width = 2.5f))

    // Inner wireframe ring
    rotate(degrees = -time * 50f, pivot = Offset(targetX, targetY)) {
        drawCircle(
            color = lockAlphaColor.copy(alpha = 0.5f),
            radius = reticleSize * 0.45f,
            center = Offset(targetX, targetY),
            style = Stroke(width = 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f))
        )
    }

    drawCircle(color = mainColor, radius = 3f, center = Offset(targetX, targetY))

    val textX = targetX + reticleSize * 0.75f + 6f
    var currentTextY = targetY - reticleSize * 0.4f
    val paintToUse = if (isAlert) alertTextPaint else textPaint

    drawContext.canvas.nativeCanvas.drawText("LOCK: $lockName", textX, currentTextY, paintToUse)
    currentTextY += 14f

    if (dist > 0f) {
        drawContext.canvas.nativeCanvas.drawText("DIST: ${String.format("%.1f", dist)}m", textX, currentTextY, paintToUse)
        currentTextY += 14f
    }

    val lockStatusStr = when {
        isAlert -> "🚨 PURSUIT LOCK"
        dist > 0f && dist < 6f -> "⚡ TARGET ACQUIRED"
        else -> "SCANNING..."
    }
    drawContext.canvas.nativeCanvas.drawText(lockStatusStr, textX, currentTextY, paintToUse)
}

/**
 * Draws the Stealth Level vector bar and sight envelope at top-right.
 */
private fun DrawScope.drawStealthTelemetry(
    w: Float,
    h: Float,
    time: Float,
    stealthMeter: Float,
    isDetected: Boolean
) {
    val barWidth = (w * 0.20f).coerceIn(90f, 160f)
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

    drawRect(color = Color.Black.copy(alpha = 0.5f), topLeft = Offset(barX, barY), size = Size(barWidth, barHeight))
    drawRect(color = stealthColor.copy(alpha = 0.3f), topLeft = Offset(barX, barY), size = Size(barWidth, barHeight), style = Stroke(width = 1f))

    if (barFillWidth > 0f) {
        drawRect(color = stealthColor, topLeft = Offset(barX, barY), size = Size(barFillWidth, barHeight))
    }

    val segments = 8
    val segW = barWidth / segments
    for (s in 1 until segments) {
        drawLine(color = Color.Black, start = Offset(barX + s * segW, barY), end = Offset(barX + s * segW, barY + barHeight), strokeWidth = 1f)
    }
}

/**
 * 80s Wireframe Nanobot Signal Interference Oscilloscope & Spectrum Analyzer.
 * Real-time CRT oscilloscope box displaying carrier frequency, harmonic interference noise,
 * dBm signal level, and multi-band frequency spectrum channels.
 */
private fun DrawScope.drawNanobotSignalInterferenceOscilloscope(
    w: Float,
    h: Float,
    time: Float,
    interferencePct: Float,
    signalDbm: Float,
    glitchOffset: Float,
    textPaint: Paint,
    isDetected: Boolean,
    isSurgeActive: Boolean
) {
    // Oscilloscope Dimensions (Positioned upper-right area below stealth bar)
    val boxWidth = (w * 0.32f).coerceIn(160f, 260f)
    val boxHeight = (h * 0.20f).coerceIn(85f, 140f)
    val boxX = w - boxWidth - 24f
    val boxY = 56f

    val themeColor = when {
        isSurgeActive || isDetected || interferencePct > 70f -> CyberRed
        interferencePct > 35f -> CyberAmber
        else -> CyberCyan
    }

    // 1. Dark CRT Background Canvas
    drawRect(
        color = CyberGridDark.copy(alpha = 0.90f),
        topLeft = Offset(boxX, boxY),
        size = Size(boxWidth, boxHeight)
    )

    // 2. Wireframe CRT Grid Lines (4x4 Grid)
    val rows = 4
    val cols = 6
    val colW = boxWidth / cols
    val rowH = boxHeight / rows

    for (c in 1 until cols) {
        drawLine(
            color = CyberCyan.copy(alpha = 0.12f),
            start = Offset(boxX + c * colW, boxY),
            end = Offset(boxX + c * colW, boxY + boxHeight),
            strokeWidth = 1f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f), 0f)
        )
    }
    for (r in 1 until rows) {
        drawLine(
            color = CyberCyan.copy(alpha = 0.12f),
            start = Offset(boxX, boxY + r * rowH),
            end = Offset(boxX + boxWidth, boxY + r * rowH),
            strokeWidth = 1f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f), 0f)
        )
    }

    // Outer CRT Scope Border with Corner Accents
    drawRect(
        color = themeColor.copy(alpha = 0.6f),
        topLeft = Offset(boxX, boxY),
        size = Size(boxWidth, boxHeight),
        style = Stroke(width = 1.5f)
    )

    // Corner wireframe brackets for oscilloscope box
    val cornerLen = 8f
    drawLine(themeColor, Offset(boxX, boxY), Offset(boxX + cornerLen, boxY), strokeWidth = 2.5f)
    drawLine(themeColor, Offset(boxX, boxY), Offset(boxX, boxY + cornerLen), strokeWidth = 2.5f)
    drawLine(themeColor, Offset(boxX + boxWidth, boxY), Offset(boxX + boxWidth - cornerLen, boxY), strokeWidth = 2.5f)
    drawLine(themeColor, Offset(boxX + boxWidth, boxY), Offset(boxX + boxWidth, boxY + cornerLen), strokeWidth = 2.5f)

    // 3. Real-Time Wireframe Oscilloscope Signal Waveform Path
    val waveCenterY = boxY + boxHeight * 0.45f
    val wavePath = Path()
    val steps = 45
    val dx = boxWidth / steps

    val noiseAmplitude = (interferencePct / 100f) * (boxHeight * 0.35f)
    val carrierFreq = 0.18f

    for (i in 0..steps) {
        val px = boxX + i * dx
        val normalizedX = i.toFloat() / steps

        // Sine carrier signal modulated by nanobot interference noise & glitches
        val carrier = sin(i * carrierFreq + time * 14f) * (boxHeight * 0.18f)
        val noiseSpike = if (interferencePct > 20f) {
            (sin(i * 0.8f + time * 65f) * cos(i * 1.5f - time * 90f) * noiseAmplitude)
        } else 0f
        val surgeEmpSpike = if (isSurgeActive) (sin(i * 2.2f + time * 120f) * 20f) else 0f

        val py = (waveCenterY + carrier + noiseSpike + surgeEmpSpike).coerceIn(boxY + 4f, boxY + boxHeight - 20f)

        if (i == 0) {
            wavePath.moveTo(px, py)
        } else {
            wavePath.lineTo(px, py)
        }
    }

    // Render primary neon signal path
    drawPath(
        path = wavePath,
        color = themeColor,
        style = Stroke(width = 2.0f, cap = StrokeCap.Round)
    )

    // Chromatic aberration ghost wave layer if high interference
    if (interferencePct > 50f || abs(glitchOffset) > 2f) {
        val ghostWavePath = Path()
        for (i in 0..steps) {
            val px = boxX + i * dx + glitchOffset
            val carrier = sin(i * carrierFreq + time * 18f) * (boxHeight * 0.18f)
            val noiseSpike = (sin(i * 1.1f + time * 80f) * noiseAmplitude)
            val py = (waveCenterY + carrier + noiseSpike - glitchOffset).coerceIn(boxY + 4f, boxY + boxHeight - 20f)

            if (i == 0) ghostWavePath.moveTo(px, py) else ghostWavePath.lineTo(px, py)
        }
        drawPath(
            path = ghostWavePath,
            color = CyberMagenta.copy(alpha = 0.5f),
            style = Stroke(width = 1.2f)
        )
    }

    // 4. Multi-Band Spectrum Channel Bar Graph (CH 01..CH 06) at Bottom of Scope Box
    val channelCount = 6
    val barAreaWidth = boxWidth - 12f
    val barWidth = barAreaWidth / (channelCount * 1.5f)
    val barMaxHeight = boxHeight * 0.22f
    val barBaseY = boxY + boxHeight - 4f

    for (ch in 0 until channelCount) {
        val chFraction = (ch + 1).toFloat() / channelCount
        // Calculate dynamic channel level (modulated by interference & time)
        val channelLevelPct = ((interferencePct * 0.01f) * (0.6f + 0.4f * sin(time * 8f + ch * 2f)) + (0.15f * sin(time * 3f + ch))).coerceIn(0.08f, 1.0f)
        val currentBarH = barMaxHeight * channelLevelPct
        val bx = boxX + 6f + ch * (barWidth * 1.5f)
        val by = barBaseY - currentBarH

        val barColor = when {
            channelLevelPct > 0.75f -> CyberRed
            channelLevelPct > 0.45f -> CyberAmber
            else -> CyberGreen
        }

        drawRect(
            color = barColor.copy(alpha = 0.85f),
            topLeft = Offset(bx, by),
            size = Size(barWidth, currentBarH)
        )

        // Peak hold line tick
        drawLine(
            color = barColor,
            start = Offset(bx, by - 2f),
            end = Offset(bx + barWidth, by - 2f),
            strokeWidth = 1.5f
        )
    }

    // 5. Digital Readout Text Overlay inside Oscilloscope Frame
    val paintNativeColor = when {
        isSurgeActive || isDetected || interferencePct > 70f -> android.graphics.Color.RED
        interferencePct > 35f -> android.graphics.Color.YELLOW
        else -> android.graphics.Color.CYAN
    }
    textPaint.color = paintNativeColor
    textPaint.textSize = (boxHeight * 0.11f).coerceIn(9f, 11.5f)

    val signalLabel = "NANOBOT INTF: ${String.format("%.1f", interferencePct)}%"
    val dbmLabel = "SIGNAL: ${String.format("%.0f", signalDbm)} dBm"
    val statusText = when {
        isSurgeActive -> "⚡ EMP SURGE OVERLOAD"
        isDetected -> "🚨 PURSUIT JAMMING ACTIVE"
        interferencePct > 65f -> "⚠️ SEVERE SIGNAL NOISE"
        interferencePct > 30f -> "⚡ MODERATE STATIC"
        else -> "CLEAR NEURAL CARRIER"
    }

    drawContext.canvas.nativeCanvas.drawText(signalLabel, boxX + 6f, boxY + 12f, textPaint)
    drawContext.canvas.nativeCanvas.drawText(dbmLabel, boxX + boxWidth - 85f, boxY + 12f, textPaint)
    drawContext.canvas.nativeCanvas.drawText("STATUS: $statusText", boxX + 6f, boxY + 23f, textPaint)
}

/**
 * 80s Wireframe Vital Stats Diagnostic Panel (Neural Pulse, Velocity, Sight Range, Sector Objectives).
 */
private fun DrawScope.drawVitalStatsDiagnosticPanel(
    w: Float,
    h: Float,
    time: Float,
    engine: GameEngine,
    glitchOffset: Float,
    textPaint: Paint
) {
    val panelW = (w * 0.32f).coerceIn(160f, 260f)
    val panelH = (h * 0.18f).coerceIn(80f, 125f)
    val panelX = w - panelW - 24f
    val panelY = h - panelH - 24f

    // Calculate Neural Pulse (BPM) & Movement Velocity
    val calculatedBpm = (65f + (engine.alertProgress * 0.6f) + ((100 - engine.willpower) * 0.35f) + (sin(time * 5f) * 3f)).coerceIn(60f, 175f)
    val vel = engine.movementVelocity.coerceIn(0f, 12f)
    val sightEnvelope = engine.effectiveDetectionRadius

    // Background Container Box
    drawRect(
        color = CyberGridDark.copy(alpha = 0.88f),
        topLeft = Offset(panelX, panelY),
        size = Size(panelW, panelH)
    )

    drawRect(
        color = CyberGreen.copy(alpha = 0.5f),
        topLeft = Offset(panelX, panelY),
        size = Size(panelW, panelH),
        style = Stroke(width = 1.2f)
    )

    // Corner Brackets
    val cLen = 6f
    drawLine(CyberGreen, Offset(panelX, panelY), Offset(panelX + cLen, panelY), strokeWidth = 2f)
    drawLine(CyberGreen, Offset(panelX, panelY), Offset(panelX, panelY + cLen), strokeWidth = 2f)
    drawLine(CyberGreen, Offset(panelX + panelW, panelY + panelH), Offset(panelX + panelW - cLen, panelY + panelH), strokeWidth = 2f)
    drawLine(CyberGreen, Offset(panelX + panelW, panelY + panelH), Offset(panelX + panelW, panelY + panelH - cLen), strokeWidth = 2f)

    textPaint.color = android.graphics.Color.GREEN
    textPaint.textSize = (panelH * 0.12f).coerceIn(9.5f, 12f)

    var curY = panelY + 14f
    drawContext.canvas.nativeCanvas.drawText("📊 VITAL STATS DIAGNOSTICS", panelX + 8f, curY, textPaint)
    curY += 15f

    // Neural Pulse BPM
    val bpmColor = if (calculatedBpm > 120f) android.graphics.Color.RED else android.graphics.Color.GREEN
    textPaint.color = bpmColor
    drawContext.canvas.nativeCanvas.drawText("NEURAL PULSE: ${String.format("%.0f", calculatedBpm)} BPM", panelX + 8f, curY, textPaint)
    curY += 14f

    // Movement Velocity
    textPaint.color = android.graphics.Color.CYAN
    drawContext.canvas.nativeCanvas.drawText("VELOCITY: ${String.format("%.1f", vel)} m/s", panelX + 8f, curY, textPaint)
    curY += 14f

    // Sight Envelope & Cover State
    val coverStr = if (engine.isStealthFieldActive) "SIGHT: ${String.format("%.1f", sightEnvelope)}m [COVER]" else "SIGHT: ${String.format("%.1f", sightEnvelope)}m [OPEN]"
    textPaint.color = if (engine.isStealthFieldActive) android.graphics.Color.CYAN else android.graphics.Color.YELLOW
    drawContext.canvas.nativeCanvas.drawText(coverStr, panelX + 8f, curY, textPaint)
    curY += 14f

    // Sector & Objectives Progress
    textPaint.color = android.graphics.Color.GREEN
    val activeObj = engine.objectives.getOrNull(engine.activeObjectiveIndex)
    val objStr = if (activeObj != null) "OBJ: ${activeObj.title}" else "OBJ: ALL CLEARED"
    drawContext.canvas.nativeCanvas.drawText(objStr, panelX + 8f, curY, textPaint)
}

private fun marginOffset(dim: Float): Float = (dim * 0.02f).coerceIn(12f, 24f)

private data class Tuple5<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)

/**
 * Shader-based visual effect function that renders screen edges with an increasingly deep electric purple vignette
 * and pulsing nanobot interference static lines as Willpower drains.
 */
private fun DrawScope.drawWillpowerNanobotEdgeTint(
    w: Float,
    h: Float,
    time: Float,
    willpower: Int
) {
    val willpowerDrain = ((100f - willpower) / 100f).coerceIn(0f, 1f)
    if (willpowerDrain <= 0.01f) return

    val pulse = 0.88f + 0.12f * sin(time * 22f)
    val alpha = (willpowerDrain * 0.82f * pulse).coerceIn(0f, 0.90f)

    val purpleColor = CyberMagenta.copy(alpha = alpha)
    val deepVioletColor = Color(0xFF8A2BE2).copy(alpha = alpha * 0.85f)
    val transparentColor = Color.Transparent

    // Radial gradient edge vignette
    val maxRadius = sqrt(w * w + h * h) * 0.55f
    val brush = Brush.radialGradient(
        colors = listOf(
            transparentColor,
            transparentColor,
            deepVioletColor,
            purpleColor
        ),
        center = Offset(w / 2f, h / 2f),
        radius = maxRadius
    )

    drawRect(brush = brush)

    // Pulsing nanobot static noise lines along screen borders when willpower is low
    if (willpowerDrain > 0.30f) {
        val edgeThickness = (h * 0.08f * willpowerDrain).coerceAtLeast(10f)
        val lineCount = (12 * willpowerDrain).toInt()

        for (i in 0 until lineCount) {
            val offsetFactor = (sin(time * 38f + i * 2.1f) * 0.5f + 0.5f)
            val strokeW = 1.2f + 1.8f * offsetFactor
            val lineAlpha = (alpha * (0.35f + 0.65f * offsetFactor)).coerceIn(0f, 1f)
            val strokeColor = CyberMagenta.copy(alpha = lineAlpha)

            // Top boundary noise line
            drawLine(
                color = strokeColor,
                start = Offset(0f, offsetFactor * edgeThickness),
                end = Offset(w, offsetFactor * edgeThickness),
                strokeWidth = strokeW
            )
            // Bottom boundary noise line
            drawLine(
                color = strokeColor,
                start = Offset(0f, h - offsetFactor * edgeThickness),
                end = Offset(w, h - offsetFactor * edgeThickness),
                strokeWidth = strokeW
            )
            // Left boundary noise line
            drawLine(
                color = strokeColor,
                start = Offset(offsetFactor * edgeThickness, 0f),
                end = Offset(offsetFactor * edgeThickness, h),
                strokeWidth = strokeW
            )
            // Right boundary noise line
            drawLine(
                color = strokeColor,
                start = Offset(w - offsetFactor * edgeThickness, 0f),
                end = Offset(w - offsetFactor * edgeThickness, h),
                strokeWidth = strokeW
            )
        }
    }
}

/**
 * 80s-Style Sweeping Radar Line Animation that pulses across the screen to simulate a radar scan when searching for nanobot signals.
 */
private fun DrawScope.draw80sRadarScanSweepAnimation(
    w: Float,
    h: Float,
    time: Float,
    isScanning: Boolean,
    scanProgress: Float,
    scanPaint: Paint
) {
    if (!isScanning && scanProgress <= 0f) return

    val progress = scanProgress.coerceIn(0f, 1f)
    val scanY = progress * h
    val center = Offset(w / 2f, h / 2f)

    // 1. Trailing Retro Radar Wave Glow Gradient
    val trailHeight = (h * 0.32f).coerceAtLeast(90f)
    val gradBrush = Brush.verticalGradient(
        colors = listOf(
            Color.Transparent,
            CyberGreen.copy(alpha = 0.08f),
            CyberCyan.copy(alpha = 0.25f),
            CyberGreen.copy(alpha = 0.50f)
        ),
        startY = (scanY - trailHeight).coerceAtLeast(0f),
        endY = scanY
    )
    drawRect(
        brush = gradBrush,
        topLeft = Offset(0f, (scanY - trailHeight).coerceAtLeast(0f)),
        size = Size(w, trailHeight.coerceAtMost(scanY))
    )

    // 2. Pulsing Concentric Radar Target Rings & Radar Axis Crosshair
    val maxRadius = sqrt(w * w + h * h) * 0.5f
    val currentRadarRadius = maxRadius * progress
    val pulseAlpha = (1f - progress) * 0.85f

    // Radar distance rings
    drawCircle(
        color = CyberGreen.copy(alpha = pulseAlpha * 0.65f),
        radius = currentRadarRadius,
        center = center,
        style = Stroke(
            width = 3.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), (time * 60f) % 30f)
        )
    )

    drawCircle(
        color = CyberCyan.copy(alpha = pulseAlpha * 0.45f),
        radius = currentRadarRadius * 0.65f,
        center = center,
        style = Stroke(
            width = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
        )
    )

    // Radial axis crosshair lines
    drawLine(
        color = CyberGreen.copy(alpha = pulseAlpha * 0.35f),
        start = Offset(center.x, 0f),
        end = Offset(center.x, h),
        strokeWidth = 1.2f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
    )
    drawLine(
        color = CyberGreen.copy(alpha = pulseAlpha * 0.35f),
        start = Offset(0f, center.y),
        end = Offset(w, center.y),
        strokeWidth = 1.2f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
    )

    // 3. Sweeping High-Intensity Beam Line & Oscillating Nanobot Frequency Wave
    val beamPath = Path()
    beamPath.moveTo(0f, scanY)
    val segments = 90
    val dx = w / segments
    for (i in 0..segments) {
        val x = i * dx
        val waveAmplitude = (1f - abs(x - w / 2f) / (w / 2f))
        val signalWave = sin(x * 0.08f + time * 42f) * cos(time * 28f) * 18f * waveAmplitude
        beamPath.lineTo(x, scanY + signalWave)
    }

    // Glowing main sweep beam
    drawPath(
        path = beamPath,
        color = CyberGreen.copy(alpha = 0.95f),
        style = Stroke(width = 4.0f)
    )
    drawPath(
        path = beamPath,
        color = Color.White.copy(alpha = 0.90f),
        style = Stroke(width = 1.8f)
    )

    // Horizontal radar beam accent flares at outer edges
    drawCircle(color = CyberCyan, radius = 6f, center = Offset(0f, scanY))
    drawCircle(color = CyberCyan, radius = 6f, center = Offset(w, scanY))

    // 4. Detected Nanobot Signal Target Ping Nodes along the Sweep Line
    val pingCount = 5
    for (p in 0 until pingCount) {
        val pingX = (sin(p * 37.2f + time * 2f) * 0.42f + 0.5f) * w
        val pingY = scanY - (p * 14f)
        if (pingY >= 0f && pingY <= h) {
            val pingAlpha = (1f - progress) * (0.65f + 0.35f * sin(time * 20f + p))
            drawCircle(
                color = CyberMagenta.copy(alpha = pingAlpha),
                radius = 9f + 4f * sin(time * 16f + p),
                center = Offset(pingX, pingY)
            )
            drawCircle(
                color = Color.White.copy(alpha = pingAlpha),
                radius = 3.5f,
                center = Offset(pingX, pingY)
            )
            // Crosshair ping reticle
            drawLine(
                color = CyberMagenta.copy(alpha = pingAlpha * 0.8f),
                start = Offset(pingX - 12f, pingY),
                end = Offset(pingX + 12f, pingY),
                strokeWidth = 1.2f
            )
            drawLine(
                color = CyberMagenta.copy(alpha = pingAlpha * 0.8f),
                start = Offset(pingX, pingY - 12f),
                end = Offset(pingX, pingY + 12f),
                strokeWidth = 1.2f
            )

            // Spatial Coordinate Indicator Tag next to radar ping
            val normX = (pingX - w / 2f) / 12f
            val normZ = (pingY - h / 2f) / 12f
            scanPaint.color = android.graphics.Color.CYAN
            scanPaint.textSize = 10f
            drawContext.canvas.nativeCanvas.drawText(
                "LOC [X:%+.1f Z:%+.1f]".format(normX, normZ),
                pingX + 14f,
                pingY + 4f,
                scanPaint
            )
        }
    }

    // 5. Monospace Retro 80s Scanning HUD Text Overlay
    scanPaint.color = android.graphics.Color.GREEN
    val pct = (progress * 100).toInt()
    val scanText = "⚡ 80s RADAR SWEEP: ${(140.0 + progress * 28.5).toInt()}.4 MHz | SEARCHING NANOBOT SIGNALS... [$pct%]"
    drawContext.canvas.nativeCanvas.drawText(
        scanText,
        28f,
        (scanY - 14f).coerceAtLeast(36f),
        scanPaint
    )
}
