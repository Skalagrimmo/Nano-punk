package com.example.engine

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class RecoveryMissionTest {
    private fun moveTo(engine: GameEngine, id: String): GameEntity {
        val entity = engine.level.entities.first { it.id == id }
        engine.camera.x = entity.position.x
        engine.camera.z = entity.position.z
        return entity
    }

    private fun override(engine: GameEngine, id: String) {
        val terminal = moveTo(engine, id)
        engine.activeTerminal = terminal
        assertTrue(engine.tryOverrideTerminal(terminal))
    }

    @Test fun sixObjectivesAdvanceOnlyOnActionsAndBothLiftTransitionsWork() {
        val engine = GameEngine()
        engine.level.entities.filter { it.type == EntityType.DRONE }.forEach { it.active = false }
        moveTo(engine, "terminal_f0_power")
        engine.updateTicks()
        assertEquals(0, engine.activeObjectiveIndex)
        moveTo(engine, "elevator_center")
        engine.tryActivateElevator()
        assertEquals(0, engine.currentFloorIndex)

        override(engine, "terminal_f0_power")
        assertEquals(1, engine.activeObjectiveIndex)
        assertEquals(75, engine.willpower)
        assertFalse(engine.level.entities.first { it.id == "field_f0_lasers" }.active)
        moveTo(engine, "upgrade_f0_will")
        engine.updateTicks()
        assertEquals(2, engine.activeObjectiveIndex)
        moveTo(engine, "elevator_center")
        engine.tryActivateElevator()
        assertEquals(1, engine.currentFloorIndex)
        assertEquals(3, engine.activeObjectiveIndex)
        override(engine, "terminal_f1_reactor")
        assertEquals(4, engine.activeObjectiveIndex)
        moveTo(engine, "elevator_center")
        engine.tryActivateElevator()
        assertEquals(2, engine.currentFloorIndex)
        assertEquals(5, engine.activeObjectiveIndex)
        override(engine, "terminal_f2_hivecore")
        assertEquals(6, engine.activeObjectiveIndex)
        assertTrue(engine.gameCompleted)
        assertTrue(engine.objectives.all { it.isCompleted })
    }

    @Test fun dashMovesOnlyIntendedDistanceAndCostsWillpower() {
        val engine = GameEngine()
        val z = engine.camera.z
        engine.triggerDash()
        assertEquals(2.5f, engine.camera.z - z, 0.001f)
        assertEquals(80, engine.willpower)
        engine.resetGame()
        assertEquals(100, engine.willpower)
        assertEquals(0, engine.activeObjectiveIndex)
        assertFalse(engine.isDashing)
    }

    @Test fun barriersTriggerOnSameFloorAndResetRestoresMission() {
        val engine = GameEngine()
        engine.level.entities.filter { it.type == EntityType.DRONE }.forEach { it.active = false }
        moveTo(engine, "field_f0_lasers")
        engine.updateTicks()
        assertTrue(engine.isGameOver)
        engine.recoverPlayerPosition()
        assertTrue(engine.isGameOver)
        engine.resetGame()
        assertFalse(engine.isGameOver)
        assertEquals(100, engine.willpower)
        assertTrue(engine.level.entities.first { it.id == "field_f0_lasers" }.active)
    }

    @Test fun willpowerRejectsOverspendingAndPausedTicksDoNotChangeIt() {
        val engine = GameEngine()
        assertTrue(engine.spendWillpower(80.5f))
        assertFalse(engine.spendWillpower(20f))
        assertEquals(19.5f, engine.willpowerAccumulator, 0.001f)
        engine.isPaused = true
        engine.updateTicks()
        assertEquals(19.5f, engine.willpowerAccumulator, 0.001f)
    }
}
