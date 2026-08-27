package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.EntityType
import com.example.engine.GameEngine
import com.example.ui.CyberAmber
import com.example.ui.CyberCyan
import com.example.ui.CyberGreen
import com.example.ui.CyberMagenta
import com.example.ui.CyberRed
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun NanobotDirectionalVectorRadarWidget(
    engine: GameEngine,
    modifier: Modifier = Modifier
) {
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val startTime = SystemClock.uptimeMillis()
        while (true) {
            time = (SystemClock.uptimeMillis() - startTime) / 1000f
            delay(16)
        }
    }

    val activeDrones = remember(engine.level.entities.size, time) {
        engine.level.entities.filter { it.active && it.type == EntityType.DRONE }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
            .border(1.dp, CyberCyan.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .padding(4.dp)
            .testTag("nanobot_directional_radar_widget")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val centerX = w / 2f
            val centerY = h / 2f
            val radius = min(w, h) * 0.42f

            // Background radar grid
            drawCircle(
                color = CyberCyan.copy(alpha = 0.2f),
                radius = radius,
                center = Offset(centerX, centerY),
                style = Stroke(width = 1.0f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
            )

            drawCircle(
                color = CyberGreen.copy(alpha = 0.15f),
                radius = radius * 0.5f,
                center = Offset(centerX, centerY)
            )

            // Crosshairs
            drawLine(CyberCyan.copy(alpha = 0.3f), Offset(centerX - radius, centerY), Offset(centerX + radius, centerY), strokeWidth = 1f)
            drawLine(CyberCyan.copy(alpha = 0.3f), Offset(centerX, centerY - radius), Offset(centerX, centerY + radius), strokeWidth = 1f)

            if (activeDrones.isEmpty()) {
                drawCircle(CyberGreen.copy(alpha = 0.8f), 3f, Offset(centerX, centerY))
            } else {
                // Render Nanobot Indicators
                activeDrones.forEach { drone ->
                    val dx = drone.position.x - engine.camera.x
                    val dz = drone.position.z - engine.camera.z
                    val dist = sqrt(dx * dx + dz * dz)

                    val worldAngle = atan2(dx.toDouble(), dz.toDouble()).toFloat()
                    val relAngle = worldAngle - engine.camera.yaw
                    val normRelAngle = atan2(sin(relAngle.toDouble()), cos(relAngle.toDouble())).toFloat()
                    val screenAngleRad = normRelAngle - Math.PI.toFloat() / 2f

                    val maxDist = 20f
                    val distRatio = (dist / maxDist).coerceIn(0f, 1f)
                    val prox = 1f - distRatio

                    val threat = (prox * 0.7f + (if (drone.isAlert) 0.3f else 0f)).coerceIn(0f, 1f)

                    val nodeColor = when {
                        threat > 0.7f -> if (sin(time * 25f) > 0f) CyberRed else CyberMagenta
                        threat > 0.35f -> CyberAmber
                        else -> CyberCyan
                    }

                    val targetR = radius * (0.28f + 0.72f * distRatio)
                    val nx = centerX + targetR * cos(screenAngleRad)
                    val ny = centerY + targetR * sin(screenAngleRad)

                    val chevPath = Path().apply {
                        val tipX = centerX + (targetR + 8f) * cos(screenAngleRad)
                        val tipY = centerY + (targetR + 8f) * sin(screenAngleRad)
                        val pRad = screenAngleRad + Math.PI.toFloat() / 2f
                        val bX = centerX + (targetR - 4f) * cos(screenAngleRad)
                        val bY = centerY + (targetR - 4f) * sin(screenAngleRad)
                        val lX = bX + 4f * cos(pRad)
                        val lY = bY + 4f * sin(pRad)
                        val rX = bX - 4f * cos(pRad)
                        val rY = bY - 4f * sin(pRad)

                        moveTo(tipX, tipY)
                        lineTo(lX, lY)
                        lineTo(rX, rY)
                        close()
                    }

                    drawPath(chevPath, nodeColor)
                    drawCircle(Color.White, 2.5f, Offset(nx, ny))
                }
            }
        }
    }
}
