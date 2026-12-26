package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioSynth
import com.example.audio.SoundType
import com.example.engine.EntityType
import com.example.engine.GameEngine
import com.example.ui.CyberAmber
import com.example.ui.CyberCyan
import com.example.ui.CyberGreen
import com.example.ui.CyberMagenta

@Composable
fun VirtualController(engine: GameEngine) {
    var joyX by remember { mutableFloatStateOf(0f) }
    var joyY by remember { mutableFloatStateOf(0f) }
    var cameraJoyX by remember { mutableFloatStateOf(0f) }
    var cameraJoyY by remember { mutableFloatStateOf(0f) }

    val interactiveTarget = engine.getTargetEntityInRange()
    val dashCost = (20 - engine.upgradeCloakLevel * 2).coerceAtLeast(10)
    val decoyCost = (15 - engine.upgradeCloakLevel * 2).coerceAtLeast(5)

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
                .size(76.dp)
                .border(1.dp, CyberGreen.copy(alpha = 0.5f), RoundedCornerShape(38.dp))
                .background(Color.Black.copy(alpha = 0.4f))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            joyX = 0f
                            joyY = 0f
                            engine.setMovementInput(0f, 0f)
                        },
                        onDragCancel = {
                            joyX = 0f
                            joyY = 0f
                            engine.setMovementInput(0f, 0f)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            joyX = (joyX + dragAmount.x).coerceIn(-100f, 100f)
                            joyY = (joyY + dragAmount.y).coerceIn(-100f, 100f)
                            
                            val forwardVal = -joyY / 100f
                            val strafeVal = joyX / 100f
                            engine.setMovementInput(forwardVal, strafeVal)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .offset(x = (joyX * 0.28f).dp, y = (joyY * 0.28f).dp)
                    .size(24.dp)
                    .background(CyberGreen, RoundedCornerShape(12.dp))
            )
        }

        // 2. Action Interface (REBOOT/ELEVATOR node trigger & ability buttons)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 2.dp)
        ) {
            if (interactiveTarget != null) {
                Button(
                    onClick = {
                        if (interactiveTarget.type == EntityType.TERMINAL) {
                            engine.activeTerminal = interactiveTarget
                            engine.triggerMenuHaptic(1.0f)
                            AudioSynth.playSound(SoundType.SCANNER)
                        } else if (interactiveTarget.type == EntityType.ELEVATOR) {
                            engine.triggerMenuHaptic(1.2f)
                            engine.tryActivateElevator()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (interactiveTarget.type == EntityType.TERMINAL) CyberAmber else CyberCyan
                    ),
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .height(30.dp)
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
                        .height(28.dp)
                        .width(96.dp)
                        .border(1.dp, Color.DarkGray, RoundedCornerShape(2.dp))
                        .background(Color.Black.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "SCANNING RANGE",
                        color = Color.DarkGray,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(3.dp))

            // Action Ability Buttons Row (4 Tactical Nanite Systems: Dash, Decoy, Ping, EMP)
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Stealth Dash Button
                Button(
                    onClick = { engine.triggerDash() },
                    enabled = engine.willpower >= dashCost || engine.isDashing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (engine.isDashing) CyberCyan else CyberCyan.copy(alpha = 0.25f),
                        disabledContainerColor = CyberCyan.copy(alpha = 0.08f),
                        contentColor = if (engine.isDashing) Color.Black else CyberCyan,
                        disabledContentColor = Color.DarkGray
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (engine.isDashing) CyberCyan else CyberCyan.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .height(28.dp)
                        .width(54.dp)
                        .testTag("stealth_dash_button"),
                    contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = if (engine.isDashing) "CLOAK" else "DASH[$dashCost]",
                        fontSize = 6.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Decoy Hologram Button
                Button(
                    onClick = { engine.triggerDecoyHologram() },
                    enabled = engine.willpower >= decoyCost || engine.isDecoyActive,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (engine.isDecoyActive) CyberMagenta else CyberMagenta.copy(alpha = 0.25f),
                        disabledContainerColor = CyberMagenta.copy(alpha = 0.08f),
                        contentColor = if (engine.isDecoyActive) Color.Black else CyberMagenta,
                        disabledContentColor = Color.DarkGray
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (engine.isDecoyActive) CyberMagenta else CyberMagenta.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .height(28.dp)
                        .width(54.dp)
                        .testTag("decoy_hologram_button"),
                    contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = if (engine.isDecoyActive) "DECOY" else "HOLO[$decoyCost]",
                        fontSize = 6.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Neural Echo Ping Button
                Button(
                    onClick = { engine.triggerNeuralEchoPing() },
                    enabled = engine.willpower >= 10 || engine.neuralPingTimeRemaining > 0f,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (engine.neuralPingTimeRemaining > 0f) CyberGreen else CyberGreen.copy(alpha = 0.25f),
                        disabledContainerColor = CyberGreen.copy(alpha = 0.08f),
                        contentColor = if (engine.neuralPingTimeRemaining > 0f) Color.Black else CyberGreen,
                        disabledContentColor = Color.DarkGray
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (engine.neuralPingTimeRemaining > 0f) CyberGreen else CyberGreen.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .height(28.dp)
                        .width(52.dp)
                        .testTag("neural_ping_button"),
                    contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = if (engine.neuralPingTimeRemaining > 0f) "PING" else "SCAN[10]",
                        fontSize = 6.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Willpower Surge Button
                Button(
                    onClick = { engine.triggerWillpowerSurge() },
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
                        .height(28.dp)
                        .width(54.dp)
                        .testTag("willpower_surge_button"),
                    contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = if (engine.isSurgeActive) "PULSE" else "EMP[15+]",
                        fontSize = 6.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 3. Right Camera Orientation Stick
        Box(
            modifier = Modifier
                .size(76.dp)
                .border(1.dp, CyberGreen.copy(alpha = 0.5f), RoundedCornerShape(38.dp))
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
                            
                            engine.rotateCamera(dragAmount.x * 0.7f, -dragAmount.y * 0.7f)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .offset(x = (cameraJoyX * 0.28f).dp, y = (cameraJoyY * 0.28f).dp)
                    .size(24.dp)
                    .background(CyberCyan, RoundedCornerShape(12.dp))
            )
        }
    }
}
