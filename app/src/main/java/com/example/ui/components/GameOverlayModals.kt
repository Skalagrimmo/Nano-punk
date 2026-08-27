package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioSynth
import com.example.audio.SoundType
import com.example.engine.GameEngine
import com.example.ui.CyberCyan
import com.example.ui.CyberGreen
import com.example.ui.CyberRed
import com.example.ui.DarkSpace

@Composable
fun GameOverOverlay(
    engine: GameEngine,
    isTablet: Boolean,
    hapticShakeX: Dp = 0.dp,
    hapticShakeY: Dp = 0.dp,
    hapticAnimVal: Float = 0f
) {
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
                .offset(x = hapticShakeX, y = hapticShakeY)
                .border(
                    width = (2f + 3f * hapticAnimVal).dp,
                    color = if (hapticAnimVal > 0.1f) Color.White else CyberRed,
                    shape = RoundedCornerShape(4.dp)
                )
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

@Composable
fun GameSuccessOverlay(
    engine: GameEngine,
    isTablet: Boolean,
    onBackToOnboarding: () -> Unit
) {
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

@Composable
fun GamePauseOverlay(
    engine: GameEngine,
    isTablet: Boolean,
    hapticShakeX: Dp = 0.dp,
    hapticShakeY: Dp = 0.dp,
    hapticAnimVal: Float = 0f,
    onBackToOnboarding: () -> Unit
) {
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
                    width = (1.5f + 3f * hapticAnimVal).dp,
                    color = if (hapticAnimVal > 0.1f) Color.White else CyberCyan,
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
            
            // Debug Settings Matrix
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
                            engine.triggerMenuHaptic(0.4f)
                            AudioSynth.playSound(SoundType.HACK)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (engine.isDebugPathDrawing) CyberGreen.copy(alpha = 0.2f) else Color.DarkGray.copy(alpha = 0.3f)
                        ),
                        border = BorderStroke(1.dp, if (engine.isDebugPathDrawing) CyberGreen else Color.Gray),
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
                            engine.triggerMenuHaptic(0.4f)
                            AudioSynth.playSound(SoundType.HACK)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (engine.isNoclip) CyberGreen.copy(alpha = 0.2f) else Color.DarkGray.copy(alpha = 0.3f)
                        ),
                        border = BorderStroke(1.dp, if (engine.isNoclip) CyberGreen else Color.Gray),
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
                            engine.triggerMenuHaptic(0.4f)
                            AudioSynth.playSound(SoundType.HACK)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (engine.isInvincible) CyberGreen.copy(alpha = 0.2f) else Color.DarkGray.copy(alpha = 0.3f)
                        ),
                        border = BorderStroke(1.dp, if (engine.isInvincible) CyberGreen else Color.Gray),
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
                Button(
                    onClick = {
                        engine.isPaused = false
                        engine.triggerMenuHaptic(0.8f)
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
                
                OutlinedButton(
                    onClick = {
                        engine.triggerMenuHaptic(1.2f)
                        engine.resetGame()
                        onBackToOnboarding()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CyberRed),
                    border = BorderStroke(1.dp, CyberRed),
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
