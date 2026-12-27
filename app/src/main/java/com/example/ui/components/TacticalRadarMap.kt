package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TacticalRadarMap(
    engine: GameEngine,
    modifier: Modifier = Modifier
) {
    val radarRange = 15f
    val currentFloorY = engine.level.floorHeights[engine.currentFloorIndex]

    Box(
        modifier = modifier
            .size(90.dp)
            .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
            .border(1.dp, CyberCyan.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .testTag("tactical_radar_map")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (minOf(size.width,size.height) / 2f) - 4f

            // Background radar grid
            drawCircle(
                color = CyberCyan.copy(alpha = 0.2f),
                radius = radius,
                center = center,
                style = Stroke(width = 1f)
            )
            drawCircle(
                color = CyberCyan.copy(alpha = 0.1f),
                radius = radius * 0.5f,
                center = center,
                style = Stroke(width = 1f)
            )
            drawLine(
                color = CyberCyan.copy(alpha = 0.15f),
                start = Offset(center.x, center.y - radius),
                end = Offset(center.x, center.y + radius),
                strokeWidth = 1f
            )
            drawLine(
                color = CyberCyan.copy(alpha = 0.15f),
                start = Offset(center.x - radius, center.y),
                end = Offset(center.x + radius, center.y),
                strokeWidth = 1f
            )

            val px = engine.camera.x
            val pz = engine.camera.z
            val pyaw = engine.camera.yaw

            val cosY = cos(-pyaw)
            val sinY = sin(-pyaw)

            // Draw radar entities
            engine.level.entities.forEach { ent ->
                if (!ent.active) return@forEach
                if (kotlin.math.abs(ent.position.y - currentFloorY) > 2.0f) return@forEach

                val dx = ent.position.x - px
                val dz = ent.position.z - pz

                val rotX = dx * cosY - dz * sinY
                val rotZ = dx * sinY + dz * cosY

                val screenX = center.x + (rotX / radarRange) * radius
                val screenY = center.y - (rotZ / radarRange) * radius

                val distFromCenter = kotlin.math.sqrt((screenX - center.x) * (screenX - center.x) + (screenY - center.y) * (screenY - center.y))
                if (distFromCenter <= radius) {
                    when (ent.type) {
                        EntityType.DRONE -> {
                            val isAlert = ent.isAlert
                            drawCircle(
                                color = if (isAlert) CyberRed else CyberMagenta,
                                radius = 2.5f,
                                center = Offset(screenX, screenY)
                            )
                        }
                        EntityType.TERMINAL -> {
                            drawCircle(
                                color = CyberAmber,
                                radius = 2.5f,
                                center = Offset(screenX, screenY)
                            )
                        }
                        EntityType.ELEVATOR -> {
                            drawRect(
                                color = CyberCyan,
                                topLeft = Offset(screenX - 2f, screenY - 2f),
                                size = Size(4f, 4f)
                            )
                        }
                        EntityType.UPGRADE -> {
                            drawCircle(
                                color = CyberGreen,
                                radius = 2.5f,
                                center = Offset(screenX, screenY)
                            )
                        }
                        else -> {}
                    }
                }
            }

            // Draw player indicator in center pointing Up
            val playerPath = Path().apply {
                moveTo(center.x, center.y - 4f)
                lineTo(center.x - 3f, center.y + 3f)
                lineTo(center.x + 3f, center.y + 3f)
                close()
            }
            drawPath(path = playerPath, color = CyberGreen)
        }
    }
}
