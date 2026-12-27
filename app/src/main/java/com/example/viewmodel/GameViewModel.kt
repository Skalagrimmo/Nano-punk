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
    fun scanNanobots(engine: GameEngine): Boolean {
        if (engine.isGameOver || engine.gameCompleted || engine.isPaused || engine.activeTerminal != null ||
            _uiState.value.isScanningNanobots) return false
        val count = engine.level.entities.count { entity ->
            entity.active && (entity.type == EntityType.DRONE || entity.type == EntityType.TERMINAL) &&
                com.example.engine.LevelLayout.isOnFloor(entity.position.y, engine.level.floorHeights[engine.currentFloorIndex]) &&
                engine.getDistanceToPlayer(entity.position) <= 22f
        }
        val cost = if (engine.genesisMode) 8f + count * 1.5f else 14f + count * 3.5f
        if (!engine.spendWillpower(cost)) {
            _uiState.update { it.copy(willpower = engine.willpowerAccumulator,
                statusMessage = "SCAN_FAILED_WILLPOWER_DEPLETED",
                statusDescription = "Requires ${cost.toInt()}% WILLPOWER.") }
            return false
        }
        _uiState.update {
            it.copy(willpower = engine.willpowerAccumulator, isScanningNanobots = true,
                nanobotsScannedCount = count,
                statusMessage = "NANOBOT_SCAN_ACTIVE (-${cost.toInt()}% WP)",
                statusDescription = "Scanned $count sensor nodes on this floor.")
        }
        return true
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
        // The engine alone owns regeneration, drain, and ability costs.
        val wp = engine.willpowerAccumulator
        val recovering = engine.isRecoveryActive
        _uiState.update {
            it.copy(
                willpower = wp,
                isHidingInShadows = recovering,
                shadowStealthFactor = if (recovering) 1f else engine.stealthCoverFactor,
                statusMessage = when {
                    it.isScanningNanobots -> it.statusMessage
                    wp <= 0f -> "CRITICAL: WILLPOWER_DEPLETED"
                    recovering && wp < 100f -> "RECOVERING WILLPOWER"
                    wp >= 100f -> "WILLPOWER_FULL"
                    else -> "NEURAL RESONANCE ACTIVE"
                }
            )
        }
    }
}
