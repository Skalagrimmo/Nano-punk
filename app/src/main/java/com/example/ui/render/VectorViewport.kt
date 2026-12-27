package com.example.ui.render

import android.graphics.RenderEffect
import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.GameEngine
import com.example.ui.CyberCyan
import com.example.ui.CyberGreen
import com.example.ui.CyberRed
import com.example.ui.DarkSpace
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

    val totalGlitch = if (engine.genesisMode) 0f else kotlin.math.max(glitchIntensity, nanobotSignal)
    val totalJitterX = if (totalGlitch > 0.05f) {
        sin(time * 30f) * (totalGlitch * 3f) + (if (willpowerInsanity > 0.1f) (sin(time * 42f) * willpowerInsanity * 1f) else 0f)
    } else 0f
    val totalJitterY = if (totalGlitch > 0.05f) {
        cos(time * 25f) * (totalGlitch * 2f) + (if (willpowerInsanity > 0.2f) (cos(time * 35f) * willpowerInsanity * 0.75f) else 0f)
    } else 0f

    val aberrationOffset = if (totalGlitch > 0.15f) (totalGlitch * 2f) else 0f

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
            .background(if(engine.genesisMode) androidx.compose.ui.graphics.Color(0xFF080910) else DarkSpace)
            .testTag("vector_viewport")
    ) {
        // The active game viewport is always first-person; maps are opened on demand.
        run {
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
                    val cx = size.width / 2f
                    val cy = size.height / 2f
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

        // A subtle border conveys cloak without covering the scene.
        if (engine.isDashing) {
            Box(Modifier.fillMaxSize().border(2.dp, CyberCyan.copy(alpha = 0.45f)))
        }
    }
}
