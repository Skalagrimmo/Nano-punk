package com.example.ui.render

import android.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import com.example.engine.Camera
import com.example.engine.GameEntity
import com.example.engine.Morphogenesis
import com.example.engine.Reconstitution
import com.example.engine.Vector3D
import kotlin.math.sqrt

/**
 * The engine owns the pose; this renderer is read-only. It reuses one mesh,
 * projected vertex buffer and two native line batches for every visible drone.
 * Far LOD skips intermediate samples without changing the underlying pose.
 */
internal class GenesisMorphRenderer {
    private val mesh=Morphogenesis.Mesh()
    private val projected=FloatArray(Morphogenesis.VERTICES*3)
    private val clipped=FloatArray(3)
    private val railPoints=FloatArray(Morphogenesis.maxEdgeCount(true,false)*SurfaceRaster.MAX_LINE_FLOATS)
    private val webPoints=FloatArray(Morphogenesis.maxEdgeCount(true,true)*SurfaceRaster.MAX_LINE_FLOATS)
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { style=Paint.Style.STROKE }

    private fun batch(camera:Camera,position:Vector3D,w:Float,h:Float,variant:Int,fine:Boolean,web:Boolean,output:FloatArray,depth:SurfaceRaster?):Int {
        val local=mesh.xyz
        var n=0
        for(e in 0 until Morphogenesis.edgeCount(variant,fine,web)) {
            val a=Morphogenesis.edgeVertex(variant,fine,web,e,0)*3
            val b=Morphogenesis.edgeVertex(variant,fine,web,e,1)*3
            val ad=projected[a+2]; val bd=projected[b+2]
            if(ad<0.1f && bd<0.1f) continue
            if(ad>=0.1f && bd>=0.1f) {
                if(depth!=null) n=depth.line(projected[a],projected[a+1],ad,projected[b],projected[b+1],bd,output,n)
                else {
                    output[n++]=projected[a]; output[n++]=projected[a+1]
                    output[n++]=projected[b]; output[n++]=projected[b+1]
                }
            } else {
                // Clip to the near plane instead of vanishing when the player
                // approaches part of a long flexible body.
                val rear=if(ad<0.1f) a else b
                val front=if(rear==a) b else a
                val rd=projected[rear+2]; val fd=projected[front+2]
                if(fd<=0.1001f) continue
                val t=(0.1001f-rd)/(fd-rd)
                val x=position.x+local[rear]+(local[front]-local[rear])*t
                val y=position.y+local[rear+1]+(local[front+1]-local[rear+1])*t
                val z=position.z+local[rear+2]+(local[front+2]-local[rear+2])*t
                if(!camera.projectCoherentInto(x,y,z,w,h,clipped,0)) continue
                if(depth!=null) n=depth.line(clipped[0],clipped[1],clipped[2],projected[front],projected[front+1],fd,output,n)
                else {
                    output[n++]=clipped[0]; output[n++]=clipped[1]
                    output[n++]=projected[front]; output[n++]=projected[front+1]
                }
            }
        }
        return n
    }

    fun render(ds:DrawScope,camera:Camera,entity:GameEntity,w:Float,h:Float,depth:SurfaceRaster?=null) {
        val pos=entity.position
        val dx=pos.x-camera.x; val dy=pos.y-camera.y; val dz=pos.z-camera.z
        val distance=sqrt(dx*dx+dy*dy+dz*dz)
        if(distance>46f || !camera.isSphereInFrustum(pos,Morphogenesis.BOUND,w,h)) return
        val state=entity.morphState()
        mesh.build(state)
        val fine=distance<Morphogenesis.DETAIL_DISTANCE
        val variant=state.variant()
        val xyz=mesh.xyz
        for(i in 0 until Morphogenesis.vertexCount(variant)) if(Morphogenesis.used(variant,fine,i)) {
            val v=i*3
            camera.projectCoherentInto(pos.x+xyz[v],pos.y+xyz[v+1],pos.z+xyz[v+2],w,h,projected,v)
        }
        val frozen=entity.stunTimer>0f
        val slowed=entity.slowTimer>0f
        // State is communicated by both colour and actual deformation speed.
        val rgb=when {
            frozen -> 0x85F3FF
            slowed -> 0xFFB55E
            entity.isAlert -> 0xFF405E
            entity.isInvestigating -> 0xF3D97A
            else -> if(entity.morphVariant>=0) Reconstitution.sentinel(entity.morphVariant).color else 0xE977A5
        }
        val opacity=(1f-distance/30f).coerceIn(0.14f,1f)
        val canvas=ds.drawContext.canvas.nativeCanvas
        val webCount=batch(camera,pos,w,h,variant,fine,true,webPoints,depth)
        if(webCount>0) {
            paint.color=((opacity*0.56f*255f).toInt() shl 24) or rgb
            paint.strokeWidth=if(fine) 1.05f else 0.9f
            canvas.drawLines(webPoints,0,webCount,paint)
        }
        val railCount=batch(camera,pos,w,h,variant,fine,false,railPoints,depth)
        if(railCount>0) {
            paint.color=((opacity*255f).toInt() shl 24) or rgb
            paint.strokeWidth=if(frozen) 2.3f else if(fine) 1.8f else 1.4f
            canvas.drawLines(railPoints,0,railCount,paint)
        }
    }
}
