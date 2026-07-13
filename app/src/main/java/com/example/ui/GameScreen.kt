package com.example.ui

import android.os.SystemClock
import android.os.Build
import android.graphics.RuntimeShader
import android.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.engine.*
import com.example.network.GeminiClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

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

    float rand(float2 co) {
        return fract(sin(dot(co, float2(12.9898, 78.233))) * 43758.5453);
    }

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / size;
        
        // 1. Scanline line horizontal displacement waves
        float wave = sin(uv.y * 120.0 + time * 15.0) * 0.003 * glitchAmount;
        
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
        
        // 3. Chromatic Aberration / Color splitting on green/red edges
        if (glitchAmount > 0.2) {
            float splitDist = 0.007 * glitchAmount;
            half4 colorR = composable.eval(clamp(float2(displacedUv.x - splitDist, displacedUv.y), 0.0, 1.0) * size);
            half4 colorB = composable.eval(clamp(float2(displacedUv.x + splitDist, displacedUv.y), 0.0, 1.0) * size);
            color.r = colorR.r;
            color.b = colorB.b;
        }
        
        // 4. Scrolling horizontal scanline shadow bar
        float scanline = sin(fragCoord.y * 1.8 + time * 5.0) * 0.08 * glitchAmount;
        color.rgb -= scanline;
        
        // 5. Retro screen noise/flicker
        float noise = (rand(fragCoord + time) - 0.5) * 0.05 * glitchAmount;
        color.rgb += float3(noise, noise, noise);

        return color;
    }
"""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(engine: GameEngine, onBackToOnboarding: () -> Unit) {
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
                engine.updateTicks()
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
        }
    }

    val config = LocalConfiguration.current
    val isTablet = config.screenWidthDp >= 600

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        containerColor = DarkSpace
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Main HUD grid splitting controls and rendering viewport
            if (isTablet) {
                // Tablet layout - horizontal split (List-Detail equivalent for tactical screens)
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1.5f)
                            .fillMaxHeight()
                            .border(1.dp, CyberGreen.copy(alpha = 0.3f))
                    ) {
                        VectorViewport(engine, isScanning, scanWaveRadius)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(Color.Black.copy(alpha = 0.8f))
                            .border(1.dp, CyberGreen.copy(alpha = 0.2f))
                            .padding(12.dp)
                    ) {
                        TacticalTelemetryHUD(engine)
                        Spacer(modifier = Modifier.weight(1f))
                        StealthControlPanel(engine, onScan = {
                            isScanning = true
                            AudioSynth.playSound(SoundType.SCANNER)
                        })
                        Spacer(modifier = Modifier.height(16.dp))
                        VirtualController(engine)
                    }
                }
            } else {
                // Mobile layout - vertical stacked layout
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1.2f)
                            .fillMaxWidth()
                            .border(1.dp, CyberGreen.copy(alpha = 0.3f))
                    ) {
                        VectorViewport(engine, isScanning, scanWaveRadius)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.9f))
                            .padding(8.dp)
                    ) {
                        TacticalTelemetryHUD(engine)
                        Spacer(modifier = Modifier.height(8.dp))
                        StealthControlPanel(engine, onScan = {
                            isScanning = true
                            AudioSynth.playSound(SoundType.SCANNER)
                        })
                        Spacer(modifier = Modifier.weight(1f))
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
                            .background(DarkSpace)
                            .border(2.dp, CyberAmber, RoundedCornerShape(4.dp))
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
        }
    }
}

@Composable
fun VectorViewport(engine: GameEngine, isScanning: Boolean, scanRadiusProgress: Float) {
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkSpace)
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

            // 2. Draw 3D Static Level Wireframe Lines
            level.lines.forEach { line ->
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
                        // Depth based fading
                        val maxDepth = 25f
                        val avgDepth = (p1.depth + p2.depth) / 2f
                        val alpha = (1.0f - (avgDepth / maxDepth)).coerceIn(0.1f, 1.0f)
                        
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

                        drawLine(
                            color = color,
                            start = Offset(p1.x + jitterOffset, p1.y),
                            end = Offset(p2.x + jitterOffset, p2.y),
                            strokeWidth = (2.0f / (avgDepth * 0.1f)).coerceIn(0.5f, 3.5f)
                        )
                    }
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
                                            color = CyberRed.copy(alpha = alpha),
                                            start = Offset(ep1.x + entityJitterOffset, ep1.y),
                                            end = Offset(ep2.x + entityJitterOffset, ep2.y),
                                            strokeWidth = 2f
                                        )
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

            // 4. Draw active scanning wave radar overlay
            if (isScanning) {
                drawCircle(
                    color = CyberGreen.copy(alpha = 0.4f * (1f - scanRadiusProgress)),
                    radius = (w * 0.8f) * scanRadiusProgress,
                    center = Offset(w / 2f, h / 2f),
                    style = Stroke(
                        width = 8f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
                    )
                )
            }
        }

        // Overlay Crosshair
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(16.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawLine(
                    color = CyberGreen.copy(alpha = 0.7f),
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 1.5f
                )
                drawLine(
                    color = CyberGreen.copy(alpha = 0.7f),
                    start = Offset(size.width / 2f, 0f),
                    end = Offset(size.width / 2f, size.height),
                    strokeWidth = 1.5f
                )
            }
        }
    }
}

@Composable
fun StealthControlPanel(engine: GameEngine, onScan: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CyberGreen.copy(alpha = 0.3f))
            .background(Color.Black)
            .padding(8.dp),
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
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (engine.isDetected) "ALERT: ${engine.detectedByDroneName}" else "STEALTH_SECURE",
                    color = if (engine.isDetected) CyberRed else CyberGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { engine.alertProgress / 100f },
                color = if (engine.alertProgress > 50f) CyberRed else CyberAmber,
                trackColor = Color.DarkGray,
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .height(6.dp)
                    .border(0.5.dp, CyberGreen.copy(alpha = 0.3f))
            )
        }

        // Right Column: Scanner action button
        Button(
            onClick = onScan,
            colors = ButtonDefaults.buttonColors(containerColor = CyberGreen),
            shape = RoundedCornerShape(2.dp),
            modifier = Modifier
                .height(36.dp)
                .testTag("scanner_sweep_button")
        ) {
            Icon(Icons.Default.Wifi, contentDescription = "Scan", tint = Color.Black, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                "SCAN",
                color = Color.Black,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CyberGreen.copy(alpha = 0.3f))
            .background(Color.Black)
            .padding(8.dp)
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
                fontSize = 12.sp
            )
            Text(
                text = "VECTOR ENGINE: ACTIVE (60FPS)",
                color = CyberGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "WILLPOWER COUPLING: ${engine.willpower}%",
                color = if (engine.willpower < 30) CyberRed else CyberGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )
            Text(
                text = "MEM_ALLOC: ${engine.currentMemory} MB / DRAW_ENT: ${engine.activeEntityCount}",
                color = CyberCyan,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "HIVEMIND NEURAL INSANITY: $pct%",
                color = if (pct > 50) CyberRed else if (pct > 20) CyberAmber else CyberGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (pct > 60) "[CRITICAL COGNITIVE RIFT]" else if (pct > 25) "[COGNITIVE CORRUPTION]" else "[STABLE ENCRYPTED]",
                color = if (pct > 50) CyberRed else if (pct > 20) CyberAmber else CyberGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { glitchIntensity },
            color = if (pct > 50) CyberRed else if (pct > 20) CyberAmber else CyberGreen,
            trackColor = Color.DarkGray,
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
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
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun VirtualController(engine: GameEngine) {
    // Joystick Drag-based inputs for mobile touch controls
    var joyX by remember { mutableStateOf(0f) }
    var joyY by remember { mutableStateOf(0f) }
    val joyRadius = 45.dp

    var cameraJoyX by remember { mutableStateOf(0f) }
    var cameraJoyY by remember { mutableStateOf(0f) }

    val interactiveTarget = engine.getTargetEntityInRange()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Left Movement Touch Stick
        Box(
            modifier = Modifier
                .size(100.dp)
                .border(1.dp, CyberGreen.copy(alpha = 0.5f), RoundedCornerShape(50.dp))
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
                    .offset(x = (joyX * 0.35f).dp, y = (joyY * 0.35f).dp)
                    .size(36.dp)
                    .background(CyberGreen, RoundedCornerShape(18.dp))
            )
        }

        // 2. Action Interface (REBOOT/ELEVATOR node trigger)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            if (interactiveTarget != null) {
                Button(
                    onClick = {
                        if (interactiveTarget.type == EntityType.TERMINAL) {
                            engine.activeTerminal = interactiveTarget
                            AudioSynth.playSound(SoundType.SCANNER)
                        } else if (interactiveTarget.type == EntityType.ELEVATOR) {
                            engine.tryActivateElevator()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (interactiveTarget.type == EntityType.TERMINAL) CyberAmber else CyberCyan
                    ),
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("action_override_button")
                ) {
                    Text(
                        text = if (interactiveTarget.type == EntityType.TERMINAL) "REBOOT NODE" else "USE LIFT",
                        color = Color.Black,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "[RANGE COUPLING STABLE]",
                    color = CyberGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp
                )
            } else {
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .width(110.dp)
                        .border(1.dp, Color.DarkGray, RoundedCornerShape(2.dp))
                        .background(Color.Black.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "SCANNING RANGE",
                        color = Color.DarkGray,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }
            }
        }

        // 3. Right Camera Orientation Stick
        Box(
            modifier = Modifier
                .size(100.dp)
                .border(1.dp, CyberGreen.copy(alpha = 0.5f), RoundedCornerShape(50.dp))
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
                    .offset(x = (cameraJoyX * 0.35f).dp, y = (cameraJoyY * 0.35f).dp)
                    .size(36.dp)
                    .background(CyberCyan, RoundedCornerShape(18.dp))
            )
        }
    }
}
