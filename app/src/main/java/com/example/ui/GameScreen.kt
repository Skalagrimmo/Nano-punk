package com.example.ui

import android.os.SystemClock
import android.os.Build
import android.graphics.RuntimeShader
import android.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.WillpowerUiState
import com.example.engine.*
import com.example.network.GeminiClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.viewinterop.AndroidView

// Theme color definitions for retro neon terminal feel
val CyberGreen = Color(0xFF00FF66)
val CyberAmber = Color(0xFFFF9900)
val CyberRed = Color(0xFFFF2244)
val CyberCyan = Color(0xFF00E5FF)
val DarkSpace = Color(0xFF020905)
val ScreenGrid = Color(0x1500FF66)

private const val GLITCH_SHADER_SRC = """
    uniform shader composable;
    uniform float2 size;
    uniform float time;
    uniform float glitchAmount;
    uniform float velocity;
    uniform float stealthFocus;
    uniform float willpowerDrain;

    float rand(float2 co) {
        return fract(sin(dot(co, float2(12.9898, 78.233))) * 43758.5453);
    }

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / size;
        
        // 1. Scanline line horizontal displacement waves (shifts with speed)
        float waveSpeed = 15.0 + velocity * 25.0;
        float waveSize = 0.003 * glitchAmount + velocity * 0.0015;
        float wave = sin(uv.y * 120.0 + time * waveSpeed) * waveSize;
        
        // 2. High frequency horizontal line tearing glitches
        float tearTime = floor(time * 12.0);
        float tearNoise = rand(float2(tearTime, 45.67));
        float tearShift = 0.0;
        if (glitchAmount > 0.1 && tearNoise < 0.45 * glitchAmount && abs(uv.y - fract(tearNoise * 13.0)) < 0.06) {
            tearShift = (rand(float2(tearTime, 89.12)) - 0.5) * 0.04 * glitchAmount;
        }
        
        // Combined UV distortion
        float2 displacedUv = float2(uv.x + wave + tearShift, uv.y);
        displacedUv = clamp(displacedUv, 0.0, 1.0);
        
        half4 color = composable.eval(displacedUv * size);
        
        // 3. Chromatic Aberration / Color splitting on green/red edges (intensifies slightly with velocity)
        float splitAmount = glitchAmount + velocity * 0.15;
        if (splitAmount > 0.2) {
            float splitDist = 0.007 * splitAmount;
            half4 colorR = composable.eval(clamp(float2(displacedUv.x - splitDist, displacedUv.y), 0.0, 1.0) * size);
            half4 colorB = composable.eval(clamp(float2(displacedUv.x + splitDist, displacedUv.y), 0.0, 1.0) * size);
            color.r = colorR.r;
            color.b = colorB.b;
        }
        
        // 4. Scrolling horizontal scanline shadow bar (speed and intensity shifts dynamically based on velocity)
        float scanlineSpeed = 5.0 + velocity * 35.0;
        float scanlineIntensity = 0.08 * glitchAmount + velocity * 0.14;
        float scanlineFreq = 1.8 - velocity * 0.5;
        float scanline = sin(fragCoord.y * scanlineFreq + time * scanlineSpeed) * scanlineIntensity;
        color.rgb -= scanline;
        
        // 4.5 Cinematic peripheral warp speed-lines at high velocities
        if (velocity > 0.1) {
            float edgeDist = min(uv.x, 1.0 - uv.x);
            if (edgeDist < 0.15) {
                float borderFactor = (0.15 - edgeDist) / 0.15;
                // High frequency border horizontal speed lines
                float speedLine = step(0.93, rand(float2(uv.y * 380.0, floor(time * 24.0)))) * borderFactor * velocity * 0.38;
                color.rgb += float3(speedLine * 0.4, speedLine, speedLine * 0.8); // Cyber Cyan glowing speed lines
            }
        }
        
        // 5. Retro screen noise/flicker
        float noise = (rand(fragCoord + time) - 0.5) * 0.05 * glitchAmount;
        color.rgb += float3(noise, noise, noise);

        // 6. Peripheral radial focus blur & vignette in Stealth mode
        if (stealthFocus > 0.05) {
            float2 center = size * 0.5;
            float2 toCenter = center - displacedUv * size;
            float dist = length(toCenter) / length(center);
            
            // Peripheral narrowing - only blur at the outer regions
            float blurStrength = pow(dist, 2.2) * 0.12 * stealthFocus;
            
            if (blurStrength > 0.005) {
                half4 blurColor = color;
                float2 stepVec = toCenter * blurStrength * 0.15;
                
                blurColor += composable.eval(clamp(displacedUv * size + stepVec * 1.0, float2(0.0), size));
                blurColor += composable.eval(clamp(displacedUv * size + stepVec * 2.0, float2(0.0), size));
                blurColor += composable.eval(clamp(displacedUv * size - stepVec * 1.0, float2(0.0), size));
                blurColor += composable.eval(clamp(displacedUv * size - stepVec * 2.0, float2(0.0), size));
                
                blurColor /= 5.0;
                
                // Blend with blurred color on the edges
                float blendFactor = clamp(pow(dist, 2.0) * stealthFocus * 0.9, 0.0, 0.9);
                color.rgb = mix(color.rgb, blurColor.rgb, blendFactor);
                
                // Add a dynamic vignette focusing effect
                float vignette = clamp(1.0 - pow(dist, 2.5) * 0.45 * stealthFocus, 0.0, 1.0);
                color.rgb *= vignette;
            }
        }

        // 7. Subtle color-shifting monochromatic violet tint when stealth is high
        if (stealthFocus > 0.05) {
            float luminance = dot(color.rgb, float3(0.299, 0.587, 0.114));
            float3 violetTint = float3(0.42 * luminance, 0.05 * luminance, 0.82 * luminance);
            float tintBlend = stealthFocus * 0.72; // max 72% monochromatic shift to be subtle but distinctive
            color.rgb = mix(color.rgb, violetTint, tintBlend);
        }

        // 8. Shader-based nanobot interference screen edge purple tint as willpower drains
        if (willpowerDrain > 0.01) {
            float2 centerUV = float2(0.5, 0.5);
            float distFromCenter = length(uv - centerUV) * 1.414;
            
            // Vignette factor focusing on outer screen edges
            float edgeVignette = smoothstep(0.32, 0.98, distFromCenter);
            
            // Pulsing nanobot signal interference wave effect
            float nanobotPulse = 0.85 + 0.15 * sin(time * 24.0 + fragCoord.y * 0.08);
            float edgeIntensity = edgeVignette * willpowerDrain * nanobotPulse;
            
            if (edgeIntensity > 0.01) {
                // Vibrant electric purple / neon magenta-purple nanobot interference color
                float3 purpleEdgeColor = float3(0.68, 0.05, 0.95);
                
                // Add high-frequency static noise on border pixels as willpower drops lower
                if (willpowerDrain > 0.35) {
                    float borderNoise = (rand(fragCoord * time) - 0.5) * 0.30 * willpowerDrain;
                    purpleEdgeColor += float3(borderNoise, borderNoise * 0.15, borderNoise * 1.25);
                }
                
                // Mix electric purple tint into screen edges
                color.rgb = mix(color.rgb, purpleEdgeColor, clamp(edgeIntensity * 0.85, 0.0, 0.90));
            }
        }

        return color;
    }
"""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(
    engine: GameEngine,
    onBackToOnboarding: () -> Unit,
    gameViewModel: GameViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val willpowerUiState by gameViewModel.uiState.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    var isScanning by remember { mutableStateOf(false) }
    var scanWaveRadius by remember { mutableStateOf(0f) }

    // Dialogue chat logs
    var chatInput by remember { mutableStateOf("") }
    val chatHistory = remember { mutableStateListOf<GeminiClient.ChatMessage>() }
    var isWaitingForHivemind by remember { mutableStateOf(false) }

    // Running the actual 60 FPS update loop
    LaunchedEffect(Unit) {
        var lastTime = SystemClock.uptimeMillis()
        while (true) {
            val now = SystemClock.uptimeMillis()
            val elapsed = now - lastTime
            if (elapsed >= 16) {
                val dt = elapsed / 1000f
                engine.updateTicks()
                gameViewModel.updateWillpowerTick(engine, dt)
                // Simple FPS calculation
                engine.fps = (1000f / elapsed).toInt().coerceIn(1, 60)
                lastTime = now
            }
            delay(16)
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
    val hapticAnim = remember { androidx.compose.animation.core.Animatable(0f) }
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
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = 280,
                    easing = androidx.compose.animation.core.LinearEasing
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
                        VectorViewport(engine, isScanning, scanWaveRadius)
                        VectorWireframeHUDLayer(engine = engine, isScanning = isScanning, scanProgress = scanWaveRadius, modifier = Modifier.fillMaxSize())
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
                        TacticalTelemetryHUD(engine)
                        Spacer(modifier = Modifier.height(4.dp))
                        StealthControlPanel(
                            engine = engine,
                            willpowerUiState = willpowerUiState,
                            onScan = {
                                isScanning = true
                                gameViewModel.scanNanobots(engine)
                                engine.triggerMenuHaptic(0.8f) // Scan haptic spike
                                AudioSynth.playSound(SoundType.SCANNER)
                                AudioSynth.playSound(SoundType.NANOBOT_STATIC, engine.getNanobotSignalInterference())
                                engine.recoverPlayerPosition()
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        VirtualController(engine)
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
                        VectorViewport(engine, isScanning, scanWaveRadius)
                        VectorWireframeHUDLayer(engine = engine, isScanning = isScanning, scanProgress = scanWaveRadius, modifier = Modifier.fillMaxSize())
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
                        TacticalTelemetryHUD(engine)
                        Spacer(modifier = Modifier.height(4.dp))
                        StealthControlPanel(
                            engine = engine,
                            willpowerUiState = willpowerUiState,
                            onScan = {
                                isScanning = true
                                gameViewModel.scanNanobots(engine)
                                engine.triggerMenuHaptic(0.8f) // Scan haptic spike
                                AudioSynth.playSound(SoundType.SCANNER)
                                AudioSynth.playSound(SoundType.NANOBOT_STATIC, engine.getNanobotSignalInterference())
                                engine.recoverPlayerPosition()
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        VirtualController(engine)
                    }
                }
            }

            // HACKING / DIALOGUE NODE OVERLAY (Real Gemini AI conversation)
            if (engine.activeTerminal != null) {
                val terminal = engine.activeTerminal!!
                // Initialize history for this terminal if empty
                if (chatHistory.isEmpty()) {
                    chatHistory.add(
                        GeminiClient.ChatMessage(
                            "model",
                            terminal.value
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.85f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(if (isTablet) 0.7f else 0.95f)
                            .fillMaxHeight(0.85f)
                            .offset(x = hapticShakeX, y = hapticShakeY)
                            .background(DarkSpace)
                            .border(
                                width = (2f + 3f * hapticAnim.value).dp,
                                color = if (hapticAnim.value > 0.1f) Color.White else CyberAmber,
                                shape = RoundedCornerShape(4.dp)
                            )
                            .padding(16.dp)
                    ) {
                        // Terminal Header
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Default.Terminal,
                                contentDescription = "Terminal",
                                tint = CyberAmber,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = terminal.name,
                                color = CyberAmber,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }

                        HorizontalDivider(
                            color = CyberAmber.copy(alpha = 0.4f),
                            modifier = Modifier.padding(vertical = 8.dp)
                        )

                        // Dialogue History List
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.5f))
                                .padding(8.dp)
                        ) {
                            items(chatHistory) { msg ->
                                val isUser = msg.role == "user"
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                                ) {
                                    Text(
                                        text = if (isUser) "[YOU_LINK]" else "[HIVEMIND_COUPLED]",
                                        color = if (isUser) CyberCyan else CyberAmber,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                if (isUser) CyberCyan.copy(alpha = 0.1f) else CyberAmber.copy(alpha = 0.1f),
                                                RoundedCornerShape(4.dp)
                                            )
                                            .border(
                                                1.dp,
                                                if (isUser) CyberCyan.copy(alpha = 0.3f) else CyberAmber.copy(alpha = 0.3f),
                                                RoundedCornerShape(4.dp)
                                            )
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            text = msg.text,
                                            color = if (isUser) CyberCyan else CyberAmber,
                                            fontSize = 14.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            }
                            if (isWaitingForHivemind) {
                                item {
                                    Text(
                                        text = "HIVEMIND NEURAL COMPILING...",
                                        color = CyberAmber,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Text Field Input
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = chatInput,
                                onValueChange = { chatInput = it },
                                placeholder = {
                                    Text(
                                        "Input tactical query/willpower command...",
                                        color = CyberAmber.copy(alpha = 0.4f),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp
                                    )
                                },
                                textStyle = LocalTextStyle.current.copy(
                                    color = CyberAmber,
                                    fontFamily = FontFamily.Monospace
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CyberAmber,
                                    unfocusedBorderColor = CyberAmber.copy(alpha = 0.5f),
                                    cursorColor = CyberAmber,
                                    focusedTextColor = CyberAmber,
                                    unfocusedTextColor = CyberAmber
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_input_field"),
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (chatInput.isNotBlank() && !isWaitingForHivemind) {
                                        val userMsg = chatInput
                                        chatHistory.add(GeminiClient.ChatMessage("user", userMsg))
                                        chatInput = ""
                                        isWaitingForHivemind = true
                                        engine.triggerMenuHaptic(1.0f) // Send button haptic buzz
                                        
                                        coroutineScope.launch {
                                            val reply = GeminiClient.getHivemindResponse(chatHistory, terminal.name)
                                            chatHistory.add(GeminiClient.ChatMessage("model", reply))
                                            isWaitingForHivemind = false
                                            
                                            // Trigger retro click buzz on text arrival
                                            AudioSynth.playSound(SoundType.HACK)
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberAmber),
                                modifier = Modifier
                                    .height(56.dp)
                                    .testTag("send_chat_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.Black)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Tactical Force-Override option using Player Willpower
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Button(
                                onClick = {
                                    if (engine.willpower >= 25) {
                                        engine.willpower -= 25
                                        terminal.active = false // unlocks!
                                        engine.triggerMenuHaptic(1.6f) // Extreme willpower override haptic spike!
                                        
                                        // Deactivate nearest forcefield
                                        val nearestField = engine.level.entities.firstOrNull { 
                                            it.type == EntityType.FORCEFIELD && 
                                            it.active && 
                                            kotlin.math.abs(it.position.y - terminal.position.y) < 3.0f 
                                        }
                                        if (nearestField != null) {
                                            nearestField.active = false
                                            engine.terminalUnlockedMessage = "SEC-GRID DISABLED"
                                        } else {
                                            engine.terminalUnlockedMessage = "SUBGRID REBOOTED"
                                        }
                                        
                                        AudioSynth.playSound(SoundType.REBOOT)
                                        engine.activeTerminal = null
                                        chatHistory.clear()
                                    }
                                },
                                enabled = engine.willpower >= 25,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CyberGreen,
                                    disabledContainerColor = CyberGreen.copy(alpha = 0.2f)
                                ),
                                modifier = Modifier.testTag("willpower_override_button")
                            ) {
                                Text(
                                    "FORCE OVERRIDE (25 WILL)",
                                    color = Color.Black,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    engine.triggerMenuHaptic(0.5f) // Subtle link closed click
                                    engine.activeTerminal = null
                                    chatHistory.clear()
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CyberAmber),
                                modifier = Modifier.testTag("close_terminal_button")
                            ) {
                                Text(
                                    "CLOSE LINK",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            // GAME OVER SCREEN (DISINTEGRATED BY NANOBOTS)
            if (engine.isGameOver) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.95f))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth(if (isTablet) 0.6f else 0.95f)
                            .border(2.dp, CyberRed, RoundedCornerShape(4.dp))
                            .background(DarkSpace)
                            .padding(24.dp)
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = "Alert",
                            tint = CyberRed,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "SYSTEM DISINTEGRATION",
                            color = CyberRed,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Your biological presence was cataloged and fully digested as raw sub-nanite resource. The collective hivemind remains intact.",
                            color = CyberRed.copy(alpha = 0.8f),
                            fontSize = 14.sp,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = { engine.resetGame() },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("respawn_button")
                        ) {
                            Text(
                                "RE-MATERIALIZE IMMUNIZED CARRIER",
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // SUCCESS SCREEN (GAME COMPLETED)
            if (engine.gameCompleted) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.95f))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth(if (isTablet) 0.6f else 0.95f)
                            .border(2.dp, CyberGreen, RoundedCornerShape(4.dp))
                            .background(DarkSpace)
                            .padding(24.dp)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = "Success",
                            tint = CyberGreen,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "HIVEMIND REBOOTED",
                            color = CyberGreen,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Trillions of nanobots have successfully synchronized with your immune biological baseline. The collective insanity is broken. Humanity has been saved from the brink of absolute extinction.",
                            color = CyberGreen.copy(alpha = 0.8f),
                            fontSize = 14.sp,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = {
                                engine.resetGame()
                                onBackToOnboarding()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("finish_game_button")
                        ) {
                            Text(
                                "RETURN TO COMMAND DECK",
                                color = Color.Black,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // FLOATING PAUSE BUTTON
            if (!engine.isGameOver && !engine.gameCompleted && engine.activeTerminal == null) {
                IconButton(
                    onClick = {
                        engine.isPaused = !engine.isPaused
                        engine.triggerMenuHaptic(0.6f) // Floating pause haptic buzz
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
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.85f))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth(if (isTablet) 0.6f else 0.95f)
                            .offset(x = hapticShakeX, y = hapticShakeY)
                            .border(
                                width = (1.5f + 3f * hapticAnim.value).dp,
                                color = if (hapticAnim.value > 0.1f) Color.White else CyberCyan,
                                shape = RoundedCornerShape(4.dp)
                            )
                            .background(DarkSpace.copy(alpha = 0.95f))
                            .padding(24.dp)
                    ) {
                        Icon(
                            Icons.Default.Pause,
                            contentDescription = "Pause",
                            tint = CyberCyan,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "SYSTEM STASIS - PAUSED",
                            color = CyberCyan,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Simulation and hostiles are frozen in stasis.",
                            color = CyberCyan.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center
                        )
                        
                        Spacer(modifier = Modifier.height(20.dp))
                        
                        // Debug Settings Frame
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, CyberCyan.copy(alpha = 0.3f), RoundedCornerShape(2.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "TACTICAL DEBUG MATRIX",
                                color = CyberCyan.copy(alpha = 0.9f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            
                            // Debug Option 1: Show Drone Paths
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "DRONE_PATHS_VISUALIZATION",
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Button(
                                    onClick = {
                                        engine.isDebugPathDrawing = !engine.isDebugPathDrawing
                                        engine.triggerMenuHaptic(0.4f) // Minor toggle haptic
                                        AudioSynth.playSound(SoundType.HACK)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (engine.isDebugPathDrawing) CyberGreen.copy(alpha = 0.2f) else Color.DarkGray.copy(alpha = 0.3f)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, if (engine.isDebugPathDrawing) CyberGreen else Color.Gray),
                                    shape = RoundedCornerShape(2.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(28.dp).testTag("debug_paths_toggle")
                                ) {
                                    Text(
                                        text = if (engine.isDebugPathDrawing) "[ ENABLED ]" else "[ DISABLED ]",
                                        color = if (engine.isDebugPathDrawing) CyberGreen else Color.Gray,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Debug Option 2: No-Clip Mode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "QUANTUM_NOCLIP_DRIFT",
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Button(
                                    onClick = {
                                        engine.isNoclip = !engine.isNoclip
                                        engine.triggerMenuHaptic(0.4f) // Minor toggle haptic
                                        AudioSynth.playSound(SoundType.HACK)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (engine.isNoclip) CyberGreen.copy(alpha = 0.2f) else Color.DarkGray.copy(alpha = 0.3f)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, if (engine.isNoclip) CyberGreen else Color.Gray),
                                    shape = RoundedCornerShape(2.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(28.dp).testTag("debug_noclip_toggle")
                                ) {
                                    Text(
                                        text = if (engine.isNoclip) "[ ACTIVE ]" else "[ INACTIVE ]",
                                        color = if (engine.isNoclip) CyberGreen else Color.Gray,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Debug Option 3: Stealth Cloak (Invincible)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "STEALTH_CLOAK_INVIOLABLE",
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Button(
                                    onClick = {
                                        engine.isInvincible = !engine.isInvincible
                                        engine.triggerMenuHaptic(0.4f) // Minor toggle haptic
                                        AudioSynth.playSound(SoundType.HACK)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (engine.isInvincible) CyberGreen.copy(alpha = 0.2f) else Color.DarkGray.copy(alpha = 0.3f)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, if (engine.isInvincible) CyberGreen else Color.Gray),
                                    shape = RoundedCornerShape(2.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(28.dp).testTag("debug_invincible_toggle")
                                ) {
                                    Text(
                                        text = if (engine.isInvincible) "[ ACTIVE ]" else "[ INACTIVE ]",
                                        color = if (engine.isInvincible) CyberGreen else Color.Gray,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(20.dp))
                        
                        // Action buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Resume button
                            Button(
                                onClick = {
                                    engine.isPaused = false
                                    engine.triggerMenuHaptic(0.8f) // Resume click haptic
                                    AudioSynth.playSound(SoundType.REBOOT)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan),
                                shape = RoundedCornerShape(2.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("resume_simulation_button")
                            ) {
                                Text(
                                    "RESUME SIMULATION",
                                    color = Color.Black,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                            
                            // Exit button
                            OutlinedButton(
                                onClick = {
                                    engine.triggerMenuHaptic(1.2f) // Abort action heavy haptic
                                    engine.resetGame()
                                    onBackToOnboarding()
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CyberRed),
                                border = androidx.compose.foundation.BorderStroke(1.dp, CyberRed),
                                shape = RoundedCornerShape(2.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("abort_simulation_button")
                            ) {
                                Text(
                                    "ABORT SIMULATION",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VectorViewport(engine: GameEngine, isScanning: Boolean, scanRadiusProgress: Float) {
    // Pre-allocated / cached Paint objects to achieve extremely low memory overhead and eliminate GC pressure
    val wpTextPaintGreen = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.GREEN
            textSize = 18f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val wpTextPaintRed = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.RED
            textSize = 18f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val labelPaintGreen = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.GREEN
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val labelPaintRed = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.RED
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val stTextPaintCyan = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.CYAN
            textSize = 18f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val stTextPaintRed = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.RED
            textSize = 18f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val labelPaintCyan = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.CYAN
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val objNamePaint = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.CYAN
            textSize = 20f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            isAntiAlias = true
        }
    }
    val objDistPaint = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.CYAN
            textSize = 16f
            typeface = android.graphics.Typeface.MONOSPACE
            isAntiAlias = true
        }
    }
    val scanCoordPaint = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.GREEN
            textSize = 12f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            isAntiAlias = true
        }
    }
    val scanCoordSubPaint = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.CYAN
            textSize = 10f
            typeface = android.graphics.Typeface.MONOSPACE
            isAntiAlias = true
        }
    }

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

    val willpowerInsanity = (1.0f - engine.willpower / 100f).coerceIn(0.0f, 1.0f)
    
    // Haptic/tactile click animation state inside viewport
    val hapticAnim = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(engine.menuHapticTriggerTime) {
        if (engine.menuHapticTriggerTime > 0L) {
            hapticAnim.snapTo(engine.menuHapticIntensity)
            hapticAnim.animateTo(
                targetValue = 0f,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = 250,
                    easing = androidx.compose.animation.core.LinearEasing
                )
            )
        }
    }
    
    // Fast, organic, nerve-like jitter frequency
    val hudJitterSpeed = time * 35f
    val hudJitterX = if (willpowerInsanity > 0.05f) {
        val threshold = if (engine.willpower < 30) 0.3f else 0.7f
        val noise = (sin(hudJitterSpeed) * 0.4f + cos(hudJitterSpeed * 1.7f) * 0.6f)
        if (willpowerInsanity > threshold) {
            noise * willpowerInsanity * 12f
        } else {
            noise * willpowerInsanity * 3f
        }
    } else 0f

    val hudJitterY = if (willpowerInsanity > 0.15f) {
        val threshold = if (engine.willpower < 30) 0.4f else 0.8f
        val noise = (cos(hudJitterSpeed * 1.3f) * 0.5f + sin(hudJitterSpeed * 2.1f) * 0.5f)
        if (willpowerInsanity > threshold) {
            noise * willpowerInsanity * 8f
        } else {
            noise * willpowerInsanity * 2f
        }
    } else 0f

    // Inject high-intensity haptic jitter spike on terminal click
    val hapticJitterX = if (hapticAnim.value > 0f) {
        (sin(time * 55f) * 14f + cos(time * 95f) * 9f) * hapticAnim.value
    } else 0f
    val hapticJitterY = if (hapticAnim.value > 0f) {
        (cos(time * 48f) * 11f + sin(time * 82f) * 6f) * hapticAnim.value
    } else 0f

    val totalJitterX = hudJitterX + hapticJitterX
    val totalJitterY = hudJitterY + hapticJitterY

    // Chromatic aberration splits colors horizontally - adds heavy haptic spike!
    val aberrationOffset = willpowerInsanity * 7f * (0.8f + 0.4f * sin(time * 18f)) + hapticAnim.value * 22f

    var isHtml5TacticalEnabled by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkSpace)
    ) {
        if (isHtml5TacticalEnabled) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = WebViewClient()
                        addJavascriptInterface(object {
                            @android.webkit.JavascriptInterface
                            fun getPlayerX(): Float = engine.camera.x
                            @android.webkit.JavascriptInterface
                            fun getPlayerZ(): Float = engine.camera.z
                            @android.webkit.JavascriptInterface
                            fun getPlayerYaw(): Float = engine.camera.yaw
                            @android.webkit.JavascriptInterface
                            fun getFloorIndex(): Int = engine.currentFloorIndex
                            @android.webkit.JavascriptInterface
                            fun getWillpower(): Int = engine.willpower
                            @android.webkit.JavascriptInterface
                            fun getStealthMeter(): Float = engine.stealthDetectionMeter
                            @android.webkit.JavascriptInterface
                            fun isDetected(): Boolean = engine.isDetected
                            @android.webkit.JavascriptInterface
                            fun isDashing(): Boolean = engine.isDashing
                            @android.webkit.JavascriptInterface
                            fun getPlayerVelocity(): Float = engine.movementVelocity
                            @android.webkit.JavascriptInterface
                            fun isRecoveryActive(): Boolean = engine.isRecoveryActive
                            @android.webkit.JavascriptInterface
                            fun getRecoverySecondsLeft(): Float = engine.recoverySecondsLeft
                            @android.webkit.JavascriptInterface
                            fun isInDroneZone(): Boolean = engine.isInDroneDetectionZone()
                            @android.webkit.JavascriptInterface
                            fun getEntitiesJson(): String {
                                val sb = StringBuilder()
                                sb.append("[")
                                engine.level.entities.forEachIndexed { idx, ent ->
                                    if (idx > 0) sb.append(",")
                                    sb.append("{")
                                    sb.append("\"id\":\"" + ent.id + "\",")
                                    sb.append("\"type\":\"" + ent.type.name + "\",")
                                    sb.append("\"x\":" + ent.position.x + ",")
                                    sb.append("\"y\":" + ent.position.y + ",")
                                    sb.append("\"z\":" + ent.position.z + ",")
                                    sb.append("\"range\":" + ent.range + ",")
                                    sb.append("\"active\":" + ent.active + ",")
                                    sb.append("\"isAlert\":" + ent.isAlert + ",")
                                    sb.append("\"name\":\"" + ent.name.replace("\"", "\\\"") + "\"")
                                    sb.append("}")
                                }
                                sb.append("]")
                                return sb.toString()
                            }
                            @android.webkit.JavascriptInterface
                            fun triggerLure(x: Float, z: Float) {
                                engine.triggerMenuHaptic(0.9f)
                                AudioSynth.playSound(SoundType.SCANNER)
                                engine.terminalUnlockedMessage = "DECOY ACTIVE AT: " + String.format("%.1f", x) + ", " + String.format("%.1f", z)
                            }
                        }, "AndroidInterface")

                        val htmlContent = """
                        <!DOCTYPE html>
                        <html>
                        <head>
                        <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no">
                        <style>
                            @keyframes monitor-flicker {
                                0% { opacity: 0.985; }
                                50% { opacity: 1.0; }
                                100% { opacity: 0.99; }
                            }
                            @keyframes beam-sweep {
                                0% { top: -10%; }
                                100% { top: 110%; }
                            }
                            @keyframes scanline-roll {
                                0% { transform: translateY(0); }
                                100% { transform: translateY(8px); }
                            }
                            @keyframes nanobot-glitch {
                                0%, 93%, 97%, 100% {
                                    transform: translate(0, 0) skew(0deg);
                                    text-shadow: 0 0 3px currentColor;
                                    opacity: 1;
                                }
                                94% {
                                    transform: translate(-1.5px, 0.5px) skew(-1.5deg);
                                    text-shadow: -1.5px 0 #ff0055, 1.5px 0 #00ffff, 0 0 4px currentColor;
                                    filter: brightness(1.3) contrast(1.15);
                                    opacity: 0.92;
                                }
                                95% {
                                    transform: translate(1.5px, -1px) skew(1deg);
                                    text-shadow: 1.5px -0.5px #ff0055, -1.5px 0.5px #00ffff, 0 0 5px currentColor;
                                    filter: brightness(1.4) hue-rotate(8deg);
                                    opacity: 0.88;
                                }
                                96% {
                                    transform: translate(-0.5px, 1px) skew(0deg);
                                    text-shadow: -0.5px 0.5px #ff0055, 0.5px -0.5px #00ffff, 0 0 3px currentColor;
                                    filter: brightness(1.1) hue-rotate(-8deg);
                                    opacity: 0.95;
                                }
                            }
                            body {
                                margin: 0;
                                padding: 0;
                                background-color: #03080c;
                                color: #00ff66;
                                font-family: 'Courier New', Courier, monospace;
                                overflow: hidden;
                                user-select: none;
                                -webkit-user-select: none;
                                animation: monitor-flicker 0.25s infinite;
                            }
                            #canvas {
                                display: block;
                                width: 100vw;
                                height: 100vh;
                                box-sizing: border-box;
                                filter: url(#vector-crt) contrast(1.15) brightness(1.2) saturate(1.1);
                            }
                            .screen-overlay {
                                position: absolute;
                                top: 0;
                                left: 0;
                                width: 100vw;
                                height: 100vh;
                                background: 
                                    linear-gradient(90deg, rgba(0, 255, 102, 0.03), rgba(0, 255, 255, 0.01), rgba(0, 255, 102, 0.03)),
                                    radial-gradient(circle, rgba(0,0,0,0) 60%, rgba(0,0,0,0.85) 100%);
                                background-size: 6px 100%, 100% 100%;
                                pointer-events: none;
                                z-index: 10;
                                opacity: 0.9;
                            }
                            .svg-scanline-overlay {
                                position: absolute;
                                top: -8px;
                                left: 0;
                                width: 100vw;
                                height: calc(100vh + 8px);
                                pointer-events: none;
                                z-index: 12;
                                animation: scanline-roll 0.22s linear infinite;
                            }
                            .scanline-beam {
                                position: absolute;
                                left: 0;
                                width: 100%;
                                height: 45px;
                                background: linear-gradient(to bottom, rgba(0, 255, 102, 0) 0%, rgba(0, 255, 102, 0.08) 50%, rgba(0, 255, 102, 0) 100%);
                                pointer-events: none;
                                z-index: 11;
                                animation: beam-sweep 6s linear infinite;
                            }
                            .hud-overlay {
                                position: absolute;
                                top: 8px;
                                left: 8px;
                                pointer-events: none;
                                z-index: 5;
                                font-size: 7.5px;
                                text-shadow: 0 0 3px #00ff66;
                                line-height: 1.2;
                                animation: nanobot-glitch 12s infinite;
                            }
                            .quantum-overlay {
                                position: absolute;
                                bottom: 35px;
                                left: 8px;
                                pointer-events: none;
                                z-index: 15;
                                font-size: 7px;
                                font-family: inherit;
                                color: #00ffff;
                                text-shadow: 0 0 3px #00ffff;
                                line-height: 1.2;
                                background: rgba(0, 16, 24, 0.65);
                                border: 1px solid rgba(0, 255, 255, 0.4);
                                padding: 4px 6px;
                                border-radius: 3px;
                                box-shadow: 0 0 6px rgba(0, 255, 255, 0.2);
                                animation: nanobot-glitch 10s infinite;
                                animation-delay: 1.5s;
                            }
                            .willpower-hud {
                                position: absolute;
                                bottom: 85px;
                                left: 8px;
                                pointer-events: none;
                                z-index: 15;
                                font-size: 7px;
                                font-family: inherit;
                                color: #00ff66;
                                text-shadow: 0 0 3px #00ff66;
                                background: rgba(0, 12, 6, 0.65);
                                border: 1px solid rgba(0, 255, 102, 0.4);
                                padding: 4px 6px;
                                border-radius: 3px;
                                box-shadow: 0 0 6px rgba(0, 255, 102, 0.15);
                                width: 110px;
                                line-height: 1.2;
                                animation: nanobot-glitch 14s infinite;
                                animation-delay: 0.5s;
                            }
                            .wp-header {
                                font-weight: bold;
                                margin-bottom: 2px;
                                letter-spacing: 0.3px;
                            }
                            .wp-bar-container {
                                display: flex;
                                gap: 2px;
                                margin: 3px 0;
                            }
                            .wp-segment {
                                flex: 1;
                                height: 5px;
                                background: rgba(0, 255, 102, 0.1);
                                border: 1px solid rgba(0, 255, 102, 0.3);
                                transform: skewX(-20deg);
                                transition: background 0.2s, box-shadow 0.2s;
                            }
                            .wp-segment.active {
                                background: #00ff66;
                                border-color: #00ff66;
                                box-shadow: 0 0 4px rgba(0, 255, 102, 0.8);
                            }
                            .wp-segment.active.low {
                                background: #ff2244;
                                border-color: #ff2244;
                                box-shadow: 0 0 4px rgba(255, 34, 68, 0.8);
                            }
                            .wp-segment.active.medium {
                                background: #ff9900;
                                border-color: #ff9900;
                                box-shadow: 0 0 4px rgba(255, 153, 0, 0.8);
                            }
                            .wp-footer {
                                font-size: 6.5px;
                                text-align: right;
                            }
                            .hud-controls {
                                position: absolute;
                                bottom: 8px;
                                left: 50%;
                                transform: translateX(-50%);
                                display: flex;
                                gap: 4px;
                                z-index: 15;
                            }
                            .btn {
                                background: rgba(0, 255, 102, 0.1);
                                border: 1px solid #00ff66;
                                color: #00ff66;
                                padding: 3px 6px;
                                font-size: 7.5px;
                                font-family: inherit;
                                text-transform: uppercase;
                                cursor: pointer;
                                outline: none;
                                box-shadow: 0 0 3px rgba(0, 255, 102, 0.2);
                            }
                            .btn:active {
                                background: rgba(0, 255, 102, 0.4);
                                box-shadow: 0 0 6px rgba(0, 255, 102, 0.6);
                            }
                            .btn.active {
                                background: rgba(0, 255, 102, 0.3);
                                border-color: #00ffff;
                                color: #00ffff;
                            }
                            #log-panel {
                                position: absolute;
                                top: 12px;
                                right: 12px;
                                max-width: 160px;
                                font-size: 8px;
                                text-align: right;
                                opacity: 0.8;
                                pointer-events: none;
                                line-height: 1.3;
                                animation: nanobot-glitch 13s infinite;
                                animation-delay: 2.5s;
                            }
                            
                            /* Persistent Tactical HUD Style */
                            .tactical-hud {
                                position: absolute;
                                bottom: 35px;
                                right: 8px;
                                width: 125px;
                                background: rgba(0, 10, 8, 0.75);
                                border: 1px solid rgba(0, 255, 102, 0.35);
                                border-radius: 4px;
                                padding: 6px;
                                z-index: 15;
                                font-size: 7px;
                                color: #00ff66;
                                font-family: inherit;
                                box-shadow: 0 0 8px rgba(0, 255, 102, 0.15);
                                text-shadow: 0 0 3px rgba(0, 255, 102, 0.5);
                                pointer-events: none;
                                display: flex;
                                flex-direction: column;
                                gap: 4px;
                                animation: nanobot-glitch 11s infinite;
                                animation-delay: 1s;
                            }
                            
                            /* 80s Tech Corner brackets */
                            .tactical-hud::before {
                                content: '';
                                position: absolute;
                                top: -1px; left: -1px;
                                width: 6px; height: 6px;
                                border-top: 2px solid #00ffff;
                                border-left: 2px solid #00ffff;
                            }
                            .tactical-hud::after {
                                content: '';
                                position: absolute;
                                bottom: -1px; right: -1px;
                                width: 6px; height: 6px;
                                border-bottom: 2px solid #00ffff;
                                border-right: 2px solid #00ffff;
                            }

                            .tac-title {
                                font-weight: bold;
                                text-transform: uppercase;
                                display: flex;
                                justify-content: space-between;
                                align-items: center;
                                border-bottom: 1px solid rgba(0, 255, 102, 0.2);
                                padding-bottom: 2px;
                                margin-bottom: 2px;
                                color: #00ffff;
                                text-shadow: 0 0 3px rgba(0, 255, 255, 0.5);
                                letter-spacing: 0.2px;
                            }

                            .tac-pulse {
                                width: 4px;
                                height: 4px;
                                background-color: #00ff66;
                                border-radius: 50%;
                                display: inline-block;
                                animation: pulse-glow 1s infinite alternate;
                            }
                            @keyframes pulse-glow {
                                0% { opacity: 0.3; box-shadow: 0 0 1px #00ff66; }
                                100% { opacity: 1.0; box-shadow: 0 0 6px #00ff66; }
                            }

                            /* Radar Visual Container */
                            .radar-scope-container {
                                width: 100%;
                                display: flex;
                                justify-content: center;
                                align-items: center;
                                margin: 4px 0;
                            }

                            .radar-scope {
                                width: 64px;
                                height: 64px;
                                border-radius: 50%;
                                border: 1px dashed rgba(0, 255, 102, 0.4);
                                position: relative;
                                background: radial-gradient(circle, rgba(0, 30, 15, 0.2) 20%, rgba(0, 10, 5, 0.45) 100%);
                                overflow: hidden;
                            }

                            /* Radar sweep animation */
                            .radar-sweep {
                                position: absolute;
                                top: 50%;
                                left: 50%;
                                width: 50%;
                                height: 50%;
                                background: linear-gradient(45deg, rgba(0, 255, 102, 0.25) 0%, rgba(0, 255, 102, 0) 60%);
                                transform-origin: 0% 0%;
                                animation: radar-spin 3s linear infinite;
                                pointer-events: none;
                            }
                            @keyframes radar-spin {
                                0% { transform: rotate(0deg); }
                                100% { transform: rotate(360deg); }
                            }

                            /* Tactical grid crosshairs */
                            .radar-cross-h {
                                position: absolute;
                                top: 50%; left: 5%; right: 5%;
                                height: 1px;
                                background: rgba(0, 255, 102, 0.2);
                            }
                            .radar-cross-v {
                                position: absolute;
                                left: 50%; top: 5%; bottom: 5%;
                                width: 1px;
                                background: rgba(0, 255, 102, 0.2);
                            }

                            /* Pulsing blips */
                            .radar-blip {
                                position: absolute;
                                width: 4px;
                                height: 4px;
                                background-color: #ff3300;
                                border-radius: 50%;
                                transform: translate(-50%, -50%);
                                box-shadow: 0 0 5px #ff3300;
                                animation: blip-fade 1.5s infinite ease-out;
                            }
                            @keyframes blip-fade {
                                0% { opacity: 1; transform: translate(-50%, -50%) scale(1); }
                                50% { opacity: 0.5; transform: translate(-50%, -50%) scale(1.3); }
                                100% { opacity: 1; transform: translate(-50%, -50%) scale(1); }
                            }

                            /* Player marker in the center of radar */
                            .radar-player-marker {
                                position: absolute;
                                top: 50%; left: 50%;
                                width: 4px;
                                height: 4px;
                                border: 1px solid #00ffff;
                                background: #0088ff;
                                transform: translate(-50%, -50%);
                                clip-path: polygon(50% 0%, 10% 100%, 90% 100%);
                                box-shadow: 0 0 3px #00ffff;
                            }

                            /* Warning alert flashing */
                            .tac-alert {
                                background: rgba(255, 51, 0, 0.15);
                                border: 1px solid #ff3300;
                                color: #ff3300;
                                text-shadow: 0 0 3px #ff3300;
                                font-weight: bold;
                                padding: 2px 4px;
                                border-radius: 2px;
                                text-align: center;
                                animation: alert-flash 0.5s steps(2, start) infinite;
                                margin-top: 2px;
                                display: none;
                            }
                            @keyframes alert-flash {
                                0% { opacity: 0.2; }
                                100% { opacity: 1.0; }
                            }

                            /* SVG stealth bar styling */
                            .tac-stealth-container {
                                display: flex;
                                flex-direction: column;
                                gap: 2px;
                            }
                            .tac-stealth-header {
                                display: flex;
                                justify-content: space-between;
                            }
                            .tac-stealth-bar {
                                height: 6px;
                                border: 1px solid rgba(0, 255, 102, 0.4);
                                position: relative;
                                background: rgba(0, 20, 10, 0.5);
                                overflow: hidden;
                            }
                            .tac-stealth-fill {
                                height: 100%;
                                width: 100%;
                                background: #00ff66;
                                box-shadow: 0 0 4px #00ff66;
                                transition: width 0.15s ease-out, background-color 0.2s;
                            }
                        </style>
                        </head>
                        <body>
                            <!-- SVG filter for retro vector phosphor glow, color bleed, and screen curvature -->
                            <svg style="position: absolute; width: 0; height: 0;" width="0" height="0">
                              <defs>
                                <filter id="vector-crt" x="-5%" y="-5%" width="110%" height="110%">
                                  <!-- Soft CRT phosphor bloom -->
                                  <feGaussianBlur stdDeviation="1.2" result="glow" />
                                  
                                  <!-- Slight horizontal displacement / aberration -->
                                  <feOffset dx="0.5" dy="0" in="SourceGraphic" result="offset1" />
                                  <feOffset dx="-0.5" dy="0.5" in="SourceGraphic" result="offset2" />
                                  
                                  <!-- Blend glows and aberration -->
                                  <feMerge>
                                    <feMergeNode in="glow" />
                                    <feMergeNode in="offset1" />
                                    <feMergeNode in="offset2" />
                                    <feMergeNode in="SourceGraphic" />
                                  </feMerge>
                                </filter>
                              </defs>
                            </svg>
                            <!-- Animated SVG scanline overlay -->
                            <svg class="svg-scanline-overlay" xmlns="http://www.w3.org/2000/svg">
                              <defs>
                                <pattern id="scanline-pattern" width="100%" height="8" patternUnits="userSpaceOnUse">
                                  <rect width="100%" height="2" fill="rgba(0, 255, 102, 0.14)" />
                                </pattern>
                              </defs>
                              <rect width="100%" height="100%" fill="url(#scanline-pattern)" />
                            </svg>
                            <div class="screen-overlay"></div>
                            <div class="scanline-beam"></div>
                            <div class="hud-overlay" id="hud">
                                SYS_STATUS: RUNNING<br>
                                COORD_X: 0.00 | COORD_Z: 0.00<br>
                                HEADING: 0.00 rad<br>
                                FLOOR: SUB-GRID F0<br>
                                DECOYS AVAILABLE: INF
                            </div>
                            <div class="quantum-overlay" id="quantum-hud">
                                QUANTUM COHERENCE: <span id="q-cohere">99.8%</span><br>
                                WAVEFUNCTION Ψ: <span id="q-state">|ψ⟩</span><br>
                                SPECTRAL DENSITY: <span id="q-fluc">0.00%</span><br>
                                DISCRETE STATE: <span id="q-eigen">1.000 eV</span>
                            </div>
                            <div class="willpower-hud" id="willpower-hud">
                                <div class="wp-header">⚡ COGNITIVE WILLPOWER INTEGRITY</div>
                                <div class="wp-bar-container">
                                    <div class="wp-segment" id="wp-seg-0"></div>
                                    <div class="wp-segment" id="wp-seg-1"></div>
                                    <div class="wp-segment" id="wp-seg-2"></div>
                                    <div class="wp-segment" id="wp-seg-3"></div>
                                    <div class="wp-segment" id="wp-seg-4"></div>
                                    <div class="wp-segment" id="wp-seg-5"></div>
                                    <div class="wp-segment" id="wp-seg-6"></div>
                                    <div class="wp-segment" id="wp-seg-7"></div>
                                    <div class="wp-segment" id="wp-seg-8"></div>
                                    <div class="wp-segment" id="wp-seg-9"></div>
                                </div>
                                <div class="wp-footer">SYNC_RATIO: <span id="wp-percent">100%</span></div>
                            </div>
                            <div class="tactical-hud" id="tactical-hud">
                                <div class="tac-title">
                                    <span>🛰️ SCANNER COUPLING</span>
                                    <span class="tac-pulse"></span>
                                </div>
                                <div class="radar-scope-container">
                                    <div class="radar-scope" id="radar-scope">
                                        <div class="radar-sweep"></div>
                                        <div class="radar-cross-h"></div>
                                        <div class="radar-cross-v"></div>
                                        <div class="radar-player-marker"></div>
                                    </div>
                                </div>
                                <div class="tac-stealth-container">
                                    <div class="tac-stealth-header">
                                        <span>STEALTH SIG:</span>
                                        <span id="tac-stealth-val">100%</span>
                                    </div>
                                    <div class="tac-stealth-bar">
                                        <div class="tac-stealth-fill" id="tac-stealth-fill" style="width: 100%;"></div>
                                    </div>
                                </div>
                                <div style="font-size: 6.5px; border-top: 1px dashed rgba(0, 255, 102, 0.2); padding-top: 2px; margin-top: 2px; line-height: 1.3;">
                                    <span>CLOSEST TRK:</span> <span id="tac-prox-val" style="color: #00ffff; font-weight: bold;">CLEAR</span><br>
                                    <span>THREAT LVL:</span> <span id="tac-threat-val" style="color: #00ff66; font-weight: bold;">SAFE</span>
                                </div>
                                <div class="tac-alert" id="tac-alert-panel">
                                    ⚠️ ALERT: INTRUDER TRACKED
                                </div>
                            </div>
                            <div id="log-panel">
                                NEURAL UPLINK STABLE<br>
                                TAP MAP TO LAUNCH LURE
                            </div>
                            <div class="hud-controls">
                                <button class="btn active" id="mode-2d">2D GRID</button>
                                <button class="btn" id="mode-3d">3D ISO</button>
                                <button class="btn" id="mode-perspective">3D WIREFRAME</button>
                                <button class="btn" id="btn-zoom-in">+</button>
                                <button class="btn" id="btn-zoom-out">-</button>
                                <button class="btn" id="btn-scan" style="background: rgba(0, 255, 255, 0.08); border-color: #00ffff; color: #00ffff; box-shadow: 0 0 4px rgba(0, 255, 255, 0.3);">SCAN</button>
                            </div>
                            <canvas id="canvas"></canvas>

                            <script>
                                var canvas = document.getElementById('canvas');
                                var ctx = canvas.getContext('2d');
                                
                                var width = canvas.width = window.innerWidth;
                                var height = canvas.height = window.innerHeight;
                                
                                window.addEventListener('resize', function() {
                                    width = canvas.width = window.innerWidth;
                                    height = canvas.height = window.innerHeight;
                                });

                                var viewMode = '2d';
                                var zoom = 1.0;
                                var panX = 0;
                                var panY = 0;
                                var viewRotation = Math.PI / 4;

                                // 3D Camera / Perspective variables
                                var camX = 0;
                                var camY = 1.6;
                                var camZ = 0;
                                var camYaw = 0;
                                var camPitch = 0;
                                
                                var camDragYaw = 0;
                                var camDragPitch = 0;
                                
                                // Scan overlay variables
                                var scanActive = false;
                                var scanProgress = -1.0;
                                var crtScanY = 0.0;
                                
                                function isInLineOfSight(wx, wy, wz) {
                                    var cX = camX;
                                    var cY = camY;
                                    var cZ = camZ;
                                    var cYaw = camYaw;
                                    var cPitch = camPitch;
                                    
                                    if (viewMode !== 'perspective') {
                                        cX = pX;
                                        cY = floorIdx * 6 + 1.2;
                                        cZ = pZ;
                                        cYaw = pYaw;
                                        cPitch = 0;
                                    }
                                    
                                    var dx = wx - cX;
                                    var dy = wy - cY;
                                    var dz = wz - cZ;
                                    
                                    var cosYaw = Math.cos(cYaw), sinYaw = Math.sin(cYaw);
                                    var rx = dx * cosYaw - dz * sinYaw;
                                    var rz = dx * sinYaw + dz * cosYaw;
                                    
                                    var cosPitch = Math.cos(cPitch), sinPitch = Math.sin(cPitch);
                                    var ry = dy * cosPitch - rz * sinPitch;
                                    var rzFinal = dy * sinPitch + rz * cosPitch;
                                    
                                    if (rzFinal <= 0.15) return false;
                                    
                                    var angleHorizontal = Math.atan2(Math.abs(rx), rzFinal);
                                    var angleVertical = Math.atan2(Math.abs(ry), rzFinal);
                                    
                                    return (angleHorizontal < 0.52 && angleVertical < 0.52);
                                }
                                
                                function drawScanlineOverlay() {
                                    // Get player velocity normalized factor
                                    var velocity = window.AndroidInterface.getPlayerVelocity ? window.AndroidInterface.getPlayerVelocity() : 0.0;
                                    
                                    // 1. Continuous slow-moving CRT Scanline Beam with speed shifted by velocity
                                    var scanSpeed = 1.2 + velocity * 6.5;
                                    crtScanY += scanSpeed;
                                    if (crtScanY > height) {
                                        crtScanY = -120;
                                    }
                                    
                                    // Subtle rolling glowing beam (intensity shifts based on velocity)
                                    var beamAlpha = 0.05 + velocity * 0.12;
                                    var crtGrad = ctx.createLinearGradient(0, crtScanY, 0, crtScanY + 120);
                                    crtGrad.addColorStop(0, 'rgba(0, 255, 255, 0.0)');
                                    crtGrad.addColorStop(0.5, 'rgba(0, 255, 255, ' + beamAlpha + ')');
                                    crtGrad.addColorStop(1.0, 'rgba(0, 255, 255, 0.0)');
                                    ctx.fillStyle = crtGrad;
                                    ctx.fillRect(0, crtScanY, width, 120);
                                    
                                    // Subtle rolling thin sweep line
                                    var lineAlpha = 0.14 + velocity * 0.28;
                                    ctx.strokeStyle = 'rgba(0, 255, 255, ' + lineAlpha + ')';
                                    ctx.lineWidth = 1.2 + velocity * 1.5;
                                    ctx.beginPath();
                                    ctx.moveTo(0, crtScanY + 60);
                                    ctx.lineTo(width, crtScanY + 60);
                                    ctx.stroke();

                                    // 2. Continuous full-screen fine CRT raster scanlines (intensity shifts based on velocity)
                                    var rasterAlpha = 0.012 + velocity * 0.038;
                                    ctx.strokeStyle = 'rgba(0, 255, 255, ' + rasterAlpha + ')';
                                    ctx.lineWidth = 1;
                                    ctx.beginPath();
                                    var phase = Math.floor(Date.now() / 65) % 4;
                                    var stepDist = 4;
                                    for (var sy = phase; sy < height; sy += stepDist) {
                                        ctx.moveTo(0, sy);
                                        ctx.lineTo(width, sy);
                                    }
                                    ctx.stroke();

                                    // 2.5 Draw peripheral speed lines near screen borders during high velocity
                                    if (velocity > 0.1) {
                                        ctx.save();
                                        var timeSec = Date.now() / 1000.0;
                                        var numSpeedLines = Math.floor(velocity * 12);
                                        ctx.strokeStyle = 'rgba(0, 255, 255, ' + (velocity * 0.45) + ')';
                                        ctx.lineWidth = 1.5;
                                        for (var i = 0; i < numSpeedLines; i++) {
                                            // Pseudo-random Y position based on line ID and time
                                            var sy = Math.abs(Math.sin(i * 45.67 + timeSec * 1.5)) * height;
                                            var lineLen = 30 + Math.abs(Math.cos(i * 12.34 + timeSec * 10.0)) * 120;
                                            
                                            // Left edge speed lines
                                            ctx.beginPath();
                                            ctx.moveTo(0, sy);
                                            ctx.lineTo(lineLen, sy);
                                            ctx.stroke();
                                            
                                            // Right edge speed lines
                                            ctx.beginPath();
                                            ctx.moveTo(width, sy);
                                            ctx.lineTo(width - lineLen, sy);
                                            ctx.stroke();
                                        }
                                        ctx.restore();
                                    }

                                    // 3. User-triggered 80s Radar Scan Line Animation (Nanobot Signal Sweep)
                                    if (scanActive) {
                                        scanProgress += 0.015;
                                        if (scanProgress > 1.0) {
                                            scanActive = false;
                                            scanProgress = -1.0;
                                            var lp = document.getElementById('log-panel');
                                            if (lp) {
                                                lp.innerHTML = '80s RADAR SWEEP COMPLETE.<br>NANOBOT SIGNALS LOCATED.';
                                            }
                                        } else {
                                            var scanY = scanProgress * height;
                                            var tSec = Date.now() / 1000.0;
                                            
                                            // 1. Trailing Retro Radar Wave Glow Gradient
                                            var trailH = Math.max(90.0, height * 0.32);
                                            var grad = ctx.createLinearGradient(0, Math.max(0, scanY - trailH), 0, scanY);
                                            grad.addColorStop(0, 'rgba(0, 255, 102, 0.0)');
                                            grad.addColorStop(0.6, 'rgba(0, 255, 255, 0.08)');
                                            grad.addColorStop(1.0, 'rgba(0, 255, 102, 0.28)');
                                            ctx.fillStyle = grad;
                                            ctx.fillRect(0, Math.max(0, scanY - trailH), width, Math.min(height, scanY) - Math.max(0, scanY - trailH));
                                            
                                            // 2. Concentric Pulsing Radar Target Rings
                                            ctx.save();
                                            var cxR = width / 2;
                                            var cyR = height / 2;
                                            var maxRadarR = Math.sqrt(width * width + height * height) * 0.5;
                                            var curR = maxRadarR * scanProgress;
                                            ctx.strokeStyle = 'rgba(0, 255, 102, ' + (0.7 * (1.0 - scanProgress)) + ')';
                                            ctx.lineWidth = 2.5;
                                            ctx.setLineDash([14, 10]);
                                            ctx.beginPath();
                                            ctx.arc(cxR, cyR, curR, 0, Math.PI * 2);
                                            ctx.stroke();
                                            ctx.restore();
                                            
                                            // 3. Sweeping High-Intensity Beam Line & Oscillating Nanobot Frequency Wave
                                            ctx.strokeStyle = '#00ff66';
                                            ctx.lineWidth = 3.5;
                                            ctx.shadowColor = '#00ff66';
                                            ctx.shadowBlur = 14;
                                            ctx.beginPath();
                                            ctx.moveTo(0, scanY);
                                            var segs = 80;
                                            var stepX = width / segs;
                                            for (var sIdx = 0; sIdx <= segs; sIdx++) {
                                                var px = sIdx * stepX;
                                                var waveAmp = 1.0 - Math.abs(px - width / 2) / (width / 2);
                                                var signalWave = Math.sin(px * 0.08 + tSec * 40.0) * Math.cos(tSec * 25.0) * 16.0 * waveAmp;
                                                ctx.lineTo(px, scanY + signalWave);
                                            }
                                            ctx.stroke();
                                            ctx.shadowBlur = 0;
                                            
                                            // 4. Target Signal Ping Blips along Sweep Line
                                            for (var pIdx = 0; pIdx < 5; pIdx++) {
                                                var pingX = (Math.sin(pIdx * 37.2 + tSec * 2.0) * 0.42 + 0.5) * width;
                                                var pingY = scanY - (pIdx * 14.0);
                                                if (pingY >= 0 && pingY <= height) {
                                                    var pAlpha = (1.0 - scanProgress) * (0.6 + 0.4 * Math.sin(tSec * 18.0 + pIdx));
                                                    ctx.fillStyle = 'rgba(255, 0, 255, ' + pAlpha + ')';
                                                    ctx.beginPath();
                                                    ctx.arc(pingX, pingY, 6, 0, Math.PI * 2);
                                                    ctx.fill();
                                                    ctx.strokeStyle = 'rgba(255, 255, 255, ' + pAlpha + ')';
                                                    ctx.lineWidth = 1;
                                                    ctx.strokeRect(pingX - 8, pingY - 8, 16, 16);
                                                }
                                            }
                                            
                                            // 5. Monospace Retro Scanning HUD Text Overlay
                                            ctx.fillStyle = '#00ff66';
                                            ctx.font = 'bold 11px monospace';
                                            var sweepFreq = (140.0 + scanProgress * 28.5).toFixed(1);
                                            ctx.fillText('⚡ 80s RADAR SWEEP: ' + sweepFreq + ' MHz | SEARCHING NANOBOT SIGNALS... [' + (scanProgress * 100).toFixed(0) + '%]', 20, Math.max(25, scanY - 12));
                                        }
                                    }
                                    
                                    // 3.5 Peripheral focal/stealth vignette overlay in HTML5
                                    var isDashing = window.AndroidInterface.isDashing ? window.AndroidInterface.isDashing() : false;
                                    var stealthMeter = window.AndroidInterface.getStealthMeter ? window.AndroidInterface.getStealthMeter() : 0.0;
                                    var stealthFocus = isDashing ? 1.0 : Math.max(0.0, Math.min(1.0, 1.0 - stealthMeter / 100.0));
                                    
                                    if (stealthFocus > 0.05) {
                                        ctx.save();
                                        var rx = width / 2;
                                        var ry = height / 2;
                                        var rMax = Math.max(width, height) * 0.75;
                                        var rMin = rMax * (1.0 - stealthFocus * 0.45);
                                        
                                        var vignetteGrad = ctx.createRadialGradient(rx, ry, rMin, rx, ry, rMax);
                                        vignetteGrad.addColorStop(0, 'rgba(3, 8, 12, 0.0)');
                                        vignetteGrad.addColorStop(0.5, 'rgba(3, 8, 12, ' + (stealthFocus * 0.3) + ')');
                                        vignetteGrad.addColorStop(1.0, 'rgba(3, 8, 12, ' + (stealthFocus * 0.85) + ')');
                                        
                                        ctx.fillStyle = vignetteGrad;
                                        ctx.fillRect(0, 0, width, height);
                                        
                                        ctx.strokeStyle = 'rgba(0, 255, 102, ' + (stealthFocus * 0.15) + ')';
                                        ctx.lineWidth = 1.5;
                                        ctx.beginPath();
                                        ctx.arc(rx, ry, rMin * 1.05, 0, Math.PI * 2);
                                        ctx.stroke();
                                        
                                        ctx.restore();
                                    }
                                    
                                    // 3.8 Nanobot Willpower Drain Screen Edge Purple Tint Effect
                                    var wpVal = window.AndroidInterface.getWillpower ? window.AndroidInterface.getWillpower() : 100;
                                    var wpDrain = Math.max(0.0, Math.min(1.0, (100 - wpVal) / 100.0));
                                    if (wpDrain > 0.01) {
                                        ctx.save();
                                        var cx = width / 2;
                                        var cy = height / 2;
                                        var outerR = Math.max(width, height) * 0.72;
                                        var innerR = outerR * (1.0 - wpDrain * 0.55);
                                        
                                        var timeSec = Date.now() / 1000.0;
                                        var pulse = 0.85 + 0.15 * Math.sin(timeSec * 22.0);
                                        var alpha = Math.min(0.85, wpDrain * 0.78 * pulse);
                                        
                                        var purpleGrad = ctx.createRadialGradient(cx, cy, innerR, cx, cy, outerR);
                                        purpleGrad.addColorStop(0, 'rgba(0, 0, 0, 0.0)');
                                        purpleGrad.addColorStop(0.5, 'rgba(138, 43, 226, ' + (alpha * 0.6) + ')');
                                        purpleGrad.addColorStop(1.0, 'rgba(255, 0, 255, ' + alpha + ')');
                                        
                                        ctx.fillStyle = purpleGrad;
                                        ctx.fillRect(0, 0, width, height);
                                        
                                        // Nanobot edge static border lines when willpower is low
                                        if (wpDrain > 0.35) {
                                            ctx.strokeStyle = 'rgba(255, 0, 255, ' + (alpha * 0.8) + ')';
                                            ctx.lineWidth = 2;
                                            var noiseOffset = Math.sin(timeSec * 35.0) * 8.0;
                                            ctx.strokeRect(4 + noiseOffset, 4 + noiseOffset, width - 8 - noiseOffset*2, height - 8 - noiseOffset*2);
                                        }
                                        
                                        ctx.restore();
                                    }
                                }
                                
                                function applyScreenTearingAndDisplacement() {
                                    var wp = window.AndroidInterface.getWillpower();
                                    var instability = (20 - wp) / 20.0;
                                    if (instability < 0) instability = 0;
                                    
                                    // Calculate nanobot intelligence influence
                                    var isDet = false;
                                    if (typeof window.AndroidInterface.isDetected !== 'undefined') {
                                        isDet = window.AndroidInterface.isDetected();
                                    }
                                    
                                    var closestDroneDist = 999;
                                    for (var i = 0; i < entities.length; i++) {
                                        var ent = entities[i];
                                        if (ent.type === 'DRONE' && ent.active) {
                                            var dX = ent.x - pX;
                                            var dZ = ent.z - pZ;
                                            var dDist = Math.sqrt(dX * dX + dZ * dZ);
                                            if (dDist < closestDroneDist) {
                                                closestDroneDist = dDist;
                                            }
                                        }
                                    }
                                    
                                    var nanobotInfluence = 0;
                                    if (closestDroneDist < 16.0) {
                                        nanobotInfluence = (16.0 - closestDroneDist) / 16.0;
                                    }
                                    if (isDet) {
                                        nanobotInfluence = Math.max(nanobotInfluence, 0.75);
                                    }
                                    
                                    // Total noise/interference factor
                                    var totalCorruption = Math.max(instability, nanobotInfluence);
                                    if (totalCorruption <= 0) return;
                                    
                                    var timeSec = Date.now() / 1000;
                                    
                                    // Full screen horizontal shake during heavy nanobot tracking or high instability
                                    if (totalCorruption > 0.4 && Math.sin(timeSec * 6.5) > 0.85) {
                                        var fullShift = Math.sin(timeSec * 45.0) * 12 * totalCorruption;
                                        ctx.drawImage(canvas, 0, 0, width, height, fullShift, 0, width, height);
                                    }
                                    
                                    // Slices/Line shifting
                                    if (Math.random() > 0.35 + (1.0 - totalCorruption) * 0.4) {
                                        var numTears = Math.floor(1 + Math.random() * 5 * totalCorruption);
                                        for (var i = 0; i < numTears; i++) {
                                            var sy = Math.random() * height;
                                            var sh = 8 + Math.random() * 45;
                                            
                                            var shiftX = (Math.random() - 0.5) * 45 * totalCorruption;
                                            // Sinusoidal wave shifting for nanobot influence
                                            if (nanobotInfluence > 0.25 && Math.random() < 0.6) {
                                                shiftX = Math.sin(sy * 0.08 + timeSec * 15.0) * 25 * nanobotInfluence;
                                            }
                                            
                                            if (Math.random() < 0.35) {
                                                ctx.fillStyle = Math.random() < 0.5 ? 'rgba(255, 0, 85, 0.22)' : 'rgba(0, 255, 255, 0.22)';
                                                ctx.fillRect(0, sy, width, sh);
                                            }
                                            
                                            // Draw original shift
                                            ctx.drawImage(canvas, 
                                                0, sy, width, sh, 
                                                shiftX, sy, width, sh
                                            );
                                            
                                            // Chromatic Aberration: Cyan / Red shift on the sliced wireframe lines
                                            if (totalCorruption > 0.25 && Math.random() < 0.5) {
                                                ctx.save();
                                                ctx.globalAlpha = 0.55 * totalCorruption;
                                                ctx.globalCompositeOperation = 'lighter';
                                                
                                                // Cyan ghost shift left
                                                ctx.drawImage(canvas, 
                                                    0, sy, width, sh, 
                                                    shiftX - (4 * totalCorruption), sy, width, sh
                                                );
                                                
                                                // Red ghost shift right
                                                ctx.drawImage(canvas, 
                                                    0, sy, width, sh, 
                                                    shiftX + (4 * totalCorruption), sy, width, sh
                                                );
                                                
                                                ctx.restore();
                                            }
                                        }
                                    }
                                    
                                    // Splitting screen tearing
                                    if (Math.random() < 0.15 * totalCorruption) {
                                        var splitY = Math.random() * height;
                                        ctx.drawImage(canvas, 
                                            0, 0, width, splitY, 
                                            0, 6, width, splitY
                                        );
                                        ctx.drawImage(canvas, 
                                            0, splitY, width, height - splitY, 
                                            0, -6, width, height - splitY
                                        );
                                    }
                                    
                                    // Digital static bursts
                                    if (Math.random() < 0.18 * totalCorruption) {
                                        var numStaticBars = Math.floor(1 + Math.random() * 4 * totalCorruption);
                                        for (var k = 0; k < numStaticBars; k++) {
                                            var bx = Math.random() * width;
                                            var by = Math.random() * height;
                                            var bw = 40 + Math.random() * 180;
                                            var bh = 1 + Math.random() * 3;
                                            ctx.fillStyle = Math.random() < 0.5 ? '#ff0055' : '#00ffff';
                                            ctx.fillRect(bx, by, bw, bh);
                                        }
                                    }
                                    
                                    // Overlay data corruption messages and streams
                                    if (Math.random() < 0.22 * totalCorruption) {
                                        ctx.font = 'bold 9px monospace';
                                        if (nanobotInfluence > 0.4 && Math.random() < 0.5) {
                                            ctx.fillStyle = 'rgba(0, 255, 102, 0.45)';
                                            var chars = "0101101100101101_NANOBOT_INTELLIGENCE_DETECTION_SYS_";
                                            var txt = "";
                                            for (var c = 0; c < 18; c++) {
                                                txt += chars[Math.floor(Math.random() * chars.length)];
                                            }
                                            ctx.fillText(txt, Math.random() * (width - 150), Math.random() * height);
                                        } else {
                                            ctx.fillStyle = 'rgba(255, 0, 85, 0.85)';
                                            var errorMsgs = [
                                                "⚠️ MENTAL INTEGRITY CRITICAL",
                                                "⚡ SYNAPTIC DISSONANCE DETECTED",
                                                "⚠️ COGNITIVE OVERRIDE IN PROGRESS",
                                                "⚠️ HIVE INTRUSION: WILLPOWER DEPLETED",
                                                "⚡ INTERFERENCE: NANOBOT PROTOCOL_109"
                                            ];
                                            var msg = errorMsgs[Math.floor(Math.random() * errorMsgs.length)];
                                            ctx.fillText(msg, 20 + Math.random() * 12, Math.random() * height);
                                        }
                                    }
                                }
                                
                                function getEnvPulse() {
                                    var pulseFactor = 0.85 + 0.15 * Math.sin(Date.now() / 400);
                                    if (Math.random() < 0.02) {
                                        pulseFactor += (Math.random() - 0.5) * 0.4; // Glitch spike!
                                    }
                                    return pulseFactor;
                                }

                                function drawThreatBorder() {
                                    if (typeof window.AndroidInterface.isDetected === 'undefined') return;
                                    var isDet = window.AndroidInterface.isDetected();
                                    if (!isDet) return;
                                    
                                    var time = Date.now() / 200;
                                    var pulse = 0.5 + 0.5 * Math.sin(time); // Pulsing factor
                                    
                                    // A red wireframe border with stylized brackets at the corners to represent standard target locking UI!
                                    ctx.strokeStyle = 'rgba(255, 0, 85, ' + (0.4 + 0.6 * pulse) + ')';
                                    ctx.lineWidth = 4 + 2 * pulse;
                                    ctx.shadowColor = 'rgba(255, 0, 85, 0.8)';
                                    ctx.shadowBlur = 10 + 10 * pulse;
                                    
                                    // Draw outer border (slightly inset)
                                    var inset = 10;
                                    ctx.beginPath();
                                    ctx.rect(inset, inset, width - 2 * inset, height - 2 * inset);
                                    ctx.stroke();
                                    
                                    // Corner target brackets
                                    var len = 40;
                                    ctx.strokeStyle = 'rgba(255, 0, 85, 1.0)';
                                    ctx.lineWidth = 6;
                                    ctx.shadowBlur = 15;
                                    
                                    // Top-Left corner bracket
                                    ctx.beginPath();
                                    ctx.moveTo(inset + len, inset);
                                    ctx.lineTo(inset, inset);
                                    ctx.lineTo(inset, inset + len);
                                    ctx.stroke();
                                    
                                    // Top-Right corner bracket
                                    ctx.beginPath();
                                    ctx.moveTo(width - inset - len, inset);
                                    ctx.lineTo(width - inset, inset);
                                    ctx.lineTo(width - inset, inset + len);
                                    ctx.stroke();
                                    
                                    // Bottom-Left corner bracket
                                    ctx.beginPath();
                                    ctx.moveTo(inset + len, height - inset);
                                    ctx.lineTo(inset, height - inset);
                                    ctx.lineTo(inset, height - inset - len);
                                    ctx.stroke();
                                    
                                    // Bottom-Right corner bracket
                                    ctx.beginPath();
                                    ctx.moveTo(width - inset - len, height - inset);
                                    ctx.lineTo(width - inset, height - inset);
                                    ctx.lineTo(width - inset, height - inset - len);
                                    ctx.stroke();
                                    
                                    // Draw tracking text inside the borders
                                    ctx.fillStyle = '#ff0055';
                                    ctx.font = 'bold 12px monospace';
                                    ctx.textAlign = 'center';
                                    ctx.fillText('⚠️ NANOBOT INTELLIGENCE TRACKING ACTIVE ⚠️', width / 2, inset + 25);
                                    
                                    ctx.shadowBlur = 0;
                                }
                                
                                // Quantum simulation state
                                var quantumPhase = 0;

                                // Wireframe model definitions
                                var cubeVertices = [
                                    {x: -1, y: -1, z: -1}, {x: 1, y: -1, z: -1}, {x: 1, y: 1, z: -1}, {x: -1, y: 1, z: -1},
                                    {x: -1, y: -1, z: 1}, {x: 1, y: -1, z: 1}, {x: 1, y: 1, z: 1}, {x: -1, y: 1, z: 1}
                                ];
                                var cubeEdges = [
                                    [0, 1], [1, 2], [2, 3], [3, 0],
                                    [4, 5], [5, 6], [6, 7], [7, 4],
                                    [0, 4], [1, 5], [2, 6], [3, 7]
                                ];

                                var octaVertices = [
                                    {x: 0, y: 1, z: 0}, {x: 1, y: 0, z: 0}, {x: 0, y: 0, z: 1},
                                    {x: -1, y: 0, z: 0}, {x: 0, y: 0, z: -1}, {x: 0, y: -1, z: 0}
                                ];
                                var octaEdges = [
                                    [0, 1], [0, 2], [0, 3], [0, 4],
                                    [5, 1], [5, 2], [5, 3], [5, 4],
                                    [1, 2], [2, 3], [3, 4], [4, 1]
                                ];

                                var droneVertices = [
                                    {x: 0, y: 0.8, z: 0}, {x: 0.8, y: 0, z: 0.8}, {x: -0.8, y: 0, z: 0.8},
                                    {x: -0.8, y: 0, z: -0.8}, {x: 0.8, y: 0, z: -0.8}, {x: 0, y: -0.8, z: 0}
                                ];
                                var droneEdges = [
                                    [0, 1], [0, 2], [0, 3], [0, 4],
                                    [5, 1], [5, 2], [5, 3], [5, 4],
                                    [1, 2], [2, 3], [3, 4], [4, 1]
                                ];

                                document.getElementById('mode-2d').addEventListener('click', function() {
                                    viewMode = '2d';
                                    document.getElementById('mode-2d').classList.add('active');
                                    document.getElementById('mode-3d').classList.remove('active');
                                    document.getElementById('mode-perspective').classList.remove('active');
                                });
                                document.getElementById('mode-3d').addEventListener('click', function() {
                                    viewMode = '3d';
                                    document.getElementById('mode-3d').classList.add('active');
                                    document.getElementById('mode-2d').classList.remove('active');
                                    document.getElementById('mode-perspective').classList.remove('active');
                                });
                                document.getElementById('mode-perspective').addEventListener('click', function() {
                                    viewMode = 'perspective';
                                    document.getElementById('mode-perspective').classList.add('active');
                                    document.getElementById('mode-2d').classList.remove('active');
                                    document.getElementById('mode-3d').classList.remove('active');
                                });
                                document.getElementById('btn-zoom-in').addEventListener('click', function() {
                                    zoom = Math.min(2.5, zoom + 0.15);
                                });
                                document.getElementById('btn-zoom-out').addEventListener('click', function() {
                                    zoom = Math.max(0.5, zoom - 0.15);
                                });
                                document.getElementById('btn-scan').addEventListener('click', function() {
                                    scanProgress = 0.0;
                                    scanActive = true;
                                    var lp = document.getElementById('log-panel');
                                    if (lp) {
                                        lp.innerHTML = '⚡ SYSTEM SCAN ACTIVE<br>SECTOR CONE PROFILE LOCKING...';
                                    }
                                });

                                var isDragging = false;
                                var lastTouchX = 0;
                                var lastTouchY = 0;
                                var dragThreshold = 5;
                                var currentDragDist = 0;

                                canvas.addEventListener('touchstart', function(e) {
                                    if (e.touches.length === 1) {
                                        isDragging = true;
                                        lastTouchX = e.touches[0].clientX;
                                        lastTouchY = e.touches[0].clientY;
                                        currentDragDist = 0;
                                    }
                                });

                                canvas.addEventListener('touchmove', function(e) {
                                    if (isDragging && e.touches.length === 1) {
                                        var tx = e.touches[0].clientX;
                                        var ty = e.touches[0].clientY;
                                        var dx = tx - lastTouchX;
                                        var dy = ty - lastTouchY;
                                        currentDragDist += Math.sqrt(dx*dx + dy*dy);
                                        
                                        if (viewMode === 'perspective') {
                                            // Camera drag controls yaw and pitch
                                            camDragYaw -= dx * 0.007;
                                            camDragPitch = Math.max(-1.4, Math.min(1.4, camDragPitch - dy * 0.007));
                                        } else {
                                            var scale = Math.min(width, height) / 45 * zoom;
                                            panX -= dx / scale;
                                            panY -= dy / scale;
                                        }
                                        
                                        lastTouchX = tx;
                                        lastTouchY = ty;
                                    }
                                });

                                canvas.addEventListener('touchend', function(e) {
                                    isDragging = false;
                                    if (currentDragDist < dragThreshold) {
                                        var rect = canvas.getBoundingClientRect();
                                        var tapX = lastTouchX - rect.left;
                                        var tapY = lastTouchY - rect.top;
                                        
                                        var worldPos = screenToWorld(tapX, tapY);
                                        if (worldPos) {
                                            if (window.AndroidInterface && window.AndroidInterface.triggerLure) {
                                                window.AndroidInterface.triggerLure(worldPos.x, worldPos.z);
                                                triggerHologramRipple(worldPos.x, worldPos.z);
                                            }
                                        }
                                    }
                                });

                                var ripples = [];
                                function triggerHologramRipple(wx, wz) {
                                    ripples.push({ wx: wx, wz: wz, radius: 0.1, maxRadius: 6, alpha: 1.0 });
                                }

                                function screenToWorld(sx, sy) {
                                    var centerX = width / 2;
                                    var centerY = height / 2;
                                    var scale = Math.min(width, height) / 45 * zoom;
                                    
                                    if (viewMode === '2d') {
                                        var wx = panX + (sx - centerX) / scale;
                                        var wz = panY + (sy - centerY) / scale;
                                        return { x: wx, z: wz };
                                    } else if (viewMode === '3d') {
                                        var cosRot = Math.cos(viewRotation);
                                        var sinRot = Math.sin(viewRotation);
                                        
                                        var tx = (sx - centerX) / scale;
                                        var ty = (sy - centerY) / scale;
                                        
                                        var rotX = tx;
                                        var rotZ = ty / 0.5;
                                        
                                        var rx = rotX * cosRot + rotZ * sinRot;
                                        var rz = -rotX * sinRot + rotZ * cosRot;
                                        
                                        return { x: rx + panX, z: rz + panY };
                                    } else if (viewMode === 'perspective') {
                                        // Raycasting intersection to floor plane Y = floorIdx * 6
                                        var targetY = floorIdx * 6;
                                        var currentFov = 400 * zoom;
                                        
                                        var rx_ray = (sx - centerX) / currentFov;
                                        var ry_ray = -(sy - centerY) / currentFov;
                                        var rz_ray = 1.0;
                                        
                                        var cosP = Math.cos(-camPitch), sinP = Math.sin(-camPitch);
                                        var ry_rot = ry_ray * cosP - rz_ray * sinP;
                                        var rz_rot = ry_ray * sinP + rz_ray * cosP;
                                        
                                        var cosY = Math.cos(-camYaw), sinY = Math.sin(-camYaw);
                                        var wx_ray = rx_ray * cosY - rz_rot * sinY;
                                        var wz_ray = rx_ray * sinY + rz_rot * cosY;
                                        var wy_ray = ry_rot;
                                        
                                        if (Math.abs(wy_ray) > 0.001) {
                                            var t = (targetY - camY) / wy_ray;
                                            if (t > 0 && t < 100) {
                                                return { x: camX + wx_ray * t, z: camZ + wz_ray * t };
                                            }
                                        }
                                        return null;
                                    }
                                }

                                function project3D(wx, wy, wz) {
                                    // Real-time quantum fluctuations using multi-frequency superposition of wave amplitudes
                                    var ampX = 0.08 * (Math.sin(quantumPhase + wx * 0.4) * Math.cos(quantumPhase * 1.3 + wz * 0.6));
                                    var ampY = 0.06 * (Math.cos(quantumPhase * 0.8 + wy * 0.5) * Math.sin(quantumPhase * 1.7 + wx * 0.4));
                                    var ampZ = 0.08 * (Math.sin(quantumPhase * 1.1 + wz * 0.5) * Math.cos(quantumPhase * 0.9 + wy * 0.7));
                                    
                                    var qX = wx + ampX;
                                    var qY = wy + ampY;
                                    var qZ = wz + ampZ;
                                    
                                    // Ambient Drone / Nanobot Intelligence Influence Filter
                                    var ambientDissonance = 0;
                                    var closestDroneDist = 999;
                                    for (var i = 0; i < entities.length; i++) {
                                        var ent = entities[i];
                                        if (ent.type === 'DRONE' && ent.active) {
                                            var dX = ent.x - camX;
                                            var dZ = ent.z - camZ;
                                            var dP = Math.sqrt(dX * dX + dZ * dZ);
                                            if (dP < closestDroneDist) {
                                                closestDroneDist = dP;
                                            }
                                            
                                            // Distance from the vertex being projected to the drone
                                            var vX = wx - ent.x;
                                            var vY = wy - ent.y;
                                            var vZ = wz - ent.z;
                                            var distToVertex = Math.sqrt(vX * vX + vY * vY + vZ * vZ);
                                            
                                            if (distToVertex < 10.0) {
                                                var inf = (10.0 - distToVertex) / 10.0;
                                                if (inf > ambientDissonance) {
                                                    ambientDissonance = inf;
                                                }
                                            }
                                        }
                                    }
                                    
                                    // If a drone is in general proximity to the player (within 16 units)
                                    if (closestDroneDist < 16.0 && ambientDissonance > 0.01) {
                                        var tSec = Date.now() / 1000;
                                        // Sporadic spikes using overlapping high/low frequency wave modulation
                                        var spike = Math.sin(tSec * 1.7) * Math.cos(tSec * 4.3) * Math.sin(tSec * 0.8);
                                        
                                        if (spike > 0.15) {
                                            // Calculate displacement intensity based on proximity to drone and player
                                            var intensity = ambientDissonance * (1.0 - closestDroneDist / 16.0) * 1.5;
                                            
                                            // Procedural coordinate displacement (flicker warp)
                                            var freq = 3.5;
                                            var dispX = Math.sin(wx * freq + tSec * 22.0) * intensity * 0.6;
                                            var dispY = Math.cos(wy * freq + tSec * 25.0) * intensity * 0.4;
                                            var dispZ = Math.sin(wz * freq + tSec * 19.0) * intensity * 0.6;
                                            
                                            qX += dispX;
                                            qY += dispY;
                                            qZ += dispZ;
                                        }
                                    }
                                    
                                    var dx = qX - camX;
                                    var dy = qY - camY;
                                    var dz = qZ - camZ;
                                    
                                    var dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                                    
                                    var isAlertDroneActive = entities.some(function(ent) {
                                        return ent.type === 'DRONE' && ent.isAlert;
                                    });
                                    
                                    var clipDist = isAlertDroneActive ? 16.0 : 23.0;
                                    var noiseStartDist = isAlertDroneActive ? 10.0 : 15.0;
                                    
                                    if (dist > clipDist) {
                                        return { x: 0, y: 0, visible: false };
                                    }
                                    
                                    if (dist > noiseStartDist) {
                                        var factor = (dist - noiseStartDist) / (clipDist - noiseStartDist);
                                        
                                        // Dynamic flicker/breaking-up of wireframe connections
                                        if (Math.random() < factor * 0.75) {
                                            return { x: 0, y: 0, visible: false };
                                        }
                                        
                                        // High-frequency 3D jitter
                                        var jitterAmp = factor * factor * (isAlertDroneActive ? 2.5 : 1.2);
                                        qX += (Math.random() - 0.5) * jitterAmp;
                                        qY += (Math.random() - 0.5) * jitterAmp;
                                        qZ += (Math.random() - 0.5) * jitterAmp;
                                        
                                        // Recompute delta vectors with noisy coordinates
                                        dx = qX - camX;
                                        dy = qY - camY;
                                        dz = qZ - camZ;
                                    }
                                    
                                    var centerX = width / 2;
                                    var centerY = height / 2;
                                    
                                    var cosYaw = Math.cos(camYaw), sinYaw = Math.sin(camYaw);
                                    var rx = dx * cosYaw - dz * sinYaw;
                                    var rz = dx * sinYaw + dz * cosYaw;
                                    
                                    var cosPitch = Math.cos(camPitch), sinPitch = Math.sin(camPitch);
                                    var ry = dy * cosPitch - rz * sinPitch;
                                    var rzFinal = dy * sinPitch + rz * cosPitch;
                                    
                                    if (rzFinal <= 0.1) {
                                        return { x: 0, y: 0, visible: false };
                                    }
                                    
                                    var currentFov = 400 * zoom;
                                    var sx = centerX + (rx * currentFov) / rzFinal;
                                    var sy = centerY - (ry * currentFov) / rzFinal;
                                    
                                    return { x: sx, y: sy, visible: true };
                                }

                                function drawWireframe(vertices, edges, wx, wy, wz, rotX, rotY, rotZ, scale, color, lineWidth, glow) {
                                    var cosX = Math.cos(rotX), sinX = Math.sin(rotX);
                                    var cosY = Math.cos(rotY), sinY = Math.sin(rotY);
                                    var cosZ = Math.cos(rotZ), sinZ = Math.sin(rotZ);
                                    
                                    var projectedVertices = [];
                                    for (var i = 0; i < vertices.length; i++) {
                                        var v = vertices[i];
                                        var x = v.x * scale;
                                        var y = v.y * scale;
                                        var z = v.z * scale;
                                        
                                        var y1 = y * cosX - z * sinX;
                                        var z1 = y * sinX + z * cosX;
                                        
                                        var x2 = x * cosY + z1 * sinY;
                                        var z2 = -x * sinY + z1 * cosY;
                                        
                                        var x3 = x2 * cosZ - y1 * sinZ;
                                        var y3 = x2 * sinZ + y1 * cosZ;
                                        
                                        var worldX = wx + x3;
                                        var worldY = wy + y3;
                                        var worldZ = wz + z2;
                                        
                                        projectedVertices.push(project3D(worldX, worldY, worldZ));
                                    }
                                    
                                    ctx.strokeStyle = color;
                                    ctx.lineWidth = lineWidth;
                                    if (glow) {
                                        ctx.shadowColor = color;
                                        ctx.shadowBlur = glow;
                                    } else {
                                        ctx.shadowBlur = 0;
                                    }
                                    
                                    for (var j = 0; j < edges.length; j++) {
                                        var edge = edges[j];
                                        var p1 = projectedVertices[edge[0]];
                                        var p2 = projectedVertices[edge[1]];
                                        
                                        if (p1 && p2 && p1.visible && p2.visible) {
                                            ctx.beginPath();
                                            ctx.moveTo(p1.x, p1.y);
                                            ctx.lineTo(p2.x, p2.y);
                                            ctx.stroke();
                                        }
                                    }
                                    ctx.shadowBlur = 0;
                                }

                                function draw3DWallLoop(points, minY, maxY, color, lineWidth, glow) {
                                    var projectedFloor = [];
                                    var projectedCeiling = [];
                                    for (var i = 0; i < points.length; i++) {
                                        var pt = points[i];
                                        projectedFloor.push(project3D(pt.x, minY, pt.z));
                                        projectedCeiling.push(project3D(pt.x, maxY, pt.z));
                                    }
                                    
                                    var isWallHighlighted = false;
                                    if (scanActive) {
                                        for (var i = 0; i < points.length; i++) {
                                            if (isInLineOfSight(points[i].x, (minY + maxY) / 2, points[i].z)) {
                                                isWallHighlighted = true;
                                                break;
                                            }
                                        }
                                    }
                                    
                                    if (isWallHighlighted) {
                                        // Draw scanning hatch lines inside the segment facets
                                        ctx.strokeStyle = 'rgba(0, 255, 255, 0.35)';
                                        ctx.lineWidth = 1;
                                        ctx.shadowBlur = 0;
                                        for (var i = 0; i < points.length; i++) {
                                            var nextIdx = (i + 1) % points.length;
                                            var f1 = projectedFloor[i];
                                            var f2 = projectedFloor[nextIdx];
                                            var c1 = projectedCeiling[i];
                                            var c2 = projectedCeiling[nextIdx];
                                            if (f1.visible && f2.visible && c1.visible && c2.visible) {
                                                for (var step = 1; step < 5; step++) {
                                                    var t_step = step / 5;
                                                    var fx = f1.x + (f2.x - f1.x) * t_step;
                                                    var fy = f1.y + (f2.y - f1.y) * t_step;
                                                    var cx = c1.x + (c2.x - c1.x) * t_step;
                                                    var cy = c1.y + (c2.y - c1.y) * t_step;
                                                    ctx.beginPath();
                                                    ctx.moveTo(fx, fy);
                                                    ctx.lineTo(cx, cy);
                                                    ctx.stroke();
                                                }
                                            }
                                        }
                                        
                                        ctx.strokeStyle = '#00ffff';
                                        ctx.lineWidth = lineWidth * 2.5;
                                        ctx.shadowColor = '#00ffff';
                                        ctx.shadowBlur = 12;
                                    } else {
                                        var envPulse = getEnvPulse();
                                        ctx.strokeStyle = color;
                                        ctx.lineWidth = lineWidth * envPulse;
                                        if (glow) {
                                            ctx.shadowColor = color;
                                            ctx.shadowBlur = glow * envPulse;
                                        } else {
                                            ctx.shadowBlur = 0;
                                        }
                                    }
                                    
                                    for (var i = 0; i < points.length; i++) {
                                        var nextIdx = (i + 1) % points.length;
                                        var f1 = projectedFloor[i];
                                        var f2 = projectedFloor[nextIdx];
                                        var c1 = projectedCeiling[i];
                                        var c2 = projectedCeiling[nextIdx];
                                        
                                        if (f1.visible && f2.visible) {
                                            ctx.beginPath();
                                            ctx.moveTo(f1.x, f1.y);
                                            ctx.lineTo(f2.x, f2.y);
                                            ctx.stroke();
                                        }
                                        if (c1.visible && c2.visible) {
                                            ctx.beginPath();
                                            ctx.moveTo(c1.x, c1.y);
                                            ctx.lineTo(c2.x, c2.y);
                                            ctx.stroke();
                                        }
                                        if (f1.visible && c1.visible) {
                                            ctx.beginPath();
                                            ctx.moveTo(f1.x, f1.y);
                                            ctx.lineTo(c1.x, c1.y);
                                            ctx.stroke();
                                        }
                                    }
                                    ctx.shadowBlur = 0;
                                }

                                function project(wx, wy, wz) {
                                    var centerX = width / 2;
                                    var centerY = height / 2;
                                    var scale = Math.min(width, height) / 45 * zoom;
                                    
                                    // Hide parts of environment based on player's stealth level
                                    var isDashing = window.AndroidInterface.isDashing ? window.AndroidInterface.isDashing() : false;
                                    var isRecoveryActive = window.AndroidInterface.isRecoveryActive ? window.AndroidInterface.isRecoveryActive() : false;
                                    var stMeter = window.AndroidInterface.getStealthMeter ? window.AndroidInterface.getStealthMeter() : 0;
                                    
                                    var stealthFactor = 0;
                                    if (isDashing) {
                                        stealthFactor = 1.0;
                                    } else if (isRecoveryActive) {
                                        stealthFactor = 0.65;
                                    } else {
                                        stealthFactor = Math.max(0.0, Math.min(0.5, 1.0 - (stMeter / 100.0)));
                                    }
                                    
                                    var dx = wx - pX;
                                    var dz = wz - pZ;
                                    var dist = Math.sqrt(dx * dx + dz * dz);
                                    var isPlayer = (Math.abs(wx - pX) < 0.01 && Math.abs(wz - pZ) < 0.01);
                                    
                                    var revealRadius = 30.0 - (stealthFactor * 18.0);
                                    if (!isPlayer && dist > revealRadius) {
                                        return { x: -9999, y: -9999 };
                                    }
                                    
                                    var projX = 0;
                                    var projY = 0;
                                    
                                    if (viewMode === '2d') {
                                        projX = centerX + (wx - panX) * scale;
                                        projY = centerY + (wz - panY) * scale;
                                    } else {
                                        var cosRot = Math.cos(viewRotation);
                                        var sinRot = Math.sin(viewRotation);
                                        
                                        var rx = wx - panX;
                                        var rz = wz - panY;
                                        
                                        var rotX = rx * cosRot - rz * sinRot;
                                        var rotZ = rx * sinRot + rz * cosRot;
                                        
                                        projX = centerX + rotX * scale;
                                        projY = centerY + (rotZ * 0.5 - wy * 0.5) * scale;
                                    }
                                    
                                    // Warp/bend reality based on stealth level
                                    if (stealthFactor > 0.15 && !isPlayer && projX !== -9999) {
                                        var time = Date.now() / 250.0;
                                        var warpStrength = stealthFactor * 12.0;
                                        projX += Math.sin(time + projY * 0.05) * warpStrength;
                                        projY += Math.cos(time * 0.8 + projX * 0.05) * warpStrength;
                                    }
                                    
                                    return { x: projX, y: projY };
                                }

                                var pX = 0, pZ = 0, pYaw = 0, floorIdx = 0;
                                var entities = [];

                                function updateFromNative() {
                                    if (window.AndroidInterface) {
                                        pX = window.AndroidInterface.getPlayerX();
                                        pZ = window.AndroidInterface.getPlayerZ();
                                        pYaw = window.AndroidInterface.getPlayerYaw();
                                        floorIdx = window.AndroidInterface.getFloorIndex();
                                        
                                        var entitiesJson = window.AndroidInterface.getEntitiesJson();
                                        try {
                                            entities = JSON.parse(entitiesJson);
                                        } catch(e) {}
                                        
                                        if (viewMode === 'perspective') {
                                            var expectedY = floorIdx * 6;
                                            camX = pX;
                                            camY = expectedY + 1.2;
                                            camZ = pZ;
                                            camYaw = pYaw + camDragYaw;
                                            camPitch = camDragPitch;
                                        } else {
                                            panX += (pX - panX) * 0.05;
                                            panY += (pZ - panY) * 0.05;
                                        }
                                    }
                                }

                                function drawGrid() {
                                    var envPulse = getEnvPulse();
                                    ctx.strokeStyle = 'rgba(0, 255, 102, ' + (0.08 * envPulse) + ')';
                                    ctx.lineWidth = 1 * envPulse;
                                    
                                    for (var i = -20; i <= 20; i += 2) {
                                        var p1 = project(-20, 0, i);
                                        var p2 = project(20, 0, i);
                                        ctx.beginPath();
                                        ctx.moveTo(p1.x, p1.y);
                                        ctx.lineTo(p2.x, p2.y);
                                        ctx.stroke();
                                        
                                        var p3 = project(i, 0, -20);
                                        var p4 = project(i, 0, 20);
                                        ctx.beginPath();
                                        ctx.moveTo(p3.x, p3.y);
                                        ctx.lineTo(p4.x, p4.y);
                                        ctx.stroke();
                                    }
                                }

                                function drawMapWalls() {
                                    var envPulse = getEnvPulse();
                                    ctx.strokeStyle = '#00ff66';
                                    ctx.shadowColor = '#00ff66';
                                    ctx.shadowBlur = 6 * envPulse;
                                    ctx.lineWidth = 2 * envPulse;

                                    var isOuterHighlighted = scanActive && isInLineOfSight(0, 0, 0);
                                    if (isOuterHighlighted) {
                                        ctx.strokeStyle = '#00ffff';
                                        ctx.shadowColor = '#00ffff';
                                        ctx.shadowBlur = 12 * envPulse;
                                        ctx.lineWidth = 3.5 * envPulse;
                                    }
                                    ctx.beginPath();
                                    var corner1 = project(-20, 0, -20);
                                    var corner2 = project(20, 0, -20);
                                    var corner3 = project(20, 0, 20);
                                    var corner4 = project(-20, 0, 20);
                                    
                                    ctx.moveTo(corner1.x, corner1.y);
                                    ctx.lineTo(corner2.x, corner2.y);
                                    ctx.lineTo(corner3.x, corner3.y);
                                    ctx.lineTo(corner4.x, corner4.y);
                                    ctx.closePath();
                                    ctx.stroke();
                                    if (isOuterHighlighted) {
                                        ctx.strokeStyle = '#00ff66';
                                        ctx.shadowColor = '#00ff66';
                                        ctx.shadowBlur = 6 * envPulse;
                                        ctx.lineWidth = 2 * envPulse;
                                    }

                                    var lab1 = project(-16, 0, -16);
                                    var lab2 = project(-8, 0, -16);
                                    var lab3 = project(-8, 0, -4);
                                    var lab4 = project(-16, 0, -4);

                                    var isLabHighlighted = scanActive && isInLineOfSight(-12, 0, -10);
                                    if (isLabHighlighted) {
                                        ctx.fillStyle = 'rgba(0, 255, 255, 0.08)';
                                        ctx.beginPath();
                                        ctx.moveTo(lab1.x, lab1.y);
                                        ctx.lineTo(lab2.x, lab2.y);
                                        ctx.lineTo(lab3.x, lab3.y);
                                        ctx.lineTo(lab4.x, lab4.y);
                                        ctx.closePath();
                                        ctx.fill();
                                    }
                                    ctx.strokeStyle = isLabHighlighted ? '#00ffff' : '#00ffcc';
                                    ctx.shadowColor = isLabHighlighted ? '#00ffff' : '#00ffcc';
                                    ctx.shadowBlur = (isLabHighlighted ? 12 : 6) * envPulse;
                                    ctx.lineWidth = (isLabHighlighted ? 3.5 : 2) * envPulse;
                                    
                                    ctx.beginPath();
                                    ctx.moveTo(lab1.x, lab1.y);
                                    ctx.lineTo(lab2.x, lab2.y);
                                    ctx.lineTo(lab3.x, lab3.y);
                                    ctx.lineTo(lab4.x, lab4.y);
                                    ctx.closePath();
                                    ctx.stroke();

                                    var vault1 = project(8, 0, 8);
                                    var vault2 = project(16, 0, 8);
                                    var vault3 = project(16, 0, 16);
                                    var vault4 = project(8, 0, 16);

                                    var isVaultHighlighted = scanActive && isInLineOfSight(12, 0, 12);
                                    if (isVaultHighlighted) {
                                        ctx.fillStyle = 'rgba(0, 255, 255, 0.08)';
                                        ctx.beginPath();
                                        ctx.moveTo(vault1.x, vault1.y);
                                        ctx.lineTo(vault2.x, vault2.y);
                                        ctx.lineTo(vault3.x, vault3.y);
                                        ctx.lineTo(vault4.x, vault4.y);
                                        ctx.closePath();
                                        ctx.fill();
                                    }
                                    ctx.strokeStyle = isVaultHighlighted ? '#00ffff' : '#00ffcc';
                                    ctx.shadowColor = isVaultHighlighted ? '#00ffff' : '#00ffcc';
                                    ctx.shadowBlur = (isVaultHighlighted ? 12 : 6) * envPulse;
                                    ctx.lineWidth = (isVaultHighlighted ? 3.5 : 2) * envPulse;
                                    
                                    ctx.beginPath();
                                    ctx.moveTo(vault1.x, vault1.y);
                                    ctx.lineTo(vault2.x, vault2.y);
                                    ctx.lineTo(vault3.x, vault3.y);
                                    ctx.lineTo(vault4.x, vault4.y);
                                    ctx.closePath();
                                    ctx.stroke();
                                    
                                    ctx.shadowBlur = 0;
                                }

                                function drawCorridors() {
                                    var envPulse = getEnvPulse();
                                    ctx.strokeStyle = 'rgba(0, 255, 204, ' + (0.15 * envPulse) + ')';
                                    ctx.lineWidth = 1.5 * envPulse;
                                    
                                    ctx.beginPath();
                                    var cX1 = project(-15, 0, 0);
                                    var cX2 = project(15, 0, 0);
                                    ctx.moveTo(cX1.x, cX1.y);
                                    ctx.lineTo(cX2.x, cX2.y);
                                    ctx.stroke();
                                    
                                    ctx.beginPath();
                                    var cZ1 = project(0, 0, -15);
                                    var cZ2 = project(0, 0, 15);
                                    ctx.moveTo(cZ1.x, cZ1.y);
                                    ctx.lineTo(cZ2.x, cZ2.y);
                                    ctx.stroke();
                                }

                                function drawPlayer() {
                                    var pCoord = project(pX, 0, pZ);
                                    
                                    ctx.strokeStyle = 'rgba(0, 240, 255, 0.18)';
                                    ctx.lineWidth = 1;
                                    ctx.beginPath();
                                    var radarRadius = (Math.min(width, height) / 45 * zoom) * 4.5;
                                    ctx.arc(pCoord.x, pCoord.y, radarRadius, 0, Math.PI * 2);
                                    ctx.stroke();
                                    
                                    ctx.strokeStyle = 'rgba(0, 240, 255, 0.4)';
                                    ctx.lineWidth = 2;
                                    ctx.beginPath();
                                    var currentAngle = (Date.now() / 350) % (Math.PI * 2);
                                    ctx.arc(pCoord.x, pCoord.y, radarRadius, currentAngle, currentAngle + 0.4);
                                    ctx.stroke();
                                    
                                    ctx.save();
                                    ctx.translate(pCoord.x, pCoord.y);
                                    ctx.rotate(pYaw + Math.PI / 2);
                                    
                                    ctx.fillStyle = '#00ffff';
                                    ctx.strokeStyle = '#ffffff';
                                    ctx.shadowColor = '#00ffff';
                                    ctx.shadowBlur = 10;
                                    ctx.lineWidth = 1.5;
                                    
                                    ctx.beginPath();
                                    ctx.moveTo(0, -10);
                                    ctx.lineTo(-7, 8);
                                    ctx.lineTo(7, 8);
                                    ctx.closePath();
                                    ctx.fill();
                                    ctx.stroke();
                                    
                                    ctx.fillStyle = 'rgba(0, 255, 255, 0.04)';
                                    ctx.beginPath();
                                    ctx.moveTo(0, 0);
                                    ctx.lineTo(-40, -120);
                                    ctx.lineTo(40, -120);
                                    ctx.closePath();
                                    ctx.fill();
                                    
                                    ctx.restore();
                                    ctx.shadowBlur = 0;
                                }

                                function drawSpectralPathways() {
                                    var isDashing = window.AndroidInterface.isDashing ? window.AndroidInterface.isDashing() : false;
                                    var isRecoveryActive = window.AndroidInterface.isRecoveryActive ? window.AndroidInterface.isRecoveryActive() : false;
                                    var stMeter = window.AndroidInterface.getStealthMeter ? window.AndroidInterface.getStealthMeter() : 0;
                                    
                                    var stealthFactor = 0;
                                    if (isDashing) {
                                        stealthFactor = 1.0;
                                    } else if (isRecoveryActive) {
                                        stealthFactor = 0.65;
                                    } else {
                                        stealthFactor = Math.max(0.0, Math.min(0.5, 1.0 - (stMeter / 100.0)));
                                    }
                                    
                                    if (stealthFactor < 0.5) return;
                                    
                                    var nearestElevator = null;
                                    var nearestElevatorDist = 9999;
                                    var nearestUpgrade = null;
                                    var nearestUpgradeDist = 9999;
                                    
                                    for (var i = 0; i < entities.length; i++) {
                                        var ent = entities[i];
                                        if (!ent.active) continue;
                                        var dx = ent.x - pX;
                                        var dz = ent.z - pZ;
                                        var d = Math.sqrt(dx * dx + dz * dz);
                                        
                                        if (ent.type === 'ELEVATOR') {
                                            if (d < nearestElevatorDist) {
                                                nearestElevatorDist = d;
                                                nearestElevator = ent;
                                            }
                                        } else if (ent.type === 'UPGRADE') {
                                            if (d < nearestUpgradeDist) {
                                                nearestUpgradeDist = d;
                                                nearestUpgrade = ent;
                                            }
                                        }
                                    }
                                    
                                    function drawDashedPath3DJS(startX, startZ, endX, endZ, color) {
                                        var segments = 15;
                                        var time = Date.now() / 150.0;
                                        for (var k = 0; k < segments; k += 2) {
                                            var sRatio = k / segments;
                                            var eRatio = (k + 1) / segments;
                                            
                                            var sX = startX + (endX - startX) * sRatio;
                                            var sZ = startZ + (endZ - startZ) * sRatio;
                                            
                                            var eX = startX + (endX - startX) * eRatio;
                                            var eZ = startZ + (endZ - startZ) * eRatio;
                                            
                                            var p1 = project(sX, 0, sZ);
                                            var p2 = project(eX, 0, eZ);
                                            
                                            if (p1.x !== -9999 && p2.x !== -9999) {
                                                ctx.strokeStyle = color;
                                                ctx.lineWidth = 3;
                                                ctx.shadowColor = color;
                                                ctx.shadowBlur = 6;
                                                
                                                var warpS = Math.sin(time + k) * 4.0 * stealthFactor;
                                                
                                                ctx.beginPath();
                                                ctx.moveTo(p1.x + warpS, p1.y + warpS);
                                                ctx.lineTo(p2.x + warpS, p2.y + warpS);
                                                ctx.stroke();
                                            }
                                        }
                                        ctx.shadowBlur = 0;
                                    }
                                    
                                    if (nearestElevator) {
                                        drawDashedPath3DJS(pX, pZ, nearestElevator.x, nearestElevator.z, '#00ff66');
                                    }
                                    if (nearestUpgrade) {
                                        drawDashedPath3DJS(pX, pZ, nearestUpgrade.x, nearestUpgrade.z, '#00ffff');
                                    }
                                }

                                function drawEntities() {
                                    entities.forEach(function(entity) {
                                        if (!entity.active) return;
                                        
                                        var expectedY = floorIdx * 6;
                                        if (Math.abs(entity.y - expectedY) > 2.0) return;
                                        
                                        var coord = project(entity.x, 0, entity.z);
                                        
                                        if (entity.type === 'DRONE') {
                                            var isAlert = entity.isAlert;
                                            var pulseSpeed = isAlert ? 60 : 150;
                                            var pulse = 1 + 0.15 * Math.sin(Date.now() / pulseSpeed);
                                            var mainColor = isAlert ? '#ff3300' : '#ff0055';
                                            var shadowColor = isAlert ? '#ff3300' : '#ff0055';
                                            var fillStyle = isAlert ? 'rgba(255, 51, 0, 0.25)' : 'rgba(255, 0, 85, 0.15)';
                                            
                                            ctx.strokeStyle = mainColor;
                                            ctx.shadowColor = shadowColor;
                                            ctx.shadowBlur = isAlert ? 15 : 8;
                                            ctx.fillStyle = fillStyle;
                                            ctx.lineWidth = isAlert ? 2.5 : 1.5;
                                            
                                            ctx.beginPath();
                                            ctx.moveTo(coord.x, coord.y - 7 * pulse);
                                            ctx.lineTo(coord.x + 7 * pulse, coord.y);
                                            ctx.lineTo(coord.x, coord.y + 7 * pulse);
                                            ctx.lineTo(coord.x - 7 * pulse, coord.y);
                                            ctx.closePath();
                                            ctx.fill();
                                            ctx.stroke();
                                            
                                            ctx.strokeStyle = isAlert ? 'rgba(255, 51, 0, 0.15)' : 'rgba(255, 0, 85, 0.08)';
                                            ctx.beginPath();
                                            var rangeRadius = (Math.min(width, height) / 45 * zoom) * entity.range;
                                            ctx.arc(coord.x, coord.y, rangeRadius, 0, Math.PI * 2);
                                            ctx.stroke();
                                            
                                            ctx.fillStyle = mainColor;
                                            ctx.font = '8px monospace';
                                            var label = isAlert ? "⚠️ BOT_ALERT_" : "BOT_DEV_";
                                            ctx.fillText(label + entity.id.substring(entity.id.length-3), coord.x + 10, coord.y - 4);
                                        } 
                                        else if (entity.type === 'TERMINAL') {
                                            ctx.strokeStyle = '#00d2ff';
                                            ctx.shadowColor = '#00d2ff';
                                            ctx.shadowBlur = 6;
                                            ctx.fillStyle = 'rgba(0, 210, 255, 0.1)';
                                            ctx.lineWidth = 1.5;
                                            
                                            ctx.beginPath();
                                            ctx.rect(coord.x - 6, coord.y - 6, 12, 12);
                                            ctx.fill();
                                            ctx.stroke();
                                            
                                            ctx.fillStyle = '#00d2ff';
                                            ctx.beginPath();
                                            ctx.arc(coord.x, coord.y, 2, 0, Math.PI * 2);
                                            ctx.fill();
                                            
                                            ctx.font = '7px monospace';
                                            ctx.fillText("TERM_NODE", coord.x + 9, coord.y + 3);
                                        } 
                                        else if (entity.type === 'FORCEFIELD') {
                                            ctx.strokeStyle = '#ffa500';
                                            ctx.shadowColor = '#ffa500';
                                            ctx.shadowBlur = 10;
                                            ctx.lineWidth = 3;
                                            
                                            ctx.beginPath();
                                            var fieldWidth = (Math.min(width, height) / 45 * zoom) * entity.range;
                                            ctx.moveTo(coord.x - fieldWidth/2, coord.y);
                                            var segments = 8;
                                            for (var s = 1; s <= segments; s++) {
                                                var sx = coord.x - fieldWidth/2 + (fieldWidth / segments) * s;
                                                var sy = coord.y + (s % 2 === 0 ? -4 : 4);
                                                ctx.lineTo(sx, sy);
                                            }
                                            ctx.stroke();
                                            
                                            ctx.font = '7px monospace';
                                            ctx.fillStyle = '#ffa500';
                                            ctx.fillText("SEC_GRID", coord.x - 18, coord.y - 8);
                                        } 
                                        else if (entity.type === 'UPGRADE') {
                                            ctx.strokeStyle = '#00ff66';
                                            ctx.shadowColor = '#00ff66';
                                            ctx.shadowBlur = 12;
                                            ctx.fillStyle = '#ffffff';
                                            ctx.lineWidth = 1;
                                            
                                            var pulse = 1 + 0.25 * Math.sin(Date.now() / 200);
                                            ctx.beginPath();
                                            for (var i = 0; i < 5; i++) {
                                                ctx.lineTo(coord.x + Math.cos((18 + i * 72) * Math.PI / 180) * 6 * pulse,
                                                           coord.y - Math.sin((18 + i * 72) * Math.PI / 180) * 6 * pulse);
                                                ctx.lineTo(coord.x + Math.cos((54 + i * 72) * Math.PI / 180) * 2.5 * pulse,
                                                           coord.y - Math.sin((54 + i * 72) * Math.PI / 180) * 2.5 * pulse);
                                            }
                                            ctx.closePath();
                                            ctx.fill();
                                            ctx.stroke();
                                        }
                                        else if (entity.type === 'ELEVATOR') {
                                            ctx.strokeStyle = '#ffa500';
                                            ctx.shadowColor = '#ffa500';
                                            ctx.shadowBlur = 4;
                                            ctx.lineWidth = 1.5;
                                            ctx.fillStyle = 'rgba(255, 165, 0, 0.05)';
                                            
                                            ctx.beginPath();
                                            ctx.rect(coord.x - 10, coord.y - 10, 20, 20);
                                            ctx.fill();
                                            ctx.stroke();
                                            
                                            ctx.font = '7px monospace';
                                            ctx.fillStyle = '#ffa500';
                                            ctx.fillText("LIFT_CAPSULE", coord.x - 22, coord.y - 14);
                                        }
                                        
                                        if (scanActive && isInLineOfSight(entity.x, entity.y, entity.z)) {
                                            ctx.save();
                                            ctx.strokeStyle = '#00ffff';
                                            ctx.lineWidth = 1.5;
                                            ctx.shadowColor = '#00ffff';
                                            ctx.shadowBlur = 8;
                                            
                                            var bx = coord.x;
                                            var by = coord.y;
                                            var size = 15;
                                            ctx.beginPath();
                                            // Top-left
                                            ctx.moveTo(bx - size, by - size + 5); ctx.lineTo(bx - size, by - size); ctx.lineTo(bx - size + 5, by - size);
                                            // Top-right
                                            ctx.moveTo(bx + size, by - size + 5); ctx.lineTo(bx + size, by - size); ctx.lineTo(bx + size - 5, by - size);
                                            // Bottom-left
                                            ctx.moveTo(bx - size, by + size - 5); ctx.lineTo(bx - size, by + size); ctx.lineTo(bx - size + 5, by + size);
                                            // Bottom-right
                                            ctx.moveTo(bx + size, by + size - 5); ctx.lineTo(bx + size, by + size); ctx.lineTo(bx + size - 5, by + size);
                                            ctx.stroke();
                                            
                                            ctx.fillStyle = '#00ffff';
                                            ctx.font = '8px monospace';
                                            var dist = Math.sqrt((entity.x - pX)*(entity.x - pX) + (entity.z - pZ)*(entity.z - pZ));
                                            ctx.fillText("[LOCK: " + entity.type + "]", bx + size + 4, by - 4);
                                            ctx.fillText("DIST: " + dist.toFixed(1) + "m", bx + size + 4, by + 5);
                                            ctx.fillText("SIG: COHERENT", bx + size + 4, by + 14);
                                            ctx.restore();
                                        }
                                    });
                                    ctx.shadowBlur = 0;
                                }

                                function drawRipples() {
                                    ctx.lineWidth = 1.5;
                                    for (var i = ripples.length - 1; i >= 0; i--) {
                                        var r = ripples[i];
                                        r.radius += 0.12;
                                        r.alpha -= 0.02;
                                        
                                        if (r.alpha <= 0) {
                                            ripples.splice(i, 1);
                                            continue;
                                        }
                                        
                                        var coord = project(r.wx, 0, r.wz);
                                        var screenRadius = (Math.min(width, height) / 45 * zoom) * r.radius;
                                        
                                        ctx.strokeStyle = 'rgba(0, 255, 255, ' + r.alpha + ')';
                                        ctx.shadowColor = '#00ffff';
                                        ctx.shadowBlur = 8 * r.alpha;
                                        ctx.beginPath();
                                        ctx.arc(coord.x, coord.y, screenRadius, 0, Math.PI * 2);
                                        ctx.stroke();
                                    }
                                    ctx.shadowBlur = 0;
                                }

                                function updateHUD() {
                                    var h = document.getElementById('hud');
                                    var recActive = window.AndroidInterface.isRecoveryActive();
                                    var recSec = window.AndroidInterface.getRecoverySecondsLeft();
                                    var inZone = window.AndroidInterface.isInDroneZone();
                                    var stMeter = window.AndroidInterface.getStealthMeter();
                                    
                                    var statusText = "SYS_STATUS: NEURAL ACTIVE";
                                    if (inZone) {
                                        statusText = "<span style='color: #ff3300; font-weight: bold;'>⚠️ WARNING: SCANNER DANGER ZONE</span>";
                                    } else if (recActive) {
                                        statusText = "<span style='color: #00ff66; font-weight: bold;'>⚡ RECOVERY COUPLING ACTIVE</span>";
                                    } else if (recSec > 0.05) {
                                        var pct = Math.min(100, Math.floor((recSec / 5.0) * 100));
                                        statusText = "<span style='color: #ffaa00; font-weight: bold;'>⏳ RECHARGING WILLPOWER: " + pct + "%</span>";
                                    }
                                    
                                    var stealthBar = "";
                                    if (stMeter > 0.1) {
                                        var barLength = Math.ceil(stMeter / 10);
                                        var filled = "▰".repeat(barLength);
                                        var empty = "▱".repeat(10 - barLength);
                                        var color = stMeter > 75 ? '#ff0055' : (stMeter > 35 ? '#ffaa00' : '#00ffff');
                                        stealthBar = "<br><span style='color: " + color + "; font-weight: bold;'>⚡ STEALTH DETECTION: [" + filled + empty + "] " + Math.floor(stMeter) + "%</span>";
                                    }
                                    
                                    h.innerHTML = statusText + stealthBar + '<br>COORD_X: ' + pX.toFixed(2) + ' | COORD_Z: ' + pZ.toFixed(2) + '<br>HEADING: ' + (pYaw * 180 / Math.PI).toFixed(0) + ' deg<br>FLOOR: SUB-GRID F' + floorIdx + '<br>DECOYS: ONLINE_TAPPED';

                                    // Update Willpower HUD CSS-based shapes and lines
                                    var wp = window.AndroidInterface.getWillpower ? window.AndroidInterface.getWillpower() : 100;
                                    var wpPctEl = document.getElementById('wp-percent');
                                    if (wpPctEl) {
                                        wpPctEl.innerText = wp + '%';
                                        if (wp < 30) {
                                            wpPctEl.style.color = '#ff2244';
                                            wpPctEl.style.fontWeight = 'bold';
                                        } else if (wp < 70) {
                                            wpPctEl.style.color = '#ff9900';
                                            wpPctEl.style.fontWeight = 'bold';
                                        } else {
                                            wpPctEl.style.color = '#00ff66';
                                            wpPctEl.style.fontWeight = 'normal';
                                        }
                                    }
                                    
                                    var activeCount = Math.round(wp / 10);
                                    for (var i = 0; i < 10; i++) {
                                        var seg = document.getElementById('wp-seg-' + i);
                                        if (seg) {
                                            if (i < activeCount) {
                                                seg.classList.add('active');
                                                if (wp < 30) {
                                                    seg.classList.add('low');
                                                    seg.classList.remove('medium');
                                                } else if (wp < 70) {
                                                    seg.classList.add('medium');
                                                    seg.classList.remove('low');
                                                } else {
                                                    seg.classList.remove('low', 'medium');
                                                }
                                            } else {
                                                seg.classList.remove('active', 'low', 'medium');
                                            }
                                        }
                                    }

                                    // Dynamic Retro 80s Persistent Tactical HUD updates
                                    var stMeterVal = stMeter ? Math.floor(stMeter) : 0;
                                    var stealthSig = Math.max(0, 100 - stMeterVal);
                                    var stFill = document.getElementById('tac-stealth-fill');
                                    var stValText = document.getElementById('tac-stealth-val');
                                    if (stFill) {
                                        stFill.style.width = stealthSig + '%';
                                        if (stealthSig < 30) {
                                            stFill.style.backgroundColor = '#ff3300';
                                            stFill.style.boxShadow = '0 0 5px #ff3300';
                                            stFill.style.borderColor = '#ff3300';
                                        } else if (stealthSig < 70) {
                                            stFill.style.backgroundColor = '#ffaa00';
                                            stFill.style.boxShadow = '0 0 5px #ffaa00';
                                            stFill.style.borderColor = '#ffaa00';
                                        } else {
                                            stFill.style.backgroundColor = '#00ff66';
                                            stFill.style.boxShadow = '0 0 5px #00ff66';
                                            stFill.style.borderColor = '#00ff66';
                                        }
                                    }
                                    if (stValText) stValText.innerText = stealthSig + '%';

                                    var closestDroneDist = 999;
                                    var closestType = 'NONE';
                                    var radarScope = document.getElementById('radar-scope');
                                    
                                    // Clean up existing dynamically created blips
                                    var oldBlips = document.querySelectorAll('.radar-blip');
                                    oldBlips.forEach(function(b) { b.remove(); });

                                    if (entities && entities.length > 0) {
                                        for (var i = 0; i < entities.length; i++) {
                                            var ent = entities[i];
                                            if (ent.active && (ent.type === 'DRONE' || ent.type === 'GUARD')) {
                                                var dX = ent.x - pX;
                                                var dZ = ent.z - pZ;
                                                var dDist = Math.sqrt(dX * dX + dZ * dZ);
                                                
                                                if (dDist < closestDroneDist) {
                                                    closestDroneDist = dDist;
                                                    closestType = ent.type;
                                                }

                                                // Radar scope plotting
                                                var radarMaxRange = 16.0;
                                                if (dDist < radarMaxRange && radarScope) {
                                                    // Rotate according to player's heading (-pYaw) so forward is always up
                                                    var cosY = Math.cos(-pYaw);
                                                    var sinY = Math.sin(-pYaw);
                                                    
                                                    var rx = dX * cosY - dZ * sinY;
                                                    var ry = dX * sinY + dZ * cosY;
                                                    
                                                    var scale = 32 / radarMaxRange; // radar center is at 32px (half of 64px)
                                                    var screenX = 32 + (rx * scale);
                                                    var screenY = 32 - (ry * scale); // Invert Y to match screen layout
                                                    
                                                    if (screenX >= 0 && screenX <= 64 && screenY >= 0 && screenY <= 64) {
                                                        var blip = document.createElement('div');
                                                        blip.className = 'radar-blip';
                                                        blip.style.left = screenX + 'px';
                                                        blip.style.top = screenY + 'px';
                                                        if (ent.isAlert) {
                                                            blip.style.backgroundColor = '#ff0055';
                                                            blip.style.boxShadow = '0 0 5px #ff0055';
                                                        } else {
                                                            blip.style.backgroundColor = '#ffaa00';
                                                            blip.style.boxShadow = '0 0 4px #ffaa00';
                                                        }
                                                        radarScope.appendChild(blip);
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    var proxText = document.getElementById('tac-prox-val');
                                    var threatText = document.getElementById('tac-threat-val');
                                    var alertPanel = document.getElementById('tac-alert-panel');
                                    var isDet = window.AndroidInterface.isDetected ? window.AndroidInterface.isDetected() : false;
                                    
                                    if (closestDroneDist < 900) {
                                        if (proxText) proxText.innerText = closestDroneDist.toFixed(1) + 'm';
                                        
                                        var threatStr = "STABLE";
                                        var threatColor = "#00ff66";
                                        
                                        if (isDet) {
                                            threatStr = "🚨 PURSUIT";
                                            threatColor = "#ff0055";
                                            if (alertPanel) {
                                                alertPanel.style.display = 'block';
                                                alertPanel.innerText = "🚨 COMPROMISED";
                                            }
                                        } else if (closestDroneDist < 4.0) {
                                            threatStr = "⚡ CRITICAL (" + closestType + ")";
                                            threatColor = "#ff3300";
                                            if (alertPanel) {
                                                alertPanel.style.display = 'block';
                                                alertPanel.innerText = "⚠️ PROXIMITY WARN";
                                            }
                                        } else if (closestDroneDist < 10.0) {
                                            threatStr = "⚠️ ELEVATED";
                                            threatColor = "#ffaa00";
                                            if (alertPanel) alertPanel.style.display = 'none';
                                        } else {
                                            threatStr = "NOMINAL";
                                            threatColor = "#00ffff";
                                            if (alertPanel) alertPanel.style.display = 'none';
                                        }
                                        
                                        if (threatText) {
                                            threatText.innerText = threatStr;
                                            threatText.style.color = threatColor;
                                        }
                                    } else {
                                        if (proxText) {
                                            proxText.innerText = "CLEAR";
                                            proxText.style.color = "#00ff66";
                                        }
                                        if (threatText) {
                                            threatText.innerText = "SAFE";
                                            threatText.style.color = "#00ff66";
                                        }
                                        if (alertPanel) alertPanel.style.display = 'none';
                                    }
                                }

                                function updateQuantumMetrics() {
                                    quantumPhase += 0.04;
                                    
                                    // Quantum fluctuation intensity using multi-frequency trigonometry
                                    var flucValue = Math.abs(Math.sin(quantumPhase) * 0.4 + Math.cos(quantumPhase * 1.6) * 0.3 + Math.sin(quantumPhase * 3.1) * 0.2);
                                    var flucPercent = (flucValue * 100).toFixed(2) + "%";
                                    
                                    // Wavefunction superposition
                                    var stateString = "";
                                    var c1 = Math.cos(quantumPhase * 0.5).toFixed(2);
                                    var s1 = Math.sin(quantumPhase * 0.5).toFixed(2);
                                    stateString = c1 + "|0⟩ + " + s1 + "e^(i" + (quantumPhase % (2*Math.PI)).toFixed(1) + ")|1⟩";
                                    
                                    // Coherence decay based on player movement
                                    var speedCoherence = Math.max(10, 100 - (Math.abs(panX) + Math.abs(panY)) * 0.15);
                                    var coherenceStr = speedCoherence.toFixed(1) + "%";
                                    
                                    // Discrete eigenvalue transition using discrete quantum states
                                    var level = 1 + Math.floor((quantumPhase / 5) % 4);
                                    var eigenvalue = (level * level * 0.529).toFixed(3) + " eV";
                                    
                                    var qCoh = document.getElementById('q-cohere');
                                    var qStat = document.getElementById('q-state');
                                    var qFluc = document.getElementById('q-fluc');
                                    var qEig = document.getElementById('q-eigen');
                                    
                                    if (qCoh) qCoh.innerText = coherenceStr;
                                    if (qStat) qStat.innerText = stateString;
                                    if (qFluc) qFluc.innerText = flucPercent;
                                    if (qEig) qEig.innerText = eigenvalue;
                                }

                                function loop() {
                                    updateFromNative();
                                    updateQuantumMetrics();
                                    var envPulse = getEnvPulse();
                                    
                                    if (viewMode === 'perspective') {
                                        ctx.fillStyle = '#03080c';
                                        ctx.fillRect(0, 0, width, height);
                                        
                                        var floorY = floorIdx * 6;
                                        var ceilY = floorY + 4;
                                        
                                        // 1. Draw 3D floor grid with quantum-wave modulated opacity & discrete nodes
                                        for (var x = -20; x <= 20; x += 2) {
                                            var p1 = project3D(x, floorY, -20);
                                            var p2 = project3D(x, floorY, 20);
                                            if (p1.visible && p2.visible) {
                                                // Trigonometric modulated quantum wave function density
                                                var psi = Math.sin(0.15 * x - quantumPhase) * Math.cos(quantumPhase * 0.5);
                                                var alpha = (0.06 + 0.14 * (psi * psi)) * envPulse;
                                                ctx.strokeStyle = 'rgba(0, 255, 102, ' + alpha + ')';
                                                ctx.lineWidth = 1 * envPulse;
                                                ctx.beginPath(); ctx.moveTo(p1.x, p1.y); ctx.lineTo(p2.x, p2.y); ctx.stroke();
                                            }
                                        }
                                        for (var z = -20; z <= 20; z += 2) {
                                            var p1 = project3D(-20, floorY, z);
                                            var p2 = project3D(20, floorY, z);
                                            if (p1.visible && p2.visible) {
                                                var psi = Math.sin(0.15 * z + quantumPhase) * Math.sin(quantumPhase * 0.7);
                                                var alpha = (0.06 + 0.14 * (psi * psi)) * envPulse;
                                                ctx.strokeStyle = 'rgba(0, 255, 102, ' + alpha + ')';
                                                ctx.lineWidth = 1 * envPulse;
                                                ctx.beginPath(); ctx.moveTo(p1.x, p1.y); ctx.lineTo(p2.x, p2.y); ctx.stroke();
                                            }
                                        }
                                        
                                        // Draw discrete quantum nodes (probability packets) at grid nodes
                                        for (var x = -16; x <= 16; x += 4) {
                                            for (var z = -16; z <= 16; z += 4) {
                                                // Check discrete modular arithmetic condition: (abs(x * z) + 3) % 7 === 0
                                                if ((Math.abs(x * z) + 3) % 7 === 0) {
                                                    var pNode = project3D(x, floorY, z);
                                                    if (pNode.visible) {
                                                        var nodeRad = 1.5 + 1.2 * Math.sin(quantumPhase * 2.5 + x + z);
                                                        ctx.fillStyle = 'rgba(0, 255, 255, 0.45)';
                                                        ctx.shadowColor = '#00ffff';
                                                        ctx.shadowBlur = 4;
                                                        ctx.beginPath();
                                                        ctx.arc(pNode.x, pNode.y, nodeRad, 0, Math.PI * 2);
                                                        ctx.fill();
                                                        ctx.shadowBlur = 0;
                                                    }
                                                }
                                            }
                                        }
                                        
                                        // 2. Draw corridors in 3D
                                        ctx.strokeStyle = 'rgba(0, 255, 204, ' + (0.25 * envPulse) + ')';
                                        ctx.lineWidth = 1.5 * envPulse;
                                        var fX1 = project3D(-15, floorY, 0), fX2 = project3D(15, floorY, 0);
                                        var cX1 = project3D(-15, ceilY, 0), cX2 = project3D(15, ceilY, 0);
                                        if (fX1.visible && fX2.visible) {
                                            ctx.beginPath(); ctx.moveTo(fX1.x, fX1.y); ctx.lineTo(fX2.x, fX2.y); ctx.stroke();
                                        }
                                        if (cX1.visible && cX2.visible) {
                                            ctx.beginPath(); ctx.moveTo(cX1.x, cX1.y); ctx.lineTo(cX2.x, cX2.y); ctx.stroke();
                                        }
                                        var fZ1 = project3D(0, floorY, -15), fZ2 = project3D(0, floorY, 15);
                                        var cZ1 = project3D(0, ceilY, -15), cZ2 = project3D(0, ceilY, 15);
                                        if (fZ1.visible && fZ2.visible) {
                                            ctx.beginPath(); ctx.moveTo(fZ1.x, fZ1.y); ctx.lineTo(fZ2.x, fZ2.y); ctx.stroke();
                                        }
                                        if (cZ1.visible && cZ2.visible) {
                                            ctx.beginPath(); ctx.moveTo(cZ1.x, cZ1.y); ctx.lineTo(cZ2.x, cZ2.y); ctx.stroke();
                                        }
                                        
                                        // 3. Draw 3D Walls
                                        draw3DWallLoop([
                                            {x:-20, z:-20}, {x:20, z:-20}, {x:20, z:20}, {x:-20, z:20}
                                        ], floorY, ceilY, '#00ff66', 2, 6);
                                        draw3DWallLoop([
                                            {x:-16, z:-16}, {x:-8, z:-16}, {x:-8, z:-4}, {x:-16, z:-4}
                                        ], floorY, ceilY, '#00ffcc', 1.5, 4);
                                        draw3DWallLoop([
                                            {x:8, z:8}, {x:16, z:8}, {x:16, z:16}, {x:8, z:16}
                                        ], floorY, ceilY, '#00ffcc', 1.5, 4);
                                        
                                        // 4. Draw 3D Entities
                                        var t = Date.now() / 1000;
                                        entities.forEach(function(entity) {
                                            if (!entity.active) return;
                                            if (Math.abs(entity.y - floorY) > 2.0) return;
                                            
                                            if (entity.type === 'DRONE') {
                                                var isAlert = entity.isAlert;
                                                var droneColor = isAlert ? '#ff3300' : '#ff0055';
                                                var droneGlow = isAlert ? 15 : 8;
                                                var droneLineWidth = isAlert ? 2.5 : 1.5;
                                                var rotSpeed = isAlert ? t * 5.0 : t * 2.0;
                                                
                                                drawWireframe(droneVertices, droneEdges, entity.x, floorY + 1.2 + 0.1 * Math.sin(t * (isAlert ? 6 : 3)), entity.z, 0, rotSpeed, t, 0.8, droneColor, droneLineWidth, droneGlow);
                                                
                                                // Bohr discrete shell orbits (tilt by 3D trigonometry for astronomical look)
                                                var stepsOrb = 24, r0 = 0.5;
                                                for (var n = 1; n <= 2; n++) {
                                                    var rn = r0 * n * n * (1.0 + 0.08 * Math.sin(quantumPhase * 2.0 + entity.x));
                                                    ctx.strokeStyle = isAlert ? (n === 1 ? 'rgba(255, 51, 0, 0.45)' : 'rgba(255, 102, 0, 0.35)') : (n === 1 ? 'rgba(255, 0, 85, 0.2)' : 'rgba(0, 255, 255, 0.15)');
                                                    ctx.lineWidth = isAlert ? 1.5 : 1;
                                                    ctx.beginPath();
                                                    var tilt = n === 1 ? 0.35 : -0.35;
                                                    for (var s = 0; s <= stepsOrb; s++) {
                                                        var ang = (s / stepsOrb) * Math.PI * 2;
                                                        var ox = rn * Math.cos(ang);
                                                        var oz = rn * Math.sin(ang);
                                                        var oy = ox * Math.sin(tilt);
                                                        ox = ox * Math.cos(tilt);
                                                        
                                                        var pt = project3D(entity.x + ox, floorY + 1.2 + oy, entity.z + oz);
                                                        if (pt.visible) {
                                                            if (s === 0) ctx.moveTo(pt.x, pt.y);
                                                            else ctx.lineTo(pt.x, pt.y);
                                                        }
                                                    }
                                                    ctx.stroke();
                                                }
                                                
                                                var steps = 16, rangeRadius = entity.range;
                                                ctx.strokeStyle = isAlert ? 'rgba(255, 51, 0, 0.35)' : 'rgba(255, 0, 85, 0.15)';
                                                ctx.lineWidth = isAlert ? 2 : 1;
                                                ctx.beginPath();
                                                for (var s = 0; s <= steps; s++) {
                                                    var ang = (s / steps) * Math.PI * 2;
                                                    var pt = project3D(entity.x + Math.cos(ang) * rangeRadius, floorY, entity.z + Math.sin(ang) * rangeRadius);
                                                    if (pt.visible) {
                                                        if (s === 0) ctx.moveTo(pt.x, pt.y);
                                                        else ctx.lineTo(pt.x, pt.y);
                                                    }
                                                }
                                                ctx.stroke();
                                            }
                                            else if (entity.type === 'TERMINAL') {
                                                drawWireframe(cubeVertices, cubeEdges, entity.x, floorY + 0.8, entity.z, t * 0.5, t, 0, 0.5, '#00d2ff', 1.5, 6);
                                                drawWireframe(octaVertices, octaEdges, entity.x, floorY + 0.8, entity.z, 0, -t * 1.5, 0, 0.25, '#ffffff', 1.0, 4);
                                                
                                                // Rising quantum energy bands using sine profile columns
                                                ctx.strokeStyle = 'rgba(0, 210, 255, 0.3)';
                                                ctx.lineWidth = 1.2;
                                                for (var band = 0; band < 3; band++) {
                                                    var bandY = floorY + 0.1 + ((quantumPhase * 0.15 + band / 3) % 1) * 1.4;
                                                    var bandR = 0.55 * Math.sin((bandY - floorY) / 1.6 * Math.PI);
                                                    ctx.beginPath();
                                                    for (var s = 0; s <= 16; s++) {
                                                        var ang = (s / 16) * Math.PI * 2;
                                                        var pt = project3D(entity.x + Math.cos(ang) * bandR, bandY, entity.z + Math.sin(ang) * bandR);
                                                        if (pt.visible) {
                                                            if (s === 0) ctx.moveTo(pt.x, pt.y);
                                                            else ctx.lineTo(pt.x, pt.y);
                                                        }
                                                    }
                                                    ctx.stroke();
                                                }
                                            }
                                            else if (entity.type === 'UPGRADE') {
                                                var bounce = 0.15 * Math.sin(t * 4);
                                                drawWireframe(octaVertices, octaEdges, entity.x, floorY + 0.8 + bounce, entity.z, 0, t * 3, 0, 0.4, '#00ff66', 1.5, 12);
                                            }
                                            else if (entity.type === 'FORCEFIELD') {
                                                ctx.strokeStyle = '#ffa500';
                                                ctx.shadowColor = '#ffa500';
                                                ctx.shadowBlur = 10;
                                                ctx.lineWidth = 2;
                                                var halfRange = entity.range / 2, steps = 6;
                                                ctx.beginPath();
                                                for (var s = 0; s <= steps; s++) {
                                                    var offset = -halfRange + (entity.range / steps) * s;
                                                    var p1 = project3D(entity.x + offset, floorY, entity.z);
                                                    var p2 = project3D(entity.x + offset, floorY + 2.5, entity.z);
                                                    if (p1.visible && p2.visible) {
                                                        ctx.moveTo(p1.x, p1.y); ctx.lineTo(p2.x, p2.y);
                                                     }
                                                }
                                                for (var h = 0; h <= 3; h++) {
                                                    var ht = floorY + (2.5 / 3) * h;
                                                    var p1 = project3D(entity.x - halfRange, ht, entity.z);
                                                    var p2 = project3D(entity.x + halfRange, ht, entity.z);
                                                    if (p1.visible && p2.visible) {
                                                        ctx.moveTo(p1.x, p1.y); ctx.lineTo(p2.x, p2.y);
                                                    }
                                                }
                                                ctx.stroke();
                                                ctx.shadowBlur = 0;
                                            }
                                            else if (entity.type === 'ELEVATOR') {
                                                ctx.strokeStyle = '#ffa500';
                                                ctx.lineWidth = 1.5;
                                                var steps = 12, r = 1.2;
                                                ctx.beginPath();
                                                for (var s = 0; s <= steps; s++) {
                                                    var ang = (s / steps) * Math.PI * 2;
                                                    var pt = project3D(entity.x + Math.cos(ang) * r, floorY, entity.z + Math.sin(ang) * r);
                                                    if (pt.visible) {
                                                        if (s === 0) ctx.moveTo(pt.x, pt.y);
                                                        else ctx.lineTo(pt.x, pt.y);
                                                    }
                                                }
                                                ctx.stroke();
                                                ctx.beginPath();
                                                for (var s = 0; s <= steps; s++) {
                                                    var ang = (s / steps) * Math.PI * 2;
                                                    var pt = project3D(entity.x + Math.cos(ang) * r, floorY + 4, entity.z + Math.sin(ang) * r);
                                                    if (pt.visible) {
                                                        if (s === 0) ctx.moveTo(pt.x, pt.y);
                                                        else ctx.lineTo(pt.x, pt.y);
                                                    }
                                                }
                                                ctx.stroke();
                                                ctx.beginPath();
                                                for (var s = 0; s < 4; s++) {
                                                    var ang = (s / 4) * Math.PI * 2;
                                                    var pt1 = project3D(entity.x + Math.cos(ang) * r, floorY, entity.z + Math.sin(ang) * r);
                                                    var pt2 = project3D(entity.x + Math.cos(ang) * r, floorY + 4, entity.z + Math.sin(ang) * r);
                                                    if (pt1.visible && pt2.visible) {
                                                        ctx.moveTo(pt1.x, pt1.y); ctx.lineTo(pt2.x, pt2.y);
                                                    }
                                                }
                                                ctx.stroke();
                                            }
                                        });
                                         
                                        // 5. Draw 3D ripples
                                        ripples.forEach(function(rp) {
                                            rp.radius += 0.12;
                                            rp.alpha -= 0.02;
                                            if (rp.alpha > 0) {
                                                ctx.strokeStyle = 'rgba(0, 255, 255, ' + rp.alpha + ')';
                                                ctx.lineWidth = 1.5;
                                                ctx.shadowColor = '#00ffff';
                                                ctx.shadowBlur = 8 * rp.alpha;
                                                ctx.beginPath();
                                                var steps = 24;
                                                for (var s = 0; s <= steps; s++) {
                                                    var ang = (s / steps) * Math.PI * 2;
                                                    var pt = project3D(rp.wx + Math.cos(ang) * rp.radius, floorY, rp.wz + Math.sin(ang) * rp.radius);
                                                    if (pt.visible) {
                                                        if (s === 0) ctx.moveTo(pt.x, pt.y);
                                                        else ctx.lineTo(pt.x, pt.y);
                                                    }
                                                }
                                                ctx.stroke();
                                                ctx.shadowBlur = 0;
                                            }
                                        });
                                        ripples = ripples.filter(function(rp) { return rp.alpha > 0; });
                                         
                                        // 6. Draw local 3D Decoy-Launcher vector outline HUD at bottom center
                                        ctx.strokeStyle = '#00ff66';
                                        ctx.lineWidth = 2;
                                        ctx.shadowColor = '#00ff66';
                                        ctx.shadowBlur = 8;
                                        ctx.beginPath();
                                        ctx.moveTo(width / 2 - 25, height);
                                        ctx.lineTo(width / 2 - 12, height - 35);
                                        ctx.lineTo(width / 2 + 12, height - 35);
                                        ctx.lineTo(width / 2 + 25, height);
                                        ctx.stroke();
                                         
                                        ctx.strokeStyle = '#00ffff';
                                        ctx.beginPath();
                                        ctx.moveTo(width / 2 - 12, height - 35);
                                        ctx.lineTo(width / 2, height - 50);
                                        ctx.lineTo(width / 2 + 12, height - 35);
                                        ctx.stroke();
                                        ctx.shadowBlur = 0;
                                        
                                        drawScanlineOverlay();
                                        drawThreatBorder();
                                        applyScreenTearingAndDisplacement();
                                        updateHUD();
                                        requestAnimationFrame(loop);
                                        return;
                                    }
                                    updateFromNative();
                                    
                                    ctx.fillStyle = '#03080c';
                                    ctx.fillRect(0, 0, width, height);
                                    
                                    if (viewMode === '3d') {
                                        viewRotation = Math.PI / 4 + 0.05 * Math.sin(Date.now() / 2500);
                                    }

                                    drawGrid();
                                    drawCorridors();
                                    drawMapWalls();
                                    drawEntities();
                                    drawRipples();
                                    drawSpectralPathways();
                                    drawPlayer();
                                    drawScanlineOverlay();
                                    drawThreatBorder();
                                    applyScreenTearingAndDisplacement();
                                    
                                    // 3.8 Color-shifting monochromatic violet tint overlay when player stealth is high
                                    if (stealthFocus > 0.05) {
                                        ctx.save();
                                        ctx.globalCompositeOperation = 'color';
                                        ctx.fillStyle = 'rgba(128, 0, 255, ' + (stealthFocus * 0.45) + ')';
                                        ctx.fillRect(0, 0, width, height);
                                        ctx.restore();
                                    }
                                    
                                    updateHUD();
                                    
                                    requestAnimationFrame(loop);
                                }
                                
                                loop();
                            </script>
                        </body>
                        </html>
                        """
                        loadDataWithBaseURL("https://local.vector.tactical", htmlContent, "text/html", "UTF-8", null)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures(panZoomLock = false) { centroid, pan, zoom, rotation ->
                            val isMultiTouch = zoom != 1f || rotation != 0f
                            if (isMultiTouch) {
                                // Two-finger gestures: Move/Strafe player
                                val pinchMove = (zoom - 1f) * 4f
                                val forwardVal = -pan.y * 0.05f + pinchMove
                                val strafeVal = pan.x * 0.05f
                                engine.movePlayer(forwardVal, strafeVal)
                            } else {
                                // Single-finger gesture: Rotate camera
                                engine.rotateCamera(pan.x * 0.6f, -pan.y * 0.6f)
                            }
                        }
                    }
                    .graphicsLayer {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            try {
                                val shader = RuntimeShader(GLITCH_SHADER_SRC)
                                shader.setFloatUniform("size", size.width, size.height)
                                shader.setFloatUniform("time", time)
                                shader.setFloatUniform("glitchAmount", glitchIntensity)
                                shader.setFloatUniform("velocity", engine.movementVelocity)
                                val stealthFocus = if (engine.isDashing) {
                                    1.0f
                                } else {
                                    (1.0f - (engine.stealthDetectionMeter / 100f)).coerceIn(0.0f, 1.0f)
                                }
                                shader.setFloatUniform("stealthFocus", stealthFocus)
                                val willpowerDrain = ((100f - engine.willpowerAccumulator) / 100f).coerceIn(0.0f, 1.0f)
                                shader.setFloatUniform("willpowerDrain", willpowerDrain)
                                renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "composable").asComposeRenderEffect()
                            } catch (e: Exception) {
                                // Fallback gracefully on any shader compilation or API level issues
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
            val camera = engine.camera
            val level = engine.level
            val w = size.width
            val h = size.height

            // 1. Draw glowing background aesthetic grid lines (NES style)
            val gridSpacing = 40f
            for (x in 0..(w.toInt()) step gridSpacing.toInt()) {
                drawLine(
                    color = ScreenGrid,
                    start = Offset(x.toFloat(), 0f),
                    end = Offset(x.toFloat(), h),
                    strokeWidth = 1f
                )
            }
            for (y in 0..(h.toInt()) step gridSpacing.toInt()) {
                drawLine(
                    color = ScreenGrid,
                    start = Offset(0f, y.toFloat()),
                    end = Offset(w, y.toFloat()),
                    strokeWidth = 1f
                )
            }

            // 2. Draw 3D Static Level Wireframe Lines (Enhanced with BSP, Quadtree, Octree, Ray-casting Spatial Engine)
            val linesToRender = if (engine.isSpatialOpenWorldMode) {
                val spatialLines = engine.openWorldEngine.queryVisibleLines(camera, w, h)
                engine.spatialTelemetry = engine.openWorldEngine.telemetry
                spatialLines
            } else {
                level.lines
            }

            linesToRender.forEach { line ->
                // Fast analytical frustum culling using bounding sphere of the line segment
                val cx = (line.start.x + line.end.x) / 2f
                val cy = (line.start.y + line.end.y) / 2f
                val cz = (line.start.z + line.end.z) / 2f
                val dx = line.end.x - line.start.x
                val dy = line.end.y - line.start.y
                val dz = line.end.z - line.start.z
                val radius = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz) * 0.5f

                if (camera.isSphereInFrustum(Vector3D(cx, cy, cz), radius, w, h)) {
                    val p1 = camera.project(line.start, w, h)
                    val p2 = camera.project(line.end, w, h)
                    
                    if (p1 != null && p2 != null) {
                        val stealthFactor = if (engine.isDashing) {
                            1.0f
                        } else if (engine.isRecoveryActive) {
                            0.65f
                        } else {
                            (1.0f - (engine.stealthDetectionMeter / 100f)).coerceIn(0.0f, 0.5f)
                        }

                        // Depth based fading and stealth reality-bubble culling
                        val maxDepth = 25f
                        val avgDepth = (p1.depth + p2.depth) / 2f
                        
                        val revealRadius = 30f - (stealthFactor * 18f)
                        val visibilityFactor = (1.0f - (avgDepth / revealRadius)).coerceIn(0.0f, 1.0f)
                        val alpha = (1.0f - (avgDepth / maxDepth)).coerceIn(0.1f, 1.0f) * visibilityFactor

                        if (alpha > 0.01f) {
                            val color = when (line.colorType) {
                                0 -> CyberGreen.copy(alpha = alpha)
                                1 -> CyberAmber.copy(alpha = alpha)
                                2 -> CyberRed.copy(alpha = alpha)
                                else -> CyberCyan.copy(alpha = alpha)
                            }

                            // Apply procedural software coordinates-based horizontal jitter (for older Android device fallback)
                            val lineId = (line.start.x * 17f + line.start.z * 31f).toInt()
                            val isJittering = glitchIntensity > 0.12f && ((time * 10f).toInt() + lineId) % 11 < (glitchIntensity * 6f).toInt()
                            val jitterOffset = if (isJittering) {
                                kotlin.math.sin(p1.y * 0.05f + time * 35f) * 15f * glitchIntensity
                            } else 0f

                            // Warp / bend reality based on stealth level
                            val warpStrength = stealthFactor * 12f
                            val (p1WarpX, p1WarpY) = if (stealthFactor > 0.15f) {
                                Pair(
                                    p1.x + kotlin.math.sin(time * 6.0f + p1.y * 0.05f) * warpStrength,
                                    p1.y + kotlin.math.cos(time * 5.0f + p1.x * 0.05f) * warpStrength
                                )
                            } else {
                                Pair(p1.x, p1.y)
                            }

                            val (p2WarpX, p2WarpY) = if (stealthFactor > 0.15f) {
                                Pair(
                                    p2.x + kotlin.math.sin(time * 6.0f + p2.y * 0.05f) * warpStrength,
                                    p2.y + kotlin.math.cos(time * 5.0f + p2.x * 0.05f) * warpStrength
                                )
                            } else {
                                Pair(p2.x, p2.y)
                            }

                            drawLine(
                                color = color,
                                start = Offset(p1WarpX + jitterOffset, p1WarpY),
                                end = Offset(p2WarpX + jitterOffset, p2WarpY),
                                strokeWidth = (2.0f / (avgDepth * 0.1f)).coerceIn(0.5f, 3.5f)
                            )
                        }
                    }
                }
            }

            // 2.5 Draw Spectral Nanobot Safe Pathways if player's stealth level is high
            val composeStealthFactor = if (engine.isDashing) {
                1.0f
            } else if (engine.isRecoveryActive) {
                0.65f
            } else {
                (1.0f - (engine.stealthDetectionMeter / 100f)).coerceIn(0.0f, 0.5f)
            }

            if (composeStealthFactor >= 0.5f) {
                val playerPos = Vector3D(camera.x, camera.y - 1.2f, camera.z)
                
                val elevator = level.entities.firstOrNull { it.type == EntityType.ELEVATOR && it.active }
                val nearestUpgrade = level.entities
                    .filter { it.type == EntityType.UPGRADE && it.active }
                    .minByOrNull { 
                        val dx = it.position.x - camera.x
                        val dy = it.position.y - (camera.y - 1.2f)
                        val dz = it.position.z - camera.z
                        dx * dx + dy * dy + dz * dz
                    }

                fun drawDashedPath3D(start: Vector3D, end: Vector3D, color: Color) {
                    val segments = 15
                    for (i in 0 until segments step 2) {
                        val sRatio = i.toFloat() / segments
                        val eRatio = (i + 1).toFloat() / segments
                        val sPos = Vector3D(
                            start.x + (end.x - start.x) * sRatio,
                            start.y + (end.y - start.y) * sRatio,
                            start.z + (end.z - start.z) * sRatio
                        )
                        val ePos = Vector3D(
                            start.x + (end.x - start.x) * eRatio,
                            start.y + (end.y - start.y) * eRatio,
                            start.z + (end.z - start.z) * eRatio
                        )
                        val p1 = camera.project(sPos, w, h)
                        val p2 = camera.project(ePos, w, h)
                        if (p1 != null && p2 != null && p1.depth < 25f && p2.depth < 25f) {
                            val avgDepth = (p1.depth + p2.depth) / 2f
                            val pAlpha = (1.0f - (avgDepth / 25f)).coerceIn(0.1f, 1.0f) * (composeStealthFactor - 0.4f) * 2f
                            if (pAlpha > 0f) {
                                val warpS = kotlin.math.sin(time * 10f + i) * 6f * composeStealthFactor
                                drawLine(
                                    color = color.copy(alpha = pAlpha.coerceIn(0f, 1f)),
                                    start = Offset(p1.x + warpS, p1.y + warpS),
                                    end = Offset(p2.x + warpS, p2.y + warpS),
                                    strokeWidth = 3f
                                )
                            }
                        }
                    }
                }

                if (elevator != null) {
                    drawDashedPath3D(playerPos, elevator.position, CyberGreen)
                }
                if (nearestUpgrade != null) {
                    drawDashedPath3D(playerPos, nearestUpgrade.position, CyberCyan)
                }
            }

            // Render 3D Willpower Surge Expanding Shockwave Ring
            if (engine.isSurgeActive) {
                val surgeCenter = engine.surgeOrigin
                val currentRadius = engine.surgeRadius
                val pulseProgress = (currentRadius / engine.surgeMaxRadius).coerceIn(0f, 1f)
                val ringAlpha = (1.0f - pulseProgress).coerceIn(0.1f, 1.0f)

                val segments = 32
                val primaryRing = mutableListOf<Point2D>()
                val innerRing = mutableListOf<Point2D>()

                for (s in 0..segments) {
                    val angle = (s.toFloat() / segments) * 2f * Math.PI.toFloat()
                    val px = surgeCenter.x + currentRadius * kotlin.math.cos(angle)
                    val pz = surgeCenter.z + currentRadius * kotlin.math.sin(angle)
                    
                    val projPt = camera.project(Vector3D(px, surgeCenter.y - 0.2f, pz), w, h)
                    if (projPt != null) {
                        primaryRing.add(projPt)
                    }

                    val pxInner = surgeCenter.x + (currentRadius * 0.85f) * kotlin.math.cos(angle)
                    val pzInner = surgeCenter.z + (currentRadius * 0.85f) * kotlin.math.sin(angle)
                    val projInner = camera.project(Vector3D(pxInner, surgeCenter.y - 0.2f, pzInner), w, h)
                    if (projInner != null) {
                        innerRing.add(projInner)
                    }
                }

                // Draw primary radial shockwave
                for (i in 0 until primaryRing.size - 1) {
                    drawLine(
                        color = CyberCyan.copy(alpha = ringAlpha),
                        start = Offset(primaryRing[i].x, primaryRing[i].y),
                        end = Offset(primaryRing[i + 1].x, primaryRing[i + 1].y),
                        strokeWidth = 3.5f
                    )
                }

                // Draw inner echo ring
                for (i in 0 until innerRing.size - 1) {
                    drawLine(
                        color = CyberAmber.copy(alpha = ringAlpha * 0.7f),
                        start = Offset(innerRing[i].x, innerRing[i].y),
                        end = Offset(innerRing[i + 1].x, innerRing[i + 1].y),
                        strokeWidth = 1.5f
                    )
                }
            }

            // Render 3D Stealth Field Dampening Hex Aura around player when near wireframe geometry
            if (engine.isStealthFieldActive) {
                val pX = camera.x
                val pY = camera.y - 0.9f
                val pZ = camera.z
                val auraRadius = 1.2f + engine.stealthCoverFactor * 0.6f
                val sides = 6
                val hexPts = mutableListOf<Point2D>()

                for (s in 0..sides) {
                    val angle = (s.toFloat() / sides) * 2f * Math.PI.toFloat() + (time * 1.5f)
                    val hx = pX + auraRadius * kotlin.math.cos(angle)
                    val hz = pZ + auraRadius * kotlin.math.sin(angle)
                    val projPt = camera.project(Vector3D(hx, pY, hz), w, h)
                    if (projPt != null) {
                        hexPts.add(projPt)
                    }
                }

                val auraAlpha = (0.3f + 0.4f * engine.stealthCoverFactor).coerceIn(0.2f, 0.9f)
                for (i in 0 until hexPts.size - 1) {
                    drawLine(
                        color = CyberGreen.copy(alpha = auraAlpha),
                        start = Offset(hexPts[i].x, hexPts[i].y),
                        end = Offset(hexPts[i + 1].x, hexPts[i + 1].y),
                        strokeWidth = 2.5f
                    )
                }
            }

            // 3. Draw Game Entities (Drones, Terminals, Upgrades, elevators)
            level.entities.forEach { entity ->
                if (!entity.active) return@forEach

                // Bounding sphere radius estimation based on entity type for culling
                val radius = when (entity.type) {
                    EntityType.FORCEFIELD -> entity.range * 1.5f
                    EntityType.ELEVATOR -> 5f
                    else -> 2f
                }

                if (camera.isSphereInFrustum(entity.position, radius, w, h)) {
                    // Rotate & offset calculation for wireframe drawing
                    val pCenter = camera.project(entity.position, w, h)
                    if (pCenter != null) {
                        val scaleFactor = (350f / pCenter.depth).coerceIn(5f, 150f)
                        val alpha = (1.0f - (pCenter.depth / 25f)).coerceIn(0.1f, 1.0f)

                        // Jitter for entities
                        val entityId = entity.name.hashCode()
                        val isEntityJittering = glitchIntensity > 0.15f && ((time * 8f).toInt() + entityId) % 7 < (glitchIntensity * 4f).toInt()
                        val entityJitterOffset = if (isEntityJittering) {
                            kotlin.math.cos(pCenter.y * 0.05f + time * 40f) * 12f * glitchIntensity
                        } else 0f

                        when (entity.type) {
                            EntityType.DRONE -> {
                                val isStunned = entity.stunTimer > 0f
                                val droneColor = if (isStunned) CyberAmber else CyberRed

                                // Draw glowing 3D octahedron
                                val rad = scaleFactor * 0.4f
                                val vertices = arrayOf(
                                    Vector3D(0f, rad, 0f),
                                    Vector3D(-rad, 0f, -rad),
                                    Vector3D(rad, 0f, -rad),
                                    Vector3D(rad, 0f, rad),
                                    Vector3D(-rad, 0f, rad),
                                    Vector3D(0f, -rad, 0f)
                                )
                                // Rotate octahedron around Y-axis
                                val cosA = cos(entity.rotationAngle)
                                val sinA = sin(entity.rotationAngle)
                                val rotated = vertices.map { v ->
                                    val rx = v.x * cosA - v.z * sinA
                                    val rz = v.x * sinA + v.z * cosA
                                    Vector3D(entity.position.x + rx, entity.position.y + v.y, entity.position.z + rz)
                                }

                                // Project vertices
                                val proj = rotated.map { camera.project(it, w, h) }
                                // Draw edges
                                val edges = arrayOf(
                                    Pair(0, 1), Pair(0, 2), Pair(0, 3), Pair(0, 4),
                                    Pair(1, 2), Pair(2, 3), Pair(3, 4), Pair(4, 1),
                                    Pair(5, 1), Pair(5, 2), Pair(5, 3), Pair(5, 4)
                                )
                                edges.forEach { edge ->
                                    val ep1 = proj[edge.first]
                                    val ep2 = proj[edge.second]
                                    if (ep1 != null && ep2 != null) {
                                        drawLine(
                                            color = droneColor.copy(alpha = alpha),
                                            start = Offset(ep1.x + entityJitterOffset, ep1.y),
                                            end = Offset(ep2.x + entityJitterOffset, ep2.y),
                                            strokeWidth = if (isStunned) 2.5f else 2f
                                        )
                                    }
                                }

                                // If stunned, draw spinning EMP arc ring above drone head
                                if (isStunned) {
                                    val topPos = Vector3D(entity.position.x, entity.position.y + 1.2f, entity.position.z)
                                    val topPt = camera.project(topPos, w, h)
                                    if (topPt != null) {
                                        val arcRad = scaleFactor * 0.35f
                                        drawCircle(
                                            color = CyberAmber.copy(alpha = alpha * 0.85f),
                                            radius = arcRad,
                                            center = Offset(topPt.x, topPt.y),
                                            style = Stroke(
                                                width = 2f,
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), time * 25f)
                                            )
                                        )
                                    }
                                }

                                // Project and draw Bohr discrete orbital shells in Kotlin!
                                val stepsOrb = 16
                                val r0 = 1.2f
                                val baseT = time * 2.0f
                                for (n in 1..2) {
                                    val rn = r0 * n * n * (1.0f + 0.08f * sin(baseT + entity.position.x))
                                    val tilt = if (n == 1) 0.35f else -0.35f
                                    val orbitalPoints = mutableListOf<Point2D>()
                                    for (s in 0..stepsOrb) {
                                        val ang = (s.toFloat() / stepsOrb) * 2.0 * Math.PI
                                        val ox = rn * cos(ang).toFloat()
                                        val oz = rn * sin(ang).toFloat()
                                        val oy = ox * sin(tilt)
                                        val rx = ox * cos(tilt)
                                        
                                        val projPt = camera.project(Vector3D(entity.position.x + rx, entity.position.y + oy, entity.position.z + oz), w, h)
                                        if (projPt != null) {
                                            orbitalPoints.add(projPt)
                                        }
                                    }
                                    for (i in 0 until orbitalPoints.size - 1) {
                                        drawLine(
                                            color = if (n == 1) CyberRed.copy(alpha = alpha * 0.4f) else CyberCyan.copy(alpha = alpha * 0.3f),
                                            start = Offset(orbitalPoints[i].x, orbitalPoints[i].y),
                                            end = Offset(orbitalPoints[i + 1].x, orbitalPoints[i + 1].y),
                                            strokeWidth = 1f
                                        )
                                    }
                                }

                                // Project and draw Dijkstra path for this drone
                                val path = engine.dronePaths[entity.id]
                                val pathIndex = engine.dronePathIndices[entity.id] ?: 0
                                if (engine.isDebugPathDrawing && path != null && path.isNotEmpty()) {
                                    val projectedNodes = path.map { camera.project(it, w, h) }
                                    for (i in pathIndex until projectedNodes.size - 1) {
                                        val p1 = projectedNodes[i]
                                        val p2 = projectedNodes[i + 1]
                                        if (p1 != null && p2 != null) {
                                            drawLine(
                                                color = CyberRed.copy(alpha = alpha * 0.4f),
                                                start = Offset(p1.x, p1.y),
                                                end = Offset(p2.x, p2.y),
                                                strokeWidth = 1.5f,
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                            )
                                        }
                                    }
                                }
                            }
                            EntityType.TERMINAL -> {
                                // Draw 3D wireframe Cube console
                                val sz = scaleFactor * 0.3f
                                val vertices = arrayOf(
                                    Vector3D(-sz, -sz, -sz), Vector3D(sz, -sz, -sz),
                                    Vector3D(sz, sz, -sz), Vector3D(-sz, sz, -sz),
                                    Vector3D(-sz, -sz, sz), Vector3D(sz, -sz, sz),
                                    Vector3D(sz, sz, sz), Vector3D(-sz, sz, sz)
                                )
                                // Rotate cube
                                val cosA = cos(0.4f)
                                val sinA = sin(0.4f)
                                val rotated = vertices.map { v ->
                                    val rx = v.x * cosA - v.z * sinA
                                    val rz = v.x * sinA + v.z * cosA
                                    Vector3D(entity.position.x + rx, entity.position.y + v.y, entity.position.z + rz)
                                }
                                val proj = rotated.map { camera.project(it, w, h) }
                                val edges = arrayOf(
                                    Pair(0, 1), Pair(1, 2), Pair(2, 3), Pair(3, 0),
                                    Pair(4, 5), Pair(5, 6), Pair(6, 7), Pair(7, 4),
                                    Pair(0, 4), Pair(1, 5), Pair(2, 6), Pair(3, 7)
                                )
                                edges.forEach { edge ->
                                    val ep1 = proj[edge.first]
                                    val ep2 = proj[edge.second]
                                    if (ep1 != null && ep2 != null) {
                                        drawLine(
                                            color = CyberAmber.copy(alpha = alpha),
                                            start = Offset(ep1.x + entityJitterOffset, ep1.y),
                                            end = Offset(ep2.x + entityJitterOffset, ep2.y),
                                            strokeWidth = 2f
                                        )
                                    }
                                }

                                // Rising quantum energy bands using sine profile columns in Kotlin!
                                val bands = 3
                                val baseT = time * 1.5f
                                for (band in 0 until bands) {
                                    val progress = ((baseT * 0.15f + band.toFloat() / 3f) % 1.0f)
                                    val bandY = entity.position.y + 0.1f + progress * 1.4f
                                    val bandR = 0.55f * sin((bandY - entity.position.y) / 1.6f * Math.PI.toFloat())
                                    
                                    val points = mutableListOf<Point2D>()
                                    val steps = 12
                                    for (s in 0..steps) {
                                        val ang = (s.toFloat() / steps) * 2.0 * Math.PI
                                        val pt = camera.project(
                                            Vector3D(
                                                entity.position.x + (bandR * cos(ang)).toFloat(),
                                                bandY,
                                                entity.position.z + (bandR * sin(ang)).toFloat()
                                            ),
                                            w, h
                                        )
                                        if (pt != null) points.add(pt)
                                    }
                                    for (i in 0 until points.size - 1) {
                                        drawLine(
                                            color = CyberCyan.copy(alpha = alpha * 0.35f),
                                            start = Offset(points[i].x, points[i].y),
                                            end = Offset(points[i + 1].x, points[i + 1].y),
                                            strokeWidth = 1.2f
                                        )
                                    }
                                }
                            }
                            EntityType.FORCEFIELD -> {
                                // Pulsing laser fence wall (X axis spanned lines)
                                val fieldWidth = entity.range * 1.5f
                                
                                for (laserOffset in -2..2) {
                                    val zDelta = laserOffset * 0.5f
                                    val left = Vector3D(entity.position.x - fieldWidth, entity.position.y + zDelta, entity.position.z)
                                    val right = Vector3D(entity.position.x + fieldWidth, entity.position.y + zDelta, entity.position.z)
                                    val ep1 = camera.project(left, w, h)
                                    val ep2 = camera.project(right, w, h)
                                    if (ep1 != null && ep2 != null) {
                                        drawLine(
                                            color = CyberAmber.copy(alpha = (0.3f + 0.7f * sin(entity.rotationAngle)) * alpha),
                                            start = Offset(ep1.x + entityJitterOffset, ep1.y),
                                            end = Offset(ep2.x + entityJitterOffset, ep2.y),
                                            strokeWidth = 3f
                                        )
                                    }
                                }
                            }
                            EntityType.UPGRADE -> {
                                // Spinning floating octahedron
                                val sz = scaleFactor * 0.25f
                                val vertices = arrayOf(
                                    Vector3D(0f, sz, 0f),
                                    Vector3D(-sz, 0f, 0f), Vector3D(0f, 0f, -sz),
                                    Vector3D(sz, 0f, 0f), Vector3D(0f, 0f, sz),
                                    Vector3D(0f, -sz, 0f)
                                )
                                val cosA = cos(entity.rotationAngle)
                                val sinA = sin(entity.rotationAngle)
                                val rotated = vertices.map { v ->
                                    val rx = v.x * cosA - v.z * sinA
                                    val rz = v.x * sinA + v.z * cosA
                                    Vector3D(entity.position.x + rx, entity.position.y + v.y + sin(entity.rotationAngle) * 0.1f, entity.position.z + rz)
                                }
                                val proj = rotated.map { camera.project(it, w, h) }
                                val edges = arrayOf(
                                    Pair(0, 1), Pair(0, 2), Pair(0, 3), Pair(0, 4),
                                    Pair(1, 2), Pair(2, 3), Pair(3, 4), Pair(4, 1),
                                    Pair(5, 1), Pair(5, 2), Pair(5, 3), Pair(5, 4)
                                )
                                edges.forEach { edge ->
                                    val ep1 = proj[edge.first]
                                    val ep2 = proj[edge.second]
                                    if (ep1 != null && ep2 != null) {
                                        drawLine(
                                            color = CyberGreen.copy(alpha = alpha),
                                            start = Offset(ep1.x + entityJitterOffset, ep1.y),
                                            end = Offset(ep2.x + entityJitterOffset, ep2.y),
                                            strokeWidth = 2.5f
                                        )
                                    }
                                }
                            }
                            else -> {}
                        }
                    }
                }
            }

            // 3.1 Draw holographic 3D Objective Beacon
            val currentObj = if (engine.activeObjectiveIndex < engine.objectives.size) {
                engine.objectives[engine.activeObjectiveIndex]
            } else null

            if (currentObj != null && currentObj.floorIndex == engine.currentFloorIndex) {
                val targetPos = currentObj.targetPosition
                
                // Draw vertical beacon light pillar
                val beaconTop = Vector3D(targetPos.x, targetPos.y + 4.0f, targetPos.z)
                val beaconBottom = Vector3D(targetPos.x, targetPos.y, targetPos.z)
                val pTop = camera.project(beaconTop, w, h)
                val pBottom = camera.project(beaconBottom, w, h)
                
                if (pBottom != null) {
                    val alpha = (1.0f - (pBottom.depth / 25f)).coerceIn(0.1f, 1.0f)
                    
                    if (pTop != null) {
                        // Vertical pillar line
                        drawLine(
                            color = CyberCyan.copy(alpha = alpha * 0.7f),
                            start = Offset(pTop.x, pTop.y),
                            end = Offset(pBottom.x, pBottom.y),
                            strokeWidth = 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), time * 20f)
                        )
                    }

                    // Draw concentric ground target rings (circles projected from 3D)
                    val ringRadii = floatArrayOf(0.4f, 0.8f)
                    val numPoints = 12
                    for (radius in ringRadii) {
                        val ringProjPoints = mutableListOf<Offset>()
                        for (i in 0 until numPoints) {
                            val angle = (i.toFloat() / numPoints) * 2.0 * Math.PI
                            val rx = Math.cos(angle).toFloat() * radius
                            val rz = Math.sin(angle).toFloat() * radius
                            val pt = Vector3D(targetPos.x + rx, targetPos.y, targetPos.z + rz)
                            val proj = camera.project(pt, w, h)
                            if (proj != null) {
                                ringProjPoints.add(Offset(proj.x, proj.y))
                            }
                        }
                        // Draw lines between adjacent points of the circle
                        for (i in ringProjPoints.indices) {
                            val p1 = ringProjPoints[i]
                            val p2 = ringProjPoints[(i + 1) % ringProjPoints.size]
                            drawLine(
                                color = CyberCyan.copy(alpha = alpha * 0.5f),
                                start = p1,
                                end = p2,
                                strokeWidth = 1.5f
                            )
                        }
                    }

                    // Draw floating, spinning octahedron diamond in the center at eye level (y + 1.2f)
                    val scaleFactor = (350f / pBottom.depth).coerceIn(5f, 150f)
                    val rad = scaleFactor * 0.35f
                    val beaconY = pBottom.y - (1.2f / pBottom.depth * 350f) // Project height of 1.2 meters to screen pixels
                    
                    val bVertices = arrayOf(
                        Vector3D(0f, rad, 0f),
                        Vector3D(-rad, 0f, -rad),
                        Vector3D(rad, 0f, -rad),
                        Vector3D(rad, 0f, rad),
                        Vector3D(-rad, 0f, rad),
                        Vector3D(0f, -rad, 0f)
                    )
                    
                    val bAngle = time * 2.5f
                    val cosA = cos(bAngle)
                    val sinA = sin(bAngle)
                    val rotatedB = bVertices.map { v ->
                        val rx = v.x * cosA - v.z * sinA
                        val rz = v.x * sinA + v.z * cosA
                        Offset(pBottom.x + rx, beaconY + v.y)
                    }

                    val edgesB = arrayOf(
                        Pair(0, 1), Pair(0, 2), Pair(0, 3), Pair(0, 4),
                        Pair(1, 2), Pair(2, 3), Pair(3, 4), Pair(4, 1),
                        Pair(5, 1), Pair(5, 2), Pair(5, 3), Pair(5, 4)
                    )
                    
                    edgesB.forEach { edge ->
                        val ep1 = rotatedB[edge.first]
                        val ep2 = rotatedB[edge.second]
                        drawLine(
                            color = CyberCyan.copy(alpha = alpha * 0.9f),
                            start = ep1,
                            end = ep2,
                            strokeWidth = 2f
                        )
                    }
                }
            }

            // 3.5 Draw Minimal Vector-Style HUD Overlay (Willpower & Objective Trackers)

            // Chromatic aberration drawing helpers
            val drawHUDLine = { color: Color, start: Offset, end: Offset, strokeWidth: Float, pathEffect: PathEffect? ->
                val sx = start.x + totalJitterX
                val sy = start.y + totalJitterY
                val ex = end.x + totalJitterX
                val ey = end.y + totalJitterY
                
                if (aberrationOffset > 0.15f) {
                    // Split Red layer
                    drawLine(
                        color = CyberRed.copy(alpha = color.alpha * 0.55f),
                        start = Offset(sx - aberrationOffset, sy),
                        end = Offset(ex - aberrationOffset, ey),
                        strokeWidth = strokeWidth,
                        pathEffect = pathEffect
                    )
                    // Split Cyan layer
                    drawLine(
                        color = CyberCyan.copy(alpha = color.alpha * 0.55f),
                        start = Offset(sx + aberrationOffset, sy),
                        end = Offset(ex + aberrationOffset, ey),
                        strokeWidth = strokeWidth,
                        pathEffect = pathEffect
                    )
                }
                // Central Primary layer
                drawLine(
                    color = color,
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = strokeWidth,
                    pathEffect = pathEffect
                )
            }

            val drawHUDCircle = { color: Color, radius: Float, center: Offset, style: Stroke ->
                val cx = center.x + totalJitterX
                val cy = center.y + totalJitterY
                
                if (aberrationOffset > 0.15f) {
                    drawCircle(
                        color = CyberRed.copy(alpha = color.alpha * 0.55f),
                        radius = radius,
                        center = Offset(cx - aberrationOffset, cy),
                        style = style
                    )
                    drawCircle(
                        color = CyberCyan.copy(alpha = color.alpha * 0.55f),
                        radius = radius,
                        center = Offset(cx + aberrationOffset, cy),
                        style = style
                    )
                }
                drawCircle(
                    color = color,
                    radius = radius,
                    center = Offset(cx, cy),
                    style = style
                )
            }

            val drawHUDArc = { color: Color, startAngle: Float, sweepAngle: Float, useCenter: Boolean, topLeft: Offset, size: androidx.compose.ui.geometry.Size, style: Stroke ->
                val tx = topLeft.x + totalJitterX
                val ty = topLeft.y + totalJitterY
                
                if (aberrationOffset > 0.15f) {
                    drawArc(
                        color = CyberRed.copy(alpha = color.alpha * 0.55f),
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = useCenter,
                        topLeft = Offset(tx - aberrationOffset, ty),
                        size = size,
                        style = style
                    )
                    drawArc(
                        color = CyberCyan.copy(alpha = color.alpha * 0.55f),
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = useCenter,
                        topLeft = Offset(tx + aberrationOffset, ty),
                        size = size,
                        style = style
                    )
                }
                drawArc(
                    color = color,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = useCenter,
                    topLeft = Offset(tx, ty),
                    size = size,
                    style = style
                )
            }

            val nativeCanvas = drawContext.canvas.nativeCanvas
            val drawHUDText = { text: String, x: Float, y: Float, paint: android.graphics.Paint ->
                val tx = x + totalJitterX
                val ty = y + totalJitterY
                
                if (aberrationOffset > 0.15f) {
                    val redPaint = android.graphics.Paint(paint).apply {
                        color = android.graphics.Color.argb(
                            (paint.alpha * 0.55f).toInt(),
                            255, 0, 85
                        )
                    }
                    val cyanPaint = android.graphics.Paint(paint).apply {
                        color = android.graphics.Color.argb(
                            (paint.alpha * 0.55f).toInt(),
                            0, 255, 255
                        )
                    }
                    nativeCanvas.drawText(text, tx - aberrationOffset, ty, redPaint)
                    nativeCanvas.drawText(text, tx + aberrationOffset, ty, cyanPaint)
                }
                nativeCanvas.drawText(text, tx, ty, paint)
            }

            // A. Willpower Coupling Ring (Bottom-Left)
            val wpRadius = 40f
            val wpCenterX = 70f
            val wpCenterY = h - 75f
            
            // Draw background wireframe ring
            drawHUDCircle(
                if (engine.willpower < 30) CyberRed.copy(alpha = 0.2f) else CyberGreen.copy(alpha = 0.2f),
                wpRadius,
                Offset(wpCenterX, wpCenterY),
                Stroke(
                    width = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                )
            )
            
            // Draw willpower arc segment
            drawHUDArc(
                if (engine.willpower < 30) CyberRed else CyberGreen,
                -90f,
                (engine.willpower / 100f) * 360f,
                false,
                Offset(wpCenterX - wpRadius, wpCenterY - wpRadius),
                androidx.compose.ui.geometry.Size(wpRadius * 2, wpRadius * 2),
                Stroke(width = 4f)
            )

            // Draw ticks for tactical wireframe gauge
            for (angle in 0..360 step 45) {
                val rad = Math.toRadians(angle.toDouble())
                val cosVal = Math.cos(rad).toFloat()
                val sinVal = Math.sin(rad).toFloat()
                drawHUDLine(
                    (if (engine.willpower < 30) CyberRed else CyberGreen).copy(alpha = 0.5f),
                    Offset(wpCenterX + cosVal * (wpRadius - 6f), wpCenterY + sinVal * (wpRadius - 6f)),
                    Offset(wpCenterX + cosVal * (wpRadius + 4f), wpCenterY + sinVal * (wpRadius + 4f)),
                    1.5f,
                    null
                )
            }

            // Draw Willpower text values inside the ring
            val activeWpTextPaint = if (engine.willpower < 30) wpTextPaintRed else wpTextPaintGreen
            val activeLabelPaint = if (engine.willpower < 30) labelPaintRed else labelPaintGreen
            
            drawHUDText("${engine.willpower}%", wpCenterX, wpCenterY + 6f, activeWpTextPaint)
            drawHUDText("WILLPOWER", wpCenterX, wpCenterY - wpRadius - 10f, activeLabelPaint)

            // A.2 Stealth Detection Ring (Bottom-Right)
            val stRadius = 40f
            val stCenterX = w - 70f
            val stCenterY = h - 75f
            val stProgress = engine.stealthDetectionMeter
            
            // Draw background wireframe ring for stealth detection
            drawHUDCircle(
                if (stProgress > 75f) CyberRed.copy(alpha = 0.2f) else CyberCyan.copy(alpha = 0.2f),
                stRadius,
                Offset(stCenterX, stCenterY),
                Stroke(
                    width = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                )
            )
            
            // Draw stealth detection arc segment
            drawHUDArc(
                if (stProgress > 75f) CyberRed else CyberCyan,
                -90f,
                (stProgress / 100f) * 360f,
                false,
                Offset(stCenterX - stRadius, stCenterY - stRadius),
                androidx.compose.ui.geometry.Size(stRadius * 2, stRadius * 2),
                Stroke(width = 4f)
            )

            // Draw ticks for tactical wireframe gauge
            for (angle in 0..360 step 45) {
                val rad = Math.toRadians(angle.toDouble())
                val cosVal = Math.cos(rad).toFloat()
                val sinVal = Math.sin(rad).toFloat()
                drawHUDLine(
                    (if (stProgress > 75f) CyberRed else CyberCyan).copy(alpha = 0.5f),
                    Offset(stCenterX + cosVal * (stRadius - 6f), stCenterY + sinVal * (stRadius - 6f)),
                    Offset(stCenterX + cosVal * (stRadius + 4f), stCenterY + sinVal * (stRadius + 4f)),
                    1.5f,
                    null
                )
            }

            // Draw Stealth text values inside the ring
            val activeStTextPaint = if (stProgress > 75f) stTextPaintRed else stTextPaintCyan
            val activeStLabelPaint = if (stProgress > 75f) labelPaintRed else labelPaintCyan
            
            drawHUDText("${stProgress.toInt()}%", stCenterX, stCenterY + 6f, activeStTextPaint)
            drawHUDText("DETECTION", stCenterX, stCenterY - stRadius - 10f, activeStLabelPaint)

            // B. 3D-Projected Objective Marker tracking
            val activeObj = if (engine.activeObjectiveIndex < engine.objectives.size) {
                engine.objectives[engine.activeObjectiveIndex]
            } else null

            if (activeObj != null && activeObj.floorIndex == engine.currentFloorIndex) {
                val pProj = camera.project(activeObj.targetPosition, w, h)
                if (pProj != null) {
                    val px = pProj.x
                    val py = pProj.y
                    
                    // Calculate 3D euclidean distance to target
                    val dx = camera.x - activeObj.targetPosition.x
                    val dy = camera.y - activeObj.targetPosition.y
                    val dz = camera.z - activeObj.targetPosition.z
                    val dist3d = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)

                    // Draw wireframe brackets around the objective
                    val bracketSize = 16f
                    drawHUDLine(CyberCyan, Offset(px - bracketSize, py), Offset(px, py - bracketSize), 2f, null)
                    drawHUDLine(CyberCyan, Offset(px, py - bracketSize), Offset(px + bracketSize, py), 2f, null)
                    drawHUDLine(CyberCyan, Offset(px + bracketSize, py), Offset(px, py + bracketSize), 2f, null)
                    drawHUDLine(CyberCyan, Offset(px, py + bracketSize), Offset(px - bracketSize, py), 2f, null)
                    
                    // Outer bracket extensions
                    drawHUDLine(CyberCyan, Offset(px - bracketSize - 6f, py), Offset(px - bracketSize, py), 1.5f, null)
                    drawHUDLine(CyberCyan, Offset(px + bracketSize, py), Offset(px + bracketSize + 6f, py), 1.5f, null)
                    
                    drawHUDText("▶ ${activeObj.title}", px + bracketSize + 10f, py + 5f, objNamePaint)
                    drawHUDText("RANGE: ${dist3d.toInt()}m", px + bracketSize + 10f, py + 24f, objDistPaint)
                }
            }

            // C. Aesthetic Vector Corner Brackets to frame the hud (low memory overhead, drawn using simple offsets)
            val padding = 24f
            val len = 30f
            // Top-Left
            drawHUDLine(CyberGreen.copy(alpha = 0.4f), Offset(padding, padding), Offset(padding + len, padding), 1.5f, null)
            drawHUDLine(CyberGreen.copy(alpha = 0.4f), Offset(padding, padding), Offset(padding, padding + len), 1.5f, null)
            // Top-Right
            drawHUDLine(CyberGreen.copy(alpha = 0.4f), Offset(w - padding, padding), Offset(w - padding - len, padding), 1.5f, null)
            drawHUDLine(CyberGreen.copy(alpha = 0.4f), Offset(w - padding, padding), Offset(w - padding, padding + len), 1.5f, null)
            // Bottom-Right
            drawHUDLine(CyberGreen.copy(alpha = 0.4f), Offset(w - padding, h - padding), Offset(w - padding - len, h - padding), 1.5f, null)
            drawHUDLine(CyberGreen.copy(alpha = 0.4f), Offset(w - padding, h - padding), Offset(w - padding, h - padding - len), 1.5f, null)

            // 4. Draw active sweeping line radar overlay and pulsing concentric scan wave
            if (isScanning) {
                val scanY = scanRadiusProgress * h
                
                // Trailing sweep glow
                val trailHeight = (h * 0.25f).coerceAtLeast(60f)
                val gradBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        CyberGreen.copy(alpha = 0.12f),
                        CyberCyan.copy(alpha = 0.35f)
                    ),
                    startY = (scanY - trailHeight).coerceAtLeast(0f),
                    endY = scanY
                )
                drawRect(
                    brush = gradBrush,
                    topLeft = Offset(0f, (scanY - trailHeight).coerceAtLeast(0f)),
                    size = androidx.compose.ui.geometry.Size(w, trailHeight.coerceAtMost(scanY))
                )

                // Sweeping neon beam line with oscillating nanobot pulse wave
                val beamPath = androidx.compose.ui.graphics.Path()
                beamPath.moveTo(0f, scanY)
                val segs = 60
                val dx = w / segs
                for (s in 0..segs) {
                    val px = s * dx
                    val wave = kotlin.math.sin(px * 0.10f + time * 35f) * 12f * (1f - kotlin.math.abs(px - w / 2f) / (w / 2f))
                    beamPath.lineTo(px, scanY + wave)
                }
                drawPath(path = beamPath, color = CyberGreen, style = Stroke(width = 3.5f))
                drawPath(path = beamPath, color = Color.White.copy(alpha = 0.8f), style = Stroke(width = 1.5f))

                // Pulsing circular radar wave expander
                val maxR = kotlin.math.sqrt(w * w + h * h) * 0.5f
                drawHUDCircle(
                    CyberGreen.copy(alpha = 0.6f * (1f - scanRadiusProgress)),
                    maxR * scanRadiusProgress,
                    Offset(w / 2f, h / 2f),
                    Stroke(
                        width = 6f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), (time * 50f) % 28f)
                    )
                )

                // Temporary Wireframe Overlay for Nearby Nanobot Clusters with Spatial Coordinate Indicators
                val scanMaxRange = 30f
                level.entities.forEach { entity ->
                    if (!entity.active) return@forEach

                    val dx = camera.x - entity.position.x
                    val dy = camera.y - entity.position.y
                    val dz = camera.z - entity.position.z
                    val dist3d = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)

                    if (dist3d <= scanMaxRange) {
                        val pProj = camera.project(entity.position, w, h)
                        if (pProj != null && pProj.depth > 0) {
                            val px = pProj.x
                            val py = pProj.y

                            if (px >= -80f && px <= w + 80f && py >= -80f && py <= h + 80f) {
                                val clusterAlpha = (1f - scanRadiusProgress * 0.35f).coerceIn(0.45f, 1f)

                                // 1. Scan Ray Vector from beam/center to nanobot cluster
                                drawLine(
                                    color = CyberGreen.copy(alpha = clusterAlpha * 0.45f),
                                    start = Offset(w / 2f, scanY),
                                    end = Offset(px, py),
                                    strokeWidth = 1.2f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), (time * 40f) % 14f)
                                )

                                // 2. Tactical Wireframe Hexagonal Reticle around Nanobot Cluster
                                val reticleRadius = (22f + 5f * kotlin.math.sin(time * 14f + entity.position.x)).coerceAtLeast(14f)
                                val polySides = 6
                                val polyPath = androidx.compose.ui.graphics.Path()
                                val rotAngle = time * 3.2f + entity.position.z
                                for (i in 0 until polySides) {
                                    val ang = rotAngle + (i * 2.0 * Math.PI / polySides)
                                    val rx = px + reticleRadius * kotlin.math.cos(ang).toFloat()
                                    val ry = py + reticleRadius * kotlin.math.sin(ang).toFloat()
                                    if (i == 0) polyPath.moveTo(rx, ry) else polyPath.lineTo(rx, ry)
                                }
                                polyPath.close()
                                drawPath(
                                    path = polyPath,
                                    color = CyberMagenta.copy(alpha = clusterAlpha * 0.9f),
                                    style = Stroke(width = 1.8f)
                                )

                                // Inner reticle crosshair
                                drawLine(
                                    color = CyberCyan.copy(alpha = clusterAlpha),
                                    start = Offset(px - reticleRadius * 0.5f, py),
                                    end = Offset(px + reticleRadius * 0.5f, py),
                                    strokeWidth = 1.5f
                                )
                                drawLine(
                                    color = CyberCyan.copy(alpha = clusterAlpha),
                                    start = Offset(px, py - reticleRadius * 0.5f),
                                    end = Offset(px, py + reticleRadius * 0.5f),
                                    strokeWidth = 1.5f
                                )

                                // 3. Leader Line & Floating Spatial Coordinate Tag Box
                                val boxX = px + reticleRadius + 14f
                                val boxY = py - 22f

                                drawLine(
                                    color = CyberGreen.copy(alpha = clusterAlpha * 0.85f),
                                    start = Offset(px + reticleRadius, py),
                                    end = Offset(boxX, boxY + 12f),
                                    strokeWidth = 1.5f
                                )
                                drawLine(
                                    color = CyberGreen.copy(alpha = clusterAlpha * 0.85f),
                                    start = Offset(boxX, boxY + 12f),
                                    end = Offset(boxX + 175f, boxY + 12f),
                                    strokeWidth = 1.5f
                                )

                                // Wireframe background tag box
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.72f * clusterAlpha),
                                    topLeft = Offset(boxX, boxY - 14f),
                                    size = androidx.compose.ui.geometry.Size(180f, 42f)
                                )
                                drawRect(
                                    color = CyberGreen.copy(alpha = 0.55f * clusterAlpha),
                                    topLeft = Offset(boxX, boxY - 14f),
                                    size = androidx.compose.ui.geometry.Size(180f, 42f),
                                    style = Stroke(width = 1f)
                                )

                                // Spatial Coordinate Text Lines
                                val clusterTag = entity.type.name
                                val coordStr = "LOC: X:%+.1f Y:%+.1f Z:%+.1f".format(entity.position.x, entity.position.y, entity.position.z)
                                val distStr = "DST: %.1fm | FREQ: %dMHz".format(dist3d, (140.0 + scanRadiusProgress * 28.5).toInt())

                                drawContext.canvas.nativeCanvas.drawText("⚡ CLUSTER: $clusterTag", boxX + 6f, boxY - 2f, scanCoordPaint)
                                drawContext.canvas.nativeCanvas.drawText(coordStr, boxX + 6f, boxY + 11f, scanCoordSubPaint)
                                drawContext.canvas.nativeCanvas.drawText(distStr, boxX + 6f, boxY + 23f, scanCoordSubPaint)
                            }
                        }
                    }
                }
            }

            // 5. Draw native speed lines near screen edges when velocity is high
            val speedFactor = engine.movementVelocity
            if (speedFactor > 0.1f) {
                val numSpeedLines = (speedFactor * 12).toInt().coerceIn(1, 15)
                for (i in 0 until numSpeedLines) {
                    val lineId = i
                    val speedSeed = time * (15f + lineId * 3f)
                    val lineLen = 40f + (lineId % 3) * 60f + (kotlin.math.sin(speedSeed) * 20f)
                    val yPos = (kotlin.math.abs(kotlin.math.sin(lineId * 54.32f + time * 2f)) * h)
                    
                    // Left edge
                    drawLine(
                        color = CyberCyan.copy(alpha = speedFactor * 0.45f),
                        start = Offset(0f, yPos),
                        end = Offset(lineLen, yPos),
                        strokeWidth = 2f
                    )
                    
                    // Right edge
                    drawLine(
                        color = CyberCyan.copy(alpha = speedFactor * 0.45f),
                        start = Offset(w, yPos),
                        end = Offset(w - lineLen, yPos),
                        strokeWidth = 2f
                    )
                }
            }
        }
        } // Close Box of native 3D viewport
        } // Close else branch of isHtml5TacticalEnabled

        // Overlay Crosshair (Only in 3D native view)
        if (!isHtml5TacticalEnabled) {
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
                        // Split Red layer
                        drawLine(
                            color = CyberRed.copy(alpha = 0.35f),
                            start = Offset(cx - halfW - aberrationOffset, cy),
                            end = Offset(cx + halfW - aberrationOffset, cy),
                            strokeWidth = 1.5f
                        )
                        drawLine(
                            color = CyberRed.copy(alpha = 0.35f),
                            start = Offset(cx - aberrationOffset, cy - halfH),
                            end = Offset(cx - aberrationOffset, cy + halfH),
                            strokeWidth = 1.5f
                        )
                        // Split Cyan layer
                        drawLine(
                            color = CyberCyan.copy(alpha = 0.35f),
                            start = Offset(cx - halfW + aberrationOffset, cy),
                            end = Offset(cx + halfW + aberrationOffset, cy),
                            strokeWidth = 1.5f
                        )
                        drawLine(
                            color = CyberCyan.copy(alpha = 0.35f),
                            start = Offset(cx + aberrationOffset, cy - halfH),
                            end = Offset(cx + aberrationOffset, cy + halfH),
                            strokeWidth = 1.5f
                        )
                    }
                    
                    // Primary layer
                    drawLine(
                        color = CyberGreen.copy(alpha = 0.7f),
                        start = Offset(cx - halfW, cy),
                        end = Offset(cx + halfW, cy),
                        strokeWidth = 1.5f
                    )
                    drawLine(
                        color = CyberGreen.copy(alpha = 0.7f),
                        start = Offset(cx, cy - halfH),
                        end = Offset(cx, cy + halfH),
                        strokeWidth = 1.5f
                    )
                }
            }
        }

        // Immersive HUD View Mode Toggle Buttons Overlay (Top Right)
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

        // Hybrid Renderer Telemetry Inspector Overlay (When OpenWorld mode is active)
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
                        text = "RAYCAST DDA: ${telem.activeRaycastScans} SCANS  |  HIT: ${String.format("%.1f", telem.lastHitDistance)}m",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.5.sp,
                        color = Color.White
                    )
                    Text(
                        text = "LINES: ${telem.totalWorldLines} WORLD / ${telem.renderedLinesCount} RENDERED (${String.format("%.1f", telem.cullingEfficiencyPct)}% CULLED)",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.5.sp,
                        color = CyberGreen
                    )
                    Text(
                        text = "FRAME BUILD LATENCY: ${String.format("%.2f", telem.frameBuildTimeMs)}ms",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.5.sp,
                        color = CyberAmber
                    )
                }
            }
        }

        // 5. Tactical Objective HUD Overlay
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

        // 6. Objective Completion Success Overlay Alert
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

        // 7. Persistent Vector-Style heads-up display (Top-Left)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 16.dp, start = 16.dp)
                .width(190.dp)
                .background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                .border(1.dp, CyberCyan.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .padding(8.dp)
                .testTag("persistent_vector_hud")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Header with glowing tech bracket line
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(CyberCyan, RoundedCornerShape(50))
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "NEURAL HUD v1.02",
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
                        Text(
                            text = "WILLPOWER COUPLING",
                            color = Color.LightGray,
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${engine.willpower}%",
                            color = if (engine.willpower < 30) CyberRed else CyberGreen,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    // Segmented horizontal block gauge (10 blocks)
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
                    if (engine.willpower < 30) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "⚠️ WARNING: COUPLING CRITICAL",
                            color = CyberRed,
                            fontSize = 7.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // 2. ACTIVE STEALTH STATUS
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "STEALTH SCAN DETECTOR",
                            color = Color.LightGray,
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${engine.stealthDetectionMeter.toInt()}%",
                            color = if (engine.isDetected) CyberRed else (if (engine.stealthDetectionMeter > 0f) CyberAmber else CyberCyan),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    // Segmented horizontal block gauge for stealth meter (10 blocks)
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
                    Spacer(modifier = Modifier.height(2.dp))
                    val stealthStatusText = when {
                        engine.isDetected -> "⚡ COMPROMISED - ACTIVE ALERT!"
                        engine.stealthDetectionMeter > 0f -> "🛰️ DETECTING - HIDDEN"
                        else -> "🛡️ STEALTH OPERATIONAL"
                    }
                    val stealthStatusColor = when {
                        engine.isDetected -> CyberRed
                        engine.stealthDetectionMeter > 0f -> CyberAmber
                        else -> CyberGreen
                    }
                    Text(
                        text = stealthStatusText,
                        color = stealthStatusColor,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 8. Tactical Radar Map (Top-Right, offset to sit below View Toggle)
        TacticalRadarMap(
            engine = engine,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 135.dp, end = 16.dp)
        )

        // 8.5 Dynamic Text-Scrolling HUD Terminal (Bottom-Left)
        ScrollingTerminalHUD(
            engine = engine,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 16.dp, start = 16.dp)
        )

        // 9. Stealth Cloak / Invisibility active fullscreen/border overlay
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

@Composable
fun StealthControlPanel(
    engine: GameEngine,
    willpowerUiState: WillpowerUiState? = null,
    onScan: () -> Unit
) {
    val willpowerPct = (willpowerUiState?.willpower ?: engine.willpower.toFloat()) / 100f
    val isHidingInShadows = willpowerUiState?.isHidingInShadows ?: (!engine.isDetected && !engine.isInDroneDetectionZone())

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CyberGreen.copy(alpha = 0.3f))
            .background(Color.Black)
            .padding(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Column: Proximity / Alert indicators
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.RemoveRedEye,
                        contentDescription = "Detection Indicator",
                        tint = if (engine.isDetected) CyberRed else CyberGreen,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (engine.isDetected) "ALERT: ${engine.detectedByDroneName}" else "STEALTH_SECURE",
                        color = if (engine.isDetected) CyberRed else CyberGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                LinearProgressIndicator(
                    progress = { engine.alertProgress / 100f },
                    color = if (engine.alertProgress > 50f) CyberRed else CyberAmber,
                    trackColor = Color.DarkGray,
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(4.dp)
                        .border(0.5.dp, CyberGreen.copy(alpha = 0.3f))
                )
            }

            // Center Column: Willpower Stat Gauge & Shadow Stealth Status
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .padding(horizontal = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "WILLPOWER",
                        color = if (willpowerPct < 0.25f) CyberRed else CyberCyan,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${(willpowerPct * 100).toInt()}%",
                        color = if (willpowerPct < 0.25f) CyberRed else CyberCyan,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                LinearProgressIndicator(
                    progress = { willpowerPct.coerceIn(0f, 1f) },
                    color = if (willpowerPct < 0.25f) CyberRed else CyberCyan,
                    trackColor = Color.DarkGray,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .border(0.5.dp, CyberCyan.copy(alpha = 0.3f))
                )
                if (isHidingInShadows) {
                    Text(
                        text = "⚡ SHADOW COVER: REGENERATING",
                        color = CyberGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Right Column: Scanner action button
            Button(
                onClick = onScan,
                colors = ButtonDefaults.buttonColors(containerColor = CyberGreen),
                shape = RoundedCornerShape(2.dp),
                modifier = Modifier
                    .height(28.dp)
                    .testTag("scanner_sweep_button"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Icon(Icons.Default.Wifi, contentDescription = "Scan", tint = Color.Black, modifier = Modifier.size(11.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    "SCAN",
                    color = Color.Black,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Status log text from WillpowerViewModel if present
        if (willpowerUiState != null && willpowerUiState.statusMessage.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "> ${willpowerUiState.statusMessage}",
                color = if (willpowerUiState.willpower < 20f) CyberRed else CyberGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.5.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun TacticalTelemetryHUD(engine: GameEngine) {
    // Elegant Retro vector diagnostics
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
            .border(1.dp, CyberGreen.copy(alpha = 0.3f))
            .background(Color.Black)
            .padding(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SEC-LEVEL: FLOOR 0${engine.currentFloorIndex}",
                color = CyberGreen,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
            Text(
                text = "VECTOR ENGINE: ACTIVE (60FPS)",
                color = CyberGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "WILLPOWER COUPLING: ${engine.willpower}%",
                color = if (engine.willpower < 30) CyberRed else CyberGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp
            )
            Text(
                text = "MEM_ALLOC: ${engine.currentMemory} MB / DRAW_ENT: ${engine.activeEntityCount}",
                color = CyberCyan,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp
            )
        }

        Spacer(modifier = Modifier.height(1.dp))
        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            val isZone = engine.isInDroneDetectionZone()
            val recText = when {
                isZone -> "COGNITIVE BLOCK: SCANNER DETECTION ZONE"
                engine.isRecoveryActive -> "NEURAL RECOVERY COUPLING: ACTIVE"
                engine.recoverySecondsLeft > 0.05f -> "CHARGING RECOVERY: ${"%.1f".format(engine.recoverySecondsLeft)}s / 5.0s"
                else -> "WILLPOWER RECOVERY SYSTEM: IDLE"
            }
            val recColor = when {
                isZone -> CyberRed
                engine.isRecoveryActive -> CyberGreen
                engine.recoverySecondsLeft > 0.05f -> CyberAmber
                else -> CyberCyan
            }
            Text(
                text = recText,
                color = recColor,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(1.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val coverPct = (engine.stealthCoverFactor * 100).toInt()
            val stText = if (engine.isStealthFieldActive) {
                "STEALTH FIELD: COVER ENGAGED ($coverPct%) | SIGHT ENVELOPE: ${"%.1f".format(engine.effectiveDetectionRadius)}m"
            } else {
                "STEALTH FIELD: OPEN AREA | SIGHT ENVELOPE: 12.0m"
            }
            val stColor = if (engine.isStealthFieldActive) CyberGreen else CyberCyan.copy(alpha = 0.7f)
            Text(
                text = stText,
                color = stColor,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                fontWeight = if (engine.isStealthFieldActive) FontWeight.Bold else FontWeight.Normal
            )
        }

        Spacer(modifier = Modifier.height(1.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val svdagNodes = engine.spatialTelemetry.svdagNodeCount
            val svdagCompress = engine.spatialTelemetry.svdagCompressionPct
            val svdagLines = engine.spatialTelemetry.svdagExtractedLinesCount
            val svdagExp = engine.spatialTelemetry.svdagLodExpansionsCount
            Text(
                text = "SVDAG OPENWORLD: $svdagNodes NODES (${"%.1f".format(svdagCompress)}% DAG COMPRESS)",
                color = CyberCyan,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "LOD DRAW: $svdagLines L (EXP: $svdagExp)",
                color = CyberCyan.copy(alpha = 0.85f),
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp
            )
        }

        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "HIVEMIND NEURAL INSANITY: $pct%",
                color = if (pct > 50) CyberRed else if (pct > 20) CyberAmber else CyberGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (pct > 60) "[CRITICAL COGNITIVE RIFT]" else if (pct > 25) "[COGNITIVE CORRUPTION]" else "[STABLE ENCRYPTED]",
                color = if (pct > 50) CyberRed else if (pct > 20) CyberAmber else CyberGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { glitchIntensity },
            color = if (pct > 50) CyberRed else if (pct > 20) CyberAmber else CyberGreen,
            trackColor = Color.DarkGray,
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .border(0.5.dp, CyberGreen.copy(alpha = 0.2f))
        )

        // Action unlocked notifications
        if (engine.terminalUnlockedMessage.isNotEmpty()) {
            LaunchedEffect(engine.terminalUnlockedMessage) {
                delay(3000)
                engine.terminalUnlockedMessage = ""
            }
            Text(
                text = ">> ${engine.terminalUnlockedMessage}",
                color = CyberAmber,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
fun VirtualController(engine: GameEngine) {
    // Joystick Drag-based inputs for mobile touch controls
    var joyX by remember { mutableStateOf(0f) }
    var joyY by remember { mutableStateOf(0f) }
    val joyRadius = 35.dp

    var cameraJoyX by remember { mutableStateOf(0f) }
    var cameraJoyY by remember { mutableStateOf(0f) }

    val interactiveTarget = engine.getTargetEntityInRange()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Left Movement Touch Stick
        Box(
            modifier = Modifier
                .size(80.dp)
                .border(1.dp, CyberGreen.copy(alpha = 0.5f), RoundedCornerShape(40.dp))
                .background(Color.Black.copy(alpha = 0.4f))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            joyX = 0f
                            joyY = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            joyX = (joyX + dragAmount.x).coerceIn(-100f, 100f)
                            joyY = (joyY + dragAmount.y).coerceIn(-100f, 100f)
                            
                            // Send motion to engine relative to camera yaw
                            val forwardVal = -joyY / 100f
                            val strafeVal = joyX / 100f
                            engine.movePlayer(forwardVal, strafeVal)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .offset(x = (joyX * 0.28f).dp, y = (joyY * 0.28f).dp)
                    .size(26.dp)
                    .background(CyberGreen, RoundedCornerShape(13.dp))
            )
        }

        // 2. Action Interface (REBOOT/ELEVATOR node trigger)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            if (interactiveTarget != null) {
                Button(
                    onClick = {
                        if (interactiveTarget.type == EntityType.TERMINAL) {
                            engine.activeTerminal = interactiveTarget
                            engine.triggerMenuHaptic(1.0f) // Terminal link established haptic
                            AudioSynth.playSound(SoundType.SCANNER)
                        } else if (interactiveTarget.type == EntityType.ELEVATOR) {
                            engine.triggerMenuHaptic(1.2f) // Lift override haptic
                            engine.tryActivateElevator()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (interactiveTarget.type == EntityType.TERMINAL) CyberAmber else CyberCyan
                    ),
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("action_override_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = if (interactiveTarget.type == EntityType.TERMINAL) "REBOOT NODE" else "USE LIFT",
                        color = Color.Black,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "[RANGE COUPLING STABLE]",
                    color = CyberGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp
                )
            } else {
                Box(
                    modifier = Modifier
                        .height(32.dp)
                        .width(100.dp)
                        .border(1.dp, Color.DarkGray, RoundedCornerShape(2.dp))
                        .background(Color.Black.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "SCANNING RANGE",
                        color = Color.DarkGray,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(4.dp))

            // Action Ability Buttons Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Dedicated Stealth Dash Button
                Button(
                    onClick = {
                        engine.triggerDash()
                    },
                    enabled = engine.willpower >= 20 || engine.isDashing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (engine.isDashing) CyberCyan else CyberCyan.copy(alpha = 0.25f),
                        disabledContainerColor = CyberCyan.copy(alpha = 0.08f),
                        contentColor = if (engine.isDashing) Color.Black else CyberCyan,
                        disabledContentColor = Color.DarkGray
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (engine.isDashing) CyberCyan else CyberCyan.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .height(30.dp)
                        .width(90.dp)
                        .testTag("stealth_dash_button"),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = if (engine.isDashing) "CLOAKED" else "DASH [20WP]",
                        fontSize = 7.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Dedicated Willpower Surge Button
                Button(
                    onClick = {
                        engine.triggerWillpowerSurge()
                    },
                    enabled = engine.willpower >= 15 || engine.isSurgeActive,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (engine.isSurgeActive) CyberAmber else CyberAmber.copy(alpha = 0.25f),
                        disabledContainerColor = CyberAmber.copy(alpha = 0.08f),
                        contentColor = if (engine.isSurgeActive) Color.Black else CyberAmber,
                        disabledContentColor = Color.DarkGray
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (engine.isSurgeActive) CyberAmber else CyberAmber.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .height(30.dp)
                        .width(110.dp)
                        .testTag("willpower_surge_button"),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = if (engine.isSurgeActive) "PULSING..." else "WP SURGE [EMP]",
                        fontSize = 7.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 3. Right Camera Orientation Stick
        Box(
            modifier = Modifier
                .size(80.dp)
                .border(1.dp, CyberGreen.copy(alpha = 0.5f), RoundedCornerShape(40.dp))
                .background(Color.Black.copy(alpha = 0.4f))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            cameraJoyX = 0f
                            cameraJoyY = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            cameraJoyX = (cameraJoyX + dragAmount.x).coerceIn(-100f, 100f)
                            cameraJoyY = (cameraJoyY + dragAmount.y).coerceIn(-100f, 100f)
                            
                            // Rotate yaw/pitch in engine
                            engine.rotateCamera(dragAmount.x * 0.7f, -dragAmount.y * 0.7f)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .offset(x = (cameraJoyX * 0.28f).dp, y = (cameraJoyY * 0.28f).dp)
                    .size(26.dp)
                    .background(CyberCyan, RoundedCornerShape(13.dp))
            )
        }
    }
}

@Composable
fun TacticalRadarMap(engine: GameEngine, modifier: Modifier = Modifier) {
    // We can animate a sweep angle for the radar sweeping line
    var sweepAngle by remember { mutableStateOf(0f) }
    
    // Launch an effect to rotate the sweep line
    LaunchedEffect(Unit) {
        while (true) {
            sweepAngle = (sweepAngle + 2.5f) % 360f
            delay(16) // roughly 60 fps
        }
    }

    Box(
        modifier = modifier
            .width(115.dp)
            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .border(1.dp, CyberCyan.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
            .padding(4.dp)
            .testTag("radar_map")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header with green/cyan indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(3.dp)
                        .background(CyberCyan, RoundedCornerShape(50))
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "RADAR v2.4",
                    color = CyberCyan,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.1.sp
                )
                Spacer(modifier = Modifier.weight(1f))
                
                // Status indicator (SAFE / DANGER)
                val isDroneNearby = engine.isInDroneDetectionZone()
                val statusText = if (isDroneNearby) "HOSTILE" else "SECURE"
                val statusColor = if (isDroneNearby) CyberRed else CyberGreen
                
                Text(
                    text = statusText,
                    color = statusColor,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            HorizontalDivider(
                color = CyberCyan.copy(alpha = 0.15f),
                modifier = Modifier.fillMaxWidth()
            )

            // Radar Circular Canvas
            Box(
                modifier = Modifier
                    .size(75.dp)
                    .padding(1.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val width = size.width
                    val height = size.height
                    val centerX = width / 2f
                    val centerY = height / 2f
                    val radarRadius = width / 2f
                    
                    // 1. Draw grid background circles (vector wireframe)
                    // Outer Ring
                    drawCircle(
                        color = CyberCyan.copy(alpha = 0.3f),
                        radius = radarRadius,
                        center = Offset(centerX, centerY),
                        style = Stroke(width = 1.5f)
                    )
                    // Middle Ring
                    drawCircle(
                        color = CyberCyan.copy(alpha = 0.15f),
                        radius = radarRadius * 0.66f,
                        center = Offset(centerX, centerY),
                        style = Stroke(
                            width = 1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                        )
                    )
                    // Inner Ring
                    drawCircle(
                        color = CyberCyan.copy(alpha = 0.12f),
                        radius = radarRadius * 0.33f,
                        center = Offset(centerX, centerY),
                        style = Stroke(
                            width = 1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f), 0f)
                        )
                    )
                    
                    // 2. Draw crosshairs
                    drawLine(
                        color = CyberCyan.copy(alpha = 0.15f),
                        start = Offset(0f, centerY),
                        end = Offset(width, centerY),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = CyberCyan.copy(alpha = 0.15f),
                        start = Offset(centerX, 0f),
                        end = Offset(centerX, height),
                        strokeWidth = 1f
                    )
                    
                    // 3. Draw radar rotating sweep line
                    val sweepRad = Math.toRadians(sweepAngle.toDouble())
                    val sweepX = centerX + cos(sweepRad).toFloat() * radarRadius
                    val sweepY = centerY + sin(sweepRad).toFloat() * radarRadius
                    drawLine(
                        color = CyberCyan.copy(alpha = 0.25f),
                        start = Offset(centerX, centerY),
                        end = Offset(sweepX, sweepY),
                        strokeWidth = 1.5f
                    )
                    
                    // 4. Plot Level Entities (Drones, Elevator, Upgrades, Terminals)
                    val maxRange = 22f // match radar scanning radius
                    val currentFloorY = engine.level.floorHeights[engine.currentFloorIndex]
                    val Px = engine.camera.x
                    val Pz = engine.camera.z
                    
                    engine.level.entities.forEach { entity ->
                        if (!entity.active) return@forEach
                        
                        // Check if entity is on the same floor height (within 2.0f vertical tolerance)
                        val entityFloorY = entity.position.y
                        if (kotlin.math.abs(entityFloorY - currentFloorY) > 2.0f) return@forEach
                        
                        val dx = entity.position.x - Px
                        val dz = entity.position.z - Pz
                        
                        // Convert relative coordinates: North (+z) is UP, South (-z) is DOWN
                        // Cartesian: x is East (right), y/z is North (up)
                        val rx = dx / maxRange
                        val rz = dz / maxRange
                        val distSq = rx*rx + rz*rz
                        
                        if (distSq <= 1.0f) {
                            val dotX = centerX + rx * radarRadius
                            val dotY = centerY - rz * radarRadius // subtract because Canvas Y runs downwards
                            
                            when (entity.type) {
                                EntityType.DRONE -> {
                                    val isStunned = entity.stunTimer > 0f
                                    val droneColor = if (isStunned) CyberAmber else CyberRed

                                    // Highlight hostile drone danger range (safe navigation indicator)
                                    val droneRadiusPixels = (entity.range / maxRange) * radarRadius
                                    drawCircle(
                                        color = droneColor.copy(alpha = if (isStunned) 0.05f else 0.1f),
                                        radius = droneRadiusPixels,
                                        center = Offset(dotX, dotY)
                                    )
                                    drawCircle(
                                        color = droneColor.copy(alpha = if (isStunned) 0.25f else 0.4f),
                                        radius = droneRadiusPixels,
                                        center = Offset(dotX, dotY),
                                        style = Stroke(
                                            width = 1f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
                                        )
                                    )
                                    
                                    // Blinking red or amber dot for drone
                                    val pulseAlpha = 0.6f + 0.4f * sin(sweepAngle * 0.15f)
                                    drawCircle(
                                        color = droneColor.copy(alpha = pulseAlpha),
                                        radius = if (isStunned) 5f else 4f,
                                        center = Offset(dotX, dotY)
                                    )
                                }
                                EntityType.ELEVATOR -> {
                                    // Elevator is a secure safe zone! Highlight as bright green shield/square
                                    drawRect(
                                        color = CyberGreen.copy(alpha = 0.8f),
                                        topLeft = Offset(dotX - 5f, dotY - 5f),
                                        size = androidx.compose.ui.geometry.Size(10f, 10f)
                                    )
                                    // Faint green border zone of safety
                                    drawCircle(
                                        color = CyberGreen.copy(alpha = 0.15f),
                                        radius = 12f,
                                        center = Offset(dotX, dotY)
                                    )
                                }
                                EntityType.UPGRADE -> {
                                    // Willpower recovery nodes (Cyan diamonds)
                                    val path = androidx.compose.ui.graphics.Path().apply {
                                        moveTo(dotX, dotY - 5f)
                                        lineTo(dotX + 5f, dotY)
                                        lineTo(dotX, dotY + 5f)
                                        lineTo(dotX - 5f, dotY)
                                        close()
                                    }
                                    drawPath(
                                        path = path,
                                        color = CyberCyan
                                    )
                                }
                                EntityType.TERMINAL -> {
                                    // Objective terminal (Amber hollow square)
                                    drawRect(
                                        color = CyberAmber,
                                        topLeft = Offset(dotX - 4f, dotY - 4f),
                                        size = androidx.compose.ui.geometry.Size(8f, 8f),
                                        style = Stroke(width = 1.5f)
                                    )
                                }
                                else -> {
                                    // Draw generic gray/cyan dot
                                    drawCircle(
                                        color = Color.LightGray.copy(alpha = 0.8f),
                                        radius = 3f,
                                        center = Offset(dotX, dotY)
                                    )
                                }
                            }
                        }
                    }
                    
                    // 5. Draw Player at the center (Triangle pointing along player's yaw/heading)
                    val yawRad = engine.camera.yaw.toDouble()
                    // Forward direction vector in radar coordinate system (+x = East, +y = North):
                    // x_dir = sin(yaw), y_dir = cos(yaw)
                    val dirX = sin(yawRad).toFloat()
                    val dirY = cos(yawRad).toFloat()
                    
                    // Draw Player's Active Stealth Visibility Envelope / Sight Perimeter
                    val playerVisibilityRadiusPixels = (engine.effectiveDetectionRadius / maxRange) * radarRadius
                    val stealthColor = if (engine.isStealthFieldActive) CyberGreen else CyberCyan
                    drawCircle(
                        color = stealthColor.copy(alpha = if (engine.isStealthFieldActive) 0.15f else 0.08f),
                        radius = playerVisibilityRadiusPixels,
                        center = Offset(centerX, centerY)
                    )
                    drawCircle(
                        color = stealthColor.copy(alpha = if (engine.isStealthFieldActive) 0.7f else 0.35f),
                        radius = playerVisibilityRadiusPixels,
                        center = Offset(centerX, centerY),
                        style = Stroke(
                            width = if (engine.isStealthFieldActive) 1.5f else 1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), sweepAngle)
                        )
                    )
                    
                    // Draw player directional heading cone (30-degree field of view indicator)
                    val coneLength = 22f
                    val coneLeftRad = yawRad - Math.toRadians(15.0)
                    val coneRightRad = yawRad + Math.toRadians(15.0)
                    
                    val coneLeftX = centerX + sin(coneLeftRad).toFloat() * coneLength
                    val coneLeftY = centerY - cos(coneLeftRad).toFloat() * coneLength
                    val coneRightX = centerX + sin(coneRightRad).toFloat() * coneLength
                    val coneRightY = centerY - cos(coneRightRad).toFloat() * coneLength
                    
                    val conePath = androidx.compose.ui.graphics.Path().apply {
                        moveTo(centerX, centerY)
                        lineTo(coneLeftX, coneLeftY)
                        lineTo(coneRightX, coneRightY)
                        close()
                    }
                    drawPath(
                        path = conePath,
                        color = CyberGreen.copy(alpha = 0.15f)
                    )
                    
                    // Draw player indicator (Triangle)
                    val playerTrianglePath = androidx.compose.ui.graphics.Path().apply {
                        // Nose of the triangle (pointing forward)
                        moveTo(centerX + dirX * 6f, centerY - dirY * 6f)
                        // Left back corner
                        lineTo(centerX - dirY * 4f - dirX * 4f, centerY - dirX * 4f + dirY * 4f)
                        // Right back corner
                        lineTo(centerX + dirY * 4f - dirX * 4f, centerY + dirX * 4f + dirY * 4f)
                        close()
                    }
                    drawPath(
                        path = playerTrianglePath,
                        color = CyberGreen
                    )
                    
                    // Faint green player pulse ring
                    drawCircle(
                        color = CyberGreen.copy(alpha = 0.2f),
                        radius = 8f,
                        center = Offset(centerX, centerY),
                        style = Stroke(width = 1f)
                    )
                }
            }

            // Radar Legend / Info Footer (compact M3 styling)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(CyberRed, RoundedCornerShape(1.dp))
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(text = "DRN", color = Color.Gray, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(CyberGreen, RoundedCornerShape(1.dp))
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(text = "SAFE LIFT", color = Color.Gray, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(CyberCyan, RoundedCornerShape(50))
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(text = "NODE", color = Color.Gray, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

data class TerminalLogLine(val text: String, val color: Color)

@Composable
fun ScrollingTerminalHUD(engine: GameEngine, modifier: Modifier = Modifier) {
    val logLines = remember { mutableStateListOf<TerminalLogLine>() }
    
    var lastObjectiveIndex by remember { mutableIntStateOf(-1) }
    var lastWillpower by remember { mutableIntStateOf(-1) }
    var lastIsDetected by remember { mutableStateOf(false) }
    var lastUnlockedMsg by remember { mutableStateOf("") }
    
    var cursorVisible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            cursorVisible = !cursorVisible
        }
    }

    // Helper to format timestamps using System clock
    fun getTimestamp(): String {
        val sec = (SystemClock.uptimeMillis() / 1000) % 60
        val min = (SystemClock.uptimeMillis() / 60000) % 60
        return "%02d:%02d".format(min, sec)
    }

    fun addLog(text: String, color: Color) {
        val timestamp = getTimestamp()
        logLines.add(TerminalLogLine("[$timestamp] $text", color))
        if (logLines.size > 3) {
            logLines.removeAt(0)
        }
    }
    
    // Initialize with boot sequence
    LaunchedEffect(Unit) {
        delay(200)
        addLog("SYS: BOOTING COGNITIVE HUD...", CyberCyan)
        delay(600)
        addLog("SYS: NEURAL LINK ESTABLISHED", CyberCyan)
        delay(500)
        if (engine.activeObjectiveIndex < engine.objectives.size) {
            val obj = engine.objectives[engine.activeObjectiveIndex]
            addLog("OBJ: ${obj.title}", CyberAmber)
        }
    }
    
    // Reactive updates
    LaunchedEffect(engine.activeObjectiveIndex, engine.willpower, engine.isDetected, engine.terminalUnlockedMessage) {
        // 1. Objective change
        if (lastObjectiveIndex != engine.activeObjectiveIndex) {
            if (lastObjectiveIndex != -1 && engine.activeObjectiveIndex < engine.objectives.size) {
                val obj = engine.objectives[engine.activeObjectiveIndex]
                addLog("✓ PREVIOUS OBJECTIVE SECURED", CyberGreen)
                addLog("OBJ: ${obj.title}", CyberAmber)
            }
            lastObjectiveIndex = engine.activeObjectiveIndex
        }
        
        // 2. Willpower change
        if (kotlin.math.abs(lastWillpower - engine.willpower) >= 5 || lastWillpower == -1) {
            if (lastWillpower != -1) {
                val wp = engine.willpower
                val statusText = when {
                    wp < 30 -> "CRITICAL"
                    wp < 70 -> "DEGRADED"
                    else -> "STABLE"
                }
                val wpColor = when {
                    wp < 30 -> CyberRed
                    wp < 70 -> CyberAmber
                    else -> CyberGreen
                }
                addLog("WP-CORE: $wp% ($statusText)", wpColor)
            }
            lastWillpower = engine.willpower
        }
        
        // 3. Detection status
        if (lastIsDetected != engine.isDetected) {
            if (engine.isDetected) {
                addLog("⚠️ COMPROMISED: EYE IN THE SKY!", CyberRed)
            } else {
                addLog("🛡️ STEALTH OPERATIONAL: HIDDEN", CyberGreen)
            }
            lastIsDetected = engine.isDetected
        }
        
        // 4. Decoy/Access message
        if (engine.terminalUnlockedMessage.isNotEmpty() && lastUnlockedMsg != engine.terminalUnlockedMessage) {
            addLog("ACCESS: ${engine.terminalUnlockedMessage}", CyberAmber)
            lastUnlockedMsg = engine.terminalUnlockedMessage
        }
    }
    
    // Periodic heartbeat line (every 8 seconds)
    LaunchedEffect(Unit) {
        while (true) {
            delay(8000)
            val wp = engine.willpower.toInt()
            val st = engine.stealthDetectionMeter.toInt()
            if (wp < 30) {
                addLog("ALERT: WILLPOWER DRIFT DETECTED", CyberRed)
            } else if (st > 50) {
                addLog("SYS: DETECTING SCANNER ENERGY ($st%)", CyberAmber)
            } else {
                val pingMs = (20 + (SystemClock.uptimeMillis() % 15)).toInt()
                addLog("PING: SYNAPSE CONNECTION (${pingMs}ms)", CyberCyan.copy(alpha = 0.8f))
            }
        }
    }

    Box(
        modifier = modifier
            .width(170.dp)
            .height(80.dp)
            .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
            .border(1.dp, CyberCyan.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .padding(4.dp)
            .testTag("scrolling_terminal_hud")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "◆ COGNITIVE_NET_LOG",
                    color = CyberCyan,
                    fontSize = 6.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .size(3.dp)
                        .background(CyberCyan, RoundedCornerShape(50))
                )
            }
            
            HorizontalDivider(
                color = CyberCyan.copy(alpha = 0.2f),
                modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp)
            )
            
            // Log Lines area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                logLines.forEach { line ->
                    Text(
                        text = line.text,
                        color = line.color,
                        fontSize = 6.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
            
            HorizontalDivider(
                color = CyberCyan.copy(alpha = 0.2f),
                modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp)
            )
            
            // Footer/Input Simulation
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SYS@NEURAL_NET:~$ ",
                    color = Color.LightGray,
                    fontSize = 6.5.sp,
                    fontFamily = FontFamily.Monospace
                )
                if (cursorVisible) {
                    Box(
                        modifier = Modifier
                            .size(width = 4.dp, height = 6.dp)
                            .background(CyberCyan)
                    )
                } else {
                    Spacer(modifier = Modifier.size(width = 4.dp, height = 6.dp))
                }
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "MONITORING_GRID",
                    color = CyberGreen.copy(alpha = 0.8f),
                    fontSize = 6.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
