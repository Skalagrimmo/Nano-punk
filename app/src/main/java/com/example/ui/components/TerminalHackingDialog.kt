package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.network.GeminiClient
import com.example.audio.AudioSynth
import com.example.audio.SoundType
import com.example.engine.GameEntity
import com.example.engine.EntityType
import com.example.engine.GameEngine
import com.example.ui.CyberAmber
import com.example.ui.CyberCyan
import com.example.ui.CyberGreen
import com.example.ui.DarkSpace
import kotlinx.coroutines.launch

@Composable
fun TerminalHackingDialog(
    engine: GameEngine,
    terminal: GameEntity,
    isTablet: Boolean,
    hapticShakeX: Dp = 0.dp,
    hapticShakeY: Dp = 0.dp,
    hapticAnimVal: Float = 0f
) {
    val coroutineScope = rememberCoroutineScope()
    var chatInput by remember { mutableStateOf("") }
    val chatHistory = remember { mutableStateListOf<GeminiClient.ChatMessage>() }
    var isWaitingForHivemind by remember { mutableStateOf(false) }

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
                    width = (2f + 3f * hapticAnimVal).dp,
                    color = if (hapticAnimVal > 0.1f) Color.White else CyberAmber,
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
                            engine.triggerMenuHaptic(1.0f)

                            coroutineScope.launch {
                                val reply = GeminiClient.getHivemindResponse(chatHistory, terminal.name)
                                chatHistory.add(GeminiClient.ChatMessage("model", reply))
                                isWaitingForHivemind = false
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

            // Force-Override Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Button(
                    onClick = {
                        if (engine.willpower >= 25) {
                            engine.willpower -= 25
                            terminal.active = false
                            engine.triggerMenuHaptic(1.6f)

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
                        engine.triggerMenuHaptic(0.5f)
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
