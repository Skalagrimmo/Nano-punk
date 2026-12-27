package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.AudioSynth
import com.example.audio.SoundType
import com.example.engine.EntityType
import com.example.engine.DistrictPlan
import com.example.engine.GameEngine
import com.example.ui.components.*
import com.example.ui.render.Html5TacticalView
import com.example.ui.render.VectorViewport
import com.example.viewmodel.GameViewModel
import kotlinx.coroutines.delay

private enum class Panel { TOOLS, UPGRADES, MAP }

@Composable
fun GameScreen(
    engine: GameEngine,
    onBackToOnboarding: () -> Unit,
    gameViewModel: GameViewModel = viewModel()
) {
    var isScanning by remember { mutableStateOf(false) }
    var scanWaveRadius by remember { mutableFloatStateOf(0f) }
    var scanMessage by remember { mutableStateOf("") }
    var panel by remember { mutableStateOf<Panel?>(null) }
    var showLookHint by remember { mutableStateOf(true) }
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600

    fun pause() {
        engine.setMovementInput(0f, 0f)
        engine.isPaused = true
    }
    fun resume() {
        panel = null
        engine.setMovementInput(0f, 0f)
        engine.isPaused = false
    }
    fun openTools() {
        pause()
        panel = Panel.TOOLS
    }
    fun scan() {
        if (gameViewModel.scanNanobots(engine)) {
            isScanning = true
            engine.triggerMenuHaptic(0.8f)
            AudioSynth.playSound(SoundType.SCANNER)
            AudioSynth.playSound(SoundType.NANOBOT_STATIC, engine.getNanobotSignalInterference())
            scanMessage = "Scan active"
        } else if (!isScanning) {
            scanMessage = "Not enough Willpower"
        }
    }
    fun interact() { engine.interactWithTarget() }

    // Fixed 16-ms simulation; no gameplay input while a modal is visible.
    LaunchedEffect(engine) {
        var previous = withFrameNanos { it }
        var accumulator = 0L
        while (true) {
            val now = withFrameNanos { it }
            val elapsed = (now - previous).coerceAtLeast(1L)
            previous = now
            accumulator += elapsed.coerceAtMost(80_000_000L)
            while (accumulator >= 16_000_000L) {
                engine.updateTicks()
                accumulator -= 16_000_000L
            }
            gameViewModel.updateWillpowerTick(engine, elapsed / 1_000_000_000f)
            engine.fps = (1_000_000_000.0 / elapsed).toInt().coerceIn(1, 240)
        }
    }
    DisposableEffect(engine) {
        onDispose {
            engine.setMovementInput(0f, 0f)
            gameViewModel.onScanAnimationCompleted()
        }
    }
    LaunchedEffect(Unit) {
        delay(5500)
        showLookHint = false
    }
    LaunchedEffect(scanMessage) {
        if (scanMessage.isNotEmpty()) {
            delay(1600)
            scanMessage = ""
        }
    }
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

    BackHandler(enabled = !engine.isGameOver && !engine.gameCompleted) {
        when {
            engine.activeTerminal != null -> engine.activeTerminal = null
            panel != null -> resume()
            engine.isPaused -> resume()
            else -> pause()
        }
    }

    Box(Modifier.fillMaxSize().background(DarkSpace)) {
        VectorViewport(engine, isScanning, scanWaveRadius, Modifier.matchParentSize())
        // Only controls and HUD respect safe areas; the game world itself fills the display.
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            if (!engine.isGameOver && !engine.gameCompleted && engine.activeTerminal == null && !engine.isPaused) {
                MobileTouchControls(
                    engine = engine,
                    onUse = ::interact,
                    onScan = ::scan,
                    onTools = ::openTools,
                    onPause = ::pause,
                    modifier = Modifier.matchParentSize()
                )
                CompactHud(engine, Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 8.dp, end = 122.dp))
                if (showLookHint) {
                    HudText("Swipe to look", CyberCyan.copy(alpha = 0.78f),
                        Modifier.align(Alignment.CenterEnd).padding(end = 18.dp))
                }
                val notice = if (scanMessage.isNotEmpty()) scanMessage else
                    if (engine.showObjectiveNotification) engine.objectiveNotification.orEmpty() else ""
                if (notice.isNotEmpty()) {
                    HudText(notice, CyberAmber,
                        Modifier.align(Alignment.TopCenter).padding(horizontal = 12.dp).padding(top = 90.dp))
                }
            }
            engine.activeTerminal?.let {
                if (engine.genesisMode) GenesisNodeDialog(engine,it)
                else TerminalHackingDialog(engine, it, isTablet)
            }
            if (engine.isGameOver && !engine.genesisMode) GameOverOverlay(engine, isTablet)
            if (engine.gameCompleted) GameSuccessOverlay(engine, isTablet, onBackToOnboarding)
        }
    }

    if (engine.genesisMode && engine.isGameOver) {
        MenuDialog("CARRIER LOST", onDismiss = {}) {
            Text("Rematerialize at the last activated source. Restored sources and logs are retained.", color=Color.LightGray,fontSize=13.sp)
            ControlButton("REMATERIALIZE",CyberGreen,Modifier.fillMaxWidth()) { engine.resetGame() }
            ControlButton("RETURN TO TITLE",CyberCyan,Modifier.fillMaxWidth()) { engine.resetGame(); onBackToOnboarding() }
        }
    }
    when (panel) {
        Panel.TOOLS -> TacticalConsole(engine, ::resume,
            onUpgrades = { panel = Panel.UPGRADES }, onMap = { panel = Panel.MAP },
            onAbility = { ability -> resume(); ability() })
        Panel.UPGRADES -> UpgradeMatrixDialog(engine, onDismiss = { panel = Panel.TOOLS })
        Panel.MAP -> Dialog(onDismissRequest = { panel = Panel.TOOLS },
            properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize().padding(12.dp), color = DarkSpace,
                shape = RoundedCornerShape(10.dp)) {
                Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlButton("BACK", CyberCyan, Modifier.width(96.dp), onClick = { panel = Panel.TOOLS })
                    if(engine.genesisMode) GenesisMap(engine, Modifier.fillMaxWidth().weight(1f))
                    else Html5TacticalView(engine, Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
        null -> if (engine.isPaused && engine.activeTerminal == null && !engine.isGameOver && !engine.gameCompleted) {
            MenuDialog(title = "PAUSED", onDismiss = ::resume) {
                ControlButton("RESUME", CyberGreen, Modifier.fillMaxWidth(), onClick = ::resume)
                ControlButton("TACTICAL CONSOLE", CyberCyan, Modifier.fillMaxWidth(), onClick = ::openTools)
                ControlButton("EXIT MISSION", CyberAmber, Modifier.fillMaxWidth(), onClick = {
                    engine.resetGame()
                    onBackToOnboarding()
                })
            }
        }
    }
}

@Composable
private fun HudText(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(text, modifier.background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(5.dp))
        .padding(horizontal = 7.dp, vertical = 4.dp), color = color,
        fontFamily = FontFamily.Monospace, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun CompactHud(engine: GameEngine, modifier: Modifier = Modifier) {
    val objective = engine.objectives.getOrNull(engine.activeObjectiveIndex)
    val distance by remember(engine, objective) {
        derivedStateOf {
            engine.gameTime
            objective?.let { engine.getDistanceToPlayer(it.targetPosition).toInt() }
        }
    }
    Column(modifier.widthIn(max = 280.dp)
        .background(Color.Black.copy(alpha = 0.63f), RoundedCornerShape(7.dp))
        .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("WP ${engine.willpower}", color = CyberCyan, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            Box(Modifier.width(64.dp).height(5.dp).background(Color.DarkGray, RoundedCornerShape(2.dp))) {
                Box(Modifier.fillMaxWidth((engine.willpower / 100f).coerceIn(0f, 1f)).fillMaxHeight()
                    .background(if (engine.willpower < 25) CyberRed else CyberCyan, RoundedCornerShape(2.dp)))
            }
            Text(if(engine.activeConnector!=null) "${DistrictPlan.label(engine.activeConnector!!.lower)}↔${DistrictPlan.label(engine.activeConnector!!.upper)}" else DistrictPlan.label(engine.currentFloorIndex),
                color = Color.LightGray, fontSize = 12.sp)
        }
        if (engine.isDetected || engine.alertProgress > 0.5f) {
            Text("ALERT ${engine.alertProgress.toInt()}%", color = CyberRed, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
        val world=engine.genesis
        if(world!=null) {
            val signal by remember(engine) { derivedStateOf {
                engine.gameTime
                engine.genesisSignal()
            } }
            val stable by remember(engine) { derivedStateOf {
                engine.gameTime
                engine.localStability()>0.9f
            } }
            val district by remember(engine) { derivedStateOf { engine.gameTime; engine.genesisDistrict().name } }
            val stage by remember(engine) { derivedStateOf { engine.gameTime; world.network.stage(engine.genesisDistrict().id) } }
            Text("${district.uppercase()} · ${world.activatedCount}/${world.totalSources} · "+(if(stable) "STABLE" else "UNSTABLE"),
                color=if(stable) CyberGreen else CyberAmber,fontSize=12.sp,maxLines=2)
            Text("$stage · $signal",color=CyberCyan,fontSize=11.sp,maxLines=2)
        } else if (objective != null) {
            val title = objective.title.substringAfter(". ")
            Text(if (distance == null) title else "$title · ${distance}m",
                color = CyberGreen, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MenuDialog(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.padding(16.dp).widthIn(max = 440.dp).fillMaxWidth(),
            color = DarkSpace, shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(title, color = CyberCyan, fontFamily = FontFamily.Monospace, fontSize = 17.sp)
                content()
            }
        }
    }
}

@Composable
private fun TacticalConsole(
    engine: GameEngine,
    onClose: () -> Unit,
    onUpgrades: () -> Unit,
    onMap: () -> Unit,
    onAbility: (() -> Unit) -> Unit
) {
    var showDetails by remember { mutableStateOf(false) }
    var showMorphLab by remember { mutableStateOf(false) }
    var showJournal by remember { mutableStateOf(false) }
    MenuDialog("TACTICAL CONSOLE", onClose) {
        ControlButton("RESUME", CyberGreen, Modifier.fillMaxWidth(), onClick = onClose)
        engine.objectives.getOrNull(engine.activeObjectiveIndex)?.let {
            Text(it.title, color = CyberGreen, fontSize = 14.sp)
            Text(it.description, color = Color.LightGray, fontSize = 13.sp)
        }
        engine.genesis?.let { world ->
            Text("Sources restored: ${world.activatedCount}/${world.totalSources}",color=CyberGreen,fontSize=14.sp)
            Text("Conduit ↔ Relay powers Foundry. Crown ↔ Root connects Nursery. Restoring both carriers lets living patterns emerge in completed districts. Memory lifts and archives return when local structure and power are restored.",color=Color.LightGray,fontSize=13.sp)
            ControlButton(if(showJournal) "HIDE JOURNAL" else "JOURNAL [${world.journal.size}]",CyberCyan,Modifier.fillMaxWidth()) {
                showJournal=!showJournal
            }
            if(showJournal) {
                if(world.journal.isEmpty()) Text("No records recovered.",color=Color.LightGray,fontSize=13.sp)
                for(id in world.journal) world.record(id)?.let { record ->
                    Text(record.title,color=CyberAmber,fontSize=13.sp)
                    Text(record.text,color=Color.LightGray,fontSize=12.sp)
                }
            }
        }
        TacticalRadarMap(engine, Modifier.fillMaxWidth().height(138.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton("PING · 10 WP", CyberCyan, Modifier.weight(1f), engine.willpower >= 10) {
                onAbility(engine::triggerNeuralEchoPing)
            }
            val cost = (15 - engine.upgradeCloakLevel * 2).coerceAtLeast(5)
            ControlButton("DECOY · $cost WP", CyberCyan, Modifier.weight(1f), engine.willpower >= cost && !engine.isDecoyActive) {
                onAbility(engine::triggerDecoyHologram)
            }
        }
        if(engine.genesisMode) {
            Text("Pulse projector: 12 WP · freeze 2.5 s · slowed recovery 8 s. Aim before firing.",color=Color.LightGray,fontSize=12.sp)
        } else ControlButton("EMP · ALL WP (MIN 15)", CyberAmber, Modifier.fillMaxWidth(), engine.willpower >= 15) {
            onAbility(engine::triggerWillpowerSurge)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton("UPGRADES [${engine.naniteCoresEarned}]", CyberGreen, Modifier.weight(1f), onClick = onUpgrades)
            ControlButton("MAP", CyberCyan, Modifier.weight(1f), onClick = onMap)
        }
        ControlButton(if (showDetails) "HIDE DIAGNOSTICS" else "DIAGNOSTICS", Color.LightGray, Modifier.fillMaxWidth(),
            onClick = { showDetails = !showDetails })
        if (showDetails) {
            Text("FPS ${engine.fps} | MEM ${engine.currentMemory} MB | ENTITIES ${engine.activeEntityCount}",
                color = Color.LightGray, fontSize = 12.sp)
            if(engine.genesisMode) {
                ControlButton(if(engine.solidSurfaces) "MATERIAL: SOLID" else "MATERIAL: WIREFRAME",
                    CyberCyan,Modifier.fillMaxWidth()) { engine.solidSurfaces=!engine.solidSurfaces }
                ControlButton(if(engine.structuralLighting) "LIGHT: LATTICE" else "LIGHT: CLASSIC",
                    CyberCyan,Modifier.fillMaxWidth()) { engine.structuralLighting=!engine.structuralLighting }
                ControlButton(if(showMorphLab) "HIDE MORPH LAB" else "MORPH LAB",CyberCyan,Modifier.fillMaxWidth()) {
                    showMorphLab=!showMorphLab
                }
                if(showMorphLab) MorphologyLab()
            } else DebugSwitch("Hybrid renderer", engine.isSpatialOpenWorldMode) { engine.isSpatialOpenWorldMode = it }
            DebugSwitch("Drone paths", engine.isDebugPathDrawing) { engine.isDebugPathDrawing = it }
            DebugSwitch("Noclip", engine.isNoclip) { engine.isNoclip = it }
            DebugSwitch("Invulnerability", engine.isInvincible) { engine.isInvincible = it }
            ScrollingTerminalHUD(engine, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DebugSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Color.LightGray, fontSize = 13.sp)
        Switch(checked, onCheckedChange = onChange)
    }
}

@Composable
private fun GenesisNodeDialog(engine: GameEngine, entity: com.example.engine.GameEntity) {
    val world=engine.genesis ?: return
    val source=world.source(entity.id)
    val record=world.record(entity.id)
    MenuDialog(entity.name,onDismiss={engine.activeTerminal=null}) {
        Text(source?.text ?: record?.text ?: entity.value,color=Color.LightGray,fontSize=14.sp)
        if(source!=null) {
            Text("Restores nearby architecture and silences nanite threats. +25 WP · +1 core",
                color=CyberGreen,fontSize=13.sp)
            ControlButton("ACTIVATE SOURCE",CyberGreen,Modifier.fillMaxWidth()) {
                engine.tryOverrideTerminal(entity)
            }
        } else {
            Text("Saved to journal.",color=CyberCyan,fontSize=12.sp)
        }
        ControlButton("CLOSE",CyberCyan,Modifier.fillMaxWidth()) { engine.activeTerminal=null }
    }
}
