package com.example.viewmodel

import androidx.lifecycle.ViewModel
import com.example.engine.EntityType
import com.example.engine.GameEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.sqrt

/**
 * UI State for Willpower stat, nanobot scanning status, and shadow stealth recovery.
 */
data class WillpowerUiState(
    val willpower: Float = 100f,
    val maxWillpower: Float = 100f,
    val isScanningNanobots: Boolean = false,
    val isHidingInShadows: Boolean = false,
    val nanobotsScannedCount: Int = 0,
    val shadowStealthFactor: Float = 0f,
    val statusMessage: String = "WILLPOWER_OPTIMAL",
    val statusDescription: String = "Neural resonance aligned."
)

/**
 * ViewModel managing the Willpower stat system.
 * - Depletes when scanning nanobots in sensor range.
 * - Regenerates slowly when hiding in the wireframe shadows.
 */
class GameViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(WillpowerUiState())
    val uiState: StateFlow<WillpowerUiState> = _uiState.asStateFlow()

    /**
     * Triggers a Nanobot Scan sweep.
     * Depletes willpower based on sensor intensity and nearby nanobot entities.
     */
    fun scanNanobots(engine: GameEngine) {
        val currentWp = _uiState.value.willpower
        if (currentWp < 10f) {
            _uiState.update {
                it.copy(
                    statusMessage = "SCAN_FAILED_WILLPOWER_DEPLETED",
                    statusDescription = "Neural WILLPOWER too low! Hide in wireframe shadows to recharge."
                )
            }
            return
        }

        // Count active Nanobots/Drones within sensor radius
        val playerX = engine.camera.x
        val playerZ = engine.camera.z
        val scanRange = 22f

        val nearbyNanobots = engine.level.entities.filter { entity ->
            entity.active && (entity.type == EntityType.DRONE || entity.type == EntityType.TERMINAL)
        }

        val inRangeNanobots = nearbyNanobots.count { entity ->
            val dx = entity.position.x - playerX
            val dz = entity.position.z - playerZ
            sqrt(dx * dx + dz * dz) <= scanRange
        }

        // Base scan depletion + extra drain per scanned nanobot entity
        val drainCost = 14f + (inRangeNanobots * 3.5f)
        val newWp = (currentWp - drainCost).coerceAtLeast(0f)

        // Sync state with GameEngine
        engine.willpowerAccumulator = newWp
        engine.willpower = newWp.toInt()

        _uiState.update {
            it.copy(
                willpower = newWp,
                isScanningNanobots = true,
                nanobotsScannedCount = inRangeNanobots,
                statusMessage = "NANOBOT_SCAN_ACTIVE (-${drainCost.toInt()}% WP)",
                statusDescription = "Scanned $inRangeNanobots nanobot/sensor nodes in wireframe grid."
            )
        }
    }

    /**
     * Call when scan wave animation finishes.
     */
    fun onScanAnimationCompleted() {
        _uiState.update { it.copy(isScanningNanobots = false) }
    }

    /**
     * Ticks willpower state on every frame.
     * Regenerates slowly when hiding in the wireframe shadows.
     */
    fun updateWillpowerTick(engine: GameEngine, deltaTimeSeconds: Float) {
        // Sync initial state if engine willpower differs (e.g. from surge or hit)
        val engineWp = engine.willpowerAccumulator
        val isNotDetected = !engine.isDetected
        val isNotInSight = !engine.isInDroneDetectionZone()
        val isStealthActive = engine.isStealthFieldActive || engine.stealthCoverFactor > 0.2f
        val isLowDetectionMeter = engine.stealthDetectionMeter < 15f

        // Hiding in wireframe shadows condition:
        // Player is not currently detected AND is out of direct drone line-of-sight or under stealth cover.
        val isHidingInShadows = isNotDetected && (isNotInSight || isStealthActive || isLowDetectionMeter)

        var currentWp = if (kotlin.math.abs(_uiState.value.willpower - engineWp) > 20f && !_uiState.value.isScanningNanobots) {
            engineWp
        } else {
            _uiState.value.willpower
        }

        var newWp = currentWp

        if (isHidingInShadows) {
            // Regenerate slowly when hiding in wireframe shadows (+9% WP / sec)
            val regenRate = 9.0f * deltaTimeSeconds
            if (currentWp < 100f) {
                newWp = (currentWp + regenRate).coerceAtMost(100f)
                engine.willpowerAccumulator = newWp
                engine.willpower = newWp.toInt()
            }
        }

        _uiState.update {
            it.copy(
                willpower = newWp,
                isHidingInShadows = isHidingInShadows,
                shadowStealthFactor = if (isHidingInShadows) 1.0f else 0.0f,
                statusMessage = when {
                    newWp <= 0f -> "CRITICAL: WILLPOWER_DEPLETED"
                    isHidingInShadows && newWp < 100f -> "HIDING_IN_SHADOWS: REGENERATING WILLPOWER (+9%/s)"
                    isHidingInShadows -> "HIDING_IN_SHADOWS: WILLPOWER_FULL"
                    else -> "EXPOSED_TO_GRID: WILLPOWER_DRAINING"
                }
            )
        }
    }
}
