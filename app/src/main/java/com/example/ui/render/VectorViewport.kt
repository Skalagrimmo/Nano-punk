package com.example.ui.render

import android.graphics.RenderEffect
import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioSynth
import com.example.audio.SoundType
import com.example.engine.GameEngine
import com.example.ui.CyberAmber
import com.example.ui.CyberCyan
import com.example.ui.CyberGreen
import com.example.ui.CyberRed
import com.example.ui.DarkSpace
import com.example.ui.components.ScrollingTerminalHUD
import com.example.ui.components.TacticalRadarMap
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VectorViewport(
    engine: GameEngine,
    isScanning: Boolean,
    scanRadiusProgress: Float,
    modifier: Modifier = Modifier
) {
    var time by remember { mutableFloatStateOf(0f) }
    var isHtml5TacticalEnabled by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val startTime = SystemClock.uptimeMillis()
        while (true) {
            time = (SystemClock.uptimeMillis() - startTime) / 1000f
            delay(16)
        }
    }

    val glitchIntensity = remember(engine.isDetected, engine.alertProgress, engine.willpower) {
        (
            (if (engine.isDetected) 0.35f else 0.05f) + 
            (engine.alertProgress / 100f) * 0.45f + 
            (1.0f - engine.willpower / 100f) * 0.2f
        ).coerceIn(0.01f, 1.0f)
    }

    val nanobotSignal = engine.getNanobotSignalInterference() / 100f
    val willpowerInsanity = (1.0f - engine.willpower / 100f).coerceIn(0.0f, 1.0f)

    val buffers = remember { RenderBuffers() }
    val glitchShader = remember { GlitchShader() }

    val totalGlitch = kotlin.math.max(glitchIntensity, nanobotSignal)
    val totalJitterX = if (totalGlitch > 0.05f) {
        sin(time * 30f) * (totalGlitch * 12f) + (if (willpowerInsanity > 0.1f) (sin(time * 42f) * willpowerInsanity * 4f) else 0f)
    } else 0f
    val totalJitterY = if (totalGlitch > 0.05f) {
        cos(time * 25f) * (totalGlitch * 8f) + (if (willpowerInsanity > 0.2f) (cos(time * 35f) * willpowerInsanity * 3f) else 0f)
    } else 0f

    val aberrationOffset = if (totalGlitch > 0.15f) (totalGlitch * 8f) else 0f

    val shaderModifier = remember(totalGlitch, time) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && glitchShader.isSupported() && totalGlitch > 0.05f) {
            val runtimeShader = glitchShader.update(time, totalGlitch)
            if (runtimeShader != null) {
                Modifier.graphicsLayer {
                    renderEffect = RenderEffect.createRuntimeShaderEffect(runtimeShader, "composable").asComposeRenderEffect()
                }
            } else {
                Modifier
            }
        } else {
            Modifier
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkSpace)
            .testTag("vector_viewport")
    ) {
        if (isHtml5TacticalEnabled) {
            Html5TacticalView(engine = engine)
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(shaderModifier)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(x = totalJitterX.dp, y = totalJitterY.dp)
                ) {
                    Wireframe3DRenderer.renderScene(
                        drawScope = this,
                        engine = engine,
                        time = time,
                        isScanning = isScanning,
                        scanRadiusProgress = scanRadiusProgress,
                        glitchIntensity = glitchIntensity,
                        nanobotSignal = nanobotSignal,
                        buffers = buffers
                    )
                }
            }

            // Crosshairs
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(16.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f + totalJitterX
                    val cy = size.height / 2f + totalJitterY
                    val halfW = size.width / 2f
                    val halfH = size.height / 2f

                    if (aberrationOffset > 0.15f) {
                        drawLine(CyberRed.copy(alpha = 0.35f), Offset(cx - halfW - aberrationOffset, cy), Offset(cx + halfW - aberrationOffset, cy), 1.5f)
                        drawLine(CyberRed.copy(alpha = 0.35f), Offset(cx - aberrationOffset, cy - halfH), Offset(cx - aberrationOffset, cy + halfH), 1.5f)
                        drawLine(CyberCyan.copy(alpha = 0.35f), Offset(cx - halfW + aberrationOffset, cy), Offset(cx + halfW + aberrationOffset, cy), 1.5f)
                        drawLine(CyberCyan.copy(alpha = 0.35f), Offset(cx + aberrationOffset, cy - halfH), Offset(cx + aberrationOffset, cy + halfH), 1.5f)
                    }

                    drawLine(CyberGreen.copy(alpha = 0.7f), Offset(cx - halfW, cy), Offset(cx + halfW, cy), 1.5f)
                    drawLine(CyberGreen.copy(alpha = 0.7f), Offset(cx, cy - halfH), Offset(cx, cy + halfH), 1.5f)
                }
            }
        }

        // View Mode Toggle Buttons (Top Right)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 62.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.End
        ) {
            Button(
                onClick = {
                    engine.triggerMenuHaptic(0.6f)
                    AudioSynth.playSound(SoundType.SCANNER)
                    isHtml5TacticalEnabled = !isHtml5TacticalEnabled
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Black.copy(alpha = 0.85f),
                    contentColor = if (isHtml5TacticalEnabled) CyberCyan else CyberGreen
                ),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        color = if (isHtml5TacticalEnabled) CyberCyan else CyberGreen.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(4.dp)
                    )
                    .height(24.dp)
                    .testTag("html5_toggle_button"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text = if (isHtml5TacticalEnabled) "VIEW: HTML5 MAP" else "VIEW: 3D NEURAL",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = {
                    engine.triggerMenuHaptic(0.8f)
                    AudioSynth.playSound(SoundType.HACK)
                    engine.isSpatialOpenWorldMode = !engine.isSpatialOpenWorldMode
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Black.copy(alpha = 0.85f),
                    contentColor = if (engine.isSpatialOpenWorldMode) CyberAmber else CyberCyan
                ),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        color = if (engine.isSpatialOpenWorldMode) CyberAmber else CyberCyan.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(4.dp)
                    )
                    .height(24.dp)
                    .testTag("spatial_openworld_toggle_button"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text = if (engine.isSpatialOpenWorldMode) "⚡ HYBRID RENDERER: ACTIVE" else "🌐 HYBRID RENDERER: OFF",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Hybrid Renderer Telemetry Inspector Overlay
        if (engine.isSpatialOpenWorldMode) {
            val telem = engine.spatialTelemetry
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 62.dp, start = 12.dp)
                    .background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                    .border(1.dp, CyberAmber.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    .padding(6.dp)
            ) {
                Column {
                    Text(
                        text = "⚡ HYBRID RENDERER (PORTAL+CHUNK+RAYCAST+VOXEL+OCTREE+BSP)",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyberAmber
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "CHUNKS: ${telem.activeChunkCount} ACTIVE  |  VOXELS: ${telem.totalVoxelBlocks} BLOCKS",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.5.sp,
                        color = CyberCyan
                    )
                    Text(
                        text = "PORTALS: ${telem.traversedSectorsCount} SECTORS / ${telem.activePortalsCount} PORTALS",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.5.sp,
                        color = CyberGreen
                    )
                    Text(
                        text = "BSP NODES: ${telem.bspNodeCount} (DEPTH ${telem.bspTreeDepth})  |  OCTREE: ${telem.octreeNodeCount} NODES",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.5.sp,
                        color = CyberCyan
                    )
                    Text(
                        text = "RAYCAST DDA: ${telem.activeRaycastScans} SCANS  |  HIT: ${"%.1f".format(telem.lastHitDistance)}m",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.5.sp,
                        color = Color.White
                    )
                    Text(
                        text = "LINES: ${telem.totalWorldLines} WORLD / ${telem.renderedLinesCount} RENDERED (${"%.1f".format(telem.cullingEfficiencyPct)}% CULLED)",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.5.sp,
                        color = CyberGreen
                    )
                    Text(
                        text = "FRAME BUILD LATENCY: ${"%.2f".format(telem.frameBuildTimeMs)}ms",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.5.sp,
                        color = CyberAmber
                    )
                }
            }
        }

        // Tactical Objective HUD Overlay
        val activeObj = if (engine.activeObjectiveIndex < engine.objectives.size) {
            engine.objectives[engine.activeObjectiveIndex]
        } else null

        if (activeObj != null) {
            val objShakeX = if (willpowerInsanity > 0.1f) {
                (sin(time * 38f) * 0.4f + cos(time * 57f) * 0.6f) * willpowerInsanity * 4f
            } else 0f
            val objShakeY = if (willpowerInsanity > 0.2f) {
                (cos(time * 31f) * 0.5f + sin(time * 47f) * 0.5f) * willpowerInsanity * 2.5f
            } else 0f

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = objShakeX.dp, y = objShakeY.dp)
                    .padding(top = 8.dp, start = 12.dp, end = 12.dp)
                    .fillMaxWidth(0.85f)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                    .border(1.dp, CyberCyan.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                    .padding(6.dp)
            ) {
                Column(horizontalAlignment = Alignment.Start) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .background(CyberCyan, RoundedCornerShape(50))
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "TACTICAL OBJECTIVE",
                            color = CyberCyan,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "LEVEL F${engine.currentFloorIndex}",
                            color = CyberCyan.copy(alpha = 0.8f),
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = activeObj.title,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = activeObj.description,
                        color = Color.LightGray,
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 10.sp
                    )
                }
            }
        }

        // Objective Completion Success Overlay Alert
        if (engine.showObjectiveNotification) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(Color.Black, RoundedCornerShape(8.dp))
                        .border(2.dp, CyberGreen, RoundedCornerShape(8.dp))
                        .padding(24.dp)
                        .fillMaxWidth(0.8f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Success",
                        tint = CyberGreen,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = engine.objectiveNotification ?: "OBJECTIVE SECURED",
                        color = CyberGreen,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.5.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = engine.objectiveNotificationSubtitle ?: "",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "SYNAPSE COUPLING STABILIZED",
                        color = CyberGreen.copy(alpha = 0.6f),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        // Chunk loading overlay
        if (engine.isChunkLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(Color.Black, RoundedCornerShape(4.dp))
                        .border(1.dp, CyberCyan, RoundedCornerShape(4.dp))
                        .padding(16.dp)
                ) {
                    CircularProgressIndicator(
                        color = CyberCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "SYNAPSE GRID REALIGNMENT...",
                        color = CyberCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "RE-COMPILING SECTOR CHUNKS",
                        color = CyberCyan.copy(alpha = 0.6f),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        // Persistent Vector-Style heads-up display (Top-Left)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 16.dp, start = 16.dp)
                .width(175.dp)
                .background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                .border(1.dp, CyberCyan.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .padding(6.dp)
                .testTag("persistent_vector_hud")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(if (engine.willpower < 30) CyberRed else CyberCyan, RoundedCornerShape(50))
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "NEURAL HUD",
                        color = CyberCyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.5.sp
                    )
                }

                HorizontalDivider(
                    color = CyberCyan.copy(alpha = 0.3f),
                    modifier = Modifier.fillMaxWidth()
                )

                // 1. WILLPOWER SYSTEM STATUS
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "Willpower",
                                tint = if (engine.willpower < 30) CyberRed else CyberGreen,
                                modifier = Modifier.size(10.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "WILLPOWER",
                                color = Color.LightGray,
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${engine.willpower}%",
                            color = if (engine.willpower < 30) CyberRed else CyberGreen,
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val activeBlocks = (engine.willpower / 10).coerceIn(0, 10)
                        for (i in 0 until 10) {
                            val isFilled = i < activeBlocks
                            val blockColor = if (isFilled) {
                                if (engine.willpower < 30) CyberRed else CyberGreen
                            } else {
                                Color.DarkGray.copy(alpha = 0.4f)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .background(blockColor, RoundedCornerShape(1.dp))
                            )
                        }
                    }
                }

                // 2. ACTIVE STEALTH STATUS
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "Stealth Scan",
                                tint = if (engine.isDetected) CyberRed else (if (engine.stealthDetectionMeter > 0f) CyberAmber else CyberCyan),
                                modifier = Modifier.size(10.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "STEALTH",
                                color = Color.LightGray,
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${engine.stealthDetectionMeter.toInt()}%",
                            color = if (engine.isDetected) CyberRed else (if (engine.stealthDetectionMeter > 0f) CyberAmber else CyberCyan),
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val activeBlocks = (engine.stealthDetectionMeter / 10f).toInt().coerceIn(0, 10)
                        for (i in 0 until 10) {
                            val isFilled = i < activeBlocks
                            val blockColor = if (isFilled) {
                                if (engine.isDetected) CyberRed else (if (engine.stealthDetectionMeter > 70f) CyberRed else CyberAmber)
                            } else {
                                Color.DarkGray.copy(alpha = 0.4f)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .background(blockColor, RoundedCornerShape(1.dp))
                            )
                        }
                    }
                }
            }
        }

        // Tactical Radar Map (Top-Right)
        TacticalRadarMap(
            engine = engine,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 135.dp, end = 16.dp)
        )

        // Text-Scrolling HUD Terminal (Bottom-Left)
        ScrollingTerminalHUD(
            engine = engine,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 16.dp, start = 16.dp)
        )

        // Stealth Cloak / Invisibility active fullscreen overlay
        if (engine.isDashing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(3.dp, CyberCyan.copy(alpha = 0.5f))
                    .background(CyberCyan.copy(alpha = 0.05f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                        .border(1.dp, CyberCyan, RoundedCornerShape(4.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = CyberCyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "SPECTRAL CLOAK ACTIVE",
                            color = CyberCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }
    }
}
