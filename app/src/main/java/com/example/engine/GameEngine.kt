package com.example.engine

import android.os.SystemClock
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GameEngine {
    // Player Camera State
    var camera by mutableStateOf(Camera(x = 0f, y = 1.2f, z = -12f, yaw = 0f, pitch = 0f))
    
    // Performance Metrics
    var fps by mutableStateOf(60)
    var currentMemory by mutableStateOf(0L) // in MB
    var activeEntityCount by mutableStateOf(0)
    
    // Core RPG Status
    var willpower by mutableStateOf(100)
    var isDetected by mutableStateOf(false)
    var detectedByDroneName by mutableStateOf("")
    var alertProgress by mutableStateOf(0f) // 0 to 100 before capture
    var isGameOver by mutableStateOf(false)
    var activeTerminal by mutableStateOf<GameEntity?>(null)
    var terminalUnlockedMessage by mutableStateOf("")
    var gameCompleted by mutableStateOf(false)
    
    // Dynamic Level State
    val level = ProceduralLevel()
    var currentFloorIndex by mutableStateOf(0)
    
    // Sound loop tracking
    private var lastFootstepTime = 0L

    init {
        resetGame()
    }

    fun resetGame() {
        level.generate(1337L)
        camera = Camera(x = 0f, y = 1.2f, z = -12f, yaw = 0f, pitch = 0f)
        willpower = 100
        isDetected = false
        detectedByDroneName = ""
        alertProgress = 0f
        isGameOver = false
        activeTerminal = null
        terminalUnlockedMessage = ""
        gameCompleted = false
        currentFloorIndex = 0
    }

    // Handles movement in 3D relative to yaw orientation
    fun movePlayer(forward: Float, strafe: Float) {
        if (isGameOver || activeTerminal != null) return

        val speed = 0.15f
        val cosYaw = cos(camera.yaw)
        val sinYaw = sin(camera.yaw)

        // Translate movement vector based on looking direction
        val dx = (strafe * cosYaw + forward * sinYaw) * speed
        val dz = (-strafe * sinYaw + forward * cosYaw) * speed

        val newX = camera.x + dx
        val newZ = camera.z + dz
        val currentFloorY = level.floorHeights[currentFloorIndex]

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

        // Trigger step sounds periodically
        val now = SystemClock.uptimeMillis()
        if ((forward != 0f || strafe != 0f) && now - lastFootstepTime > 400) {
            AudioSynth.playSound(SoundType.FOOTSTEP)
            lastFootstepTime = now
        }
    }

    fun rotateCamera(deltaYaw: Float, deltaPitch: Float) {
        if (isGameOver || activeTerminal != null) return
        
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
        if (isGameOver) return

        val currentFloorY = level.floorHeights[currentFloorIndex]
        var closestDroneDistance = 100f
        var detectionDrone: GameEntity? = null

        level.entities.forEach { entity ->
            if (!entity.active) return@forEach

            when (entity.type) {
                EntityType.DRONE -> {
                    // Update drone patrol movement (procedural back and forth)
                    entity.rotationAngle += 0.05f
                    
                    // Simple linear patrol along startPos
                    val offset = sin(entity.rotationAngle * 0.5f) * entity.movementRange
                    entity.position = Vector3D(
                        entity.startPos.x + (if (entity.id.contains("patrol")) offset else 0f),
                        entity.position.y,
                        entity.startPos.z + (if (!entity.id.contains("patrol")) offset else 0f)
                    )

                    // Track if this drone is on player's floor
                    if (kotlin.math.abs(entity.position.y - currentFloorY) < 2.5f) {
                        val d = getDistanceToPlayer(entity.position)
                        if (d < closestDroneDistance) {
                            closestDroneDistance = d
                            detectionDrone = entity
                        }
                    }
                }
                EntityType.FORCEFIELD -> {
                    // Oscillating laser barrier ranges
                    entity.rotationAngle += 0.02f
                    // Touch detection
                    if (kotlin.math.abs(entity.position.y - currentFloorY) < 2.0f) {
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
                            AudioSynth.playSound(SoundType.REBOOT)
                        }
                    }
                }
                else -> {}
            }
        }

        // Stealth and Alert Logic
        if (detectionDrone != null) {
            val d = closestDroneDistance
            if (d < 5f) {
                isDetected = true
                detectedByDroneName = detectionDrone!!.name
                
                // Alert increases faster the closer the player is
                val alertSpeed = when {
                    d < 2.0f -> 4.5f
                    d < 3.5f -> 2.0f
                    else -> 0.8f
                }
                alertProgress = (alertProgress + alertSpeed).coerceAtMost(100f)
                
                if (alertProgress >= 100f) {
                    isGameOver = true
                    AudioSynth.playSound(SoundType.ALERT)
                }
            } else {
                coolAlert()
            }
        } else {
            coolAlert()
        }

        // Check if player solved the hivemind core (F2 Core Terminal is active and cleared)
        val motherNode = level.entities.firstOrNull { it.id == "terminal_f2_hivecore" }
        if (motherNode != null && !motherNode.active) {
            gameCompleted = true
        }

        // Read Memory usage (Performance optimization target)
        val runtime = Runtime.getRuntime()
        currentMemory = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        activeEntityCount = level.entities.filter { it.active }.size + level.lines.size
    }

    private fun coolAlert() {
        isDetected = false
        alertProgress = (alertProgress - 0.5f).coerceAtLeast(0f)
    }

    private fun getDistanceToPlayer(pos: Vector3D): Float {
        val dx = camera.x - pos.x
        val dz = camera.z - pos.z
        return sqrt(dx * dx + dz * dz)
    }
}
