package com.example.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.AudioSynth
import com.example.audio.SoundType
import com.example.engine.GameEngine
import com.example.ui.components.GameOverOverlay
import com.example.ui.components.GamePauseOverlay
import com.example.ui.components.GameSuccessOverlay
import com.example.ui.components.StealthControlPanel
import com.example.ui.components.TacticalTelemetryHUD
import com.example.ui.components.TerminalHackingDialog
import com.example.ui.components.UpgradeMatrixDialog
import com.example.ui.components.VirtualController
import com.example.ui.render.VectorViewport
import com.example.viewmodel.GameViewModel
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GameScreen(
    engine: GameEngine,
    onBackToOnboarding: () -> Unit,
    gameViewModel: GameViewModel = viewModel()
) {
    val willpowerUiState by gameViewModel.uiState.collectAsStateWithLifecycle()
    var isScanning by remember { mutableStateOf(false) }
    var scanWaveRadius by remember { mutableStateOf(0f) }
    var showUpgradeDialog by remember { mutableStateOf(false) }

    // Fixed 16-ms simulation step. Clamp catch-up after a long frame/backgrounding.
    LaunchedEffect(engine) {
        var previous = withFrameNanos { it }
        var accumulator = 0L
        while (true) {
            val now = withFrameNanos { it }
            val elapsed = (now - previous).coerceAtLeast(1L)
            previous = now
            accumulator += elapsed.coerceAtMost(80_000_000L)
            while (accumulator >= 16_000_000L) {
                engine.updateTicks()
                accumulator -= 16_000_000L
            }
            gameViewModel.updateWillpowerTick(engine, elapsed / 1_000_000_000f)
            engine.fps = (1_000_000_000.0 / elapsed).toInt().coerceIn(1, 240)
        }
    }
    DisposableEffect(engine) {
        onDispose {
            engine.setMovementInput(0f, 0f)
            gameViewModel.onScanAnimationCompleted()
        }
    }

    // Scanner animation loop
    LaunchedEffect(isScanning) {
        if (isScanning) {
            scanWaveRadius = 0f
            while (scanWaveRadius < 1f) {
                scanWaveRadius += 0.05f
                delay(16)
            }
            isScanning = false
            gameViewModel.onScanAnimationCompleted()
        }
    }

    // Top-level haptic visual feedback state for tactical menus
    val hapticAnim = remember { Animatable(0f) }
    var hapticTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val startTime = SystemClock.uptimeMillis()
        while (true) {
            hapticTime = (SystemClock.uptimeMillis() - startTime) / 1000f
            delay(16)
        }
    }
    LaunchedEffect(engine.menuHapticTriggerTime) {
        if (engine.menuHapticTriggerTime > 0L) {
            hapticAnim.snapTo(engine.menuHapticIntensity)
            hapticAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = 280,
                    easing = LinearEasing
                )
            )
        }
    }

    val hapticShakeX = if (hapticAnim.value > 0.01f) {
        (sin(hapticTime * 75f) * 11f * hapticAnim.value).dp
    } else 0.dp
    val hapticShakeY = if (hapticAnim.value > 0.01f) {
        (cos(hapticTime * 65f) * 9f * hapticAnim.value).dp
    } else 0.dp

    val config = LocalConfiguration.current
    val isTablet = config.screenWidthDp >= 600

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        containerColor = DarkSpace
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val screenW = maxWidth
            val screenH = maxHeight
            val isLandscape = screenW > screenH
            val isWideLayout = isLandscape || screenW >= 600.dp

            // Main HUD grid splitting controls and rendering viewport dynamically based on display metrics
            if (isWideLayout) {
                // Wide / Landscape / Tablet layout - side-by-side adaptive split
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(if (screenW >= 800.dp) 2.0f else 1.4f)
                            .fillMaxHeight()
                            .border(1.dp, CyberGreen.copy(alpha = 0.3f))
                    ) {
                        VectorViewport(
                            engine = engine,
                            isScanning = isScanning,
                            scanRadiusProgress = scanWaveRadius,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .offset(x = hapticShakeX, y = hapticShakeY)
                            .background(Color.Black.copy(alpha = 0.85f))
                            .border(
                                width = 1.dp,
                                color = if (hapticAnim.value > 0.1f) Color.White.copy(alpha = 0.4f) else CyberGreen.copy(alpha = 0.2f)
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(if (screenH < 400.dp) 4.dp else 8.dp)
                    ) {
                        TacticalTelemetryHUD(
                            engine = engine,
                            onOpenUpgrades = { showUpgradeDialog = true }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        StealthControlPanel(
                            engine = engine,
                            willpowerUiState = willpowerUiState,
                            onScan = {
                                if (gameViewModel.scanNanobots(engine)) {
                                    isScanning = true
                                    engine.triggerMenuHaptic(0.8f)
                                    AudioSynth.playSound(SoundType.SCANNER)
                                    AudioSynth.playSound(SoundType.NANOBOT_STATIC, engine.getNanobotSignalInterference())
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        VirtualController(engine = engine)
                    }
                }
            } else {
                // Portrait mobile / small display layout - vertical stacked layout
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(if (screenH >= 700.dp) 1.6f else 1.2f)
                            .fillMaxWidth()
                            .border(1.dp, CyberGreen.copy(alpha = 0.3f))
                    ) {
                        VectorViewport(
                            engine = engine,
                            isScanning = isScanning,
                            scanRadiusProgress = scanWaveRadius,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .offset(x = hapticShakeX, y = hapticShakeY)
                            .background(Color.Black.copy(alpha = 0.9f))
                            .border(
                                width = 1.dp,
                                color = if (hapticAnim.value > 0.1f) Color.White.copy(alpha = 0.4f) else Color.Transparent
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(4.dp)
                    ) {
                        TacticalTelemetryHUD(
                            engine = engine,
                            onOpenUpgrades = { showUpgradeDialog = true }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        StealthControlPanel(
                            engine = engine,
                            willpowerUiState = willpowerUiState,
                            onScan = {
                                if (gameViewModel.scanNanobots(engine)) {
                                    isScanning = true
                                    engine.triggerMenuHaptic(0.8f)
                                    AudioSynth.playSound(SoundType.SCANNER)
                                    AudioSynth.playSound(SoundType.NANOBOT_STATIC, engine.getNanobotSignalInterference())
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        VirtualController(engine = engine)
                    }
                }
            }

            // NANITE UPGRADE MATRIX MODAL
            if (showUpgradeDialog) {
                UpgradeMatrixDialog(
                    engine = engine,
                    onDismiss = { showUpgradeDialog = false }
                )
            }

            // HACKING / DIALOGUE NODE OVERLAY (Real Gemini AI conversation)
            if (engine.activeTerminal != null) {
                TerminalHackingDialog(
                    engine = engine,
                    terminal = engine.activeTerminal!!,
                    isTablet = isTablet,
                    hapticShakeX = hapticShakeX,
                    hapticShakeY = hapticShakeY,
                    hapticAnimVal = hapticAnim.value
                )
            }

            // GAME OVER SCREEN (DISINTEGRATED BY NANOBOTS)
            if (engine.isGameOver) {
                GameOverOverlay(
                    engine = engine,
                    isTablet = isTablet,
                    hapticShakeX = hapticShakeX,
                    hapticShakeY = hapticShakeY,
                    hapticAnimVal = hapticAnim.value
                )
            }

            // SUCCESS SCREEN (GAME COMPLETED)
            if (engine.gameCompleted) {
                GameSuccessOverlay(
                    engine = engine,
                    isTablet = isTablet,
                    onBackToOnboarding = onBackToOnboarding
                )
            }

            // FLOATING PAUSE BUTTON
            if (!engine.isGameOver && !engine.gameCompleted && engine.activeTerminal == null) {
                IconButton(
                    onClick = {
                        engine.isPaused = !engine.isPaused
                        engine.triggerMenuHaptic(0.6f)
                        AudioSynth.playSound(SoundType.HACK)
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(40.dp)
                        .border(1.dp, CyberCyan.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .testTag("pause_toggle_button")
                ) {
                    Icon(
                        imageVector = if (engine.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = "Toggle Pause",
                        tint = CyberCyan,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // PAUSE OVERLAY (SYSTEM STASIS)
            if (engine.isPaused) {
                GamePauseOverlay(
                    engine = engine,
                    isTablet = isTablet,
                    hapticShakeX = hapticShakeX,
                    hapticShakeY = hapticShakeY,
                    hapticAnimVal = hapticAnim.value,
                    onBackToOnboarding = onBackToOnboarding
                )
            }
        }
    }
}
