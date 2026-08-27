package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.GameEngine
import com.example.ui.CyberAmber
import com.example.ui.CyberCyan
import com.example.ui.CyberGreen
import com.example.ui.CyberRed
import com.example.viewmodel.WillpowerUiState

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
