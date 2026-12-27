package com.example.engine

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import kotlin.math.ceil
import kotlin.math.sqrt

data class GenesisProgress(val sources: Set<String> = emptySet(), val journal: Set<String> = emptySet(),
                           val checkpoint: String? = null)
data class GenesisDistrict(val id:Int,val name:String,val bounds:Platform)

data class GenesisSource(val id: String, val name: String, val floor: Int, val x: Float, val z: Float,
                         val radius: Float, val text: String)
data class GenesisRecord(val id: String, val title: String, val floor: Int, val x: Float, val z: Float, val text: String)
data class GenesisLift(val id: String, val floor: Int, val destination: Int, val x: Float, val z: Float)
data class Platform(val x1: Float, val z1: Float, val x2: Float, val z2: Float) {
    fun contains(x: Float, z: Float) = x in x1..x2 && z in z1..z2
}
data class GenesisWall(val floor: Int, val x1: Float, val z1: Float, val x2: Float, val z2: Float) {
    fun blocks(x: Float, z: Float, r: Float): Boolean {
        val dx = x - x.coerceIn(x1, x2)
        val dz = z - z.coerceIn(z1, z2)
        return dx * dx + dz * dz < r * r
    }
}

/** Authored district. Platforms, walls and lift destinations drive geometry and collision together. */
object GenesisLayout {
    val bound = DistrictPlan.MAX.toFloat()
    const val minCoordinate = DistrictPlan.MIN
    const val maxCoordinate = DistrictPlan.MAX
    val districts=listOf(
        GenesisDistrict(0,"Genesis",Platform(-32f,-32f,32f,32f)),
        GenesisDistrict(1,"Foundry",Platform(40f,-28f,96f,28f)),
        GenesisDistrict(2,"Nursery",Platform(-28f,40f,28f,96f))
    )
    fun districtAt(x:Float,z:Float)=districts[DistrictPlan.district(x,z)]
    val platforms=(0 until DistrictPlan.FLOORS).map { floor ->
        DistrictPlan.decks(floor).map { Platform(it[0],it[1],it[2],it[3]) }
    }
    val walls=(0 until DistrictPlan.FLOORS).flatMap { floor ->
        DistrictPlan.walls(floor).map { GenesisWall(floor,it[0],it[1],it[2],it[3]) }
    }
    val sources = listOf(
        GenesisSource("source_archive","Archive Source",0,-23f,-6f,25f,
            "Civil registry recovered. The archives preserve the last addresses of the living. Rebuild their foundations."),
        GenesisSource("source_conduit","Conduit Source",1,19f,7f,25f,
            "Distribution mesh isolated. The elevated conduit still remembers how to carry energy across the district."),
        GenesisSource("source_crown","Crown Source",2,0f,25f,25f,
            "The upper relay was built to keep the biogenic lattice alive. The northern canopy causeway leads to Nursery; its seeds are waiting for a carrier signal."),
        GenesisSource("source_kiln","Kiln Source",0,76f,-14f,26f,
            "The Foundry once printed replacement matter. It was never instructed to stop. Restore a bounded production lattice."),
        GenesisSource("source_relay","Relay Source",1,85f,10f,24f,
            "Conduit restored. The gantries can transmit the new structural signature once the Genesis Conduit answers. Do not mistake manufacture for life."),
        GenesisSource("source_root","Root Source",0,-14f,62f,25f,
            "The Nursery stores the last living templates. The root matrices can return structure to tissue, not merely machinery. They require the Crown carrier from Genesis."),
        GenesisSource("source_canopy","Canopy Source",2,14f,78f,27f,
            "The canopy is listening. Life is not the absence of failure; it is a pattern able to begin again.")
    )
    val records = listOf(
        GenesisRecord("log_first","Maintenance dispatch 01",0,1f,-25f,
            "GOD TECH — NO LIFE. The western archive has a surviving source. A service shutter controls the south shortcut; the east gap remains open. Both sides of a shutter have local controls. Use them to change your route or break a swarm's line of sight."),
        GenesisRecord("log_archive","Registry fragment",0,-20f,0f,
            "We stopped counting citizens and started counting atoms. The west lift beyond the courtyard still connects to the upper terraces."),
        GenesisRecord("log_service","Service route bulletin",0,18f,-12f,
            "Both the western and eastern lifts reach the same mezzanine. The eastern service stair starts at the south wall; the west ramp is another route. The skybridge edges are not traversable."),
        GenesisRecord("log_bridge","Technician's recording",1,-2f,6f,
            "The Conduit Source is on the eastern terrace. The narrow north causeway leads to the Crown lift or the stair that rises from the central bridge."),
        GenesisRecord("log_ramp","Service architect",0,-10f,-26f,
            "The west incline is still intact. Walk to the raised terrace without switching decks at a lift. Keep within the rails."),
        GenesisRecord("log_pulse","Carrier equipment note",0,5f,-25f,
            "The pulse projector does not destroy a swarm. Aim into its path, release a short interference wave, then escape while its geometry reforms. Swarms hear vibration: move with a light touch on the stick. Marked resonance forks can lure them after a short delay."),
        GenesisRecord("log_crown","Last gardener",2,-14f,23f,
            "When the lattice is quiet, watch the ground. We left dormant seeds in the old terraces. The towers were never meant to be empty."),
        GenesisRecord("log_east_gateway","East causeway manifest",0,28f,0f,
            "FOUNDRY lies east. Cross the ground causeway at the eastern edge, or take the elevated bridge from the conduit terrace. Both paths are still intact."),
        GenesisRecord("log_north_gateway","Nursery route marker",0,0f,30f,
            "NURSERY lies north. Ground causeway, maintenance bridge and Crown canopy aqueduct all reach the same district. Avoid the gaps between platforms."),
        GenesisRecord("log_foundry_intake","Foundry intake warning",0,46f,-4f,
            "The production orders became recursive. The kiln chamber is deeper inside the east complex; a local shutter separates the bypass from the hall. A ramp rises from the western bay. The underworks have entries at opposite ends of the plant."),
        GenesisRecord("log_kiln","Final production order",0,74f,-10f,
            "We ordered abundance. The machine interpreted every empty surface as an unfinished task. It began to consume the city."),
        GenesisRecord("log_foundry_relay","Gantry operator",1,64f,8f,
            "The relay is at the far end of the eastern gantry. The lift in the western bay descends to the ground route. Two stairways lead to the observation ring above. The pulse buys time, not victory. The gantry resonance fork can send a false vibration through its deck."),
        GenesisRecord("log_foundry_underworks","Underworks dispatch",DistrictPlan.BASEMENT,56f,14f,
            "Two service entrances, north-west and south-east. The return channels circle the sealed reactors below the production floor. A shutter in the western service vault can isolate the shorter path; the eastern loop remains open."),
        GenesisRecord("log_foundry_coolant","Coolant recursion",DistrictPlan.BASEMENT,69f,-4f,
            "The coolant stopped carrying heat. It began carrying instructions. We isolated the return channels, but the lattice had already crossed the valves."),
        GenesisRecord("log_foundry_shutdown","Manual shutdown",DistrictPlan.BASEMENT,86f,-21f,
            "Shutdown refused: the system classified the absence of production as a defect. We pulled the carrier instead."),
        GenesisRecord("log_foundry_observatory","Observation ring",2,53f,14f,
            "From here we could inspect both production halls. The ring still has two stairways; the central void is not a crossing."),
        GenesisRecord("log_foundry_operator","Last operator",2,88f,-12f,
            "We measured perfect replication, then watched the world become a single process. A living pattern must be allowed to stop."),
        GenesisRecord("log_nursery_gate","Living archive",0,0f,46f,
            "Root matrices in the western greenhouse were insulated from the production network. The atrium leads to two wings; look for the stair and lift. The root and incubator shutters can reroute swarms through the longer garden paths."),
        GenesisRecord("log_nursery_roots","Seed inventory",0,-14f,66f,
            "We kept no bodies, only potential. Without a stable lattice the embryos cannot retain shape."),
        GenesisRecord("log_nursery_membrane","Membrane research note",1,-12f,58f,
            "The lower gallery studies the precursor cells. The membrane bridge links the two wings. The east stair, western incline and canopy lift lead to the upper lattice. The rest of the atrium remains open."),
        GenesisRecord("log_nursery_canopy","Canopy keeper",2,-13f,76f,
            "The nanoplague does not know why it builds. We do. Restore the canopy, and let the first living patterns decide what comes next."),
        GenesisRecord("log_nursery_incubator","Incubation ledger",0,21f,83f,
            "The new tissue was not printed. It was allowed to grow. The eastern stair connects the incubation chambers to the membrane gallery."),
        GenesisRecord("log_nursery_membrane_bridge","Membrane bridge",1,-3f,60f,
            "The bridge holds a dormant vascular pattern. First restore its matrix; then return the carrier. The tissue will extend along its support ribs without closing the passage."),
        GenesisRecord("log_nursery_pollination","Pollination walk",2,0f,70f,
            "Above the open atrium we built a place for exchange, not duplication. A living structure can respond differently to the same signal. The western resonance fork draws investigating swarms away from their patrols."),
        GenesisRecord("log_nursery_west_canopy","Growth protocol",2,-11f,78f,
            "Root and canopy rebuild the local matrix. The Crown link supplies its carrier. When both district links return, the mature crowns unfold. We did not give them a final shape.")
    )
    val lifts = listOf(
        GenesisLift("lift_west_up",0,1,-18f,7f), GenesisLift("lift_west_down",1,0,-18f,7f),
        GenesisLift("lift_east_up",0,1,16f,7f), GenesisLift("lift_east_down",1,0,16f,7f),
        GenesisLift("lift_crown_up",1,2,0f,22f), GenesisLift("lift_crown_down",2,1,0f,22f),
        GenesisLift("lift_foundry_up",0,1,52f,8f),GenesisLift("lift_foundry_down",1,0,52f,8f),
        GenesisLift("lift_root_up",0,1,-14f,70f),GenesisLift("lift_root_down",1,0,-14f,70f),
        GenesisLift("lift_canopy_up",1,2,14f,78f),GenesisLift("lift_canopy_down",2,1,14f,78f)
    )

    // Memory infrastructure is absent until the local structure and a carrier link
    // are restored. Its landings already have physical decks; no mandatory route is gated.
    val memoryRecords = listOf(
        GenesisRecord("memory_genesis_log","Recovered civic memory",2,5f,24f,
            "The city was not built as a weapon. Each district depended on the others. Send a carrier through Foundry and the living templates through Nursery."),
        GenesisRecord("memory_foundry_log","Bounded manufacture",1,88f,-7f,
            "The reconstructed relay now rejects recursive orders. A limited production loop can support organic tissue without consuming it."),
        GenesisRecord("memory_nursery_log","First living signature",2,-8f,80f,
            "The membranes remember their own shape. This is no longer a simulation of a seed. It is a beginning.")
    )
    val memoryLifts = listOf(
        GenesisLift("memory_genesis_up",0,2,-4f,24f), GenesisLift("memory_genesis_down",2,0,-4f,24f),
        GenesisLift("memory_foundry_up",0,1,86f,-12f), GenesisLift("memory_foundry_down",1,0,86f,-12f),
        GenesisLift("memory_nursery_up",0,2,-14f,80f), GenesisLift("memory_nursery_down",2,0,-14f,80f)
    )
    val allRecords = records + memoryRecords
    val allLifts = lifts + memoryLifts
    private val memoryDistricts = (memoryRecords.map { it.id to districtAt(it.x,it.z).id } +
        memoryLifts.map { it.id to districtAt(it.x,it.z).id }).toMap()
    fun memoryDistrict(id:String):Int? = memoryDistricts[id]

    /** Continuous collision across district and platform seams. */
    fun isBlocked(x:Float,z:Float,floor:Int,radius:Float=0.25f):Boolean =
        DistrictPlan.blocked(x,z,floor,radius)

    fun populate(level: ProceduralLevel) {
        level.lines.clear()
        level.entities.clear()
        fun segment(a: Vector3D, b: Vector3D, color: Int) {
            val length = (b-a).length()
            val n = ceil(length / 4f).toInt().coerceAtLeast(1)
            for (i in 0 until n) {
                level.lines.add(Line3D(a + (b-a)*(i.toFloat()/n), a + (b-a)*((i+1f)/n), color))
            }
        }
        fun line(x: Float,y: Float,z: Float, xx: Float,yy: Float,zz: Float,c: Int=0) =
            segment(Vector3D(x,y,z),Vector3D(xx,yy,zz),c)
        for ((floor, decks) in platforms.withIndex()) {
            val y=DistrictPlan.height(floor)
            for (deck in decks) {
                with(deck) {
                    // Grid cells and perimeter; upper walkways have visible rails and piers.
                    // A cut shaft can have fractional edges; never round a
                    // grid line out of its physical rectangle into the shaft.
                    for (x in (ceil(x1/4f).toInt()*4)..x2.toInt() step 4) if(x.toFloat()<=x2) line(x.toFloat(),y,z1,x.toFloat(),y,z2)
                    for (z in (ceil(z1/4f).toInt()*4)..z2.toInt() step 4) if(z.toFloat()<=z2) line(x1,y,z.toFloat(),x2,y,z.toFloat())
                    line(x1,y,z1,x2,y,z1); line(x2,y,z1,x2,y,z2)
                    line(x2,y,z2,x1,y,z2); line(x1,y,z2,x1,y,z1)
                    if (floor != DistrictPlan.BASEMENT) {
                        // Rails only where the neighboring position has no supporting deck.
                        fun rail(x: Float,z: Float,xx: Float,zz: Float,nx: Float,nz: Float) {
                            // Fine boundary classification, merged contiguous runs.
                            // A top landing only opens its own mouth, not the
                            // long sides of the stairwell on the upper floor.
                            val n=ceil(sqrt((xx-x)*(xx-x)+(zz-z)*(zz-z))/0.75f).toInt().coerceAtLeast(1)
                            var start=-1
                            fun finish(end:Int) {
                                if(start<0)return
                                val a=start.toFloat()/n;val b=end.toFloat()/n
                                val ax=x+(xx-x)*a;val az=z+(zz-z)*a
                                val bx=x+(xx-x)*b;val bz=z+(zz-z)*b
                                line(ax,y+1f,az,bx,y+1f,bz,LatticeGuide.GUARD)
                                for(j in start..end step 4) {
                                    val t=j.toFloat()/n;val px=x+(xx-x)*t;val pz=z+(zz-z)*t
                                    line(px,y,pz,px,y+1f,pz,3)
                                }
                                start=-1
                            }
                            for (i in 0 until n) {
                                val t=(i+0.5f)/n
                                val mx=x+(xx-x)*t;val mz=z+(zz-z)*t
                                val connectorOpening=GenesisTraversal.connectors.any { c ->
                                    val at=c.along(mx,mz)
                                    ((c.lower==floor && kotlin.math.abs(at)<0.15f) ||
                                      (c.upper==floor && kotlin.math.abs(at-c.length)<0.15f)) &&
                                    kotlin.math.abs(c.lateral(mx,mz))<=c.halfWidth+0.12f
                                }
                                val edge=!connectorOpening && !DistrictPlan.supported(mx+nx,mz+nz,floor) &&
                                    (floor!=0 || DistrictPlan.shaftInterior(mx+nx,mz+nz,floor))
                                if(edge && start<0)start=i
                                if(!edge && start>=0)finish(i)
                            }
                            finish(n)
                        }
                        rail(x1,z1,x2,z1,0f,-0.3f); rail(x2,z1,x2,z2,0.3f,0f)
                        rail(x2,z2,x1,z2,0f,0.3f); rail(x1,z2,x1,z1,-0.3f,0f)
                    }
                }
            }
        }
        // Structural piers belong to original decks, not every sub-rectangle
        // created by clipping a shaft or removing coplanar overlap.
        for(floor in 1 until DistrictPlan.BASEMENT) for(deck in DistrictPlan.originalDecks(floor)) {
            for(x in listOf(deck[0],deck[2])) for(z in listOf(deck[1],deck[3])) {
                if(GenesisTraversal.connectors.none { c ->
                    DistrictPlan.height(c.lower)<DistrictPlan.height(floor) && c.along(x,z) in -0.2f..(c.length+0.2f) &&
                        kotlin.math.abs(c.lateral(x,z))<=c.halfWidth+0.2f
                }) line(x,0f,z,x,DistrictPlan.height(floor),z,3)
            }
        }
        for (wall in walls) with(wall) {
            val y=DistrictPlan.height(floor); val h=DistrictPlan.wallHeight(floor)
            line(x1,y,z1,x2,y,z2,LatticeGuide.OUTLINE); line(x1,y+h,z1,x2,y+h,z2,LatticeGuide.OUTLINE)
            val n=ceil(sqrt((x2-x1)*(x2-x1)+(z2-z1)*(z2-z1))/3f).toInt().coerceAtLeast(1)
            for (i in 0..n) {
                val t=i.toFloat()/n; val x=x1+(x2-x1)*t; val z=z1+(z2-z1)*t
                line(x,y,z,x,y+h,z,3)
                if(i<n) {
                    val u=(i+1f)/n; line(x,y,z,x1+(x2-x1)*u,y+h,z1+(z2-z1)*u,3)
                }
            }
        }
        for(c in GenesisTraversal.connectors) {
            val steps=if(c.stairs) 24 else ceil(c.length/1.4f).toInt()
            val width=c.halfWidth
            for(i in 0 until steps) {
                val a=c.length*i/steps
                val b=c.length*(i+1)/steps
                val h0=c.height(a); val h1=c.height(b)
                // Treads and risers are explicit wire geometry. Player height follows a
                // smoothed incline across the steps rather than jolting the camera.
                for(side in listOf(-width,width)) {
                    if(c.stairs) {
                        segment(c.point(a,side,h0),c.point(b,side,h0),3)
                        segment(c.point(b,side,h0),c.point(b,side,h1),3)
                    } else segment(c.point(a,side),c.point(b,side),3)
                    segment(c.point(a,side,h0+1f),c.point(b,side,h1+1f),LatticeGuide.GUARD)
                    if(i%3==0) segment(c.point(a,side,h0),c.point(a,side,h0+1f),3)
                }
                segment(c.point(b,-width,h1),c.point(b,width,h1),if(i%3==2 || i==steps-1) LatticeGuide.TREAD else 0)
            }
            // Reinforced landing frame at each end.
            for(d in listOf(0f,c.length)) {
                for(side in listOf(-width,width)) segment(c.point(d,side),c.point(d,side,c.height(d)+2.5f),1)
                segment(c.point(d,-width,c.height(d)+2.5f),c.point(d,width,c.height(d)+2.5f),1)
            }
        }
        // Closed connector bases, with sparse braces in wireframe mode.
        // The upper edges are already the tread/ramp outline; do not double
        // every tread into a new set of wire draw calls.
        for(c in GenesisTraversal.connectors) {
            val y=DistrictPlan.height(c.lower)
            val n=if(c.stairs) 24 else ceil(c.length/1.4f).toInt()
            for(side in listOf(-c.halfWidth,c.halfWidth)) {
                segment(c.point(0f,side,y),c.point(c.length,side,y),3)
                for(i in 3 until n step 3) {
                    val d=c.length*i/n
                    segment(c.point(d,side,y),c.point(d,side),3)
                }
                segment(c.point(c.length,side,y),c.point(c.length,side),3)
            }
            segment(c.point(c.length,-c.halfWidth,y),c.point(c.length,c.halfWidth,y),3)
        }
        // Roofs/wire ceiling ribs provide genuine enclosed rooms without making
        // the entire district one repeated flat floor. Roofs avoid stair shafts.
        fun roof(x1:Float,z1:Float,x2:Float,z2:Float,y:Float) {
            for(x in x1.toInt()..x2.toInt() step 3) line(x.toFloat(),y,z1,x.toFloat(),y,z2,3)
            for(z in z1.toInt()..z2.toInt() step 3) line(x1,y,z.toFloat(),x2,y,z.toFloat(),3)
            line(x1,y,z1,x2,y,z1,3); line(x2,y,z1,x2,y,z2,3)
            line(x2,y,z2,x1,y,z2,3); line(x1,y,z2,x1,y,z1,3)
        }
        roof(-28f,-14f,-12f,4f,4f)
        roof(8f,-20f,21f,-6f,4f)
        roof(-24f,-5f,-12f,4f,10f)
        roof(12f,1f,24f,11f,10f)
        roof(-7f,19f,7f,27f,16f)
        // Foundry's high furnace ribs, overhead lattice and elevated conveyor.
        roof(50f,-22f,88f,-7f,10.5f)
        roof(64f,5f,88f,12f,10f)
        for(x in 54..86 step 8) {
            val xf=x.toFloat()
            line(xf,0f,-22f,xf,9f,-18f,3)
            line(xf,9f,-18f,xf,10.5f,-12f,3)
            line(xf,10.5f,-12f,xf,9f,-7f,3)
            line(xf,9f,-7f,xf,0f,-4f,3)
        }
        // Underworks: restrained overhead conduits on the two return tunnels.
        for(z in listOf(-20f,13.5f)) {
            for(dz in listOf(-0.45f,0.45f)) line(61f,-2.6f,z+dz,77f,-2.6f,z+dz,6)
            for(x in 62..76 step 4) line(x.toFloat(),-2.6f,z-0.45f,x.toFloat(),-2.6f,z+0.45f,3)
        }
        // Nursery: tall translucent greenhouse arches and branching upper ribs.
        for(z in 50..86 step 6) {
            val zz=z.toFloat()
            for(side in listOf(-1f,1f)) {
                line(side*24f,0f,zz,side*20f,10f,zz,3)
                line(side*20f,10f,zz,side*12f,16f,zz,3)
                line(side*12f,16f,zz,side*5f,18f,zz,3)
            }
            line(-5f,18f,zz,5f,18f,zz,3)
        }
        for(x in listOf(-12f,12f)) line(x,16f,50f,x,16f,86f,3)
        // Ground causeways are suspended above the void, with clear side rails.
        for(z in listOf(-5f,5f)) {
            line(32f,1f,z,40f,1f,z,LatticeGuide.GUARD)
            for(x in 32..40 step 4) line(x.toFloat(),0f,z,x.toFloat(),1f,z,3)
        }
        for(x in listOf(-5f,5f)) {
            line(x,1f,32f,x,1f,40f,LatticeGuide.GUARD)
            for(z in 32..40 step 4) line(x,0f,z.toFloat(),x,1f,z.toFloat(),3)
        }
        // Distinctive amber portal frames identify the physical district routes.
        for(gx in listOf(32f,40f)) {
            for(z in listOf(-5f,5f)) line(gx,0f,z,gx,6f,z,1)
            line(gx,6f,-5f,gx,6f,5f,1)
        }
        for(gz in listOf(32f,40f)) {
            for(x in listOf(-5f,5f)) line(x,0f,gz,x,6f,gz,1)
            line(-5f,6f,gz,5f,6f,gz,1)
        }
        // Two different spectral carrier bands ride the already supported links.
        // Material 6 is Foundry's power signal, 7 Nursery's living-template signal.
        line(32f,1.06f,-5f,40f,1.06f,-5f,6)
        line(26f,7.06f,5f,46f,7.06f,5f,6)
        line(-5f,1.06f,32f,-5f,1.06f,40f,7)
        line(-3f,7.06f,28f,-3f,7.06f,48f,7)
        line(-4f,13.06f,30f,-4f,13.06f,46f,7)
        // Dotted inlaid tracks are on the deck, not floating objective arrows.
        // Their physical validity is also covered by standalone topology tests.
        for(s in LatticeGuide.strips()) line(s.x,s.y,s.z,s.xx,s.y,s.zz,s.role)
        for(l in allLifts.filter { DistrictPlan.height(it.floor)<DistrictPlan.height(it.destination) }) {
            val material=if(memoryDistrict(l.id)!=null) 5 else 3
            val y0=DistrictPlan.height(l.floor); val y1=DistrictPlan.height(l.destination)
            for(dx in listOf(-1.3f,1.3f)) for(dz in listOf(-1.3f,1.3f)) {
                line(l.x+dx,y0,l.z+dz,l.x+dx,y1+3f,l.z+dz,material)
            }
        }
        for (s in sources) {
            val y=DistrictPlan.height(s.floor)
            level.entities.add(GameEntity(s.id,EntityType.TERMINAL,Vector3D(s.x,y+0.9f,s.z),2.4f,name=s.name,value=s.text))
            // Source tower: unmistakable architectural landmark, not floating objective text.
            for (dx in listOf(-1.6f,1.6f)) for (dz in listOf(-1.6f,1.6f))
                line(s.x+dx,y,s.z+dz,s.x+dx,y+4.5f,s.z+dz,1)
            line(s.x-1.6f,y+4.5f,s.z-1.6f,s.x+1.6f,y+4.5f,s.z+1.6f,1)
            line(s.x+1.6f,y+4.5f,s.z-1.6f,s.x-1.6f,y+4.5f,s.z+1.6f,1)
            // Dormant life geometry only becomes visible once stabilized.
            for ((dx,dz) in listOf(-4f to 2f,4f to -2f,-2f to 4f)) {
                val px=s.x+dx; val pz=s.z+dz
                if (!isBlocked(px,pz,s.floor)) {
                    line(px,y,pz,px,y+1.8f,pz,4)
                    line(px,y+0.7f,pz,px-0.8f,y+1.3f,pz,4)
                    line(px,y+1.1f,pz,px+0.8f,y+1.7f,pz,4)
                    line(px,y+1.8f,pz,px,y+2.2f,pz+0.6f,4)
                }
            }
        }
        for (r in allRecords) {
            val memory=memoryDistrict(r.id)!=null
            level.entities.add(GameEntity(r.id,EntityType.TERMINAL,Vector3D(r.x,DistrictPlan.height(r.floor)+0.8f,r.z),2.2f,active=!memory,name=r.title,value=r.text))
            if(memory) {
                val y=DistrictPlan.height(r.floor)
                // Reconstructed archive alcove: an architectural outline, not a solid obstacle.
                for(dx in listOf(-1.2f,1.2f)) {
                    line(r.x+dx,y,r.z+1.1f,r.x+dx,y+2.7f,r.z+1.1f,5)
                    line(r.x+dx,y+2.7f,r.z+1.1f,r.x+dx,y+2.7f,r.z-1.1f,5)
                }
                line(r.x-1.2f,y+2.7f,r.z-1.1f,r.x+1.2f,y+2.7f,r.z-1.1f,5)
            }
        }
        // Local shutter controls on opposite sides of genuine doorway gaps.
        for(g in ShiftGateField.gates()) {
            val y=DistrictPlan.height(g.floor)
            for(side in listOf(-1,1)) {
                val x=g.controlX(side);val z=g.controlZ(side)
                level.entities.add(GameEntity(if(side<0)g.controlA else g.controlB,EntityType.TERMINAL,
                    Vector3D(x,y+.85f,z),1.8f,name=g.label))
                line(x,y,z,x,y+.85f,z,1)
            }
            // Permanent lintel/frame, moving panel drawn from the same collision state.
            for((x,z) in listOf(g.x1 to g.z1,g.x2 to g.z2)) line(x,y,z,x,y+ShiftGateField.HEIGHT,z,1)
            line(g.x1,y+ShiftGateField.HEIGHT,g.z1,g.x2,y+ShiftGateField.HEIGHT,g.z2,1)
        }
        // Resonance forks are visible, optional environmental tools, not sources or records.
        for(d in ResonanceField.devices()) {
            val y=DistrictPlan.height(d.floor)
            level.entities.add(GameEntity(d.id,EntityType.TERMINAL,Vector3D(d.x,y+0.78f,d.z),
                2.25f,name="Resonance fork"))
            for(axis in 0..1) for(sign in listOf(-1f,1f)) {
                val dx=if(axis==0)sign*0.58f else 0f
                val dz=if(axis==1)sign*0.58f else 0f
                line(d.x,y+0.15f,d.z,d.x+dx,y+0.65f,d.z+dz,1)
                line(d.x+dx,y+0.65f,d.z+dz,d.x+dx,y+1.8f,d.z+dz,1)
                line(d.x+dx,y+1.8f,d.z+dz,d.x+dx*0.55f,y+2.25f,d.z+dz*0.55f,1)
            }
        }
        // Compact native material life: different branching profiles on each district.
        for((f,x,z) in listOf(Triple(0,-24f,9f),Triple(1,-16f,12f),Triple(2,5f,20f),
            Triple(0,54f,-10f),Triple(1,88f,17f),Triple(0,84f,-19f))) {
            if(isBlocked(x,z,f)) continue
            val y=DistrictPlan.height(f)
            val h=1.6f
            line(x,y,z,x,y+h,z,4)
            for(i in 0..3) {
                val a=i*1.5707963f
                val dx=kotlin.math.cos(a)*0.7f
                val dz=kotlin.math.sin(a)*0.7f
                line(x,y+h*0.4f,z,x+dx,y+h*0.72f,z+dz,4)
                line(x+dx,y+h*0.72f,z+dz,x+dx*0.7f,y+h,z+dz*0.7f,4)
            }
        }
        for (l in allLifts) {
            val memory=memoryDistrict(l.id)!=null
            val material=if(memory) 5 else 3
            val y=DistrictPlan.height(l.floor)
            level.entities.add(GameEntity(l.id,EntityType.ELEVATOR,Vector3D(l.x,y,l.z),2.2f,active=!memory,name=if(memory) "Memory lift to ${DistrictPlan.label(l.destination)}" else "Lift to ${DistrictPlan.label(l.destination)}"))
            for (dx in listOf(-1.2f,1.2f)) for (dz in listOf(-1.2f,1.2f))
                line(l.x+dx,y,l.z+dz,l.x+dx,y+3f,l.z+dz,material)
            line(l.x-1.2f,y+3f,l.z-1.2f,l.x+1.2f,y+3f,l.z+1.2f,material)
        }
        listOf(Triple(0,24f,24f),Triple(1,16f,2f),Triple(2,4f,18f),
            Triple(0,66f,-18f),Triple(1,78f,8f),Triple(0,16f,58f),Triple(2,-14f,60f)).forEachIndexed { i,(floor,x,z) ->
            level.entities.add(GameEntity("genesis_drone_$i",EntityType.DRONE,Vector3D(x,DistrictPlan.height(floor)+1.5f,z),range=2.5f,name="${Morphogenesis.formName(i)} sentinel",morphVariant=i%3))
        }
        level.entities.add(GameEntity("genesis_core",EntityType.UPGRADE,Vector3D(12f,1f,-24f),1.5f,name="Neural reserve"))
        level.entities.add(GameEntity("foundry_core",EntityType.UPGRADE,Vector3D(56f,1f,-20f),1.5f,name="Foundry reserve"))
        level.entities.add(GameEntity("nursery_core",EntityType.UPGRADE,Vector3D(-14f,7f,80f),1.5f,name="Nursery reserve"))
    }
}

/** Activated source identities are durable. Their expanding visual field is simulation time, not wall time. */
class GenesisWorld(initial: GenesisProgress = GenesisProgress()) {
    private val radii = mutableStateMapOf<String,Float>()
    val network = Reconstitution()
    val journal = mutableStateListOf<String>()
    var progressListener: ((GenesisProgress)->Unit)? = null
    private var checkpointId:String?=null
    init {
        GenesisLayout.sources.filter { it.id in initial.sources }.forEach { radii[it.id]=it.radius }
        GenesisLayout.allRecords.filter { it.id in initial.journal }.forEach { journal.add(it.id) }
        checkpointId=initial.checkpoint?.takeIf { isActivated(it) }
        network.snap(settledMask())
    }
    val activatedCount get() = radii.size
    val totalSources get() = GenesisLayout.sources.size
    val allActivated get() = activatedCount == totalSources
    val allSettled get() = allActivated && GenesisLayout.sources.all { (radii[it.id] ?: 0f) >= it.radius }
    fun isActivated(id: String) = radii.containsKey(id)
    fun source(id: String) = GenesisLayout.sources.firstOrNull { it.id==id }
    fun record(id: String) = GenesisLayout.allRecords.firstOrNull { it.id==id }
    fun available(id:String) = GenesisLayout.memoryDistrict(id)?.let { network.memoryReady(it) } ?: true
    private fun settledMask():Int {
        var mask=0
        for(s in GenesisLayout.sources) if((radii[s.id] ?: 0f)>=s.radius) mask=mask or Reconstitution.bit(s.id)
        return mask
    }
    fun progress() = GenesisProgress(radii.keys.toSet(),journal.toSet(),checkpointId)
    fun checkpointSource() = checkpointId?.let { source(it) }
    fun restoreSettled() { GenesisLayout.sources.forEach { if (isActivated(it.id)) radii[it.id]=it.radius }; network.snap(settledMask()) }
    fun activate(id: String): Boolean {
        if (source(id)==null || isActivated(id)) return false
        radii[id]=0.6f
        checkpointId=id
        progressListener?.invoke(progress())
        return true
    }
    fun read(id: String): Boolean {
        if (record(id)==null || !available(id) || id in journal) return false
        journal.add(id); progressListener?.invoke(progress()); return true
    }
    fun tick(dt: Float) {
        for (s in GenesisLayout.sources) {
            val r=radii[s.id] ?: continue
            if (r<s.radius) radii[s.id]=(r+dt*7f).coerceAtMost(s.radius)
        }
        network.tick(settledMask(),dt)
    }
    fun radius(id: String) = radii[id] ?: 0f
    fun stabilityAt(x: Float,z: Float): Float {
        var stability=network.baselineAt(x,z)
        for (s in GenesisLayout.sources) {
            val r=radii[s.id] ?: continue
            val dx=x-s.x; val dz=z-s.z
            val edge = r - sqrt(dx*dx+dz*dz)
            stability=maxOf(stability,(edge/2f).coerceIn(0f,1f))
        }
        return stability
    }
}
