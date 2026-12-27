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
        for(floor in 0 until DistrictPlan.FLOORS) {
            val pathfinder=DijkstraPathfinder(level,DistrictPlan.height(floor))
            val points = (GenesisLayout.sources.filter { it.floor==floor }.map { it.x to it.z } +
                GenesisLayout.allRecords.filter { it.floor==floor }.map { it.x to it.z } +
                GenesisLayout.allLifts.filter { it.floor==floor }.map { it.x to it.z })
            for((x,z) in points) {
                val start=when {
                    floor==0 -> 0f to -28f
                    floor==2 && x>=40f -> 56f to 12f
                    floor==DistrictPlan.BASEMENT -> 54f to 13f
                    else -> points.last()
                }
                assertFalse("Interactable on blocked cell ($floor,$x,$z)",level.isBlocked(x,z,DistrictPlan.height(floor)))
                val path=pathfinder.findPath(Vector3D(start.first,DistrictPlan.height(floor),start.second),Vector3D(x,DistrictPlan.height(floor),z))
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
        for(id in GenesisLayout.sources.map { it.id }.filter { it!="source_crown" }) {
            val entity=moveTo(restored,id)
            assertTrue(restored.interactWithTarget())
            assertTrue(restored.tryOverrideTerminal(entity))
        }
        repeat(300) { restored.genesis!!.tick(0.016f) }
        assertTrue(restored.genesis!!.allSettled)
        assertEquals(7,restored.genesis!!.activatedCount)
        assertFalse("Continued exploration is allowed",restored.gameCompleted)
    }

    @Test fun crossingDistrictsIsContinuousOnGroundAndUpperBridges() {
        val engine=GameEngine(true)
        fun pose(f:Int,x:Float,z:Float,yaw:Float) {
            engine.currentFloorIndex=f
            engine.camera.x=x;engine.camera.z=z;engine.camera.y=DistrictPlan.height(f)+1.2f;engine.camera.yaw=yaw
        }
        pose(0,30f,0f,(Math.PI/2).toFloat())
        repeat(90) { engine.movePlayer(1f,0f) }
        assertTrue(engine.camera.x>43f)
        assertEquals(1,engine.genesisDistrict().id)
        assertEquals(1.2f,engine.camera.y,0.001f)
        repeat(90) { engine.movePlayer(-1f,0f) }
        assertEquals(0,engine.genesisDistrict().id)
        pose(0,0f,30f,0f)
        repeat(90) { engine.movePlayer(1f,0f) }
        assertTrue(engine.camera.z>43f);assertEquals(2,engine.genesisDistrict().id)
        pose(1,25f,8f,(Math.PI/2).toFloat())
        repeat(145) { engine.movePlayer(1f,0f) }
        assertTrue(engine.camera.x>46f);assertEquals(1,engine.currentFloorIndex)
        assertEquals(7.2f,engine.camera.y,0.001f)
        pose(1,0f,26f,0f)
        repeat(155) { engine.movePlayer(1f,0f) }
        assertTrue(engine.camera.z>49f);assertEquals(2,engine.genesisDistrict().id)
        pose(2,0f,28f,0f)
        repeat(140) { engine.movePlayer(1f,0f) }
        assertTrue(engine.camera.z>48f);assertEquals(2,engine.currentFloorIndex)
        pose(0,36f,0f,0f)
        repeat(50) { engine.movePlayer(1f,0f) }
        assertTrue("Unsupported bridge edge blocks movement",engine.camera.z<=4.76f)
    }

    @Test fun nurseryGrowthFollowsSettledSourcesAndReopensAtSameStage() {
        val world=GenesisWorld()
        fun growth(w:GenesisWorld)=NurseryGrowth.progress(w.network.structure(2),w.network.power(2),w.network.life(2))
        fun settle(){ repeat(800) { world.tick(.016f) } }
        assertEquals(0f,growth(world),.0001f)
        world.activate("source_root");world.activate("source_canopy");settle()
        assertEquals(.36f,growth(world),.0001f)
        world.activate("source_crown");settle()
        assertEquals(.65f,growth(world),.0001f)
        for(source in GenesisLayout.sources)world.activate(source.id)
        settle()
        assertEquals(1f,growth(world),.0001f)
        assertEquals(growth(world),growth(GenesisWorld(world.progress())),.0001f)
        val engine=GameEngine(true)
        val log=moveTo(engine,"log_nursery_pollination")
        assertEquals(2,engine.currentFloorIndex)
        assertEquals(log.id,engine.getTargetEntityInRange()?.id)
        assertTrue(engine.interactWithTarget())
        assertTrue(log.id in engine.genesis!!.journal)
    }

    @Test fun belowGroundArchiveRespectsElevationAndSurvivesRestart() {
        val engine=GameEngine(true)
        val terminal=moveTo(engine,"log_foundry_coolant")
        assertEquals(DistrictPlan.BASEMENT,engine.currentFloorIndex)
        assertEquals(-4.8f,engine.camera.y,0.001f)
        assertEquals(terminal.id,engine.getTargetEntityInRange()?.id)
        assertTrue(engine.interactWithTarget())
        val saved=engine.genesis!!.progress()
        assertTrue(terminal.id in saved.journal)
        assertTrue(terminal.id in GameEngine(true,saved).genesis!!.journal)
        val above=GameEngine(true)
        above.camera.x=terminal.position.x;above.camera.z=terminal.position.z
        assertNotEquals(terminal.id,above.getTargetEntityInRange()?.id)
    }

    @Test fun oldSaveKeepsThreeRestoredSourcesAndNewCheckpointSurvivesRestart() {
        val old=GenesisProgress(setOf("source_archive","source_conduit","source_crown"),setOf("log_first"))
        val engine=GameEngine(true,old)
        val world=engine.genesis!!
        assertEquals(3,world.activatedCount)
        assertEquals(7,world.totalSources)
        assertFalse(world.allActivated)
        assertTrue("log_first" in world.journal)
        assertEquals(0,engine.currentFloorIndex)
        var saved=old
        engine.setGenesisProgressListener { saved=it }
        val anchor=moveTo(engine,"source_canopy")
        assertTrue(engine.interactWithTarget())
        assertTrue(engine.tryOverrideTerminal(anchor))
        assertEquals("source_canopy",saved.checkpoint)
        val restored=GameEngine(true,saved)
        assertEquals(4,restored.genesis!!.activatedCount)
        assertEquals(2,restored.currentFloorIndex)
        assertEquals(14f,restored.camera.x,0.001f)
        assertEquals(78f,restored.camera.z,0.001f)
        assertTrue("log_first" in restored.genesis!!.journal)
        assertFalse(restored.level.entities.first { it.id=="source_canopy" }.active)
    }

    @Test fun memoryLiftsAndArchivesUnlockWithoutGatingOriginalRoutes() {
        val initial=GenesisProgress(setOf("source_kiln","source_relay"))
        val engine=GameEngine(true,initial)
        val world=engine.genesis!!
        assertFalse(world.network.memoryReady(1))
        val locked=moveTo(engine,"memory_foundry_up")
        assertFalse(locked.active)
        assertFalse(engine.interactWithTarget())
        assertFalse(world.read("memory_foundry_log"))
        moveTo(engine,"lift_foundry_up")
        assertTrue(engine.interactWithTarget()) // ordinary route never locked
        assertEquals(1,engine.currentFloorIndex)

        val conduit=moveTo(engine,"source_conduit")
        assertTrue(engine.interactWithTarget())
        assertTrue(engine.tryOverrideTerminal(conduit))
        assertFalse(world.network.memoryReady(1))
        repeat(800) { world.tick(0.016f) }
        engine.updateTicks()
        assertTrue(world.network.memoryReady(1))
        assertEquals(0f,world.network.life(1),0f) // north carrier not linked
        assertTrue(locked.active)
        moveTo(engine,"memory_foundry_up")
        assertTrue(engine.interactWithTarget())
        assertEquals(1,engine.currentFloorIndex)
        assertTrue(engine.interactWithTarget())
        assertEquals(0,engine.currentFloorIndex)
        moveTo(engine,"memory_foundry_log")
        assertTrue(engine.interactWithTarget())
        assertTrue("memory_foundry_log" in world.journal)
        val reopened=GameEngine(true,world.progress())
        assertTrue(reopened.genesis!!.network.memoryReady(1))
        assertTrue("memory_foundry_log" in reopened.genesis!!.journal)
        assertTrue(reopened.level.entities.first { it.id=="memory_foundry_down" }.active)
    }

    @Test fun fullRestorationDerivedFromOldSaveLeavesWorldExplorable() {
        val progress=GenesisProgress(GenesisLayout.sources.map { it.id }.toSet(),setOf("log_first"))
        val engine=GameEngine(true,progress)
        assertTrue(engine.genesis!!.network.allLiving())
        assertFalse(engine.gameCompleted)
        assertTrue(engine.level.entities.filter { it.id.startsWith("memory_") }.all { it.active })
        assertTrue(engine.level.entities.filter { it.type==EntityType.DRONE }.none { it.active })
        for(d in GenesisLayout.districts) {
            val x=(d.bounds.x1+d.bounds.x2)*0.5f
            val z=(d.bounds.z1+d.bounds.z2)*0.5f
            assertEquals(1f,engine.genesis!!.stabilityAt(x,z),0.0001f)
        }
    }
}
