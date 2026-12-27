package com.example.engine

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class GenesisArchitectureTest {
    @Test fun allThirteenConnectorsClimbAndDescendContinuouslyWithoutLifts() {
        for(c in GenesisTraversal.connectors) {
            val engine=GameEngine(true)
            val start=c.point(-0.5f)
            engine.currentFloorIndex=c.lower
            engine.camera.x=start.x; engine.camera.z=start.z
            engine.camera.y=DistrictPlan.height(c.lower)+1.2f
            engine.camera.yaw=atan2(c.ux,c.uz)
            assertFalse(GenesisLayout.isBlocked(start.x,start.z,c.lower))
            assertTrue(DistrictPlan.supported(c.x1,c.z1,c.upper))
            val landing=c.point(c.length+0.5f)
            assertFalse(GenesisLayout.isBlocked(landing.x,landing.z,c.upper))
            val shaft=c.point(c.length-0.5f)
            assertTrue("Real stairwell has no upper floor inside it",GenesisLayout.isBlocked(shaft.x,shaft.z,c.upper))
            var observedIntermediate=false
            var previous=engine.camera.y
            val steps=ceil((c.length+1.0f)/0.15f).toInt()
            repeat(steps) {
                engine.movePlayer(1f,0f)
                val y=engine.camera.y
                assertTrue("Camera elevation jumped on ${c.id}",abs(y-previous)<0.20f)
                if(y>DistrictPlan.height(c.lower)+1.5f && y<DistrictPlan.height(c.upper)+0.9f) {
                    observedIntermediate=true
                    assertNotNull(engine.activeConnectorId)
                    assertNull("No interacting through intermediate floors",engine.getTargetEntityInRange())
                }
                previous=y
            }
            assertTrue("Never entered ${c.id}",observedIntermediate)
            assertEquals(c.upper,engine.currentFloorIndex)
            assertEquals(DistrictPlan.height(c.upper)+1.2f,engine.camera.y,0.001f)
            assertNull(engine.activeConnectorId)
            repeat(steps+2) { engine.movePlayer(-1f,0f) }
            assertEquals(c.lower,engine.currentFloorIndex)
            assertEquals(DistrictPlan.height(c.lower)+1.2f,engine.camera.y,0.001f)
            assertNull(engine.activeConnectorId)
        }
    }

    @Test fun shaftLipOwnsPlayerRadiusWithoutAllowingSidewaysDrop() {
        for(c in GenesisTraversal.connectors) {
            val start=c.point(c.length+0.4f)
            val lip=c.point(c.length+0.10f)
            assertTrue(GenesisLayout.isBlocked(lip.x,lip.z,c.upper))
            val descent=GenesisTraversal.step(c.upper,null,start.x,start.z,lip.x,lip.z)
            assertEquals(c.id,descent?.connector)
            assertEquals(DistrictPlan.height(c.upper),descent!!.height,0.001f)
            val below=c.point(c.length-0.2f)
            val slope=GenesisTraversal.step(c.upper,c.id,lip.x,lip.z,below.x,below.z)
            assertNotNull(slope)
            assertTrue(slope!!.height<DistrictPlan.height(c.upper))
            val top=GenesisTraversal.step(c.upper,c.id,below.x,below.z,lip.x,lip.z)
            assertEquals(c.id,top?.connector)
            val exit=GenesisTraversal.step(c.upper,c.id,lip.x,lip.z,start.x,start.z)
            assertNotNull(exit)
            assertNull(exit!!.connector)
            assertEquals(c.upper,exit.floor)
            val middle=c.point(c.length*0.5f)
            val side=c.point(c.length*0.5f,c.halfWidth+0.25f)
            assertNull("No upper-deck sideways entry into a shaft",GenesisTraversal.step(c.upper,null,side.x,side.z,middle.x,middle.z))
        }
    }

    @Test fun sideEntryCannotTeleportAndRailRejectsExitIntoAir() {
        val c=GenesisTraversal.connectors.first()
        val middle=c.point(c.length/2)
        val outside=c.point(c.length/2,c.halfWidth+0.3f)
        val fromGround=GenesisTraversal.step(c.lower,null,outside.x,outside.z,middle.x,middle.z)
        assertNull("Closed stair base must block a flank approach",fromGround)
        assertNull(GenesisTraversal.step(c.lower,c.id,middle.x,middle.z,outside.x,outside.z))
        val engine=GameEngine(true)
        val start=c.point(-0.5f)
        engine.camera.x=start.x; engine.camera.z=start.z
        engine.camera.yaw=atan2(c.ux,c.uz)
        engine.triggerDash()
        assertEquals(c.id,engine.activeConnectorId)
        assertTrue(engine.camera.y>1.2f)
        val before=engine.camera.y
        repeat(30) { engine.movePlayer(0f,1f) }
        assertTrue(abs(c.lateral(engine.camera.x,engine.camera.z))<=c.halfWidth-0.25f+0.001f)
        assertEquals(before,engine.camera.y,0.01f)
    }

    @Test fun walkingAndDashStopAtWallsAndClosedStairBacks() {
        val engine=GameEngine(true)
        engine.camera.x=-25f;engine.camera.z=-16f;engine.camera.y=1.2f;engine.camera.yaw=0f
        repeat(24){engine.movePlayer(1f,0f)}
        assertTrue("Walking crossed the archive wall",engine.camera.z<=-14.25f+0.001f)
        engine.triggerDash()
        assertTrue("Dash crossed the archive wall",engine.camera.z<=-14.25f+0.001f)
        val c=GenesisTraversal.connectors.first()
        val rear=c.point(c.length+0.6f)
        val fromRear=GameEngine(true)
        fromRear.camera.x=rear.x;fromRear.camera.z=rear.z;fromRear.camera.y=1.2f
        fromRear.camera.yaw=atan2(-c.ux,-c.uz)
        repeat(24){fromRear.movePlayer(1f,0f)}
        assertTrue("Walked under the stair from behind",c.along(fromRear.camera.x,fromRear.camera.z)>=c.length+0.25f-0.001f)
        fromRear.triggerDash()
        assertTrue("Dashed into stair base",c.along(fromRear.camera.x,fromRear.camera.z)>=c.length+0.25f-0.001f)
        assertNull(fromRear.activeConnectorId)
        assertEquals(1.2f,fromRear.camera.y,0.001f)
    }

    @Test fun latticeMarksAreVisibleGeometryWithoutNewCollisionOrActors() {
        val engine=GameEngine(true)
        assertTrue(engine.structuralLighting)
        val strips=LatticeGuide.strips()
        assertEquals(166,strips.size)
        assertEquals(strips.size,engine.level.lines.count { LatticeGuide.added(it.colorType) })
        assertTrue(engine.level.lines.any { it.colorType==LatticeGuide.GUARD })
        assertTrue(engine.level.lines.any { it.colorType==LatticeGuide.TREAD })
        assertTrue(engine.level.lines.any { it.colorType==LatticeGuide.OUTLINE })
        val entities=engine.level.entities.size
        for(s in strips) {
            assertFalse(GenesisLayout.isBlocked((s.x+s.xx)*.5f,(s.z+s.zz)*.5f,s.floor,.10f))
        }
        engine.structuralLighting=false
        assertEquals(entities,engine.level.entities.size)
        assertEquals(strips.size,engine.level.lines.count { LatticeGuide.added(it.colorType) })
    }

    @Test fun pulseIsDirectionalAndDoesNotHitAcrossWallsOrDecks() {
        val engine=GameEngine(true)
        engine.level.entities.filter{ it.type==EntityType.DRONE }.forEach{it.active=false}
        engine.camera.x=0f; engine.camera.z=-26f; engine.camera.y=1.2f; engine.camera.yaw=0f
        fun add(id:String,x:Float,y:Float,z:Float)=GameEntity(id,EntityType.DRONE,Vector3D(x,y,z)).also{engine.level.entities.add(it)}
        val ahead=add("ahead",0f,1.5f,-18f)
        val side=add("side",8f,1.5f,-26f)
        val behind=add("behind",0f,1.5f,-30f)
        val above=add("above",0f,7.5f,-14f)
        val distant=add("distant",0f,1.5f,0f)
        assertTrue(engine.canPulse)
        engine.triggerImpulse()
        assertEquals(88,engine.willpower)
        assertTrue(ahead.active)
        assertEquals(ImpulseRules.FREEZE,ahead.stunTimer,0.001f)
        assertEquals(ImpulseRules.SLOW,ahead.slowTimer,0.001f)
        for(e in listOf(side,behind,above,distant)) assertEquals(0f,e.stunTimer,0.001f)
        assertFalse(engine.canPulse)
        engine.triggerImpulse()
        assertEquals(88,engine.willpower)
        assertFalse(ImpulseRules.clearWalls(Vector3D(-24f,1f,-16f),Vector3D(-24f,1.5f,-12f),0))
        assertTrue(ImpulseRules.clearWalls(Vector3D(0f,1f,-26f),Vector3D(0f,1.5f,-18f),0))
    }

    @Test fun afterFreezeDroneIsAliveAndSlowForEightSeconds() {
        val engine=GameEngine(true)
        engine.level.entities.filter{it.type==EntityType.DRONE}.forEach{it.active=false}
        engine.isInvincible=true
        val target=GameEntity("test_drone",EntityType.DRONE,Vector3D(0f,1.5f,-18f))
        engine.level.entities.add(target)
        engine.camera.x=0f;engine.camera.z=-26f;engine.camera.yaw=0f
        val pose=target.morphState()
        repeat(12) { pose.advance(0.016f,1f,true,0.02f,0f) }
        val mesh=Morphogenesis.Mesh()
        mesh.build(pose)
        val frozenMesh=mesh.xyz.clone()
        val frozenPhase=pose.phase()
        val frozenCycle=pose.cycle()
        val frozenAlert=pose.alert()
        val frozenHeading=pose.heading()
        engine.triggerImpulse()
        val original=target.position;val rotation=target.rotationAngle
        repeat(100){engine.updateTicks()}
        assertEquals(original,target.position)
        assertEquals(rotation,target.rotationAngle,0.001f)
        assertEquals(ImpulseRules.SLOW,target.slowTimer,0.001f)
        mesh.build(pose)
        assertArrayEquals("A pulse locks every vertex in world-relative pose",frozenMesh,mesh.xyz,0f)
        assertEquals(frozenPhase,pose.phase(),0f)
        assertEquals(frozenCycle,pose.cycle(),0f)
        assertEquals(frozenAlert,pose.alert(),0f)
        assertEquals(frozenHeading,pose.heading(),0f)
        repeat(60){engine.updateTicks()}
        assertEquals(0f,target.stunTimer,0.001f)
        assertTrue(target.slowTimer>7.8f)
        assertTrue(target.active)
        engine.dronePaths[target.id]=listOf(Vector3D(1f,1.5f,-18f))
        engine.dronePathIndices[target.id]=0
        val before=target.position
        val phaseBefore=pose.phase()
        engine.updateTicks()
        val phaseStep=(pose.phase()-phaseBefore+6.2831853f)%6.2831853f
        assertEquals(0.016f*ImpulseRules.SLOW_MULTIPLIER*(0.88f+pose.alert()*0.66f),phaseStep,0.00001f)
        val traveled=(target.position-before).length()
        assertTrue(traveled>0f && traveled<=0.011f)
    }

    @Test fun specialisedSentinelsKeepTheExactSamePulseSlowMultiplier() {
        for(variant in 0..2) {
            val engine=GameEngine(true)
            engine.level.entities.filter { it.type==EntityType.DRONE }.forEach { it.active=false }
            engine.isInvincible=true
            val target=GameEntity("profile_test_$variant",EntityType.DRONE,Vector3D(0f,1.5f,-18f),morphVariant=variant)
            engine.level.entities.add(target)
            engine.camera.x=0f;engine.camera.z=-26f;engine.camera.yaw=0f
            engine.triggerImpulse()
            repeat(100) { engine.updateTicks() }
            assertEquals(Vector3D(0f,1.5f,-18f),target.position)
            repeat(60) { engine.updateTicks() }
            assertEquals(0f,target.stunTimer,0.001f)
            assertTrue(target.slowTimer>7.8f)
            val before=target.position
            // The authored sentinel owns its real route now. During an
            // unalerted patrol all three preserve the exact pulse multiplier.
            engine.updateTicks()
            val traveled=(target.position-before).length()
            val expected=Reconstitution.sentinel(variant).patrol*ImpulseRules.SLOW_MULTIPLIER*0.016f
            assertEquals(expected,traveled,0.0002f)
        }
    }
    @Test fun observedPlayerEnteringStairCanBeFollowedWithoutSeeingThroughFloors() {
        val engine=GameEngine(true)
        engine.level.entities.filter { it.type==EntityType.DRONE }.forEach { it.active=false }
        val c=GenesisTraversal.connectors.first()
        val start=c.point(-.5f)
        val watcher=c.point(-3f,y=DistrictPlan.height(c.lower)+1.5f)
        val target=GameEntity("stair_watcher",EntityType.DRONE,watcher,morphVariant=1)
        engine.level.entities.add(target)
        engine.currentFloorIndex=c.lower
        engine.camera.x=start.x;engine.camera.z=start.z
        engine.camera.y=DistrictPlan.height(c.lower)+1.2f
        engine.camera.yaw=atan2(c.ux,c.uz)
        repeat(14){engine.movePlayer(1f,0f)}
        assertEquals(c.id,engine.activeConnectorId)
        engine.updateTicks()
        val agent=engine.sentinelAgent(target)
        assertEquals(SentinelBrain.Mode.TRACK,agent.mode)
        assertEquals(c.upper,agent.lastKnown().floor)
        engine.isInvincible=true // no new sightings; only the observed exit
        var reached=false
        repeat(850){
            engine.updateTicks()
            if(agent.floor==c.upper&&agent.connector==null)reached=true
        }
        assertTrue("Sentinel should reach the real upper landing using its remembered exit",reached)
    }

    @Test fun resonanceForkUsesExistingInteractionWithoutCostOrJournalProgress() {
        val engine=GameEngine(true)
        engine.isInvincible=true // eliminate sight, not the device stimulus
        val device=ResonanceField.devices().first()
        val drone=engine.level.entities.first { it.id=="genesis_drone_0" }
        engine.level.entities.filter { it.type==EntityType.DRONE && it!==drone }.forEach { it.active=false }
        engine.currentFloorIndex=device.floor
        engine.camera.x=device.x;engine.camera.z=device.z
        engine.camera.y=DistrictPlan.height(device.floor)+1.2f
        val progress=engine.genesisProgress()
        val will=engine.willpower
        assertEquals(device.id,engine.getTargetEntityInRange()?.id)
        assertTrue(engine.interactWithTarget())
        assertNull(engine.activeTerminal)
        assertEquals(will,engine.willpower)
        assertEquals(progress,engine.genesisProgress())
        assertTrue(engine.resonatorArmed(device.id))
        assertFalse(engine.interactWithTarget())
        repeat(60){engine.updateTicks()}
        assertFalse(drone.isInvestigating)
        repeat(20){engine.updateTicks()}
        assertTrue(drone.isInvestigating)
        assertFalse(drone.isAlert)
        assertFalse(engine.isDetected)
        assertFalse(engine.resonatorArmed(device.id))
        assertTrue(engine.resonatorRemaining(device.id)>0f)
        engine.resetGame()
        assertEquals(0f,engine.resonatorRemaining(device.id),0f)
        assertEquals(progress,engine.genesisProgress())
    }

    @Test fun footstepsAndDashUseActualDisplacement() {
        val engine=GameEngine(true)
        engine.level.entities.filter { it.type==EntityType.DRONE }.forEach { it.active=false }
        repeat(20){engine.movePlayer(0f,0f)}
        assertNull(engine.resonance.listen(0,engine.camera.x,engine.camera.z,0,0L))
        repeat(8){engine.movePlayer(1f,0f)}
        val step=engine.resonance.listen(0,engine.camera.x,engine.camera.z,0,0L)
        assertNotNull(step)
        assertTrue(step!!.radius<=7.01f)
        engine.triggerDash()
        val dash=engine.resonance.listen(0,engine.camera.x,engine.camera.z,0,step.serial)
        assertNotNull(dash)
        assertTrue(dash!!.radius>step.radius)
        assertNull(engine.resonance.listen(1,engine.camera.x,engine.camera.z,0,0L))
    }

    @Test fun shuttersUseContextualBothSideControlsAndActualMovementClearance() {
        val engine=GameEngine(true)
        engine.isInvincible=true
        engine.level.entities.filter { it.type==EntityType.DRONE }.forEach { it.active=false }
        val gate=ShiftGateField.gate(0)
        fun place(side:Int) {
            engine.currentFloorIndex=gate.floor
            engine.camera.x=gate.controlX(side);engine.camera.z=gate.controlZ(side)
            engine.camera.y=DistrictPlan.height(gate.floor)+1.2f
            engine.camera.yaw=atan2(gate.nx,gate.nz)
        }
        place(-1)
        val progress=engine.genesisProgress()
        val will=engine.willpower
        assertEquals(gate.controlA,engine.getTargetEntityInRange()?.id)
        repeat(20){engine.movePlayer(1f,0f)}
        assertTrue(engine.camera.z<=gate.z-.25f+.001f)
        place(-1)
        assertTrue(engine.interactWithTarget())
        assertNull(engine.activeTerminal)
        assertEquals(will,engine.willpower)
        repeat(20){engine.updateTicks()}
        repeat(20){engine.movePlayer(1f,0f)}
        assertTrue("Panel must still block until physically high enough",engine.camera.z<=gate.z-.25f+.001f)
        repeat(60){engine.updateTicks()}
        assertTrue(engine.shiftGates.passable(0))
        repeat(14){engine.movePlayer(1f,0f)}
        assertTrue(engine.camera.z>gate.z+1f)
        place(1)
        assertEquals(gate.controlB,engine.getTargetEntityInRange()?.id)
        engine.camera.x=gate.x;engine.camera.z=gate.z
        assertFalse("Cannot lower panel onto player",engine.interactWithTarget())
        place(1)
        assertTrue(engine.interactWithTarget())
        repeat(80){engine.updateTicks()}
        assertFalse(engine.shiftGates.passable(0))
        assertEquals(progress,engine.genesisProgress())
        engine.resetGame()
        assertFalse(engine.shiftGates.passable(0))
        assertEquals(progress,engine.genesisProgress())
    }

    @Test fun closedShutterBlocksDashAndDirectionalPulseButOpenOneDoesNot() {
        fun prepare(open:Boolean):Pair<GameEngine,GameEntity> {
            val e=GameEngine(true)
            e.level.entities.filter { it.type==EntityType.DRONE }.forEach { it.active=false }
            val g=ShiftGateField.gate(0)
            e.camera.x=g.controlX(-1);e.camera.z=g.controlZ(-1);e.camera.y=1.2f
            e.camera.yaw=atan2(g.nx,g.nz)
            val bot=GameEntity("shift_test_bot",EntityType.DRONE,Vector3D(g.controlX(1),1.5f,g.controlZ(1)))
            e.level.entities.add(bot)
            if(open){assertTrue(e.interactWithTarget());e.shiftGates.tick(2f) { false }}
            return e to bot
        }
        val (closed,blockedBot)=prepare(false)
        closed.triggerImpulse()
        assertEquals(0f,blockedBot.stunTimer,0f)
        closed.triggerDash()
        assertTrue(closed.camera.z<=ShiftGateField.gate(0).z-.25f+.001f)
        val (open,seenBot)=prepare(true)
        open.triggerImpulse()
        assertEquals(ImpulseRules.FREEZE,seenBot.stunTimer,0f)
        open.triggerDash()
        assertTrue(open.camera.z>ShiftGateField.gate(0).z)
    }
}
