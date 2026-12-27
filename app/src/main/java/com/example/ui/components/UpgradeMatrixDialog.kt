package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.window.Dialog
import com.example.engine.GameEngine
import com.example.ui.CyberAmber
import com.example.ui.CyberCyan
import com.example.ui.CyberGreen
import com.example.ui.CyberMagenta

@Composable
fun UpgradeMatrixDialog(
    engine: GameEngine,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .border(2.dp, CyberCyan, RoundedCornerShape(4.dp))
                .testTag("upgrade_matrix_dialog"),
            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.95f)),
            shape = RoundedCornerShape(4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "NANITE UPGRADE MATRIX",
                            color = CyberCyan,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "CYBERNETIC CHASSIS RECONFIGURATION",
                            color = Color.Gray,
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Box(
                        modifier = Modifier
                            .border(1.dp, CyberAmber, RoundedCornerShape(2.dp))
                            .background(CyberAmber.copy(alpha = 0.15f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "CORES: ${engine.naniteCoresEarned}",
                            color = CyberAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 4 Upgrade Nodes
                UpgradeNodeItem(
                    title = "NEURAL OVERCLOCK",
                    code = "SPD-01",
                    description = "+15% movement velocity & dash leap distance per tier",
                    level = engine.upgradeOverclockLevel,
                    accentColor = CyberCyan,
                    canAfford = engine.naniteCoresEarned >= 1 && engine.upgradeOverclockLevel < 3,
                    onUpgrade = { engine.purchaseUpgrade("overclock") }
                )

                Spacer(modifier = Modifier.height(6.dp))

                UpgradeNodeItem(
                    title = "PHASE CAMOUFLAGE",
                    code = "CLK-02",
                    description = "+0.5s dash stealth, +2s decoy hologram lifespan, -2 WP cost",
                    level = engine.upgradeCloakLevel,
                    accentColor = CyberMagenta,
                    canAfford = engine.naniteCoresEarned >= 1 && engine.upgradeCloakLevel < 3,
                    onUpgrade = { engine.purchaseUpgrade("cloak") }
                )

                Spacer(modifier = Modifier.height(6.dp))

                UpgradeNodeItem(
                    title = if(engine.genesisMode) "IMPULSE CAPACITOR" else "EMP SURGE CAPACITOR",
                    code = "EMP-03",
                    description = if(engine.genesisMode) "+2 m range, +0.5 s freeze, +1 s slowed recovery per level" else "+25% EMP shockwave radius & +30% nanobot stun duration",
                    level = engine.upgradeEmpLevel,
                    accentColor = CyberAmber,
                    canAfford = engine.naniteCoresEarned >= 1 && engine.upgradeEmpLevel < 3,
                    onUpgrade = { engine.purchaseUpgrade("emp") }
                )

                Spacer(modifier = Modifier.height(6.dp))

                UpgradeNodeItem(
                    title = "COGNITIVE FIREWALL",
                    code = "FWL-04",
                    description = "-22% willpower cognitive drain from hostile patrol detection",
                    level = engine.upgradeFirewallLevel,
                    accentColor = CyberGreen,
                    canAfford = engine.naniteCoresEarned >= 1 && engine.upgradeFirewallLevel < 3,
                    onUpgrade = { engine.purchaseUpgrade("firewall") }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Close Button
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan),
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .testTag("close_upgrade_matrix_button"),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = "RESUME NEURAL STREAM",
                        color = Color.Black,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun UpgradeNodeItem(
    title: String,
    code: String,
    description: String,
    level: Int,
    accentColor: Color,
    canAfford: Boolean,
    onUpgrade: () -> Unit
) {
    val isMax = level >= 3
    val nextCost = 1

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "[$code] $title",
                        color = accentColor,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    // Tier Pips
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (i in 1..3) {
                            Box(
                                modifier = Modifier
                                    .size(width = 8.dp, height = 4.dp)
                                    .background(
                                        if (i <= level) accentColor else Color.DarkGray,
                                        RoundedCornerShape(1.dp)
                                    )
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    color = Color.LightGray,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 7.5.sp,
                    lineHeight = 9.5.sp
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = onUpgrade,
                enabled = canAfford && !isMax,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    disabledContainerColor = Color.DarkGray.copy(alpha = 0.3f),
                    contentColor = Color.Black,
                    disabledContentColor = Color.Gray
                ),
                shape = RoundedCornerShape(2.dp),
                modifier = Modifier
                    .height(28.dp)
                    .width(72.dp)
                    .testTag("upgrade_${code.lowercase()}_button"),
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(
                    text = if (isMax) "MAXED" else "LVL ${level + 1} [$nextCost]",
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
