package com.example.ui.render

import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.engine.Camera
import com.example.engine.DistrictPlan
import com.example.engine.GameEngine
import com.example.engine.GenesisLayout
import com.example.engine.LatticeGuide
import com.example.engine.Line3D
import com.example.engine.Point2D
import com.example.engine.Reconstitution
import com.example.engine.Vector3D
import kotlin.math.floor
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Geometry cache and one-pass spectral renderer for Genesis.
 * Distances, phase coefficients and segment bounds are baked once per layout.
 * Shared endpoints use the same local deformation and projection per frame.
 */
internal class GenesisPhotonics {
    private class Vertex(val pos: Vector3D) {
        val horizontal=FloatArray(GenesisLayout.sources.size)
        val spatialSquared=FloatArray(horizontal.size)
        val sample=PhotonField.Sample()
        // Doorway transition weights, baked once for each shared endpoint.
        val east=Reconstitution.eastWeight(pos.x)
        val north=(1f-east)*Reconstitution.northWeight(pos.z)
        val genesis=1f-east-north
        private val phaseX=pos.x*0.42f+pos.z*0.33f
        private val phaseY=pos.y*0.45f+pos.z*0.32f
        val sinX=sin(phaseX); val cosX=cos(phaseX)
        val sinY=sin(phaseY); val cosY=cos(phaseY)
        var frame=0L
        var visible=false
        var sx=0f; var sy=0f; var rawX=0f; var rawY=0f; var depth=0f
        init {
            for(i in horizontal.indices) {
                val source=GenesisLayout.sources[i]
                val dx=pos.x-source.x; val dz=pos.z-source.z
                val dy=pos.y-(DistrictPlan.height(source.floor)+2.2f)
                horizontal[i]=sqrt(dx*dx+dz*dz)
                spatialSquared[i]=dx*dx+dz*dz+dy*dy
            }
        }
    }
    private class Edge(val a:Vertex,val b:Vertex,val material:Int) {
        val center=(a.pos+b.pos)*0.5f
        val radius=(b.pos-a.pos).length()*0.5f+0.3f
        val district=GenesisLayout.districtAt(center.x,center.z).id
        val east=Reconstitution.eastWeight(center.x)
        val north=(1f-east)*Reconstitution.northWeight(center.z)
        val ordered=LatticeLighting.orderedWire(material,east,north)
    }
    private var layout:List<Line3D>?=null
    private var first:Line3D?=null
    private var edgeCount=0
    private var buckets=emptyMap<Long,List<Edge>>()
    private fun cell(v:Float) = floor(v/16f).toInt()
    private fun key(x:Int,z:Int) = (x.toLong() shl 32) or (z.toLong() and 0xffffffffL)
    private val radii=FloatArray(GenesisLayout.sources.size)
    private val limits=FloatArray(radii.size) { GenesisLayout.sources[it].radius }
    private val baseline=FloatArray(3)
    private val power=FloatArray(3)
    private var frame=0L
    private var timeSinX=0f; private var timeCosX=0f
    private var timeSinY=0f; private var timeCosY=0f
    private val ringCos=FloatArray(41) { cos(it*6.2831853f/40f) }
    private val ringSin=FloatArray(41) { sin(it*6.2831853f/40f) }

    private val nurseryGrowth=NurseryGrowthRenderer()
    private val screen=FloatArray(3)
    private val near=FloatArray(3)
    private val wirePoints=FloatArray(SurfaceRaster.MAX_LINE_FLOATS)
    private val wirePaint=Paint(Paint.ANTI_ALIAS_FLAG).apply { style=Paint.Style.STROKE }

    private fun cache(lines:List<Line3D>) {
        if(layout===lines && first===lines.firstOrNull() && edgeCount==lines.size) return
        val vertices=HashMap<Vector3D,Vertex>()
        fun vertex(pos:Vector3D)=vertices.getOrPut(pos) { Vertex(pos) }
        val chunks=HashMap<Long,MutableList<Edge>>()
        for(line in lines) {
            val edge=Edge(vertex(line.start),vertex(line.end),line.colorType)
            chunks.getOrPut(key(cell(edge.center.x),cell(edge.center.z))) { mutableListOf() }.add(edge)
        }
        buckets=chunks; edgeCount=lines.size
        layout=lines; first=lines.firstOrNull()
    }

    private fun project(v:Vertex,camera:Camera,w:Float,h:Float):Boolean {
        if(v.frame==frame) return v.visible
        v.frame=frame
        v.visible=camera.projectCoherentInto(v.pos.x,v.pos.y,v.pos.z,w,h,screen,0)
        v.depth=screen[2]
        PhotonField.sample(v.horizontal,v.spatialSquared,radii,limits,v.sample)
        val regional=baseline[0]*v.genesis+baseline[1]*v.east+baseline[2]*v.north
        if(regional>v.sample.coherence) {
            v.sample.coherence=regional
            v.sample.front=minOf(v.sample.front,1f-PhotonField.smooth((regional-0.65f)/0.35f))
        }
        v.sample.emission=maxOf(v.sample.emission,(power[0]*v.genesis+power[1]*v.east+power[2]*v.north)*0.34f)
        val warp=PhotonField.warpAmplitude(v.sample.coherence)
        // Time coefficients are common to the whole frame; no per-edge sin/cos.
        if(v.visible) {
            v.rawX=screen[0];v.rawY=screen[1]
            v.sx=screen[0]+(timeSinX*v.cosX+timeCosX*v.sinX)*4f*warp
            v.sy=screen[1]+(timeCosY*v.cosY-timeSinY*v.sinY)*3f*warp
        }
        return v.visible
    }

    fun render(ds:DrawScope,engine:GameEngine,time:Float,w:Float,h:Float,surfaces:GenesisSurfaceRenderer?) {
        val world=engine.genesis ?: return
        val camera=engine.camera
        cache(engine.level.lines)
        for(i in radii.indices) radii[i]=world.radius(GenesisLayout.sources[i].id)
        for(d in 0..2) { baseline[d]=world.network.baseline(d); power[d]=world.network.power(d) }
        frame++
        timeSinX=sin(time*2.1f); timeCosX=cos(time*2.1f)
        timeSinY=sin(time*1.7f); timeCosY=cos(time*1.7f)
        val carrierSin=sin(time*1.2f); val carrierCos=cos(time*1.2f)
        var glows=0
        val lattice=engine.structuralLighting
        val reach=PhotonField.DRAW_DISTANCE
        for(cx in cell(camera.x-reach)..cell(camera.x+reach)) for(cz in cell(camera.z-reach)..cell(camera.z+reach)) {
            val chunk=buckets[key(cx,cz)] ?: continue
            for(e in chunk) {
            if(!lattice && LatticeGuide.added(e.material))continue
            if(!LatticeGuide.visibleFrom(e.material,e.center.y,camera.y))continue
            val role=if(lattice) e.material else LatticeGuide.classic(e.material)
            val visibility=when(role) {
                4 -> world.network.life(e.district)
                5 -> world.network.memory(e.district)
                6 -> power[1]
                7 -> power[2]
                else -> 1f
            }
            if(visibility<=0.001f) continue
            val dx=e.center.x-camera.x; val dz=e.center.z-camera.z
            if(dx*dx+dz*dz>PhotonField.DRAW_DISTANCE*PhotonField.DRAW_DISTANCE) continue
            if(!camera.isSphereInFrustum(e.center,e.radius,w,h)) continue
            val av=project(e.a,camera,w,h);val bv=project(e.b,camera,w,h)
            if(!av&&!bv) continue
            // Physical route cues stay attached to rails/treads even while the
            // surrounding material is unstable and its ordinary mesh deforms.
            val anchored=lattice && LatticeGuide.isGuide(role)
            var ax=if(anchored)e.a.rawX else e.a.sx; var ay=if(anchored)e.a.rawY else e.a.sy; var ad=e.a.depth
            var bx=if(anchored)e.b.rawX else e.b.sx; var by=if(anchored)e.b.rawY else e.b.sy; var bd=e.b.depth
            if(!av || !bv) {
                val rear=if(!av)e.a else e.b; val frontVertex=if(!av)e.b else e.a
                if(frontVertex.depth<=SurfaceRaster.NEAR)continue
                val t=(SurfaceRaster.NEAR-rear.depth)/(frontVertex.depth-rear.depth)
                val p=rear.pos;val q=frontVertex.pos
                if(!camera.projectCoherentInto(p.x+(q.x-p.x)*t,p.y+(q.y-p.y)*t,p.z+(q.z-p.z)*t,w,h,near,0))continue
                if(!av){ax=near[0];ay=near[1];ad=near[2]}else{bx=near[0];by=near[1];bd=near[2]}
            }
            val count=surfaces?.raster?.line(ax,ay,ad,bx,by,bd,wirePoints,0) ?: -1
            if(count==0)continue
            val a=e.a.sample; val b=e.b.sample
            val stable=(a.coherence+b.coherence)*0.5f
            if(role==4 && PhotonField.lifeVisibility(stable)<=0.001f) continue
            val front=maxOf(a.front,b.front)
            val emission=(a.emission+b.emission)*0.5f
            val depth=(ad+bd)*0.5f
            // Slow travelling carrier, phase-linked to the existing shared nodes.
            val carrier=0.5f+0.25f*(carrierSin*(e.a.cosX+e.b.cosX)+carrierCos*(e.a.sinX+e.b.sinX))
            val distance=if(lattice)sqrt(dx*dx+dz*dz) else depth
            val radial=if(lattice)LatticeLighting.distanceFade(distance) else PhotonField.depthFactor(depth)
            val special=role in 4..7
            val spectral=when(role) {
                5 -> Color(0xFFD8D4FF).copy(alpha=radial)
                6,7 -> (if(role==6) Color(0xFFFAD29A) else Color(0xFF8BFFD0))
                    .copy(alpha=radial*(0.6f+0.4f*carrier))
                4 -> Color(PhotonField.color(4,stable,front,emission,depth,carrier)).let {
                    if(lattice)it.copy(alpha=(it.alpha/PhotonField.depthFactor(depth)*radial).coerceIn(0f,1f)) else it
                }
                else -> if(lattice)Color(LatticeLighting.wire(role,e.ordered,stable,front,emission,distance,carrier))
                    else Color(PhotonField.color(role,stable,front,emission,depth,carrier))
            }
            val color=if(visibility<1f) spectral.copy(alpha=spectral.alpha*visibility) else spectral
            // Only highlights get a second, thin halo; no texture, bloom, or
            // full-screen effect. Budget remains constant as the map grows.
            val bright=if(lattice) special || role==1 || (front>0.45f && role==LatticeGuide.OUTLINE) ||
                (LatticeGuide.isGuide(role) && stable>0.85f && emission>0.46f)
                else front>0.28f || (stable>0.85f && emission>0.46f) || role>=4
            if(bright && depth<20f && glows<PhotonField.GLOW_BUDGET) {
                val glowAlpha=color.alpha*0.16f
                if(count<0) ds.drawLine(color.copy(alpha=glowAlpha),Offset(ax,ay),Offset(bx,by),strokeWidth=4.2f)
                else {
                    wirePaint.color=color.copy(alpha=glowAlpha).toArgb();wirePaint.strokeWidth=4.2f
                    ds.drawContext.canvas.nativeCanvas.drawLines(wirePoints,0,count,wirePaint)
                }
                glows++
            }
            val width=if(lattice && !special) LatticeLighting.width(role)
                else if(role>=4) 2f else if(role==1) 1.6f else 1.15f
            if(count<0) ds.drawLine(color,Offset(ax,ay),Offset(bx,by),strokeWidth=width+front*0.55f)
            else {
                wirePaint.color=color.toArgb();wirePaint.strokeWidth=width+front*0.55f
                ds.drawContext.canvas.nativeCanvas.drawLines(wirePoints,0,count,wirePaint)
            }
            }
        }
        nurseryGrowth.render(ds,camera,world.network,w,h,surfaces?.raster)
        renderSources(ds,engine,w,h,surfaces)
    }

    private fun renderSources(ds:DrawScope,engine:GameEngine,w:Float,h:Float,surfaces:GenesisSurfaceRenderer?) {
        fun stroke(a:Point2D,b:Point2D,color:Color,width:Float) {
            if(surfaces!=null) surfaces.drawLine(ds,a,b,color,width)
            else ds.drawLine(color,Offset(a.x,a.y),Offset(b.x,b.y),width)
        }
        val camera=engine.camera
        val floor=engine.currentFloorIndex
        val y=engine.level.floorHeights[floor]+0.04f
        for(i in radii.indices) {
            val source=GenesisLayout.sources[i]
            val r=radii[i]
            if(r<=0f) continue
            val sourceDX=source.x-camera.x; val sourceDZ=source.z-camera.z
            val reach=PhotonField.DRAW_DISTANCE+r
            if(sourceDX*sourceDX+sourceDZ*sourceDZ>reach*reach) continue
            // The field reaches across levels according to the world rules,
            // but its visible contour belongs only on supported floor surfaces.
            if(r<source.radius) {
                val decks=GenesisLayout.platforms[floor]
                for(j in 0 until 40) {
                    val ax=source.x+ringCos[j]*r; val az=source.z+ringSin[j]*r
                    val bx=source.x+ringCos[j+1]*r; val bz=source.z+ringSin[j+1]*r
                    if(!decks.any { it.contains(ax,az) } || !decks.any { it.contains(bx,bz) } ||
                       !decks.any { it.contains((ax+bx)*0.5f,(az+bz)*0.5f) }) continue
                    val a=camera.projectCoherent(Vector3D(ax,y,az),w,h)
                    val b=camera.projectCoherent(Vector3D(bx,y,bz),w,h)
                    if(a!=null && b!=null) {
                        val opacity=PhotonField.depthFactor((a.depth+b.depth)*0.5f)
                        stroke(a,b,Color(0xFFF3C481).copy(alpha=opacity*0.9f),2f)
                    }
                }
            }
            // A stable source has a steady crystalline heart, not a floating
            // objective icon. It is anchored inside the existing source tower.
            val center=Vector3D(source.x,DistrictPlan.height(source.floor)+2.2f,source.z)
            val dx=center.x-camera.x; val dz=center.z-camera.z
            if(dx*dx+dz*dz>PhotonField.DRAW_DISTANCE*PhotonField.DRAW_DISTANCE ||
                !camera.isSphereInFrustum(center,1.3f,w,h)) continue
            val top=Vector3D(center.x,center.y+0.85f,center.z)
            val bottom=Vector3D(center.x,center.y-0.85f,center.z)
            val pTop=camera.projectCoherent(top,w,h)
            val pBottom=camera.projectCoherent(bottom,w,h)
            for(j in 0 until 4) {
                val p=camera.projectCoherent(Vector3D(center.x+ringCos[j*10]*0.72f,
                    center.y,center.z+ringSin[j*10]*0.72f),w,h) ?: continue
                val c=Color(0xFFE5FFF3).copy(alpha=PhotonField.depthFactor(p.depth))
                if(pTop!=null) stroke(p,pTop,c,2.1f)
                if(pBottom!=null) stroke(p,pBottom,c,2.1f)
            }
        }
    }
}
