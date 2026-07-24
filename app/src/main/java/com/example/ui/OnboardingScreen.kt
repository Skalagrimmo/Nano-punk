package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.AudioSynth
import com.example.engine.SoundType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(onStartGame: () -> Unit) {
    var logoRotation by remember { mutableStateOf(0f) }
    
    // Local haptic feedback state for initialization sequence
    val coroutineScope = rememberCoroutineScope()
    val hapticAnim = remember { androidx.compose.animation.core.Animatable(0f) }
    var hapticTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val startTime = android.os.SystemClock.uptimeMillis()
        while (true) {
            hapticTime = (android.os.SystemClock.uptimeMillis() - startTime) / 1000f
            delay(16)
        }
    }

    val hapticShakeX = if (hapticAnim.value > 0.01f) {
        (kotlin.math.sin(hapticTime * 75f) * 14f * hapticAnim.value).dp
    } else 0.dp
    val hapticShakeY = if (hapticAnim.value > 0.01f) {
        (kotlin.math.cos(hapticTime * 65f) * 11f * hapticAnim.value).dp
    } else 0.dp

    // Animate logo wireframe rotation
    LaunchedEffect(Unit) {
        while (true) {
            logoRotation += 0.01f
            delay(16)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkSpace)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Aesthetic rotating tech rings background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.85f, size.height * 0.15f)
            val baseRadius = size.width * 0.3f
            
            // Outer dashed vector ring
            drawCircle(
                color = CyberGreen.copy(alpha = 0.08f),
                radius = baseRadius,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2f,
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f), logoRotation * 50f)
                )
            )

            // Inner solid vector ring
            drawCircle(
                color = CyberCyan.copy(alpha = 0.05f),
                radius = baseRadius * 0.7f,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 1f
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = hapticShakeX, y = hapticShakeY)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            // Glowing Low-Poly Logo Banner
            Text(
                text = "N A N O - P U N K",
                color = CyberGreen,
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center
            )
            Text(
                text = "WIREFRAME TACTICAL OVERRIDE SYSTEM",
                color = CyberCyan,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(30.dp))

            // Lore briefing card (High-contrast analog screen border)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CyberGreen.copy(alpha = 0.3f), RoundedCornerShape(2.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(16.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = "Briefing",
                            tint = CyberGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SEC-GRID BREACH PROTOCOL",
                            color = CyberGreen,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "End of the 21st century. Rogue nanobot swarms have established isolated hives in desert zones. 78% of augmented humans went insane due to losing internal nanite containment.\n\nYou are immune: your biology possesses no neural response, shielding you from hive possession. But you are vulnerable—a single contact from defender drones will disintegrate you instantly.",
                        color = CyberGreen.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 20.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Tactical parameters status cards
            Text(
                text = "CARRIER PARAMETERS",
                color = CyberAmber,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Parameter 1: Neural Response
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, CyberGreen.copy(alpha = 0.2f))
                        .background(Color.Black)
                        .padding(8.dp)
                ) {
                    Column {
                        Icon(Icons.Default.DeveloperBoard, contentDescription = "Neural", tint = CyberCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("NEURAL RESP", color = Color.Gray, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                        Text("0.00% (IMMUNE)", color = CyberCyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }
                }
                
                // Parameter 2: Physical Shields
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, CyberGreen.copy(alpha = 0.2f))
                        .background(Color.Black)
                        .padding(8.dp)
                ) {
                    Column {
                        Icon(Icons.Default.Shield, contentDescription = "Shield", tint = CyberRed, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("PHYS SHIELD", color = Color.Gray, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                        Text("0% (VULNERABLE)", color = CyberRed, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CyberAmber.copy(alpha = 0.2f))
                    .background(Color.Black)
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = "Willpower Weapon",
                        tint = CyberAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "PRIMARY WEAPON: WILLPOWER OVERRIDE",
                            color = CyberAmber,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "Your biological willpower is the only frequency capable of rebooting security nodes or negotiating with hive structures. Stand in proximity to activate links.",
                            color = CyberAmber.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            // Action: Connect Willpower Core
            Button(
                onClick = {
                    AudioSynth.playSound(SoundType.REBOOT)
                    coroutineScope.launch {
                        hapticAnim.snapTo(1f)
                        hapticAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = androidx.compose.animation.core.tween(
                                durationMillis = 450,
                                easing = androidx.compose.animation.core.LinearEasing
                            )
                        )
                        onStartGame()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CyberGreen),
                shape = RoundedCornerShape(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("initialize_willpower_button")
            ) {
                Text(
                    text = "INITIALIZE WILLPOWER LINK",
                    color = Color.Black,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.height(30.dp))
        }

        // Tactile white/green high-voltage flash overlay
        if (hapticAnim.value > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.75f * hapticAnim.value))
            )
        }
    }
}
