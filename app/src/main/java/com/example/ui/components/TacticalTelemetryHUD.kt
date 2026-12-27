package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioSynth
import com.example.audio.SoundType
import com.example.engine.DistrictPlan
import com.example.engine.GameEngine
import com.example.ui.CyberAmber
import com.example.ui.CyberCyan
import com.example.ui.CyberGreen
import com.example.ui.CyberMagenta
import com.example.ui.CyberRed
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TacticalTelemetryHUD(
    engine: GameEngine,
    onOpenUpgrades: () -> Unit = {}
) {
    var showDetailedLogs by remember { mutableStateOf(false) }

    val glitchIntensity = remember(engine.isDetected, engine.alertProgress, engine.willpower) {
        (
            (if (engine.isDetected) 0.35f else 0.05f) + 
            (engine.alertProgress / 100f) * 0.45f + 
            (1.0f - engine.willpower / 100f) * 0.2f
        ).coerceIn(0.01f, 1.0f)
    }
    val pct = (glitchIntensity * 100).toInt()

    var hudTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val startTime = SystemClock.uptimeMillis()
        while (true) {
            hudTime = (SystemClock.uptimeMillis() - startTime) / 1000f
            delay(16)
        }
    }

    val willpowerInsanity = (1.0f - engine.willpower / 100f).coerceIn(0.0f, 1.0f)
    val shakeX = if (willpowerInsanity > 0.1f) {
        val speed = hudTime * 40f
        val shake = (sin(speed) * 0.4f + cos(speed * 1.5f) * 0.6f) * willpowerInsanity * 4f
        shake.dp
    } else 0.dp

    val shakeY = if (willpowerInsanity > 0.2f) {
        val speed = hudTime * 33f
        val shake = (cos(speed * 1.2f) * 0.5f + sin(speed * 2.1f) * 0.5f) * willpowerInsanity * 2.5f
        shake.dp
    } else 0.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .offset(x = shakeX, y = shakeY)
            .border(1.dp, CyberGreen.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
            .background(Color.Black, RoundedCornerShape(4.dp))
            .padding(6.dp)
            .testTag("tactical_telemetry_hud")
    ) {
        // Compact Main Interactive Graphic HUD Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Floor & Status Badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(CyberGreen.copy(alpha = 0.15f), RoundedCornerShape(3.dp))
                        .border(1.dp, CyberGreen.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = "Floor Level",
                            tint = CyberGreen,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if(engine.genesisMode) DistrictPlan.label(engine.currentFloorIndex) else "F-0${engine.currentFloorIndex}",
                            color = CyberGreen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }

                // Stealth Cover Status Chip
                Box(
                    modifier = Modifier
                        .background(
                            if (engine.isStealthFieldActive) CyberGreen.copy(alpha = 0.2f) else Color.DarkGray.copy(alpha = 0.3f),
                            RoundedCornerShape(3.dp)
                        )
                        .border(
                            1.dp,
                            if (engine.isStealthFieldActive) CyberGreen else Color.Gray.copy(alpha = 0.4f),
                            RoundedCornerShape(3.dp)
                        )
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Stealth Field",
                            tint = if (engine.isStealthFieldActive) CyberGreen else Color.Gray,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (engine.isStealthFieldActive) "COVER" else "OPEN",
                            color = if (engine.isStealthFieldActive) CyberGreen else Color.Gray,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                    }
                }

                // Neural Charging Recovery Active Indicator
                if (engine.isRecoveryActive || engine.recoverySecondsLeft > 0.05f) {
                    Box(
                        modifier = Modifier
                            .background(CyberAmber.copy(alpha = 0.2f), RoundedCornerShape(3.dp))
                            .border(1.dp, CyberAmber, RoundedCornerShape(3.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.FlashOn,
                                contentDescription = "Neural Recovery",
                                tint = CyberAmber,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "RECOVERY",
                                color = CyberAmber,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.5.sp
                            )
                        }
                    }
                }
            }

            // Upgrades & Interactive Diagnostics Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Nanite Upgrade Matrix Button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable {
                            engine.triggerMenuHaptic(0.6f)
                            AudioSynth.playSound(SoundType.HACK)
                            onOpenUpgrades()
                        }
                        .background(CyberMagenta.copy(alpha = 0.15f), RoundedCornerShape(3.dp))
                        .border(1.dp, CyberMagenta.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                        .testTag("open_upgrade_matrix_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Memory,
                        contentDescription = "Nanite Upgrade Matrix",
                        tint = CyberMagenta,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "MATRIX[${engine.naniteCoresEarned}]",
                        color = CyberMagenta,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Interactive Diagnostics Logs Toggle Button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable {
                            showDetailedLogs = !showDetailedLogs
                            engine.triggerMenuHaptic(0.5f)
                            AudioSynth.playSound(SoundType.SCANNER)
                        }
                        .background(CyberCyan.copy(alpha = 0.12f), RoundedCornerShape(3.dp))
                        .border(1.dp, CyberCyan.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = "Toggle Diagnostics",
                        tint = CyberCyan,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = if (showDetailedLogs) "LOGS" else "DEV",
                        color = CyberCyan,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Graphic Threat / Insanity Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.BugReport,
                contentDescription = "Threat Level",
                tint = if (pct > 50) CyberRed else if (pct > 20) CyberAmber else CyberGreen,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            LinearProgressIndicator(
                progress = { glitchIntensity },
                color = if (pct > 50) CyberRed else if (pct > 20) CyberAmber else CyberGreen,
                trackColor = Color.DarkGray.copy(alpha = 0.5f),
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .border(0.5.dp, CyberGreen.copy(alpha = 0.2f), RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "$pct%",
                color = if (pct > 50) CyberRed else if (pct > 20) CyberAmber else CyberGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        NanobotDirectionalVectorRadarWidget(engine = engine)

        // Action unlocked notifications
        if (engine.terminalUnlockedMessage.isNotEmpty()) {
            LaunchedEffect(engine.terminalUnlockedMessage) {
                delay(3000)
                engine.terminalUnlockedMessage = ""
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = ">> ${engine.terminalUnlockedMessage}",
                color = CyberAmber,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Expanded Diagnostics Text Drawer
        AnimatedVisibility(visible = showDetailedLogs) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .background(Color.Black.copy(alpha = 0.9f), RoundedCornerShape(2.dp))
                    .border(1.dp, CyberCyan.copy(alpha = 0.3f), RoundedCornerShape(2.dp))
                    .padding(4.dp)
            ) {
                Text(
                    text = "OPENGL VBO: ${engine.spatialTelemetry.vboBufferedVertices} VERTS (${engine.spatialTelemetry.vboAllocatedBytes} B) | STABILITY: ${"%.1f".format(engine.spatialTelemetry.quantumStabilityPct)}%",
                    color = CyberGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "COORD PIPELINE: MODEL → WORLD → VIEW → CLIP → NDC/SCREEN",
                    color = CyberCyan,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 7.5.sp
                )
                Text(
                    text = "ENGINE: 60FPS | MEM: ${engine.currentMemory}MB | ENTITIES: ${engine.activeEntityCount}",
                    color = CyberCyan.copy(alpha = 0.85f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp
                )
                Text(
                    text = "SVDAG: ${engine.spatialTelemetry.svdagNodeCount} NODES (${"%.1f".format(engine.spatialTelemetry.svdagCompressionPct)}% COMPR)",
                    color = CyberCyan.copy(alpha = 0.85f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp
                )
                Text(
                    text = "SIGHT ENVELOPE: ${"%.1f".format(engine.effectiveDetectionRadius)}m",
                    color = CyberGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp
                )
            }
        }
    }
}
