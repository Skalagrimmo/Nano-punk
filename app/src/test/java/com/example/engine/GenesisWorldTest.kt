package com.example.engine

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class GenesisWorldTest {
    private fun moveTo(engine: GameEngine,id: String): GameEntity {
        val target=engine.level.entities.first { it.id==id }
        engine.currentFloorIndex=engine.getFloorIndexFromY(target.position.y)
        engine.camera.x=target.position.x
        engine.camera.z=target.position.z
        engine.camera.y=engine.level.floorHeights[engine.currentFloorIndex]+1.2f
        return target
    }
    @Test fun surfacesAreConnectedButOpenAirIsBlocked() {
        val level=ProceduralLevel(true)
        level.generate(1337L)
        assertFalse(level.isBlocked(0f,-28f,0f))
        assertTrue(level.isBlocked(-28f,-7f,0f))
        assertFalse(level.isBlocked(-12f,-5f,0f))
        assertTrue(level.isBlocked(0f,0f,6f))
        assertFalse(level.isBlocked(0f,6f,6f))
        assertTrue(level.isBlocked(4.1f,15f,6f))
        assertTrue(level.isBlocked(25f,25f,12f))
        for(floor in 0..2) {
            val pathfinder=DijkstraPathfinder(level,floor*6f)
            val points = (GenesisLayout.sources.filter { it.floor==floor }.map { it.x to it.z } +
                GenesisLayout.records.filter { it.floor==floor }.map { it.x to it.z } +
                GenesisLayout.lifts.filter { it.floor==floor }.map { it.x to it.z })
            val start=if(floor==0) 0f to -28f else points.last()
            for((x,z) in points) {
                assertFalse("Interactable on blocked cell ($floor,$x,$z)",level.isBlocked(x,z,floor*6f))
                val path=pathfinder.findPath(Vector3D(start.first,floor*6f,start.second),Vector3D(x,floor*6f,z))
                assertTrue("No route on floor $floor to $x,$z",path.isNotEmpty())
                assertEquals(x,path.last().x,0.01f)
                assertEquals(z,path.last().z,0.01f)
            }
        }
    }
    @Test fun liftsAreBidirectionalWithoutMissionLocksAndEdgesStopMovement() {
        val engine=GameEngine(genesisMode=true)
        moveTo(engine,"lift_east_up")
        assertTrue(engine.interactWithTarget())
        assertEquals(1,engine.currentFloorIndex)
        assertEquals(7.2f,engine.camera.y,0.01f)
        assertTrue(engine.interactWithTarget())
        assertEquals(0,engine.currentFloorIndex)
        moveTo(engine,"lift_east_up")
        engine.interactWithTarget()
        moveTo(engine,"lift_crown_up")
        engine.interactWithTarget()
        assertEquals(2,engine.currentFloorIndex)
        engine.interactWithTarget()
        assertEquals(1,engine.currentFloorIndex)
        engine.camera.x=3.5f; engine.camera.z=16f; engine.camera.yaw=0f
        repeat(24) { engine.movePlayer(0f,1f) }
        assertTrue(engine.camera.x<=3.76f)
    }
    @Test fun sourceWaveIsSpatialAndProgressSurvivesRespawnAndReconstruction() {
        val engine=GameEngine(genesisMode=true)
        val world=engine.genesis!!
        var saved=GenesisProgress()
        engine.setGenesisProgressListener { saved=it }
        val crown=moveTo(engine,"source_crown")
        assertFalse(engine.tryOverrideTerminal(crown))
        assertTrue(engine.interactWithTarget())
        assertTrue(engine.tryOverrideTerminal(crown))
        assertFalse(engine.tryOverrideTerminal(crown))
        assertEquals(1,world.activatedCount)
        assertTrue(world.stabilityAt(0f,25f)<0.4f)
        assertEquals(0f,world.stabilityAt(-23f,-6f),0.01f)
        repeat(300) { world.tick(0.016f) }
        assertTrue(world.stabilityAt(0f,25f)>0.99f)
        val log=moveTo(engine,"log_crown")
        assertTrue(engine.interactWithTarget())
        assertEquals(log,engine.activeTerminal)
        assertTrue("log_crown" in saved.journal)
        assertTrue("source_crown" in saved.sources)
        engine.activeTerminal=null
        engine.resetGame()
        assertEquals(1,world.activatedCount)
        assertFalse(engine.level.entities.first { it.id=="source_crown" }.active)
        assertTrue("log_crown" in world.journal)
        val restored=GameEngine(true,saved)
        assertEquals(1,restored.genesis!!.activatedCount)
        assertEquals(1f,restored.genesis!!.stabilityAt(0f,25f),0.01f)
        assertTrue("log_crown" in restored.genesis!!.journal)
        for(id in listOf("source_conduit","source_archive")) {
            val entity=moveTo(restored,id)
            assertTrue(restored.interactWithTarget())
            assertTrue(restored.tryOverrideTerminal(entity))
        }
        repeat(300) { restored.genesis!!.tick(0.016f) }
        assertTrue(restored.genesis!!.allSettled)
        assertFalse("Continued exploration is allowed",restored.gameCompleted)
    }
}
