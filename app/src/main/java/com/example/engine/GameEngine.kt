package com.example.engine

import android.os.SystemClock
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class GameObjective(
    val id: String,
    val title: String,
    val description: String,
    val targetPosition: Vector3D,
    val floorIndex: Int,
    val range: Float = 3.0f,
    var isCompleted: Boolean = false,
    val targetEntityId: String? = null
)

class GameEngine(
    val genesisMode: Boolean = false,
    initialProgress: GenesisProgress = GenesisProgress()
) {
    val genesis = if (genesisMode) GenesisWorld(initialProgress) else null
    private var districtSettled = false
    fun genesisProgress(): GenesisProgress = genesis?.progress() ?: GenesisProgress()
    fun setGenesisProgressListener(listener: (GenesisProgress) -> Unit) {
        genesis?.progressListener = listener
    }
    fun genesisSource(id: String) = genesis?.source(id)
    fun genesisRecord(id: String) = genesis?.record(id)
    fun genesisDistrict() = GenesisLayout.districtAt(camera.x,camera.z)
    fun genesisSignal(): String {
        val world = genesis ?: return ""
        if (world.allActivated) return if (world.network.allLiving()) "LIFE RETURNS" else "RECONSTITUTING"
        val here=genesisDistrict()
        val local=GenesisLayout.sources.filter { !world.isActivated(it.id) &&
            GenesisLayout.districtAt(it.x,it.z).id==here.id }
        val nearest=local.filter { it.floor==currentFloorIndex }.minByOrNull {
            getDistanceToPlayer(Vector3D(it.x,DistrictPlan.height(it.floor),it.z)) }
        if(nearest!=null) {
            val dist=getDistanceToPlayer(Vector3D(nearest.x,DistrictPlan.height(nearest.floor),nearest.z))
            return when { dist<6f -> "SIGNAL STRONG"; dist<15f -> "SIGNAL MEDIUM"; else -> "SIGNAL WEAK" }
        }
        if(local.isNotEmpty()) return "SEARCH ${DistrictPlan.label(local.first().floor)}"
        val next=GenesisLayout.districts.firstOrNull { d -> GenesisLayout.sources.any {
            !world.isActivated(it.id) && GenesisLayout.districtAt(it.x,it.z).id==d.id } }
        return when(next?.id) {
            0 -> "RETURN TO GENESIS"
            1 -> if(here.id==0) "FOUNDRY · EAST" else "VIA GENESIS → FOUNDRY"
            2 -> if(here.id==0) "NURSERY · NORTH" else "VIA GENESIS → NURSERY"
            else -> "SEARCH OTHER DISTRICT"
        }
    }
    fun localStability(): Float = genesis?.stabilityAt(camera.x,camera.z) ?: 0f

    // Player Camera State
    var camera by mutableStateOf(Camera(x = 0f, y = 1.2f, z = -12f, yaw = 0f, pitch = 0f))
    var gameTime by mutableFloatStateOf(0f)
    @Volatile var audioSignal = 0f
        private set
    val terminalLogs = mutableStateListOf<String>()

    fun addLog(msg: String) {
        if (terminalLogs.size > 20) {
            terminalLogs.removeAt(0)
        }
        terminalLogs.add(msg)
    }

    // Stuck & Chunk Loading State properties
    var lastIntendedMoveTime by mutableStateOf(0L)
    var lastPositionX by mutableStateOf(0f)
    var lastPositionZ by mutableStateOf(0f)
    var lastPositionChangeTime by mutableStateOf(0L)
    var isPlayerStuck by mutableStateOf(false)
    var isChunkLoading by mutableStateOf(false)

    fun triggerChunkLoading() {
        if (!isChunkLoading) {
            isChunkLoading = true
            CoroutineScope(Dispatchers.Main).launch {
                delay(650) // Immersive sector compilation delay
                isChunkLoading = false
            }
        }
    }
    
    // Performance Metrics
    var fps by mutableStateOf(60)
    var currentMemory by mutableStateOf(0L) // in MB
    var activeEntityCount by mutableStateOf(0)
    
    // Carrier Cyber Upgrade Matrix State
    var naniteCoresEarned by mutableIntStateOf(1) // Start with 1 core for immediate tactical customization
    var upgradeOverclockLevel by mutableIntStateOf(0)
    var upgradeCloakLevel by mutableIntStateOf(0)
    var upgradeEmpLevel by mutableIntStateOf(0)
    var upgradeFirewallLevel by mutableIntStateOf(0)
    var isUpgradeMatrixOpen by mutableStateOf(false)

    fun purchaseUpgrade(type: String): Boolean {
        val cost = 1
        if (naniteCoresEarned < cost) {
            AudioSynth.playSound(SoundType.ALERT)
            return false
        }
        val maxLevel = 3
        var success = false
        when (type) {
            "overclock" -> if (upgradeOverclockLevel < maxLevel) { upgradeOverclockLevel++; success = true }
            "cloak" -> if (upgradeCloakLevel < maxLevel) { upgradeCloakLevel++; success = true }
            "emp" -> if (upgradeEmpLevel < maxLevel) { upgradeEmpLevel++; success = true }
            "firewall" -> if (upgradeFirewallLevel < maxLevel) { upgradeFirewallLevel++; success = true }
        }
        if (success) {
            naniteCoresEarned -= cost
            triggerMenuHaptic(1.2f)
            AudioSynth.playSound(SoundType.REBOOT)
            addLog("UPGRADE INSTALLED: ${type.uppercase()} MK.${getUpgradeLevel(type)}")
        } else {
            AudioSynth.playSound(SoundType.ALERT)
        }
        return success
    }

    fun getUpgradeLevel(type: String): Int {
        return when (type) {
            "overclock" -> upgradeOverclockLevel
            "cloak" -> upgradeCloakLevel
            "emp" -> upgradeEmpLevel
            "firewall" -> upgradeFirewallLevel
            else -> 0
        }
    }
    
    // Core RPG Status
    val willpower: Int get() = willpowerAccumulator.toInt()
    var isDetected by mutableStateOf(false)
    var detectedByDroneName by mutableStateOf("")
    var alertProgress by mutableStateOf(0f) // 0 to 100 before capture
    var stealthDetectionMeter by mutableStateOf(0f) // 0 to 100 stealth tracking
    var isGameOver by mutableStateOf(false)
    var activeTerminal by mutableStateOf<GameEntity?>(null)
    var terminalUnlockedMessage by mutableStateOf("")
    var gameCompleted by mutableStateOf(false)
    
    // Pause and Debug State
    var isPaused by mutableStateOf(false)
    var isDebugPathDrawing by mutableStateOf(false)
    var solidSurfaces by mutableStateOf(true)
    var structuralLighting by mutableStateOf(true)
    var isNoclip by mutableStateOf(false)
    var isInvincible by mutableStateOf(false)
    var isDashing by mutableStateOf(false)
    var movementVelocity by mutableStateOf(0f)
    
    // Decoy Hologram Node Projection State
    var isDecoyActive by mutableStateOf(false)
    var decoyPosition by mutableStateOf(Vector3D(0f, 0f, 0f))
    var decoyTimeRemaining by mutableFloatStateOf(0f)
    val decoyMaxDuration = 8.0f

    // Willpower Surge Ability State
    var isSurgeActive by mutableStateOf(false)
    var surgeRadius by mutableStateOf(0f)
    var surgeMaxRadius by mutableStateOf(25f)
    var surgeOrigin by mutableStateOf(Vector3D(0f, 0f, 0f))
    var surgeStunCount by mutableStateOf(0)
    
    // Neural Tactical Echo Ping (Sonar Recon) State
    var isNeuralPingActive by mutableStateOf(false)
    var neuralPingRadius by mutableStateOf(0f)
    var neuralPingMaxRadius by mutableStateOf(32f)
    var neuralPingOrigin by mutableStateOf(Vector3D(0f, 0f, 0f))
    var neuralPingDiscoveredCount by mutableStateOf(0)
    var neuralPingTimeRemaining by mutableFloatStateOf(0f)
    
    // Stealth Field Visibility Manager State
    var isStealthFieldActive by mutableStateOf(false)
    var stealthCoverFactor by mutableStateOf(0f) // 0.0 (no cover) to 1.0 (full cover)
    var effectiveDetectionRadius by mutableStateOf(12.0f)
    var nearestObstacleDistance by mutableStateOf(99f)
    
    // Willpower Cooldown Recovery State
    var isRecoveryActive by mutableStateOf(false)
    var recoverySecondsLeft by mutableStateOf(0f)
    var lastMovedTime by mutableStateOf(SystemClock.uptimeMillis())
    var stationaryRecoveryPosX by mutableStateOf(0f)
    var stationaryRecoveryPosZ by mutableStateOf(0f)
    var willpowerAccumulator by mutableFloatStateOf(100f)
        private set

    fun spendWillpower(cost: Float): Boolean {
        if (cost < 0f || !cost.isFinite() || willpowerAccumulator < cost) return false
        willpowerAccumulator -= cost
        return true
    }

    private fun restoreWillpower(amount: Float) {
        willpowerAccumulator = (willpowerAccumulator + amount).coerceIn(0f, 100f)
    }
    
    // Haptic/Tactile Menu Animation State
    var menuHapticTriggerTime by mutableStateOf(0L)
    var menuHapticIntensity by mutableStateOf(0f)
    
    fun triggerMenuHaptic(intensity: Float = 1.0f) {
        menuHapticIntensity = intensity
        menuHapticTriggerTime = SystemClock.uptimeMillis()
    }
    
    // Objective Management System
    val objectives = mutableStateListOf<GameObjective>()
    var activeObjectiveIndex by mutableStateOf(0)
    var objectiveNotification by mutableStateOf<String?>(null)
    var objectiveNotificationSubtitle by mutableStateOf<String?>(null)
    var showObjectiveNotification by mutableStateOf(false)
        private set
    private var notificationUntil = 0L
    private var dashUntil = 0L

    private fun notifyPlayer(title: String, subtitle: String) {
        objectiveNotification = title
        objectiveNotificationSubtitle = subtitle
        showObjectiveNotification = true
        notificationUntil = SystemClock.uptimeMillis() + 2200L
    }

    private var moveForward = 0f
    private var moveStrafe = 0f
    fun setMovementInput(forward: Float, strafe: Float) {
        moveForward = forward.coerceIn(-1f, 1f)
        moveStrafe = strafe.coerceIn(-1f, 1f)
    }
    
    // Dynamic Level & Open-World Spatial Engine
    val level = ProceduralLevel(genesisMode)
    val worldGenerationPlugin = WorldGenerationPlugin(level)
    val openWorldEngine = com.example.spatial.OpenWorldEngine()
    var isSpatialOpenWorldMode by mutableStateOf(false)
    var spatialTelemetry by mutableStateOf(com.example.spatial.SpatialTelemetry())
    var currentFloorIndex by mutableStateOf(0)
    var activeConnectorId by mutableStateOf<String?>(null)
        private set
    val activeConnector get() = GenesisTraversal.connectors.firstOrNull { it.id==activeConnectorId }

    // Genesis uses one directional, nonlethal pulse instead of a ranged damage weapon.
    var impulseCooldown by mutableFloatStateOf(0f)
        private set
    var impulseWaveAge by mutableFloatStateOf(0f)
        private set
    var impulseWaveRange by mutableFloatStateOf(18f)
        private set
    var impulseOrigin by mutableStateOf(Vector3D(0f,0f,0f))
        private set
    var impulseYaw by mutableFloatStateOf(0f)
        private set
    var impulsePitch by mutableFloatStateOf(0f)
        private set
    val isImpulseActive get() = impulseWaveAge>0f
    val canPulse get() = genesisMode && impulseCooldown<=0f && willpower>=ImpulseRules.COST &&
        !isPaused && !isGameOver && activeTerminal==null

    
    // Pathfinding & AI Systems
    private val pathfinders = mutableMapOf<Int, DijkstraPathfinder>()
    val dronePaths = mutableMapOf<String, List<Vector3D>>()
    val dronePathIndices = mutableMapOf<String, Int>()
    private val droneWpIndices = mutableMapOf<String, Int>()
    val shiftGates=ShiftGateField()
    private val sentinelNavigator by lazy { SentinelNavigator(shiftGates) }
    private val sentinelAgents=mutableMapOf<String,SentinelBrain.Agent>()
    internal val resonance=ResonanceField()
    private val gateOccupancy=ShiftGateField.Occupancy { gate ->
        gate.near(camera.x,camera.z,camera.y-1.2f) ||
            level.entities.any { e -> e.active&&e.type==EntityType.DRONE&&
                gate.near(e.position.x,e.position.z,e.position.y-1.5f) }
    }
    private var stepDistance=0f
    private var stepCooldown=0f

    fun resonatorRemaining(id:String):Float=resonance.remaining(id)
    fun resonatorArmed(id:String):Boolean=resonance.armed(id)

    private fun recordFootstep(distance:Float) {
        if(!genesisMode||isInvincible||isNoclip) return
        if(activeConnectorId!=null){stepDistance=0f;return}
        if(distance<=0.001f) return
        stepDistance+=distance
        if(stepDistance<0.85f||stepCooldown>0f) return
        stepDistance=0f
        stepCooldown=0.26f
        resonance.emit(currentFloorIndex,camera.x,camera.z,ResonanceField.stepRadius(distance/0.15f,localStability()),0.65f)
    }
    internal fun sentinelAgent(entity:GameEntity):SentinelBrain.Agent = sentinelAgents.getOrPut(entity.id) {
        val f=getFloorIndexFromY(entity.position.y)
        val patrol=getPatrolWaypoints(f,entity.startPos).map { SentinelBrain.Target(f,it.x,it.z,false) }.toTypedArray()
        SentinelBrain.Agent(entity.morphVariant,f,entity.position.x,entity.position.z,patrol)
    }

    fun getPathfinder(floorIndex: Int): DijkstraPathfinder {
        return pathfinders.getOrPut(floorIndex) {
            val height = level.floorHeights[floorIndex]
            DijkstraPathfinder(level, height)
        }
    }

    fun invalidatePathfinders() {
        pathfinders.clear()
        dronePaths.clear()
        dronePathIndices.clear()
        droneWpIndices.clear()
    }

    fun getFloorIndexFromY(y: Float): Int {
        var closestIndex = 0
        var minDiff = Float.MAX_VALUE
        level.floorHeights.forEachIndexed { index, height ->
            val diff = kotlin.math.abs(height - y)
            if (diff < minDiff) {
                minDiff = diff
                closestIndex = index
            }
        }
        return closestIndex
    }

    fun getPatrolWaypoints(floorIndex: Int,home:Vector3D?=null): List<Vector3D> {
        if (genesisMode) {
            val district=home?.let { GenesisLayout.districtAt(it.x,it.z).id } ?: 0
            val points = when(district) {
                1 -> when(floorIndex) {
                    0 -> listOf(66f to -18f,74f to -12f,82f to -16f,86f to -10f)
                    1 -> listOf(78f to 8f,85f to 8f,88f to 18f,81f to 8f)
                    2 -> listOf(53f to 14f,70f to 14f,85f to 14f,86f to -13f,70f to -13f)
                    else -> listOf(69f to 12f,69f to -10f,64f to -19f,75f to -19f)
                }
                2 -> when(floorIndex) {
                    0 -> listOf(16f to 58f,14f to 66f,20f to 68f,16f to 78f)
                    1 -> listOf(-14f to 60f,-14f to 68f,-14f to 78f,-18f to 65f)
                    else -> listOf(-14f to 60f,-14f to 68f,-14f to 78f,-8f to 78f)
                }
                else -> when(floorIndex) {
                0 -> listOf(24f to 24f, 24f to 8f, 8f to 26f, 15f to 16f)
                1 -> listOf(16f to 2f, 21f to 7f, 15f to -3f, 11f to 4f)
                else -> listOf(4f to 18f, 0f to 17f, 4f to 25f, 0f to 22f)
                }
            }
            return points.map { Vector3D(it.first, DistrictPlan.height(floorIndex)+1.5f,it.second) }
        }
        return when (floorIndex) {
            0 -> listOf(
                Vector3D(-10f, 1.5f, 10f),
                Vector3D(0f, 1.5f, 12f),
                Vector3D(0f, 1.5f, 0f),
                Vector3D(-12f, 1.5f, -10f),
                Vector3D(-12f, 1.5f, 0f),
                Vector3D(12f, 1.5f, 12f),
                Vector3D(12f, 1.5f, 0f)
            )
            1 -> listOf(
                Vector3D(0f, 7.5f, -12f),
                Vector3D(0f, 7.5f, 0f),
                Vector3D(0f, 7.5f, 12f),
                Vector3D(12f, 7.5f, 0f),
                Vector3D(-12f, 7.5f, 0f),
                Vector3D(12f, 7.5f, 8f)
            )
            2 -> listOf(
                Vector3D(8f, 13.5f, 8f),
                Vector3D(0f, 13.5f, 0f),
                Vector3D(0f, 13.5f, 14f),
                Vector3D(-8f, 13.5f, 8f),
                Vector3D(0f, 13.5f, -8f)
            )
            else -> listOf(Vector3D(0f, floorIndex * 6f + 1.5f, 0f))
        }
    }

    fun hasLineOfSight(dronePos: Vector3D, playerPos: Vector3D, floorIndex: Int): Boolean {
        val dx = playerPos.x - dronePos.x
        val dz = playerPos.z - dronePos.z
        val dist = sqrt(dx * dx + dz * dz)
        if (dist > effectiveDetectionRadius) return false
        if(genesisMode&&shiftGates.blocks(dronePos.x,dronePos.z,playerPos.x,playerPos.z,
                dronePos.y,playerPos.y,.12f,.1f))return false
        val steps = kotlin.math.ceil(dist / 0.15f).toInt().coerceAtLeast(1)
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            if (level.isBlocked(dronePos.x + dx * t, dronePos.z + dz * t, level.floorHeights[floorIndex])) return false
        }
        return true
    }

    /** An observed player on a stair supplies only the far landing, not
     * their future position. Agents may pursue it through real geometry. */
    private fun sentinelSight(entity:GameEntity,agent:SentinelBrain.Agent,profile:Reconstitution.Sentinel):SentinelBrain.Target? {
        if(isInvincible || isDashing || localStability()>=.9f)return null
        val dx=camera.x-agent.x; val dz=camera.z-agent.z
        val heading=entity.morphState().heading()
        if(!SentinelBrain.senses(agent.variant,heading,dx,dz,effectiveDetectionRadius*profile.detection))return null
        val playerConnector=activeConnector
        if(playerConnector==null && agent.connector==null && agent.floor==currentFloorIndex) {
            return if(SentinelBrain.clearDeck(agent.floor,agent.x,agent.z,camera.x,camera.z,shiftGates))
                SentinelBrain.Target(currentFloorIndex,camera.x,camera.z,false) else null
        }
        if(playerConnector!=null) {
            val along=playerConnector.along(camera.x,camera.z)
            if(agent.connector==playerConnector.id) {
                val forward=along>=playerConnector.along(agent.x,agent.z)
                val landing=playerConnector.point(if(forward)playerConnector.length+.5f else -.5f)
                return SentinelBrain.Target(if(forward)playerConnector.upper else playerConnector.lower,landing.x,landing.z,true)
            }
            if(agent.connector!=null)return null
            val fromLower=agent.floor==playerConnector.lower && along<=2.5f
            val fromUpper=agent.floor==playerConnector.upper && along>=playerConnector.length-2.5f
            if(!fromLower && !fromUpper)return null
            val mouth=playerConnector.point(if(fromLower)-.5f else playerConnector.length+.5f)
            if(!SentinelBrain.clearDeck(agent.floor,agent.x,agent.z,mouth.x,mouth.z,shiftGates))return null
            val exit=playerConnector.point(if(fromLower)playerConnector.length+.5f else -.5f)
            return SentinelBrain.Target(if(fromLower)playerConnector.upper else playerConnector.lower,exit.x,exit.z,true)
        }
        return null
    }

    private fun updateAuthoredSentinel(entity:GameEntity,coherence:Float,profile:Reconstitution.Sentinel):Boolean {
        val pose=entity.morphState()
        if(entity.stunTimer>0f) {
            entity.stunTimer=(entity.stunTimer-.016f).coerceAtLeast(0f)
            entity.isAlert=false
            entity.isInvestigating=false
            return false
        }
        val slowed=entity.slowTimer>0f
        if(slowed)entity.slowTimer=(entity.slowTimer-.016f).coerceAtLeast(0f)
        val scale=(if(slowed)ImpulseRules.SLOW_MULTIPLIER else 1f)*(1f-coherence*profile.susceptibility)
        val dx=entity.position.x-camera.x;val dz=entity.position.z-camera.z
        if(dx*dx+dz*dz>52f*52f) {
            sentinelAgents[entity.id]?.interrupt()
            entity.isAlert=false
            entity.isInvestigating=false
            pose.advance(.016f,scale,false,0f,0f)
            return false
        }
        val agent=sentinelAgent(entity)
        val decoy=if(agent.connector==null && isDecoyActive && LevelLayout.isOnFloor(decoyPosition.y,DistrictPlan.height(agent.floor)) &&
            SentinelBrain.senses(agent.variant,pose.heading(),decoyPosition.x-agent.x,decoyPosition.z-agent.z,22f) &&
            SentinelBrain.clearDeck(agent.floor,agent.x,agent.z,decoyPosition.x,decoyPosition.z,shiftGates))
            SentinelBrain.Target(agent.floor,decoyPosition.x,decoyPosition.z,false) else null
        val player=if(decoy==null)sentinelSight(entity,agent,profile) else null
        val seen=decoy?:player
        val alert=seen!=null||agent.alerted()
        val event=if(!alert&&agent.connector==null&&coherence<.83f)
            resonance.listen(agent.floor,agent.x,agent.z,agent.variant,agent.lastHeardSerial,shiftGates) else null
        val heard=event?.let {
            agent.lastHeardSerial=it.serial
            SentinelBrain.Target(it.floor,it.x,it.z,false)
        }
        val investigating=!alert&&(heard!=null||agent.investigating())
        val speed=profile.speed(alert,coherence)*(if(slowed)ImpulseRules.SLOW_MULTIPLIER else 1f)*
            SentinelBrain.cadence(agent.variant,alert,pose.phase())*(if(investigating)1.15f else 1f)
        val previous=entity.position
        agent.tick(.016f,seen,heard,coherence,speed,sentinelNavigator)
        entity.position=Vector3D(agent.x,agent.height+1.5f,agent.z)
        entity.isAlert=agent.alerted()
        entity.isInvestigating=agent.investigating()
        val mx=entity.position.x-previous.x;val mz=entity.position.z-previous.z
        pose.advance(.016f,scale,entity.isAlert,mx,mz)
        if(mx*mx+mz*mz<.000001f)pose.sweep(.016f,scale)
        return player!=null&&coherence<.83f
    }

    // Sound loop tracking
    private var lastFootstepTime = 0L

    init {
        resetGame()
    }

    fun initObjectives() {
        objectives.clear()
        if (genesisMode) {
            activeObjectiveIndex = 0
            showObjectiveNotification = false
            objectiveNotification = null
            objectiveNotificationSubtitle = null
            return
        }
        objectives.add(
            GameObjective(
                id = "decrypt_f0",
                title = "1. OVERRIDE SECURITY HUB",
                description = "Locate F0: SUBGRID CONTROL TERMINAL in the West Room (Left Lab). Tap Action to hack it.",
                targetPosition = Vector3D(-12f, 0.5f, -8f),
                floorIndex = 0,
                range = 3.5f,
                targetEntityId = "terminal_f0_power"
            )
        )
        objectives.add(
            GameObjective(
                id = "absorb_f0",
                title = "2. RETRIEVE NEURAL AMPLIFIER",
                description = "Go to the East Room (Right Vault) and absorb the glowing WILLPOWER AMPLIFIER CORE.",
                targetPosition = Vector3D(12f, 1f, -12f),
                floorIndex = 0,
                range = 2.0f,
                targetEntityId = "upgrade_f0_will"
            )
        )
        objectives.add(
            GameObjective(
                id = "ascend_f1",
                title = "3. ASCEND TO FLOOR 1",
                description = "Navigate to the Central Nano-Lift and activate the elevator to ascend to F1.",
                targetPosition = Vector3D(0f, 0f, 0f),
                floorIndex = 0,
                range = 3.0f,
                targetEntityId = "elevator_center"
            )
        )
        objectives.add(
            GameObjective(
                id = "reactor_f1",
                title = "4. INTERFACE WITH REACTOR CONSOLE",
                description = "Secure F1: NANO-REACTOR CONSOLE in the East Room to bypass subgrid gridlocks.",
                targetPosition = Vector3D(12f, 6.5f, 8f),
                floorIndex = 1,
                range = 3.5f,
                targetEntityId = "terminal_f1_reactor"
            )
        )
        objectives.add(
            GameObjective(
                id = "ascend_f2",
                title = "5. ASCEND TO FLOOR 2",
                description = "Return to the Central Nano-Lift and ascend to F2: Mother-Node Sanctum.",
                targetPosition = Vector3D(0f, 6f, 0f),
                floorIndex = 1,
                range = 3.0f,
                targetEntityId = "elevator_center"
            )
        )
        objectives.add(
            GameObjective(
                id = "hack_hivecore",
                title = "6. OVERLINK THE MOTHER-NODE",
                description = "Reach F2: HIVEMIND MOTHER-NODE in the North Sanctum to complete the override.",
                targetPosition = Vector3D(0f, 12.5f, 14f),
                floorIndex = 2,
                range = 3.5f,
                targetEntityId = "terminal_f2_hivecore"
            )
        )
        activeObjectiveIndex = 0
        showObjectiveNotification = false
        objectiveNotification = null
        objectiveNotificationSubtitle = null
    }

    private fun triggerObjectiveCompleted(objective: GameObjective) {
        if (objectives.getOrNull(activeObjectiveIndex) !== objective || objective.isCompleted) return
        objective.isCompleted = true
        activeObjectiveIndex++
        notifyPlayer("OBJECTIVE SECURED", objective.title)
        AudioSynth.playSound(SoundType.REBOOT)
        if (activeObjectiveIndex >= objectives.size) gameCompleted = true
    }

    private fun checkObjectiveProgress() {
        if (genesisMode) return
        val objective = objectives.getOrNull(activeObjectiveIndex) ?: return
        if (objective.floorIndex != currentFloorIndex || objective.targetEntityId == "elevator_center") return
        val target = level.entities.firstOrNull { it.id == objective.targetEntityId } ?: return
        if (!target.active) triggerObjectiveCompleted(objective)
    }

    /** One authoritative terminal action, including its cost and associated barrier. */
    fun tryOverrideTerminal(terminal: GameEntity): Boolean {
        if (genesisMode) return activateGenesisSource(terminal)
        if (isGameOver || isPaused || gameCompleted || activeTerminal !== terminal ||
            !terminal.active || terminal.type != EntityType.TERMINAL ||
            !LevelLayout.isOnFloor(terminal.position.y, level.floorHeights[currentFloorIndex]) ||
            getDistanceToPlayer(terminal.position) >= terminal.range ||
            !spendWillpower(25f)) return false
        terminal.active = false
        val field = level.entities.firstOrNull {
            it.type == EntityType.FORCEFIELD && it.active &&
                LevelLayout.isOnFloor(it.position.y, level.floorHeights[currentFloorIndex])
        }
        field?.active = false
        terminalUnlockedMessage = if (field != null) "SEC-GRID DISABLED" else "SUBGRID REBOOTED"
        invalidatePathfinders()
        activeTerminal = null
        checkObjectiveProgress()
        triggerMenuHaptic(1.0f)
        AudioSynth.playSound(SoundType.REBOOT)
        return true
    }

    /** Open authored information or a source. No AI/network dependency. */
    fun interactWithTarget(): Boolean {
        if (isGameOver || gameCompleted || isPaused || activeTerminal != null) return false
        val target=getTargetEntityInRange() ?: return false
        if (target.type == EntityType.ELEVATOR) { setMovementInput(0f,0f);tryActivateElevator(); return true }
        if (target.type != EntityType.TERMINAL) return false
        val gateIndex=if(genesisMode) ShiftGateField.controlIndex(target.id) else -1
        if(gateIndex>=0) {
            if(!shiftGates.toggle(gateIndex,gateOccupancy)) {
                notifyPlayer("SHUTTER BLOCKED","Clear the doorway")
                return false
            }
            val gate=ShiftGateField.gate(gateIndex)
            notifyPlayer(if(shiftGates.targetOpen(gateIndex)) "SHUTTER OPENING" else "SHUTTER CLOSING",gate.label)
            AudioSynth.playSound(SoundType.SCANNER)
            triggerMenuHaptic(.45f)
            return true
        }
        if(genesisMode&&ResonanceField.isDevice(target.id)) {
            val local=genesis?.stabilityAt(target.position.x,target.position.z) ?: 0f
            if(!resonance.arm(target.id,local)) {
                notifyPlayer("RESONATOR COOLING", "${kotlin.math.ceil(resonance.remaining(target.id)).toInt()}s until ready")
                return false
            }
            notifyPlayer("RESONATOR ARMED", "Move away before the vibration")
            triggerMenuHaptic(0.45f)
            AudioSynth.playSound(SoundType.SCANNER)
            return true
        }
        setMovementInput(0f,0f)
        activeTerminal=target
        if (genesis?.read(target.id)==true) addLog("ARCHIVE RECOVERED: ${target.name}")
        triggerMenuHaptic(0.8f)
        AudioSynth.playSound(SoundType.SCANNER)
        return true
    }

    private fun activateGenesisSource(terminal: GameEntity): Boolean {
        val world=genesis ?: return false
        if (isGameOver || isPaused || activeTerminal !== terminal || !terminal.active ||
            world.source(terminal.id)==null || world.isActivated(terminal.id) ||
            getTargetEntityInRange() !== terminal) return false
        if (!world.activate(terminal.id)) return false
        terminal.active=false
        activeTerminal=null
        restoreWillpower(25f)
        naniteCoresEarned++
        addLog("SOURCE ONLINE: ${terminal.name}")
        notifyPlayer("SOURCE ONLINE", "Stabilization wave spreading")
        AudioSynth.playSound(SoundType.REBOOT)
        return true
    }

    fun resetGame() {
        camera = Camera(x = 0f, y = 1.2f, z = if (genesisMode) -28f else -12f, yaw = 0f, pitch = 0f)
        level.generate(1337L)
        worldGenerationPlugin.clear()
        if (!genesisMode) worldGenerationPlugin.update(camera.x, camera.z)
        genesis?.let { world ->
            world.restoreSettled()
            level.entities.forEach { entity ->
                if (world.isActivated(entity.id)) entity.active=false
                if (entity.id.startsWith("memory_")) entity.active=world.available(entity.id)
                if (entity.type==EntityType.DRONE && world.stabilityAt(entity.position.x,entity.position.z)>0.95f) entity.active=false
            }
            districtSettled=world.network.allLiving()
            world.checkpointSource()?.let { anchor ->
                if(!GenesisLayout.isBlocked(anchor.x,anchor.z,anchor.floor))
                    camera=Camera(x=anchor.x,y=DistrictPlan.height(anchor.floor)+1.2f,z=anchor.z,yaw=0f,pitch=0f)
            }
        }
        isSpatialOpenWorldMode = false
        spatialTelemetry = com.example.spatial.SpatialTelemetry()
        gameTime = 0f
        audioSignal = 0f
        terminalLogs.clear()
        naniteCoresEarned = 1
        upgradeOverclockLevel = 0
        upgradeCloakLevel = 0
        upgradeEmpLevel = 0
        upgradeFirewallLevel = 0
        isUpgradeMatrixOpen = false
        isDecoyActive = false
        decoyTimeRemaining = 0f
        dashUntil = 0L
        notificationUntil = 0L
        setMovementInput(0f, 0f)
        lastIntendedMoveTime = 0L
        lastPositionX = camera.x
        lastPositionZ = camera.z
        lastPositionChangeTime = SystemClock.uptimeMillis()
        isPlayerStuck = false
        isChunkLoading = false
        willpowerAccumulator = 100f
        isRecoveryActive = false
        recoverySecondsLeft = 0f
        lastMovedTime = SystemClock.uptimeMillis()
        stationaryRecoveryPosX = camera.x
        stationaryRecoveryPosZ = camera.z
        isDetected = false
        detectedByDroneName = ""
        alertProgress = 0f
        stealthDetectionMeter = 0f
        isGameOver = false
        activeTerminal = null
        terminalUnlockedMessage = ""
        gameCompleted = false
        currentFloorIndex = if(genesisMode) getFloorIndexFromY(camera.y) else 0
        activeConnectorId=null
        impulseCooldown=0f
        impulseWaveAge=0f
        impulseWaveRange=ImpulseRules.BASE_RANGE
        isSurgeActive = false
        surgeRadius = 0f
        surgeStunCount = 0
        isNeuralPingActive = false
        neuralPingRadius = 0f
        neuralPingDiscoveredCount = 0
        neuralPingTimeRemaining = 0f
        isStealthFieldActive = false
        stealthCoverFactor = 0f
        effectiveDetectionRadius = 12.0f
        nearestObstacleDistance = 99f
        
        isPaused = false
        isDebugPathDrawing = false
        isNoclip = false
        isInvincible = false
        isDashing = false
        movementVelocity = 0f
        
        dronePaths.clear()
        dronePathIndices.clear()
        droneWpIndices.clear()
        pathfinders.clear()
        sentinelAgents.clear()
        resonance.reset()
        shiftGates.reset()
        stepDistance=0f
        stepCooldown=0f

        initObjectives()
    }

    // Handles movement in 3D relative to yaw orientation
    fun movePlayer(forward: Float, strafe: Float) {
        if (isGameOver || gameCompleted || isPaused || activeTerminal != null) return

        if (forward != 0f || strafe != 0f) {
            lastIntendedMoveTime = SystemClock.uptimeMillis()
        }

        val speedMultiplier = 1.0f + (upgradeOverclockLevel * 0.15f)
        val speed = (if (isDashing) 0.38f else 0.15f) * speedMultiplier
        val cosYaw = cos(camera.yaw)
        val sinYaw = sin(camera.yaw)

        // Translate movement vector based on looking direction
        val inputLength = sqrt(forward * forward + strafe * strafe).coerceAtLeast(1f)
        val dx = (strafe * cosYaw + forward * sinYaw) * speed / inputLength
        val dz = (-strafe * sinYaw + forward * cosYaw) * speed / inputLength

        val startMoveX=camera.x;val startMoveZ=camera.z
        val newX = camera.x + dx
        val newZ = camera.z + dz
        val currentFloorY = level.floorHeights[currentFloorIndex]

        if (isNoclip) {
            camera.x = newX
            camera.z = newZ
            if(genesisMode) {
                activeConnectorId=null
                camera.y=currentFloorY+1.2f
            }
        } else if(genesisMode) {
            // Real continuous elevation and rail/edge collision, shared by dash.
            advanceGenesis(newX,camera.z)
            advanceGenesis(camera.x,newZ)
        } else {
            // Wall & Bounds Collision detection
            if (genesisMode || (newX in -19.5f..19.5f && newZ in -19.5f..19.5f)) {
                // Check partition boundaries (rooms)
                if (!checkWallCollision(newX, camera.z, currentFloorY)) {
                    camera.x = newX
                }
                if (!checkWallCollision(camera.x, newZ, currentFloorY)) {
                    camera.z = newZ
                }
            }
        }

        val moved=sqrt((camera.x-startMoveX)*(camera.x-startMoveX)+(camera.z-startMoveZ)*(camera.z-startMoveZ))
        recordFootstep(moved)
        // Trigger step sounds periodically
        val now = SystemClock.uptimeMillis()
        if (moved>0.001f && now - lastFootstepTime > 400) {
            AudioSynth.playSound(SoundType.FOOTSTEP)
            lastFootstepTime = now
        }
    }

    // Preserve wall sliding and move as far as the obstacle allows, even
    // when overclock or an active dash increases the normal walking speed.
    private fun advanceGenesis(x:Float,z:Float) {
        val startX=camera.x; val startZ=camera.z
        val dx=x-startX; val dz=z-startZ
        val count=kotlin.math.ceil(sqrt(dx*dx+dz*dz)/0.10f).toInt().coerceAtLeast(1)
        for(i in 1..count) {
            val t=i.toFloat()/count
            if(!tryGenesisStep(startX+dx*t,startZ+dz*t))break
        }
    }

    private fun tryGenesisStep(x:Float,z:Float): Boolean {
        if(kotlin.math.abs(x-camera.x)+kotlin.math.abs(z-camera.z)<0.00001f) return true
        val surface=GenesisTraversal.step(currentFloorIndex,activeConnectorId,camera.x,camera.z,x,z,shiftGates) ?: return false
        camera.x=x
        camera.z=z
        camera.y=surface.height+1.2f
        currentFloorIndex=surface.floor
        activeConnectorId=surface.connector
        return true
    }

    fun rotateCamera(deltaYaw: Float, deltaPitch: Float) {
        if (isGameOver || gameCompleted || isPaused || activeTerminal != null) return
        
        camera.yaw += deltaYaw * 0.005f
        camera.pitch = (camera.pitch + deltaPitch * 0.005f).coerceIn(-1.4f, 1.4f)
    }

    // Wall collision checking on horizontal plane
    private fun checkWallCollision(x: Float, z: Float, y: Float): Boolean =
        level.isBlocked(x,z,y)||(genesisMode&&shiftGates.blocks(x,z,x,z,y,y,.25f,1.65f))

    // Process elevator activation
    fun tryActivateElevator() {
        if (isGameOver || gameCompleted || isPaused || activeTerminal != null) return
        if (genesisMode) {
            val target = getTargetEntityInRange() ?: return
            val lift = GenesisLayout.allLifts.firstOrNull { it.id == target.id && it.floor == currentFloorIndex } ?: return
            if(genesis?.available(lift.id)!=true) return
            val destY = level.floorHeights[lift.destination]
            if (level.isBlocked(lift.x,lift.z,destY)) return
            setMovementInput(0f,0f)
            currentFloorIndex=lift.destination
            activeConnectorId=null
            camera.x=lift.x; camera.z=lift.z; camera.y=destY+1.2f
            lastPositionX=camera.x; lastPositionZ=camera.z
            stationaryRecoveryPosX=camera.x; stationaryRecoveryPosZ=camera.z
            notifyPlayer("LEVEL ${DistrictPlan.label(lift.destination)}", "Lift transfer complete")
            AudioSynth.playSound(SoundType.SCANNER)
            return
        }
        val elevator = level.entities.firstOrNull { it.type == EntityType.ELEVATOR && it.active } ?: return
        if (getDistanceToPlayer(elevator.position) >= elevator.range) return
        val objective = objectives.getOrNull(activeObjectiveIndex)
        if (objective == null || objective.targetEntityId != elevator.id ||
            objective.floorIndex != currentFloorIndex) {
            notifyPlayer("LIFT LOCKED", "Complete the current objective first.")
            return
        }
        val nextFloorIndex = currentFloorIndex + 1
        if (nextFloorIndex !in level.floorHeights.indices) return
        currentFloorIndex = nextFloorIndex
        camera.y = level.floorHeights[nextFloorIndex] + 1.2f
        elevator.position = Vector3D(0f, level.floorHeights[nextFloorIndex], 0f)
        triggerObjectiveCompleted(objective)
        AudioSynth.playSound(SoundType.SCANNER)
    }

    // Moves the player back 2 steps and unfreezes if stuck / game over
    fun recoverPlayerPosition() {
        if (isGameOver || gameCompleted || isPaused || !isPlayerStuck) return
        isPlayerStuck = false
        triggerMenuHaptic(1.0f)
        AudioSynth.playSound(SoundType.SCANNER)
        
        // Move backward along the camera's current heading
        val cosYaw = cos(camera.yaw)
        val sinYaw = sin(camera.yaw)
        
        // Move backward by 2 steps (2 * 0.3f = 0.6f)
        val backDistance = -0.6f
        val dx = sinYaw * backDistance
        val dz = cosYaw * backDistance
        
        val low=if(genesisMode) GenesisLayout.minCoordinate+1f else -level.gridBound+1f
        val high=if(genesisMode) GenesisLayout.maxCoordinate-1f else level.gridBound-1f
        val candidateX = (camera.x + dx).coerceIn(low,high)
        val candidateZ = (camera.z + dz).coerceIn(low,high)
        if(genesisMode) advanceGenesis(candidateX,candidateZ)
        else if (!level.isBlocked(candidateX,candidateZ,level.floorHeights[currentFloorIndex])) {
            camera.x = candidateX
            camera.z = candidateZ
        }
        
        // Reset movement tracking timestamps to avoid immediate re-stalling
        lastPositionX = camera.x
        lastPositionZ = camera.z
        lastPositionChangeTime = SystemClock.uptimeMillis()
        
        terminalUnlockedMessage = "COGNITIVE OVERRIDE: SECTOR RE-ALIGNED"
        android.util.Log.d("GameEngine", "RECOVERY_TRIGGERED - Player moved back 2 steps. New position: x=${camera.x}, z=${camera.z}")
    }

    // Check interaction ranges
    fun getTargetEntityInRange(): GameEntity? {
        if(genesisMode && activeConnectorId!=null) return null
        val currentFloorY = level.floorHeights[currentFloorIndex]
        return level.entities.asSequence().filter {
            it.active && (it.type == EntityType.TERMINAL || it.type == EntityType.ELEVATOR) &&
                LevelLayout.isOnFloor(it.position.y, currentFloorY) &&
                getDistanceToPlayer(it.position) < it.range &&
                (!genesisMode || hasInteractionPath(it.position, currentFloorY))
        }.minByOrNull { getDistanceToPlayer(it.position) }
    }

    private fun hasInteractionPath(pos: Vector3D, floorY: Float): Boolean {
        if(shiftGates.blocks(camera.x,camera.z,pos.x,pos.z,floorY+.8f,floorY+.8f,.15f,.1f))return false
        val steps=kotlin.math.ceil(getDistanceToPlayer(pos)/0.2f).toInt().coerceAtLeast(1)
        for(i in 1 until steps) {
            val t=i.toFloat()/steps
            if(level.isBlocked(camera.x+(pos.x-camera.x)*t,camera.z+(pos.z-camera.z)*t,floorY,0.15f)) return false
        }
        return true
    }

    // Standard tick update loop (runs on game coroutine)
    fun updateTicks() {
        val now = SystemClock.uptimeMillis()
        if (showObjectiveNotification && now >= notificationUntil) showObjectiveNotification = false
        if (isDashing && now >= dashUntil) isDashing = false
        if (isGameOver || gameCompleted || isPaused || activeTerminal != null) return
        gameTime += 0.016f
        if(genesisMode){
            resonance.tick(.016f)
            if(shiftGates.tick(.016f,gateOccupancy)>0)notifyPlayer("SHUTTER REOPENING","Obstruction detected")
            stepCooldown=(stepCooldown-.016f).coerceAtLeast(0f)
        }
        if (moveForward != 0f || moveStrafe != 0f) movePlayer(moveForward, moveStrafe)

        // Calculate exact movement velocity since last tick
        val actualDist = sqrt((camera.x - lastPositionX) * (camera.x - lastPositionX) + (camera.z - lastPositionZ) * (camera.z - lastPositionZ))
        val targetVelocity = if (actualDist > 0.001f) actualDist else 0f
        val rawNormalized = (targetVelocity / 0.38f).coerceIn(0f, 1f)
        movementVelocity = movementVelocity * 0.82f + rawNormalized * 0.18f

        // Collision diagnostics only; no per-frame Logcat spam.
        val currentFloorY = level.floorHeights[currentFloorIndex]
        val isColliding = checkWallCollision(camera.x, camera.z, currentFloorY)
        if (isColliding && !genesisMode) {
            android.util.Log.w("GameEngine", "BOUNDARY_COLLISION - Player is colliding with wall boundary at x=${camera.x}, z=${camera.z}")
        }

        // 3. Stall Detection & Auto-Recovery (2-second check)
        if (lastIntendedMoveTime > 0L && now - lastIntendedMoveTime < 500) {
            val distMoved = sqrt((camera.x - lastPositionX) * (camera.x - lastPositionX) + (camera.z - lastPositionZ) * (camera.z - lastPositionZ))
            if (distMoved > 0.002f) {
                // Moving successfully
                lastPositionX = camera.x
                lastPositionZ = camera.z
                lastPositionChangeTime = now
                isPlayerStuck = false
            } else {
                // Trying to move but trapped/stuck
                if (!genesisMode && now - lastPositionChangeTime > 2000) {
                    android.util.Log.w("GameEngine", "AUTO_RECOVERY - Player stuck at (${camera.x}, ${camera.z}) for 2s. Executing auto-recovery.")
                    isPlayerStuck = true
                    recoverPlayerPosition()
                }
            }
        } else {
            // Player is not currently attempting movement
            lastPositionX = camera.x
            lastPositionZ = camera.z
            lastPositionChangeTime = now
        }

        if (!genesisMode) worldGenerationPlugin.update(camera.x, camera.z, this)
        if(impulseCooldown>0f) impulseCooldown=(impulseCooldown-0.016f).coerceAtLeast(0f)
        if(impulseWaveAge>0f) impulseWaveAge=if(impulseWaveAge+0.016f>=ImpulseRules.WAVE_DURATION) 0f else impulseWaveAge+0.016f

        genesis?.let { world ->
            world.tick(0.016f)
            // Memory assets are preauthored and never regenerate the geometry cache.
            // Only the availability flag changes after the reconstruction fade.
            for(entity in level.entities) if(entity.id.startsWith("memory_") && !entity.active && world.available(entity.id)) {
                entity.active=true
                if(entity.id.endsWith("_log")) {
                    addLog("MEMORY RECOVERED: ${GenesisLayout.districtAt(entity.position.x,entity.position.z).name}")
                }
            }
            if (world.network.allLiving() && !districtSettled) {
                districtSettled=true
                notifyPlayer("LIFE RETURNS", "All districts reconstituted. Explore freely.")
                addLog("GOD TECH — LIFE RETURNS")
            }
            if (localStability()>0.9f) restoreWillpower(0.10f)
        }

        // Update Stealth Field visibility manager based on proximity to wireframe obstacles
        updateStealthField()

        // Expand Willpower Surge radial shockwave
        if (isSurgeActive) {
            surgeRadius += 45f * 0.016f
            if (surgeRadius >= surgeMaxRadius) {
                isSurgeActive = false
            }
        }

        // Expand Neural Tactical Echo Ping wave
        if (isNeuralPingActive) {
            neuralPingRadius += 50f * 0.016f
            if (neuralPingRadius >= neuralPingMaxRadius) {
                isNeuralPingActive = false
            }
        }
        if (neuralPingTimeRemaining > 0f) {
            neuralPingTimeRemaining = (neuralPingTimeRemaining - 0.016f).coerceAtLeast(0f)
        }

        // Update Nanite Decoy Hologram timer
        if (isDecoyActive) {
            decoyTimeRemaining = (decoyTimeRemaining - 0.016f).coerceAtLeast(0f)
            if (decoyTimeRemaining <= 0f) {
                isDecoyActive = false
                addLog("DECOY HOLOGRAM SIGNAL COLLAPSED")
            }
        }

        var closestDroneDistance = 100f
        var detectionDrone: GameEntity? = null

        level.entities.forEach { entity ->
            if (!entity.active) return@forEach

            when (entity.type) {
                EntityType.DRONE -> {
                    val coherence=genesis?.stabilityAt(entity.position.x,entity.position.z) ?: 0f
                    // Only explicitly authored Genesis variants get specialised pursuit.
                    // Generic (variant=-1) entities retain original default speeds.
                    val profile=if(genesisMode && entity.morphVariant>=0) Reconstitution.sentinel(entity.morphVariant) else null
                    if (genesisMode && coherence>0.95f) {
                        entity.active=false
                        entity.isAlert=false
                        entity.isInvestigating=false
                        dronePaths.remove(entity.id)
                        sentinelAgents.remove(entity.id)
                        return@forEach
                    }
                    if(profile!=null) {
                        if(updateAuthoredSentinel(entity,coherence,profile)) {
                            val d=getDistanceToPlayer(entity.position)
                            if(d<closestDroneDistance){closestDroneDistance=d;detectionDrone=entity}
                        }
                        return@forEach
                    }
                    if (entity.stunTimer > 0f) {
                        // Nanobot entity is stunned by Willpower Surge EMP pulse
                        entity.stunTimer = (entity.stunTimer - 0.016f).coerceAtLeast(0f)
                        entity.isAlert = false
                        dronePaths.remove(entity.id)
                        if(!genesisMode) entity.rotationAngle += 0.25f // Legacy glitching spin; Genesis freezes the shape.
                    } else {
                        // Slow timer begins only after the freeze phase is over.
                        val previousDronePosition=entity.position
                        val slowed=entity.slowTimer>0f
                        if(slowed) entity.slowTimer=(entity.slowTimer-0.016f).coerceAtLeast(0f)
                        entity.rotationAngle += if(slowed) 0.018f else 0.05f
                        
                        if(genesisMode) {
                            val dx=entity.position.x-camera.x; val dz=entity.position.z-camera.z
                            if(dx*dx+dz*dz>52f*52f) {
                                if(entity.isAlert) { entity.isAlert=false; dronePaths.remove(entity.id); dronePathIndices.remove(entity.id) }
                                entity.morphState().advance(0.016f,(if(slowed) ImpulseRules.SLOW_MULTIPLIER else 1f)*(1f-coherence*(profile?.susceptibility ?: 0f)),false,0f,0f)
                                return@forEach
                            }
                        }
                        val droneFloorIndex = getFloorIndexFromY(entity.position.y)
                        val playerPos = Vector3D(camera.x, camera.y, camera.z)
                        val sameFloor = (droneFloorIndex == currentFloorIndex)
                        
                        // Check if drone can see active decoy hologram
                        var canSeeDecoy = false
                        if (sameFloor && isDecoyActive && LevelLayout.isOnFloor(decoyPosition.y, currentFloorY)) {
                            val dxDecoy = entity.position.x - decoyPosition.x
                            val dzDecoy = entity.position.z - decoyPosition.z
                            val dDecoy = kotlin.math.sqrt(dxDecoy * dxDecoy + dzDecoy * dzDecoy)
                            if (dDecoy < 22f && hasLineOfSight(entity.position, decoyPosition, droneFloorIndex)) {
                                canSeeDecoy = true
                            }
                        }

                        var canSeePlayer = false
                        if (sameFloor && !isInvincible && !isDashing && !canSeeDecoy && (!genesisMode || localStability()<0.9f)) {
                            val d = getDistanceToPlayer(entity.position)
                            val los = hasLineOfSight(entity.position, playerPos, droneFloorIndex)
                            if (los && d < effectiveDetectionRadius*(profile?.detection ?: 1f)) { // Reduced detection radius when near wireframe obstacles
                                canSeePlayer = true
                            }
                        }
                        
                        // Pathfinding and Target Management based on alert/detection/decoy state
                        if (canSeeDecoy) {
                            entity.isAlert = true
                            val path = dronePaths[entity.id]
                            val pathIndex = dronePathIndices[entity.id] ?: 0
                            val pathTarget = path?.lastOrNull()
                            
                            val needsRecalc = path == null || path.isEmpty() || pathIndex >= path.size || 
                                              pathTarget == null || (kotlin.math.sqrt((pathTarget.x - decoyPosition.x)*(pathTarget.x - decoyPosition.x) + (pathTarget.z - decoyPosition.z)*(pathTarget.z - decoyPosition.z)) > 1.5f)
                            
                            if (needsRecalc) {
                                val pathfinder = getPathfinder(droneFloorIndex)
                                val newPath = pathfinder.findPath(entity.position, decoyPosition)
                                dronePaths[entity.id] = newPath
                                dronePathIndices[entity.id] = 0
                            }
                        } else if (canSeePlayer) {
                            entity.isAlert = true
                            val path = dronePaths[entity.id]
                            val pathIndex = dronePathIndices[entity.id] ?: 0
                            val pathTarget = path?.lastOrNull()
                            
                            // Recalculate if no path, finished, or if player has moved far from current path destination
                            val needsRecalc = path == null || path.isEmpty() || pathIndex >= path.size || 
                                              pathTarget == null || (kotlin.math.sqrt((pathTarget.x - playerPos.x)*(pathTarget.x - playerPos.x) + (pathTarget.z - playerPos.z)*(pathTarget.z - playerPos.z)) > 1.5f)
                            
                            if (needsRecalc) {
                                val pathfinder = getPathfinder(droneFloorIndex)
                                val newPath = pathfinder.findPath(entity.position, playerPos)
                                dronePaths[entity.id] = newPath
                                dronePathIndices[entity.id] = 0
                            }
                        } else {
                            val path = dronePaths[entity.id]
                            val pathIndex = dronePathIndices[entity.id] ?: 0
                            
                            if (entity.isAlert) {
                                // If we can't see the player anymore, and we have reached last known player pos
                                if (path == null || path.isEmpty() || pathIndex >= path.size) {
                                    entity.isAlert = false
                                    dronePaths.remove(entity.id)
                                }
                            } else {
                                // Normal patrol waypoint logic
                                if (path == null || path.isEmpty() || pathIndex >= path.size) {
                                    val waypoints = getPatrolWaypoints(droneFloorIndex,entity.startPos)
                                    val currentWpIdx = droneWpIndices[entity.id] ?: -1
                                    val nextWpIdx = (currentWpIdx + 1) % waypoints.size
                                    droneWpIndices[entity.id] = nextWpIdx
                                    
                                    val targetWp = waypoints[nextWpIdx]
                                    val pathfinder = getPathfinder(droneFloorIndex)
                                    val newPath = pathfinder.findPath(entity.position, targetWp)
                                    
                                    dronePaths[entity.id] = newPath
                                    dronePathIndices[entity.id] = 0
                                }
                            }
                        }
                        
                        // Move the Drone along its active path
                        val activePath = dronePaths[entity.id]
                        var activePathIndex = dronePathIndices[entity.id] ?: 0
                        
                        if (activePath != null && activePathIndex < activePath.size) {
                            val targetNode = activePath[activePathIndex]
                            val dx = targetNode.x - entity.position.x
                            val dz = targetNode.z - entity.position.z
                            val dist = kotlin.math.sqrt(dx * dx + dz * dz)
                            
                            if (dist < 0.4f) {
                                dronePathIndices[entity.id] = activePathIndex + 1
                            } else {
                                // Nanobots travel faster when alert/detecting the player
                                val baseSpeed=profile?.speed(entity.isAlert,coherence) ?: (if(entity.isAlert) 3.2f else 1.8f)
                                val speed = baseSpeed * (if(slowed) ImpulseRules.SLOW_MULTIPLIER else 1f)
                                val step = speed * 0.016f
                                val ratio = (step / dist).coerceAtMost(1.0f)
                                val nextX=entity.position.x+dx*ratio
                                val nextZ=entity.position.z+dz*ratio
                                if(!genesisMode || !level.isBlocked(nextX,nextZ,DistrictPlan.height(droneFloorIndex))) {
                                    entity.position=Vector3D(nextX,entity.position.y,nextZ)
                                } else {
                                    dronePaths.remove(entity.id)
                                    dronePathIndices.remove(entity.id)
                                }
                            }
                        }
                        
                        // All shape, turn and tension animation uses the same
                        // simulation clock as locomotion. Stunned branch never advances it.
                        if(genesisMode) entity.morphState().advance(0.016f,
                            (if(slowed) ImpulseRules.SLOW_MULTIPLIER else 1f)*(1f-coherence*(profile?.susceptibility ?: 0f)),entity.isAlert,
                            entity.position.x-previousDronePosition.x,
                            entity.position.z-previousDronePosition.z)
                        // Track player detection alert level
                        if (canSeePlayer) {
                            val d = getDistanceToPlayer(entity.position)
                            if (d < closestDroneDistance) {
                                closestDroneDistance = d
                                detectionDrone = entity
                            }
                        }
                    }
                }
                EntityType.FORCEFIELD -> {
                    // Oscillating laser barrier ranges
                    entity.rotationAngle += 0.02f
                    // Touch detection
                    if (LevelLayout.isOnFloor(entity.position.y, currentFloorY) && !isInvincible) {
                        val d = getDistanceToPlayer(entity.position)
                        if (d < entity.range) {
                            // Crossing forcefield without deactivating causes instant alert!
                            alertProgress = 100f
                            isGameOver = true
                            AudioSynth.playSound(SoundType.ALERT)
                        }
                    }
                }
                EntityType.UPGRADE -> {
                    // Slowly rotate upgrade core
                    entity.rotationAngle += 0.03f
                    // Automatic collection
                    if (kotlin.math.abs(entity.position.y - currentFloorY) < 2.0f) {
                        val d = getDistanceToPlayer(entity.position)
                        if (d < entity.range) {
                            entity.active = false
                            restoreWillpower(40f)
                            naniteCoresEarned += 1
                            AudioSynth.playSound(SoundType.REBOOT)
                            addLog("ABSORBED WILLPOWER AMPLIFIER (+40 WP, +1 NANITE CORE)")
                        }
                    }
                }
                else -> {}
            }
        }

        // Stealth and Alert Logic
        if (detectionDrone != null) {
            val d = closestDroneDistance
            isDetected = true
            detectedByDroneName = detectionDrone!!.name
            
            // Alert increases faster the closer the player is
            val alertSpeed = when {
                d < 2.0f -> 4.5f
                d < 3.5f -> 2.0f
                d < 5.0f -> 1.0f
                else -> 0.4f
            }
            alertProgress = (alertProgress + alertSpeed * (if (genesisMode) 0.45f else 1f)).coerceAtMost(100f)
            
            // Fills up as player remains in line of sight
            val stealthSpeed = when {
                d < 2.0f -> 5.0f
                d < 3.5f -> 3.2f
                d < 5.0f -> 2.0f
                else -> 1.0f
            }
            stealthDetectionMeter = (stealthDetectionMeter + stealthSpeed).coerceAtMost(100f)
            
            if (alertProgress >= 100f) {
                isGameOver = true
                AudioSynth.playSound(SoundType.ALERT)
            }
        } else {
            coolAlert()
            // Stealth detection meter cools down when not in line of sight
            stealthDetectionMeter = (stealthDetectionMeter - 1.2f).coerceAtLeast(0f)
        }

        // Impede willpower based on stealth detection meter level (reduced by Cognitive Firewall upgrade)
        if (stealthDetectionMeter > 0f && !isInvincible) {
            val firewallReduction = 1.0f - (upgradeFirewallLevel * 0.22f)
            val drainAmount = (stealthDetectionMeter / 100f) * 0.32f * firewallReduction
            restoreWillpower(-drainAmount)
        }

        // Only successful interactions/collection advance the mission, never mere proximity.
        if (!isGameOver) checkObjectiveProgress()

        // Cooldown-based Willpower Recovery Check
        val inZone = isInDroneDetectionZone()
        val hasMoved = kotlin.math.abs(camera.x - stationaryRecoveryPosX) > 0.005f || 
                       kotlin.math.abs(camera.z - stationaryRecoveryPosZ) > 0.005f
                       
        if (hasMoved || inZone) {
            stationaryRecoveryPosX = camera.x
            stationaryRecoveryPosZ = camera.z
            lastMovedTime = now
            isRecoveryActive = false
            recoverySecondsLeft = 0f
        } else {
            val stationaryDurationMs = now - lastMovedTime
            if (stationaryDurationMs >= 5000L) {
                isRecoveryActive = true
                recoverySecondsLeft = 5.0f
                if (willpower < 100) {
                    restoreWillpower(0.25f)
                }
            } else {
                isRecoveryActive = false
                recoverySecondsLeft = stationaryDurationMs / 1000f
            }
        }

        // Read Memory usage (Performance optimization target)
        val runtime = Runtime.getRuntime()
        currentMemory = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        activeEntityCount = level.entities.count { it.active }
        audioSignal = getNanobotSignalInterference()
    }

    fun triggerDash() {
        if (isGameOver || gameCompleted || isPaused || activeTerminal != null || isDashing) return
        val dashCost = (20 - upgradeCloakLevel * 2).coerceAtLeast(10)
        if (spendWillpower(dashCost.toFloat())) {
            isDashing = true
            
            // Thrust forward in direction of camera yaw
            val cosYaw = cos(camera.yaw)
            val sinYaw = sin(camera.yaw)
            val leapDist = 2.5f * (1.0f + upgradeOverclockLevel * 0.15f)
            val dx = sinYaw * leapDist
            val dz = cosYaw * leapDist
            val dashStartX=camera.x;val dashStartZ=camera.z
            val targetX = camera.x + dx
            val targetZ = camera.z + dz
            val currentFloorY = level.floorHeights[currentFloorIndex]
            
            if (isNoclip) {
                camera.x = targetX
                camera.z = targetZ
                if(genesisMode) { activeConnectorId=null; camera.y=currentFloorY+1.2f }
            } else {
                val startX = camera.x
                val startZ = camera.z
                val steps = kotlin.math.ceil(leapDist / 0.15f).toInt().coerceAtLeast(1)
                for (step in 1..steps) {
                    val ratio = step.toFloat() / steps
                    val stepX = startX + dx * ratio
                    val stepZ = startZ + dz * ratio
                    if(genesisMode) {
                        if(!tryGenesisStep(stepX,stepZ)) break
                    } else if (!checkWallCollision(stepX, stepZ, currentFloorY) && stepX in -19.5f..19.5f && stepZ in -19.5f..19.5f) {
                        camera.x = stepX
                        camera.z = stepZ
                    } else {
                        break
                    }
                }
            }
            
            val actualLeap=sqrt((camera.x-dashStartX)*(camera.x-dashStartX)+(camera.z-dashStartZ)*(camera.z-dashStartZ))
            if(genesisMode&&!isInvincible&&!isNoclip&&activeConnectorId==null&&actualLeap>.25f) {
                resonance.emit(currentFloorIndex,camera.x,camera.z,ResonanceField.damp(16f,localStability()),1.1f)
                stepDistance=0f
                stepCooldown=.26f
            }
            AudioSynth.playSound(SoundType.SCANNER)
            
            dashUntil = SystemClock.uptimeMillis() + 1200L + upgradeCloakLevel * 500L
        } else {
            AudioSynth.playSound(SoundType.ALERT)
        }
    }

    fun triggerImpulse() {
        if(!canPulse || !spendWillpower(ImpulseRules.COST.toFloat())) return
        impulseOrigin=Vector3D(camera.x,camera.y,camera.z)
        impulseYaw=camera.yaw
        impulsePitch=camera.pitch
        impulseWaveRange=ImpulseRules.BASE_RANGE+upgradeEmpLevel*2f
        impulseWaveAge=0.001f
        impulseCooldown=ImpulseRules.COOLDOWN
        val aim=ImpulseRules.direction(impulseYaw,impulsePitch)
        val floor=currentFloorIndex
        var hits=0
        for(entity in level.entities) {
            if(!entity.active || entity.type!=EntityType.DRONE) continue
            val agent=sentinelAgents[entity.id]
            if(agent?.connector!=null) {
                if(agent.connector!=activeConnectorId) {
                    val c=GenesisTraversal.connectors.firstOrNull { it.id==agent.connector } ?: continue
                    val along=c.along(agent.x,agent.z)
                    if(!(floor==c.lower && along<2.5f || floor==c.upper && along>c.length-2.5f))continue
                }
            } else if((agent?.floor?:getFloorIndexFromY(entity.position.y))!=floor)continue
            if(!ImpulseRules.inCone(impulseOrigin,aim,entity.position,impulseWaveRange)) continue
            // Trace against authored walls, not radar detection distance. Open air is not a wall.
            if(!ImpulseRules.clearWalls(impulseOrigin,entity.position,floor) ||
                (genesisMode&&shiftGates.blocks(impulseOrigin.x,impulseOrigin.z,entity.position.x,entity.position.z,
                    impulseOrigin.y,entity.position.y,.15f,.1f))) continue
            entity.stunTimer=maxOf(entity.stunTimer,ImpulseRules.FREEZE+upgradeEmpLevel*0.5f)
            entity.slowTimer=maxOf(entity.slowTimer,ImpulseRules.SLOW+upgradeEmpLevel*1f)
            entity.isAlert=false
            entity.isInvestigating=false
            dronePaths.remove(entity.id)
            dronePathIndices.remove(entity.id)
            sentinelAgents[entity.id]?.interrupt()
            hits++
        }
        triggerMenuHaptic(0.55f)
        AudioSynth.playSound(SoundType.REBOOT)
        notifyPlayer(if(hits>0) "PULSE · $hits STALLED" else "PULSE", "Freeze followed by slow recovery")
    }

    fun triggerWillpowerSurge() {
        if(genesisMode) { triggerImpulse(); return }
        if (isGameOver || gameCompleted || isPaused || activeTerminal != null) return
        if (willpower < 15) {
            triggerMenuHaptic(0.3f)
            AudioSynth.playSound(SoundType.SCANNER)
            notifyPlayer("SURGE FAILED: LOW WILLPOWER", "Requires at least 15% Willpower Coupling")
            return
        }

        val consumedWillpower = willpower
        // Deplete current willpower gauge completely
        spendWillpower(willpowerAccumulator)

        val playerPos = Vector3D(camera.x, camera.y, camera.z)
        
        // Scale radial pulse max radius and stun duration based on depleted willpower + EMP upgrades
        val empRadiusMultiplier = 1.0f + (upgradeEmpLevel * 0.25f)
        val maxRadius = (12f + (consumedWillpower / 100f) * 28f) * empRadiusMultiplier
        val stunDurationSeconds = (4.0f + (consumedWillpower / 100f) * 8.0f) * (1.0f + upgradeEmpLevel * 0.3f)

        surgeOrigin = playerPos
        surgeMaxRadius = maxRadius
        surgeRadius = 0.5f
        isSurgeActive = true

        var stunnedCount = 0
        level.entities.forEach { entity ->
            if (entity.active && entity.type == EntityType.DRONE) {
                val dx = entity.position.x - playerPos.x
                val dy = entity.position.y - playerPos.y
                val dz = entity.position.z - playerPos.z
                val dist = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
                if (dist <= maxRadius) {
                    entity.stunTimer = stunDurationSeconds
                    entity.isAlert = false
                    dronePaths.remove(entity.id)
                    stunnedCount++
                }
            }
        }

        surgeStunCount = stunnedCount

        triggerMenuHaptic(1.0f)
        AudioSynth.playSound(SoundType.REBOOT)

        notifyPlayer("WILLPOWER SURGE UNLEASHED!", "Depleted $consumedWillpower% WP | EMP Pulse Stunned $stunnedCount Nanobots (${String.format("%.1f", stunDurationSeconds)}s)")
    }

    fun triggerDecoyHologram() {
        if (isGameOver || gameCompleted || isPaused || activeTerminal != null || isDecoyActive) return
        val cost = (15 - upgradeCloakLevel * 2).coerceAtLeast(5)
        if (willpower < cost) {
            triggerMenuHaptic(0.3f)
            AudioSynth.playSound(SoundType.ALERT)
            notifyPlayer("DECOY FAILED: LOW WILLPOWER", "Requires at least $cost% Willpower Coupling")
            return
        }

        if (!spendWillpower(cost.toFloat())) return

        val cosYaw = cos(camera.yaw)
        val sinYaw = sin(camera.yaw)
        val decoyDist = 3.0f
        val dx = sinYaw * decoyDist
        val dz = cosYaw * decoyDist
        val low=if(genesisMode) GenesisLayout.minCoordinate+1.5f else -level.gridBound+1.5f
        val high=if(genesisMode) GenesisLayout.maxCoordinate-1.5f else level.gridBound-1.5f
        var spawnX = (camera.x + dx).coerceIn(low,high)
        var spawnZ = (camera.z + dz).coerceIn(low,high)
        val currentFloorY = level.floorHeights[currentFloorIndex]

        if(genesisMode) {
            val targetX=spawnX; val targetZ=spawnZ
            spawnX=camera.x; spawnZ=camera.z
            for(i in 1..15) {
                val t=i/15f
                val x=camera.x+(targetX-camera.x)*t; val z=camera.z+(targetZ-camera.z)*t
                if(level.isBlocked(x,z,currentFloorY)) break
                spawnX=x; spawnZ=z
            }
        }
        decoyPosition = Vector3D(spawnX, currentFloorY + 1.2f, spawnZ)
        decoyTimeRemaining = decoyMaxDuration + (upgradeCloakLevel * 2.0f)
        isDecoyActive = true

        triggerMenuHaptic(1.0f)
        AudioSynth.playSound(SoundType.REBOOT)
        addLog("DECOY HOLOGRAM DEPLOYED [3M AHEAD]")
        notifyPlayer("NANITE DECOY HOLOGRAM PROJECTED", "Hostile patrols lured to synthetic decoy coordinate")
    }

    fun triggerNeuralEchoPing() {
        if (isGameOver || gameCompleted || isPaused || activeTerminal != null) return
        if (willpower < 10) {
            triggerMenuHaptic(0.3f)
            AudioSynth.playSound(SoundType.ALERT)
            notifyPlayer("PING FAILED: LOW WILLPOWER", "Requires at least 10% Willpower Coupling")
            return
        }

        if (!spendWillpower(10f)) return

        val playerPos = Vector3D(camera.x, camera.y, camera.z)
        neuralPingOrigin = playerPos
        neuralPingMaxRadius = 32f
        neuralPingRadius = 0.5f
        isNeuralPingActive = true
        neuralPingTimeRemaining = 6.0f

        val currentFloorY = level.floorHeights[currentFloorIndex]
        val detected = level.entities.filter {
            it.active &&
            kotlin.math.abs(it.position.y - currentFloorY) < 2.5f &&
            getDistanceToPlayer(it.position) <= neuralPingMaxRadius
        }.size

        neuralPingDiscoveredCount = detected
        triggerMenuHaptic(0.75f)
        AudioSynth.playSound(SoundType.SCANNER)

        notifyPlayer("NEURAL ECHO PING EMITTED", "$detected SIGNATURES HIGHLIGHTED (32M RECON SCAN)")
    }

    fun updateStealthField() {
        val floorIndex = currentFloorIndex
        val pX=camera.x; val pZ=camera.z
        val minCoord=if(genesisMode) GenesisLayout.minCoordinate.toFloat() else -level.gridBound
        val maxCoord=if(genesisMode) GenesisLayout.maxCoordinate.toFloat() else level.gridBound
        val gridMax=(maxCoord-minCoord).toInt()
        val centerGx=((pX-minCoord).coerceIn(0f,gridMax.toFloat())).toInt()
        val centerGz=((pZ-minCoord).coerceIn(0f,gridMax.toFloat())).toInt()
        var minDistance=99f
        val pathfinder=if(genesisMode) null else getPathfinder(floorIndex)
        for(gx in centerGx-2..centerGx+2) for(gz in centerGz-2..centerGz+2) {
            if(gx !in 0..gridMax || gz !in 0..gridMax) continue
            val tileX=gx+minCoord; val tileZ=gz+minCoord
            val blocked=if(genesisMode) level.isBlocked(tileX,tileZ,level.floorHeights[floorIndex])
                else !pathfinder!!.isTileWalkable(gx,gz)
            if(blocked) {
                val dx=pX-tileX; val dz=pZ-tileZ
                minDistance=minOf(minDistance,sqrt(dx*dx+dz*dz))
            }
        }

        if(genesisMode)for(i in 0 until ShiftGateField.count()){
            val g=ShiftGateField.gate(i)
            if(g.floor!=floorIndex||shiftGates.passable(i))continue
            val dx=pX-pX.coerceIn(g.x1,g.x2);val dz=pZ-pZ.coerceIn(g.z1,g.z2)
            minDistance=minOf(minDistance,sqrt(dx*dx+dz*dz))
        }
        // Check distance to nearby wireframe interactive structures & obstacles (Terminals, Doors, Elevators, Forcefields)
        level.entities.forEach { entity ->
            if (entity.active && (!genesisMode||ShiftGateField.controlIndex(entity.id)<0) &&
                (entity.type == EntityType.TERMINAL || entity.type == EntityType.DOOR || entity.type == EntityType.ELEVATOR || entity.type == EntityType.FORCEFIELD)) {
                val dx = pX - entity.position.x
                val dz = pZ - entity.position.z
                val dist = kotlin.math.sqrt(dx * dx + dz * dz)
                if (dist < minDistance) {
                    minDistance = dist
                }
            }
        }
        
        nearestObstacleDistance = minDistance
        
        // Stealth Field engages when player is standing near wireframe geometry obstacles (within 2.8 meters)
        if (minDistance <= 2.8f) {
            val factor = ((2.8f - minDistance) / 1.8f).coerceIn(0f, 1f)
            val wasActive = isStealthFieldActive
            stealthCoverFactor = factor
            isStealthFieldActive = factor > 0.05f
            effectiveDetectionRadius = 12.0f * (1.0f - factor * 0.55f) // 12.0m base detection radius reduced down to ~5.4m
            
            if (!wasActive && isStealthFieldActive && !isGameOver) {
                triggerMenuHaptic(0.3f)
            }
        } else {
            stealthCoverFactor = 0f
            isStealthFieldActive = false
            effectiveDetectionRadius = 12.0f
        }
    }

    /**
     * Calculates current nanobot signal interference percentage (0% to 100%).
     * Driven by drone proximity, alert levels, willpower drain, and EMP surges.
     */
    fun getNanobotSignalInterference(): Float {
        var baseInterference = 5f // Ambient background static

        // 1. Drone Proximity
        val pX = camera.x
        val pZ = camera.z
        var nearestDroneDist = 99f
        level.entities.forEach { entity ->
            if (entity.active && entity.type == EntityType.DRONE &&
                LevelLayout.isOnFloor(entity.position.y, level.floorHeights[currentFloorIndex])) {
                val dx = pX - entity.position.x
                val dz = pZ - entity.position.z
                val dist = kotlin.math.sqrt(dx * dx + dz * dz)
                if (dist < nearestDroneDist) {
                    nearestDroneDist = dist
                }
            }
        }

        if (nearestDroneDist < 18f) {
            val proximityFactor = ((18f - nearestDroneDist) / 18f).coerceIn(0f, 1f)
            baseInterference += proximityFactor * 45f
        }

        // 2. Alert & Detection State
        if (isDetected) {
            baseInterference += 35f
        }
        baseInterference += (alertProgress / 100f) * 20f

        // 3. Willpower Cognitive Noise
        val willpowerDrain = (100f - willpower) / 100f
        baseInterference += willpowerDrain * 18f

        // 4. Willpower EMP Surge Spike
        if (isSurgeActive) {
            baseInterference += 60f
        }

        // 5. Stealth Field Dampening Effect
        if (isStealthFieldActive) {
            baseInterference -= stealthCoverFactor * 15f
        }

        return (baseInterference * (if (genesisMode) 1f - localStability()*0.9f else 1f)).coerceIn(0f, 100f)
    }

    /**
     * Converts interference percentage to signal strength in dBm (-115 dBm clear to -35 dBm jammed).
     */
    fun getNanobotSignalDbm(): Float {
        val interference = getNanobotSignalInterference()
        return -115f + (interference / 100f) * 80f
    }

    fun isInDroneDetectionZone(): Boolean {
        if (isDetected) return true
        val currentFloorY = level.floorHeights[currentFloorIndex]
        val rangeMultiplier = (1.0f - stealthCoverFactor * 0.5f)
        return level.entities.any { entity ->
            entity.active &&
            entity.type == EntityType.DRONE &&
            kotlin.math.abs(entity.position.y - currentFloorY) < 2.0f &&
            getDistanceToPlayer(entity.position) <= (entity.range * rangeMultiplier)
        }
    }

    private fun coolAlert() {
        isDetected = false
        alertProgress = (alertProgress - 0.5f).coerceAtLeast(0f)
    }

    fun getDistanceToPlayer(pos: Vector3D): Float {
        val dx = camera.x - pos.x
        val dz = camera.z - pos.z
        return sqrt(dx * dx + dz * dz)
    }
}
