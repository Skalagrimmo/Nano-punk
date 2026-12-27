package com.example.ui.render

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import com.example.engine.GameEngine
import com.example.engine.GenesisLayout
import com.example.engine.GenesisTraversal
import com.example.engine.Point2D
import com.example.engine.SurfacePlan
import com.example.engine.Vector3D
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sqrt

/** Solid physical plates, using a small fixed-budget software depth layer and
 * the same camera/Photonics as the full-resolution vector overlay. */
internal class GenesisSurfaceRenderer {
    private class Face(val panel:SurfacePlan.Panel) {
        val center=Vector3D(panel.x,panel.y,panel.z)
        val horizontal=FloatArray(GenesisLayout.sources.size)
        val spatial=FloatArray(horizontal.size)
        init {
            for(i in horizontal.indices) {
                val s=GenesisLayout.sources[i]
                val dx=panel.x-s.x; val dz=panel.z-s.z; val dy=panel.y-s.floor*6f-2.2f
                horizontal[i]=sqrt(dx*dx+dz*dz)
                spatial[i]=dx*dx+dz*dz+dy*dy
            }
        }
    }
    private fun cell(v:Float)=floor(v/16f).toInt()
    private fun key(x:Int,z:Int)=(x.toLong() shl 32) or (z.toLong() and 0xffffffffL)
    private val chunks by lazy {
        val panels=SurfacePlan.architecture()
        panels.addAll(SurfacePlan.connectorShell())
        fun add(kind:Int,f:Int,a:Vector3D,b:Vector3D,c:Vector3D,d:Vector3D) {
            panels.add(SurfacePlan.Panel(kind,f,a.x,a.y,a.z,b.x,b.y,b.z,c.x,c.y,c.z,d.x,d.y,d.z))
        }
        for(c in GenesisTraversal.connectors) {
            // Match the authored visual step count and tread/riser geometry.
            val n=if(c.stairs) 24 else ceil(c.length/4f).toInt()
            val width=c.halfWidth
            for(i in 0 until n) {
                val a=c.length*i/n;val b=c.length*(i+1)/n
                val y0=c.height(a);val y1=c.height(b)
                add(SurfacePlan.RAMP,c.lower,
                    c.point(a,-width,y0),c.point(a,width,y0),
                    c.point(b,width,if(c.stairs)y0 else y1),c.point(b,-width,if(c.stairs)y0 else y1))
                if(c.stairs) add(SurfacePlan.RAMP,c.lower,
                    c.point(b,-width,y0),c.point(b,width,y0),c.point(b,width,y1),c.point(b,-width,y1))
            }
        }
        panels.map { Face(it) }.groupBy { key(cell(it.panel.x),cell(it.panel.z)) }
    }
    val raster=SurfaceRaster()
    private val view=FloatArray(12)
    private val sample=PhotonField.Sample()
    private val radii=FloatArray(GenesisLayout.sources.size)
    private val limits=FloatArray(radii.size) { GenesisLayout.sources[it].radius }
    // HWUI can consume a recorded frame asynchronously. Rotate a small ring
    // of explicitly opaque bitmaps instead of rewriting the image most
    // recently submitted to the GPU (older Mali drivers are sensitive to this).
    private var bitmaps=emptyArray<Bitmap>()
    private var bufferIndex=0
    private val rect=RectF()
    private val imagePaint=Paint(Paint.FILTER_BITMAP_FLAG)
    private val linePaint=Paint(Paint.ANTI_ALIAS_FLAG).apply { style=Paint.Style.STROKE }
    private val linePoints=FloatArray(SurfaceRaster.MAX_LINE_FLOATS)

    fun render(ds:DrawScope,engine:GameEngine,w:Float,h:Float) {
        val world=engine.genesis ?: return
        val camera=engine.camera
        raster.begin(w,h)
        for(i in radii.indices) radii[i]=world.radius(GenesisLayout.sources[i].id)
        val reach=PhotonField.DRAW_DISTANCE+16f
        for(cx in cell(camera.x-reach)..cell(camera.x+reach)) for(cz in cell(camera.z-reach)..cell(camera.z+reach)) {
            for(face in chunks[key(cx,cz)] ?: continue) {
                val p=face.panel
                val dx=p.x-camera.x;val dz=p.z-camera.z
                val max=PhotonField.DRAW_DISTANCE+8f+p.radius
                if(dx*dx+dz*dz>max*max || !camera.isSphereInFrustum(face.center,p.radius,w,h)) continue
                for(i in 0 until 12 step 3) camera.viewInto(p.xyz[i],p.xyz[i+1],p.xyz[i+2],view,i)
                if(view[2]<SurfaceRaster.NEAR && view[5]<SurfaceRaster.NEAR && view[8]<SurfaceRaster.NEAR && view[11]<SurfaceRaster.NEAR) continue
                PhotonField.sample(face.horizontal,face.spatial,radii,limits,sample)
                val regional=world.network.baselineAt(p.x,p.z)
                val coherent=maxOf(sample.coherence,regional)
                val light=maxOf(sample.emission,world.network.carrierAt(p.x,p.z)*0.34f)
                val front=minOf(sample.front,1f-PhotonField.smooth((coherent-0.65f)/0.35f))
                val distance=sqrt(dx*dx+dz*dz)
                raster.quad(view,SurfaceRaster.material(p.district,p.kind,coherent,front,light,distance))
            }
        }
        if(bitmaps.isEmpty() || bitmaps[0].width!=raster.width() || bitmaps[0].height!=raster.height()) {
            bitmaps=Array(3) {
                Bitmap.createBitmap(raster.width(),raster.height(),Bitmap.Config.ARGB_8888).apply { setHasAlpha(false) }
            }
            bufferIndex=0
        }
        val frameBitmap=bitmaps[bufferIndex]
        bufferIndex=(bufferIndex+1)%bitmaps.size
        frameBitmap.setPixels(raster.pixels(),0,raster.width(),0,0,raster.width(),raster.height())
        rect.set(0f,0f,w,h)
        ds.drawContext.canvas.nativeCanvas.drawBitmap(frameBitmap,null,rect,imagePaint)
    }

    fun drawLine(ds:DrawScope,a:Point2D,b:Point2D,color:Color,width:Float) {
        val n=raster.line(a.x,a.y,a.depth,b.x,b.y,b.depth,linePoints,0)
        if(n==0)return
        linePaint.color=color.toArgb()
        linePaint.strokeWidth=width
        ds.drawContext.canvas.nativeCanvas.drawLines(linePoints,0,n,linePaint)
    }
}
