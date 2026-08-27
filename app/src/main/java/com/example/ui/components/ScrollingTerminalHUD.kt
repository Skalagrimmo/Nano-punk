package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.GameEngine
import com.example.ui.CyberCyan
import com.example.ui.CyberGreen
import com.example.ui.CyberRed

@Composable
fun ScrollingTerminalHUD(
    engine: GameEngine,
    modifier: Modifier = Modifier
) {
    val logs = remember(engine.terminalLogs.size, engine.gameTime) {
        engine.terminalLogs.takeLast(4)
    }

    Box(
        modifier = modifier
            .width(220.dp)
            .background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
            .border(1.dp, CyberGreen.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .padding(6.dp)
            .testTag("scrolling_terminal_hud")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // Mini Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .background(CyberGreen, RoundedCornerShape(50))
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "NEURAL SYSLOG",
                    color = CyberGreen,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "AUTO-SYNC",
                    color = CyberGreen.copy(alpha = 0.5f),
                    fontSize = 7.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Log messages
            if (logs.isEmpty()) {
                Text(
                    text = "> KERNEL ONLINE. MONITORING...",
                    color = CyberGreen.copy(alpha = 0.6f),
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace
                )
            } else {
                logs.forEach { log ->
                    val color = when {
                        log.contains("ALERT") || log.contains("BREACH") || log.contains("OVERHEAT") -> CyberRed
                        log.contains("PURGE") || log.contains("SECURED") || log.contains("UPGRADE") -> CyberCyan
                        else -> CyberGreen
                    }
                    Text(
                        text = "> $log",
                        color = color.copy(alpha = 0.9f),
                        fontSize = 7.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
