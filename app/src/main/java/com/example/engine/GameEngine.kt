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

class GameEngine {
    // Player Camera State
    var camera by mutableStateOf(Camera(x = 0f, y = 1.2f, z = -12f, yaw = 0f, pitch = 0f))
    var gameTime by mutableFloatStateOf(0f)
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
    var willpower by mutableStateOf(100)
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
    var isDebugPathDrawing by mutableStateOf(true)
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
    var willpowerAccumulator = 100f
    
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
    
    // Dynamic Level & Open-World Spatial Engine
    val level = ProceduralLevel()
    val worldGenerationPlugin = WorldGenerationPlugin(level)
    val openWorldEngine = com.example.spatial.OpenWorldEngine()
    var isSpatialOpenWorldMode by mutableStateOf(false)
    var spatialTelemetry by mutableStateOf(com.example.spatial.SpatialTelemetry())
    var currentFloorIndex by mutableStateOf(0)
    
    // Pathfinding & AI Systems
    private val pathfinders = mutableMapOf<Int, DijkstraPathfinder>()
    val dronePaths = mutableMapOf<String, List<Vector3D>>()
    val dronePathIndices = mutableMapOf<String, Int>()
    private val droneWpIndices = mutableMapOf<String, Int>()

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

    fun getPatrolWaypoints(floorIndex: Int): List<Vector3D> {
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
        if (isSpatialOpenWorldMode) {
            return openWorldEngine.hasLineOfSight(dronePos, playerPos)
        }
        val dx = playerPos.x - dronePos.x
        val dz = playerPos.z - dronePos.z
        val dist = kotlin.math.sqrt(dx * dx + dz * dz)
        
        if (dist > effectiveDetectionRadius) return false
        
        // Step along the ray in small increments
        val steps = (dist / 0.25f).toInt()
        val pathfinder = getPathfinder(floorIndex)
        
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val px = dronePos.x + dx * t
            val pz = dronePos.z + dz * t
            
            val gx = ((px + 20f).coerceIn(0f, 40f).toInt())
            val gz = ((pz + 20f).coerceIn(0f, 40f).toInt())
            
            if (!pathfinder.isTileWalkable(gx, gz)) {
                return false
            }
        }
        return true
    }

    // Sound loop tracking
    private var lastFootstepTime = 0L

    init {
        resetGame()
    }

    fun initObjectives() {
        objectives.clear()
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

    fun triggerObjectiveCompleted(objective: GameObjective) {
        if (showObjectiveNotification) return
        objectiveNotification = "OBJECTIVE SECURED"
        objectiveNotificationSubtitle = objective.title
        showObjectiveNotification = true
        AudioSynth.playSound(SoundType.REBOOT)
        
        CoroutineScope(Dispatchers.Main).launch {
            delay(3500)
            showObjectiveNotification = false
            activeObjectiveIndex++
            if (activeObjectiveIndex >= objectives.size) {
                gameCompleted = true
            }
        }
    }

    fun resetGame() {
        level.generate(1337L)
        worldGenerationPlugin.clear()
        worldGenerationPlugin.update(camera.x, camera.z)
        openWorldEngine.buildOpenWorld(1337L)
        lastIntendedMoveTime = 0L
        lastPositionX = camera.x
        lastPositionZ = camera.z
        lastPositionChangeTime = SystemClock.uptimeMillis()
        isPlayerStuck = false
        isChunkLoading = false
        camera = Camera(x = 0f, y = 1.2f, z = -12f, yaw = 0f, pitch = 0f)
        willpower = 100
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
        currentFloorIndex = 0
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
        isDebugPathDrawing = true
        isNoclip = false
        isInvincible = false
        isDashing = false
        movementVelocity = 0f
        
        dronePaths.clear()
        dronePathIndices.clear()
        droneWpIndices.clear()
        pathfinders.clear()

        initObjectives()
    }

    // Handles movement in 3D relative to yaw orientation
    fun movePlayer(forward: Float, strafe: Float) {
        if (isGameOver || isPaused || activeTerminal != null) return

        if (forward != 0f || strafe != 0f) {
            lastIntendedMoveTime = SystemClock.uptimeMillis()
        }

        val speedMultiplier = 1.0f + (upgradeOverclockLevel * 0.15f)
        val speed = (if (isDashing) 0.38f else 0.15f) * speedMultiplier
        val cosYaw = cos(camera.yaw)
        val sinYaw = sin(camera.yaw)

        // Translate movement vector based on looking direction
        val dx = (strafe * cosYaw + forward * sinYaw) * speed
        val dz = (-strafe * sinYaw + forward * cosYaw) * speed

        val newX = camera.x + dx
        val newZ = camera.z + dz
        val currentFloorY = level.floorHeights[currentFloorIndex]

        if (isNoclip) {
            camera.x = newX
            camera.z = newZ
        } else {
            // Wall & Bounds Collision detection
            if (newX in -19.5f..19.5f && newZ in -19.5f..19.5f) {
                // Check partition boundaries (rooms)
                if (!checkWallCollision(newX, camera.z, currentFloorY)) {
                    camera.x = newX
                }
                if (!checkWallCollision(camera.x, newZ, currentFloorY)) {
                    camera.z = newZ
                }
            }
        }

        // Trigger step sounds periodically
        val now = SystemClock.uptimeMillis()
        if ((forward != 0f || strafe != 0f) && now - lastFootstepTime > 400) {
            AudioSynth.playSound(SoundType.FOOTSTEP)
            lastFootstepTime = now
        }
    }

    fun rotateCamera(deltaYaw: Float, deltaPitch: Float) {
        if (isGameOver || isPaused || activeTerminal != null) return
        
        camera.yaw += deltaYaw * 0.005f
        camera.pitch = (camera.pitch + deltaPitch * 0.005f).coerceIn(-1.4f, 1.4f)
    }

    // Wall collision checking on horizontal plane
    private fun checkWallCollision(x: Float, z: Float, y: Float): Boolean {
        // Lab room partition walls
        if (y == 0f || y == 6f || y == 12f) {
            // Left lab room: X: -16 to -8, Z: -16 to -4
            if (x in -16.2f..-7.8f && z in -16.2f..-3.8f) {
                // Must be inside or outside - cannot cross the wall boundary
                val wasOutsideX = camera.x < -16.2f || camera.x > -7.8f
                val wasOutsideZ = camera.z < -16.2f || camera.z > -3.8f
                if (wasOutsideX || wasOutsideZ) return true
            }
            // Right Vault room: X: 8 to 16, Z: 8 to 16
            if (x in 7.8f..16.2f && z in 7.8f..16.2f) {
                val wasOutsideX = camera.x < 7.8f || camera.x > 16.2f
                val wasOutsideZ = camera.z < 7.8f || camera.z > 16.2f
                if (wasOutsideX || wasOutsideZ) return true
            }
        }
        return false
    }

    // Process elevator activation
    fun tryActivateElevator() {
        val elevator = level.entities.firstOrNull { it.type == EntityType.ELEVATOR } ?: return
        val dist = getDistanceToPlayer(elevator.position)
        if (dist < elevator.range) {
            // Move player to next floor!
            val nextFloorIndex = (currentFloorIndex + 1) % level.floorHeights.size
            currentFloorIndex = nextFloorIndex
            
            // Instantly transition player's vertical position
            val targetY = level.floorHeights[nextFloorIndex] + 1.2f
            camera.y = targetY
            elevator.position = Vector3D(0f, level.floorHeights[nextFloorIndex], 0f)
            
            AudioSynth.playSound(SoundType.SCANNER)
        }
    }

    // Moves the player back 2 steps and unfreezes if stuck / game over
    fun recoverPlayerPosition() {
        if (isGameOver) {
            isGameOver = false // Unfreeze if game was over or crashed due to boundary trigger
        }
        isPaused = false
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
        
        camera = Camera(
            x = (camera.x + dx).coerceIn(-19f, 19f),
            y = camera.y,
            z = (camera.z + dz).coerceIn(-19f, 19f),
            yaw = camera.yaw,
            pitch = camera.pitch
        )
        
        // Reset movement tracking timestamps to avoid immediate re-stalling
        lastPositionX = camera.x
        lastPositionZ = camera.z
        lastPositionChangeTime = SystemClock.uptimeMillis()
        
        terminalUnlockedMessage = "COGNITIVE OVERRIDE: SECTOR RE-ALIGNED"
        android.util.Log.d("GameEngine", "RECOVERY_TRIGGERED - Player moved back 2 steps. New position: x=${camera.x}, z=${camera.z}")
    }

    // Check interaction ranges
    fun getTargetEntityInRange(): GameEntity? {
        val currentFloorY = level.floorHeights[currentFloorIndex]
        return level.entities.firstOrNull {
            it.active && 
            kotlin.math.abs(it.position.y - currentFloorY) < 2.0f && 
            getDistanceToPlayer(it.position) < it.range
        }
    }

    // Standard tick update loop (runs on game coroutine)
    fun updateTicks() {
        val now = SystemClock.uptimeMillis()
        
        // Calculate exact movement velocity since last tick
        val actualDist = sqrt((camera.x - lastPositionX) * (camera.x - lastPositionX) + (camera.z - lastPositionZ) * (camera.z - lastPositionZ))
        val targetVelocity = if (actualDist > 0.001f) actualDist else 0f
        val rawNormalized = (targetVelocity / 0.38f).coerceIn(0f, 1f)
        movementVelocity = movementVelocity * 0.82f + rawNormalized * 0.18f

        // 1. Log player position every frame as requested
        android.util.Log.d("GameEngine", "FRAME_LOG - Player pos: x=${camera.x}, y=${camera.y}, z=${camera.z}, floor=$currentFloorIndex, yaw=${camera.yaw}")

        // 2. Check if player is stuck/colliding with a boundary wall
        val currentFloorY = level.floorHeights[currentFloorIndex]
        val isColliding = checkWallCollision(camera.x, camera.z, currentFloorY)
        if (isColliding) {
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
                if (now - lastPositionChangeTime > 2000) {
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

        if (isGameOver || isPaused) return

        worldGenerationPlugin.update(camera.x, camera.z, this)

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
                    if (entity.stunTimer > 0f) {
                        // Nanobot entity is stunned by Willpower Surge EMP pulse
                        entity.stunTimer = (entity.stunTimer - 0.016f).coerceAtLeast(0f)
                        entity.isAlert = false
                        dronePaths.remove(entity.id)
                        entity.rotationAngle += 0.25f // Glitching rapid spin
                    } else {
                        // Slowly oscillate rotation angle for drone rendering
                        entity.rotationAngle += 0.05f
                        
                        val droneFloorIndex = getFloorIndexFromY(entity.position.y)
                        val playerPos = Vector3D(camera.x, camera.y, camera.z)
                        val sameFloor = (droneFloorIndex == currentFloorIndex)
                        
                        // Check if drone can see active decoy hologram
                        var canSeeDecoy = false
                        if (sameFloor && isDecoyActive) {
                            val dxDecoy = entity.position.x - decoyPosition.x
                            val dzDecoy = entity.position.z - decoyPosition.z
                            val dDecoy = kotlin.math.sqrt(dxDecoy * dxDecoy + dzDecoy * dzDecoy)
                            if (dDecoy < 22f && hasLineOfSight(entity.position, decoyPosition, droneFloorIndex)) {
                                canSeeDecoy = true
                            }
                        }

                        var canSeePlayer = false
                        if (sameFloor && !isInvincible && !isDashing && !canSeeDecoy) {
                            val d = getDistanceToPlayer(entity.position)
                            val los = hasLineOfSight(entity.position, playerPos, droneFloorIndex)
                            if (los && d < effectiveDetectionRadius) { // Reduced detection radius when near wireframe obstacles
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
                                    val waypoints = getPatrolWaypoints(droneFloorIndex)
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
                                val speed = if (entity.isAlert) 3.2f else 1.8f
                                val step = speed * 0.016f
                                val ratio = (step / dist).coerceAtMost(1.0f)
                                entity.position = Vector3D(
                                    entity.position.x + dx * ratio,
                                    entity.position.y,
                                    entity.position.z + dz * ratio
                                )
                            }
                        }
                        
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
                    if (kotlin.math.abs(entity.position.y - currentFloorY) < 2.0f && !isInvincible) {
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
                            willpower = (willpower + 40).coerceAtMost(100)
                            willpowerAccumulator = willpower.toFloat()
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
            alertProgress = (alertProgress + alertSpeed).coerceAtMost(100f)
            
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
            willpowerAccumulator = (willpowerAccumulator - drainAmount).coerceAtLeast(0f)
            willpower = willpowerAccumulator.toInt()
        }

        // Objective Management System: Check progress
        if (activeObjectiveIndex < objectives.size) {
            val activeObjective = objectives[activeObjectiveIndex]
            if (currentFloorIndex == activeObjective.floorIndex) {
                var completedByAction = false
                if (activeObjective.targetEntityId != null) {
                    val targetEnt = level.entities.firstOrNull { it.id == activeObjective.targetEntityId }
                    if (targetEnt != null) {
                        if (activeObjective.targetEntityId.startsWith("terminal") && !targetEnt.active) {
                            completedByAction = true
                        }
                        if (activeObjective.targetEntityId.startsWith("upgrade") && !targetEnt.active) {
                            completedByAction = true
                        }
                    }
                }

                val dx = camera.x - activeObjective.targetPosition.x
                val dz = camera.z - activeObjective.targetPosition.z
                val dist = kotlin.math.sqrt(dx * dx + dz * dz)
                
                val reached = if (activeObjective.targetEntityId == "elevator_center") {
                    currentFloorIndex != activeObjective.floorIndex
                } else {
                    dist < activeObjective.range
                }

                if (reached || completedByAction) {
                    activeObjective.isCompleted = true
                    triggerObjectiveCompleted(activeObjective)
                }
            }
        }

        // Check if player solved the hivemind core (F2 Core Terminal is active and cleared)
        val motherNode = level.entities.firstOrNull { it.id == "terminal_f2_hivecore" }
        if (motherNode != null && !motherNode.active) {
            gameCompleted = true
        }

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
            willpowerAccumulator = willpower.toFloat()
        } else {
            val stationaryDurationMs = now - lastMovedTime
            if (stationaryDurationMs >= 5000L) {
                isRecoveryActive = true
                recoverySecondsLeft = 5.0f
                if (willpower < 100) {
                    willpowerAccumulator = (willpowerAccumulator + 0.25f).coerceAtMost(100f)
                    willpower = willpowerAccumulator.toInt()
                }
            } else {
                isRecoveryActive = false
                recoverySecondsLeft = stationaryDurationMs / 1000f
            }
        }

        // Read Memory usage (Performance optimization target)
        val runtime = Runtime.getRuntime()
        currentMemory = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        activeEntityCount = level.entities.filter { it.active }.size + level.lines.size
    }

    fun triggerDash() {
        if (isGameOver || isPaused || activeTerminal != null || isDashing) return
        val dashCost = (20 - upgradeCloakLevel * 2).coerceAtLeast(10)
        if (willpower >= dashCost) {
            willpowerAccumulator = (willpowerAccumulator - dashCost.toFloat()).coerceAtLeast(0f)
            willpower = willpowerAccumulator.toInt()
            isDashing = true
            
            // Thrust forward in direction of camera yaw
            val cosYaw = cos(camera.yaw)
            val sinYaw = sin(camera.yaw)
            val leapDist = 2.5f * (1.0f + upgradeOverclockLevel * 0.15f)
            val dx = sinYaw * leapDist
            val dz = cosYaw * leapDist
            val targetX = camera.x + dx
            val targetZ = camera.z + dz
            val currentFloorY = level.floorHeights[currentFloorIndex]
            
            if (isNoclip) {
                camera.x = targetX
                camera.z = targetZ
            } else {
                val steps = 5
                for (step in 1..steps) {
                    val ratio = step.toFloat() / steps
                    val stepX = camera.x + dx * ratio
                    val stepZ = camera.z + dz * ratio
                    if (!checkWallCollision(stepX, stepZ, currentFloorY) && stepX in -19.5f..19.5f && stepZ in -19.5f..19.5f) {
                        camera.x = stepX
                        camera.z = stepZ
                    } else {
                        break
                    }
                }
            }
            
            AudioSynth.playSound(SoundType.SCANNER)
            
            CoroutineScope(Dispatchers.Main).launch {
                val cloakDurationMs = (1200L + upgradeCloakLevel * 500L)
                delay(cloakDurationMs) // cloaked duration in ms
                isDashing = false
            }
        } else {
            AudioSynth.playSound(SoundType.ALERT)
        }
    }

    fun triggerWillpowerSurge() {
        if (isGameOver || isPaused || activeTerminal != null) return
        if (willpower < 15) {
            triggerMenuHaptic(0.3f)
            AudioSynth.playSound(SoundType.SCANNER)
            objectiveNotification = "SURGE FAILED: LOW WILLPOWER"
            objectiveNotificationSubtitle = "Requires at least 15% Willpower Coupling"
            showObjectiveNotification = true
            return
        }

        val consumedWillpower = willpower
        // Deplete current willpower gauge completely
        willpowerAccumulator = 0f
        willpower = 0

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

        objectiveNotification = "WILLPOWER SURGE UNLEASHED!"
        objectiveNotificationSubtitle = "Depleted $consumedWillpower% WP | EMP Pulse Stunned $stunnedCount Nanobots (${String.format("%.1f", stunDurationSeconds)}s)"
        showObjectiveNotification = true
    }

    fun triggerDecoyHologram() {
        if (isGameOver || isPaused || activeTerminal != null || isDecoyActive) return
        val cost = (15 - upgradeCloakLevel * 2).coerceAtLeast(5)
        if (willpower < cost) {
            triggerMenuHaptic(0.3f)
            AudioSynth.playSound(SoundType.ALERT)
            objectiveNotification = "DECOY FAILED: LOW WILLPOWER"
            objectiveNotificationSubtitle = "Requires at least $cost% Willpower Coupling"
            showObjectiveNotification = true
            return
        }

        willpowerAccumulator = (willpowerAccumulator - cost).coerceAtLeast(0f)
        willpower = willpowerAccumulator.toInt()

        val cosYaw = cos(camera.yaw)
        val sinYaw = sin(camera.yaw)
        val decoyDist = 3.0f
        val dx = sinYaw * decoyDist
        val dz = cosYaw * decoyDist
        val spawnX = (camera.x + dx).coerceIn(-18.5f, 18.5f)
        val spawnZ = (camera.z + dz).coerceIn(-18.5f, 18.5f)
        val currentFloorY = level.floorHeights[currentFloorIndex]

        decoyPosition = Vector3D(spawnX, currentFloorY + 1.2f, spawnZ)
        decoyTimeRemaining = decoyMaxDuration + (upgradeCloakLevel * 2.0f)
        isDecoyActive = true

        triggerMenuHaptic(1.0f)
        AudioSynth.playSound(SoundType.REBOOT)
        addLog("DECOY HOLOGRAM DEPLOYED [3M AHEAD]")
        objectiveNotification = "NANITE DECOY HOLOGRAM PROJECTED"
        objectiveNotificationSubtitle = "Hostile patrols lured to synthetic decoy coordinate"
        showObjectiveNotification = true
    }

    fun triggerNeuralEchoPing() {
        if (isGameOver || isPaused || activeTerminal != null) return
        if (willpower < 10) {
            triggerMenuHaptic(0.3f)
            AudioSynth.playSound(SoundType.ALERT)
            objectiveNotification = "PING FAILED: LOW WILLPOWER"
            objectiveNotificationSubtitle = "Requires at least 10% Willpower Coupling"
            showObjectiveNotification = true
            return
        }

        willpowerAccumulator = (willpowerAccumulator - 10f).coerceAtLeast(0f)
        willpower = willpowerAccumulator.toInt()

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

        objectiveNotification = "NEURAL ECHO PING EMITTED"
        objectiveNotificationSubtitle = "$detected SIGNATURES HIGHLIGHTED (32M RECON SCAN)"
        showObjectiveNotification = true
    }

    fun updateStealthField() {
        val floorIndex = currentFloorIndex
        val pathfinder = getPathfinder(floorIndex)
        
        val pX = camera.x
        val pZ = camera.z
        val centerGx = ((pX + 20f).coerceIn(0f, 40f).toInt())
        val centerGz = ((pZ + 20f).coerceIn(0f, 40f).toInt())
        
        var minDistance = 99f
        
        // Scan 5x5 grid cells surrounding the player for wireframe geometry / walls
        for (gx in (centerGx - 2)..(centerGx + 2)) {
            for (gz in (centerGz - 2)..(centerGz + 2)) {
                if (gx in 0..40 && gz in 0..40) {
                    if (!pathfinder.isTileWalkable(gx, gz)) {
                        val tileWorldX = gx - 20f
                        val tileWorldZ = gz - 20f
                        val dx = pX - tileWorldX
                        val dz = pZ - tileWorldZ
                        val dist = kotlin.math.sqrt(dx * dx + dz * dz)
                        if (dist < minDistance) {
                            minDistance = dist
                        }
                    }
                }
            }
        }
        
        // Check distance to nearby wireframe interactive structures & obstacles (Terminals, Doors, Elevators, Forcefields)
        level.entities.forEach { entity ->
            if (entity.active && (entity.type == EntityType.TERMINAL || entity.type == EntityType.DOOR || entity.type == EntityType.ELEVATOR || entity.type == EntityType.FORCEFIELD)) {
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
            if (entity.active && entity.type == EntityType.DRONE) {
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

        return baseInterference.coerceIn(0f, 100f)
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
