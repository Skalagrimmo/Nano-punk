package com.example.engine

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import kotlin.math.ceil
import kotlin.math.sqrt

data class GenesisProgress(val sources: Set<String> = emptySet(), val journal: Set<String> = emptySet())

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
    const val bound = 32f
    val platforms = listOf(
        listOf(Platform(-32f,-32f,32f,32f)),
        listOf(Platform(-26f,-8f,-8f,15f), Platform(-10f,2f,10f,10f),
            Platform(8f,-8f,26f,16f), Platform(-4f,8f,4f,24f), Platform(-8f,20f,8f,28f)),
        listOf(Platform(-10f,15f,10f,30f), Platform(-18f,20f,-8f,26f), Platform(8f,20f,18f,26f))
    )
    val walls = listOf(
        // Archive courtyard with south and east entrances.
        GenesisWall(0,-28f,-14f,-28f,4f), GenesisWall(0,-28f,4f,-12f,4f),
        GenesisWall(0,-28f,-14f,-22f,-14f), GenesisWall(0,-18f,-14f,-12f,-14f),
        GenesisWall(0,-12f,-14f,-12f,-7f), GenesisWall(0,-12f,-3f,-12f,4f),
        // Industrial service hall and central spine with open passages.
        GenesisWall(0,8f,-20f,26f,-20f), GenesisWall(0,26f,-20f,26f,-6f),
        GenesisWall(0,8f,-20f,8f,-13f), GenesisWall(0,8f,-9f,8f,-6f),
        GenesisWall(0,8f,-6f,14f,-6f), GenesisWall(0,18f,-6f,26f,-6f),
        GenesisWall(0,-7f,13f,-7f,22f), GenesisWall(0,7f,13f,7f,22f),
        // Mezzanine maintenance compartments, leaving skybridge connections open.
        GenesisWall(1,-24f,-5f,-12f,-5f), GenesisWall(1,-24f,-5f,-24f,2f),
        GenesisWall(1,12f,11f,24f,11f), GenesisWall(1,24f,1f,24f,11f),
        // Crown chamber with two entrances.
        GenesisWall(2,-7f,19f,-7f,27f), GenesisWall(2,7f,19f,7f,27f),
        GenesisWall(2,-7f,27f,-2f,27f), GenesisWall(2,2f,27f,7f,27f)
    )
    val sources = listOf(
        GenesisSource("source_archive","Archive Source",0,-23f,-6f,25f,
            "Civil registry recovered. The archives preserve the last addresses of the living. Rebuild their foundations."),
        GenesisSource("source_conduit","Conduit Source",1,19f,7f,25f,
            "Distribution mesh isolated. The elevated conduit still remembers how to carry energy across the district."),
        GenesisSource("source_crown","Crown Source",2,0f,25f,25f,
            "The upper relay was built to keep the biogenic lattice alive. Restore the carrier signal. Let the world remember life.")
    )
    val records = listOf(
        GenesisRecord("log_first","Maintenance dispatch 01",0,1f,-25f,
            "GOD TECH — NO LIFE. The western archive has a surviving source. Follow the broken wall toward the west; there are gaps on its south and east sides."),
        GenesisRecord("log_archive","Registry fragment",0,-20f,0f,
            "We stopped counting citizens and started counting atoms. The west lift beyond the courtyard still connects to the upper terraces."),
        GenesisRecord("log_service","Service route bulletin",0,18f,-12f,
            "Both the western and eastern lifts reach the same mezzanine. The skybridge is still traversable, but the edges are not."),
        GenesisRecord("log_bridge","Technician's recording",1,-2f,6f,
            "The Conduit Source is on the eastern terrace. The narrow north causeway leads to a second lift and the Crown."),
        GenesisRecord("log_crown","Last gardener",2,-14f,23f,
            "When the lattice is quiet, watch the ground. We left dormant seeds in the old terraces. The towers were never meant to be empty.")
    )
    val lifts = listOf(
        GenesisLift("lift_west_up",0,1,-18f,7f), GenesisLift("lift_west_down",1,0,-18f,7f),
        GenesisLift("lift_east_up",0,1,16f,7f), GenesisLift("lift_east_down",1,0,16f,7f),
        GenesisLift("lift_crown_up",1,2,0f,22f), GenesisLift("lift_crown_down",2,1,0f,22f)
    )

    /** Radius samples against union of connected platforms; no invisible floors over gaps. */
    fun isBlocked(x: Float, z: Float, floor: Int, radius: Float = 0.25f): Boolean {
        if (floor !in platforms.indices || !x.isFinite() || !z.isFinite()) return true
        val decks = platforms[floor]
        fun supported(px: Float, pz: Float) = decks.any { it.contains(px, pz) }
        if (!supported(x,z) || !supported(x-radius,z) || !supported(x+radius,z) ||
            !supported(x,z-radius) || !supported(x,z+radius)) return true
        return walls.any { it.floor == floor && it.blocks(x,z,radius) }
    }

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
            val y=floor*6f
            for (deck in decks) {
                with(deck) {
                    // Grid cells and perimeter; upper walkways have visible rails and piers.
                    for (x in x1.toInt()..x2.toInt() step 4) line(x.toFloat(),y,z1,x.toFloat(),y,z2)
                    for (z in z1.toInt()..z2.toInt() step 4) line(x1,y,z.toFloat(),x2,y,z.toFloat())
                    line(x1,y,z1,x2,y,z1); line(x2,y,z1,x2,y,z2)
                    line(x2,y,z2,x1,y,z2); line(x1,y,z2,x1,y,z1)
                    if (floor > 0) {
                        for (x in listOf(x1,x2)) for (z in listOf(z1,z2)) line(x,0f,z,x,y,z,3)
                        // Rails only where the neighboring position has no supporting deck.
                        fun rail(x: Float,z: Float,xx: Float,zz: Float,nx: Float,nz: Float) {
                            val n=ceil(sqrt((xx-x)*(xx-x)+(zz-z)*(zz-z))/4f).toInt().coerceAtLeast(1)
                            for (i in 0 until n) {
                                val a=i.toFloat()/n; val b=(i+1f)/n
                                val ax=x+(xx-x)*a; val az=z+(zz-z)*a
                                val bx=x+(xx-x)*b; val bz=z+(zz-z)*b
                                if (decks.none { it.contains((ax+bx)/2f+nx,(az+bz)/2f+nz) }) {
                                    line(ax,y+1f,az,bx,y+1f,bz,3); line(ax,y,az,ax,y+1f,az,3)
                                }
                            }
                        }
                        rail(x1,z1,x2,z1,0f,-0.3f); rail(x2,z1,x2,z2,0.3f,0f)
                        rail(x2,z2,x1,z2,0f,0.3f); rail(x1,z2,x1,z1,-0.3f,0f)
                    }
                }
            }
        }
        for (wall in walls) with(wall) {
            val y=floor*6f
            line(x1,y,z1,x2,y,z2); line(x1,y+4f,z1,x2,y+4f,z2,3)
            val n=ceil(sqrt((x2-x1)*(x2-x1)+(z2-z1)*(z2-z1))/3f).toInt().coerceAtLeast(1)
            for (i in 0..n) {
                val t=i.toFloat()/n; val x=x1+(x2-x1)*t; val z=z1+(z2-z1)*t
                line(x,y,z,x,y+4f,z,3)
                if(i<n) {
                    val u=(i+1f)/n; line(x,y,z,x1+(x2-x1)*u,y+4f,z1+(z2-z1)*u,3)
                }
            }
        }
        for (s in sources) {
            val y=s.floor*6f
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
        for (r in records) level.entities.add(GameEntity(r.id,EntityType.TERMINAL,Vector3D(r.x,r.floor*6f+0.8f,r.z),2.2f,name=r.title,value=r.text))
        for (l in lifts) {
            val y=l.floor*6f
            level.entities.add(GameEntity(l.id,EntityType.ELEVATOR,Vector3D(l.x,y,l.z),2.2f,name="Lift to F${l.destination}"))
            for (dx in listOf(-1.2f,1.2f)) for (dz in listOf(-1.2f,1.2f))
                line(l.x+dx,y,l.z+dz,l.x+dx,y+3f,l.z+dz,3)
            line(l.x-1.2f,y+3f,l.z-1.2f,l.x+1.2f,y+3f,l.z+1.2f,3)
        }
        listOf(Triple(0,24f,24f),Triple(1,16f,2f),Triple(2,4f,18f)).forEachIndexed { i,(floor,x,z) ->
            level.entities.add(GameEntity("genesis_drone_$i",EntityType.DRONE,Vector3D(x,floor*6f+1.5f,z),range=2.5f,name="Drifting sentinel"))
        }
        level.entities.add(GameEntity("genesis_core",EntityType.UPGRADE,Vector3D(12f,1f,-24f),1.5f,name="Neural reserve"))
    }
}

/** Activated source identities are durable. Their expanding visual field is simulation time, not wall time. */
class GenesisWorld(initial: GenesisProgress = GenesisProgress()) {
    private val radii = mutableStateMapOf<String,Float>()
    val journal = mutableStateListOf<String>()
    var progressListener: ((GenesisProgress)->Unit)? = null
    init {
        GenesisLayout.sources.filter { it.id in initial.sources }.forEach { radii[it.id]=it.radius }
        GenesisLayout.records.filter { it.id in initial.journal }.forEach { journal.add(it.id) }
    }
    val activatedCount get() = radii.size
    val totalSources get() = GenesisLayout.sources.size
    val allActivated get() = activatedCount == totalSources
    val allSettled get() = allActivated && GenesisLayout.sources.all { (radii[it.id] ?: 0f) >= it.radius }
    fun isActivated(id: String) = radii.containsKey(id)
    fun source(id: String) = GenesisLayout.sources.firstOrNull { it.id==id }
    fun record(id: String) = GenesisLayout.records.firstOrNull { it.id==id }
    fun progress() = GenesisProgress(radii.keys.toSet(),journal.toSet())
    fun restoreSettled() { GenesisLayout.sources.forEach { if (isActivated(it.id)) radii[it.id]=it.radius } }
    fun activate(id: String): Boolean {
        if (source(id)==null || isActivated(id)) return false
        radii[id]=0.6f
        progressListener?.invoke(progress())
        return true
    }
    fun read(id: String): Boolean {
        if (record(id)==null || id in journal) return false
        journal.add(id); progressListener?.invoke(progress()); return true
    }
    fun tick(dt: Float) {
        for (s in GenesisLayout.sources) {
            val r=radii[s.id] ?: continue
            if (r<s.radius) radii[s.id]=(r+dt*7f).coerceAtMost(s.radius)
        }
    }
    fun radius(id: String) = radii[id] ?: 0f
    fun stabilityAt(x: Float,z: Float): Float {
        var stability=0f
        for (s in GenesisLayout.sources) {
            val r=radii[s.id] ?: continue
            val dx=x-s.x; val dz=z-s.z
            val edge = r - sqrt(dx*dx+dz*dz)
            stability=maxOf(stability,(edge/2f).coerceIn(0f,1f))
        }
        return stability
    }
}
