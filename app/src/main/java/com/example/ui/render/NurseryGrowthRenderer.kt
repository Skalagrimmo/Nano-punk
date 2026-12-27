package com.example.ui.render

import android.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import com.example.engine.Camera
import com.example.engine.NurseryGrowth
import com.example.engine.Reconstitution
import com.example.engine.Vector3D
import kotlin.math.sqrt

/** Extending geometry, rather than alpha-only foliage. Static plant groups
 * reuse one projection and line buffer, and share the architectural depth grid. */
internal class NurseryGrowthRenderer {
    private class Group(val plant:NurseryGrowth.Plant) {
        val center=Vector3D(plant.x,plant.y,plant.z)
    }
    private val groups=NurseryGrowth.plants().map { Group(it) }
    private val view=FloatArray(6)
    private val lines=FloatArray(16*SurfaceRaster.MAX_LINE_FLOATS)
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { style=Paint.Style.STROKE }
    private val rgb=intArrayOf(0x80C6A0,0xADF2BD,0xDDF4C3)
    private val widths=floatArrayOf(1.65f,1.45f,1.1f)

    private fun append(camera:Camera,e:NurseryGrowth.Edge,t:Float,w:Float,h:Float,depth:SurfaceRaster?,offset:Int):Int {
        val a=e.from; val b=e.to
        camera.viewInto(a.x,a.y,a.z,view,0)
        camera.viewInto(a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t,a.z+(b.z-a.z)*t,view,3)
        val near=SurfaceRaster.NEAR
        if(view[2]<near && view[5]<near)return offset
        if(view[2]<near || view[5]<near) {
            val r=if(view[2]<near) 0 else 3; val f=3-r
            val q=(near-view[r+2])/(view[f+2]-view[r+2])
            view[r]+=q*(view[f]-view[r]);view[r+1]+=q*(view[f+1]-view[r+1]);view[r+2]=near
        }
        val ax=w*.5f+400f*view[0]/view[2];val ay=h*.5f-400f*view[1]/view[2]
        val bx=w*.5f+400f*view[3]/view[5];val by=h*.5f-400f*view[4]/view[5]
        if(depth!=null)return depth.line(ax,ay,view[2],bx,by,view[5],lines,offset)
        lines[offset]=ax;lines[offset+1]=ay;lines[offset+2]=bx;lines[offset+3]=by
        return offset+4
    }
    fun render(ds:DrawScope,camera:Camera,network:Reconstitution,w:Float,h:Float,depth:SurfaceRaster?) {
        val progress=NurseryGrowth.progress(network.structure(2),network.power(2),network.life(2))
        if(progress<=.025f)return
        val canvas=ds.drawContext.canvas.nativeCanvas
        for(group in groups) {
            val p=group.plant
            val dx=p.x-camera.x;val dz=p.z-camera.z
            val distance=sqrt(dx*dx+dz*dz)
            val fade=LatticeLighting.distanceFade(distance)
            if(fade<=.01f || !camera.isSphereInFrustum(group.center,p.radius,w,h))continue
            for(tone in 0..2) {
                val detail=if(tone==NurseryGrowth.CROWN) 1f-PhotonField.smooth((distance-22f)/12f) else 1f
                val opacity=(fade*detail*(if(tone==NurseryGrowth.CROWN) .80f else .94f)*255f).toInt().coerceIn(0,255)
                if(opacity<=3)continue
                paint.color=(opacity shl 24) or rgb[tone]
                paint.strokeWidth=widths[tone]
                var n=0
                for(e in p.edges) {
                    if(e.tone!=tone)continue
                    val t=e.fraction(progress)
                    if(t<=.0001f)continue
                    if(n+SurfaceRaster.MAX_LINE_FLOATS>lines.size) {
                        if(n>0)canvas.drawLines(lines,0,n,paint)
                        n=0
                    }
                    n=append(camera,e,t,w,h,depth,n)
                }
                if(n>0)canvas.drawLines(lines,0,n,paint)
            }
        }
    }
}
