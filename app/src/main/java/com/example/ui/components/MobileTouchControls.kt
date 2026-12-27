package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.EntityType
import com.example.engine.GameEngine
import com.example.engine.TouchInput
import com.example.ui.*

/** Two non-overlapping pointer targets permit simultaneous move + look. */
@Composable
fun MobileTouchControls(
    engine: GameEngine,
    onUse: () -> Unit,
    onScan: () -> Unit,
    onTools: () -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val joystickSize = if (maxHeight < 320.dp) 96.dp else 116.dp
        // Right-side relative look surface. Buttons drawn above it keep their own hit targets.
        Box(
            Modifier.align(Alignment.CenterEnd)
                .fillMaxWidth(0.56f)
                .fillMaxHeight()
                .testTag("look_pad")
                .pointerInput(engine, density) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        down.consume()
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val delta = change.positionChange()
                            val look = TouchInput.look(delta.x, delta.y, density)
                            engine.rotateCamera(look.yaw, look.pitch)
                            change.consume()
                        } while (true)
                    }
                }
        )

        MovementStick(engine, Modifier.align(Alignment.BottomStart)
            .padding(start = 14.dp, bottom = 16.dp).size(joystickSize))

        // No scrollable container and no hidden right stick; the look pad extends
        // above and between these actions. Context action appears only in range.
        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val target by remember(engine) { derivedStateOf {
                engine.gameTime // Camera position is mutable; refresh range on simulation ticks.
                engine.getTargetEntityInRange()
            } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (target != null) {
                    ControlButton(
                        label = when {
                            target?.type==EntityType.ELEVATOR -> "LIFT"
                            engine.genesisSource(target?.id.orEmpty())!=null -> "SOURCE"
                            engine.genesisRecord(target?.id.orEmpty())!=null -> "READ"
                            engine.genesisMode && com.example.engine.ShiftGateField.controlIndex(target?.id.orEmpty())>=0 -> "SHIFT"
                            engine.genesisMode && com.example.engine.ResonanceField.isDevice(target?.id.orEmpty()) -> "LURE"
                            else -> "USE"
                        },
                        color = CyberAmber,
                        modifier = Modifier.width(74.dp).testTag("action_override_button"),
                        onClick = onUse
                    )
                }
                if(engine.genesisMode) {
                    ControlButton(
                        if(engine.impulseCooldown>0f) "${kotlin.math.ceil(engine.impulseCooldown).toInt()}S" else "PULSE",
                        CyberCyan, Modifier.width(74.dp).testTag("pulse_button"),
                        enabled=engine.canPulse,onClick=engine::triggerImpulse
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ControlButton("SCAN", CyberCyan, Modifier.width(60.dp).testTag("scanner_sweep_button"), onClick = onScan)
                ControlButton("DASH", CyberGreen, Modifier.width(68.dp).testTag("stealth_dash_button"),
                    enabled = engine.willpower >= (20 - engine.upgradeCloakLevel * 2).coerceAtLeast(10) && !engine.isDashing,
                    onClick = engine::triggerDash)
            }
        }

        Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(Modifier.size(48.dp).background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                .border(1.dp, CyberCyan.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                .clickable(onClick = onTools).testTag("tactical_console_button"), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.MoreVert, contentDescription = "Tactical console", tint = CyberCyan)
            }
            Box(Modifier.size(48.dp).background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                .border(1.dp, CyberCyan.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                .clickable(onClick = onPause).testTag("pause_toggle_button"), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Pause, contentDescription = "Pause", tint = CyberCyan)
            }
        }
    }
}

@Composable
private fun MovementStick(engine: GameEngine, modifier: Modifier) {
    var forward by remember { mutableFloatStateOf(0f) }
    var strafe by remember { mutableFloatStateOf(0f) }
    DisposableEffect(engine) {
        onDispose { engine.setMovementInput(0f, 0f) }
    }
    Canvas(
        modifier.testTag("move_stick").pointerInput(engine) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = true)
                down.consume()
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = minOf(size.width, size.height) * 0.38f
                fun update(position: Offset) {
                    val move = TouchInput.movement(position.x - center.x, position.y - center.y, radius)
                    forward = move.forward
                    strafe = move.strafe
                    engine.setMovementInput(move.forward, move.strafe)
                }
                try {
                    update(down.position)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        update(change.position)
                        change.consume()
                    } while (true)
                } finally {
                    forward = 0f
                    strafe = 0f
                    engine.setMovementInput(0f, 0f)
                }
            }
        }
    ) {
        val c = center
        val radius = size.minDimension * 0.46f
        drawCircle(Color.Black.copy(alpha = 0.48f), radius, c)
        drawCircle(CyberCyan.copy(alpha = 0.5f), radius, c, style = Stroke(1.5.dp.toPx()))
        drawCircle(CyberCyan.copy(alpha = 0.18f), radius * 0.62f, c, style = Stroke(1.dp.toPx()))
        val p = c + Offset(strafe, -forward) * (radius * 0.66f)
        drawCircle(CyberCyan.copy(alpha = 0.36f), radius * 0.30f, p)
        drawCircle(CyberCyan.copy(alpha = 0.85f), radius * 0.30f, p, style = Stroke(1.5.dp.toPx()))
    }
}

@Composable
internal fun ControlButton(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier.heightIn(min = 48.dp)
            .background(Color.Black.copy(alpha = 0.76f), shape)
            .border(1.dp, color.copy(alpha = if (enabled) 0.75f else 0.25f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = color.copy(alpha = if (enabled) 1f else 0.45f),
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
            fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
