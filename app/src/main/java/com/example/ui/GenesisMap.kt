package com.example.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.DistrictPlan
import com.example.engine.GameEngine
import com.example.engine.GenesisLayout
import com.example.engine.GenesisTraversal
import com.example.engine.ShiftGateField
import com.example.ui.components.ControlButton
import kotlin.math.ceil
import kotlin.math.floor

/** Overview plus readable local floor maps. Unrestored sources remain undisclosed. */
@Composable
fun GenesisMap(engine: GameEngine, modifier: Modifier = Modifier) {
    var deckIndex by remember { mutableIntStateOf(engine.currentFloorIndex) }
    var region by remember { mutableIntStateOf(engine.genesisDistrict().id) }
    val world=engine.genesis ?: return
    val paint=remember { Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color=android.graphics.Color.LTGRAY
        typeface=Typeface.MONOSPACE
        textAlign=Paint.Align.CENTER
    } }
    Column(modifier,verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            ControlButton("WORLD",if(region==-1) CyberGreen else CyberCyan,Modifier.weight(1f)) { region=-1 }
            for(d in GenesisLayout.districts)
                ControlButton(d.name.uppercase(),if(region==d.id) CyberGreen else CyberCyan,Modifier.weight(1f)) { region=d.id; if(deckIndex==DistrictPlan.BASEMENT && region!=1) deckIndex=0 }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            for(i in listOf(DistrictPlan.BASEMENT,0,1,2)) ControlButton(DistrictPlan.label(i),if(i==deckIndex) CyberGreen else CyberCyan,Modifier.weight(1f)) {
                deckIndex=i; if(i==DistrictPlan.BASEMENT && region!=1) region=1
            }
        }
        val restoration=if(region==-1) GenesisLayout.districts.joinToString(" · ") { "${it.name}: ${world.network.stage(it.id)}" }
            else world.network.stage(region)
        Text(restoration,color=CyberGreen,fontSize=11.sp,maxLines=2)
        if(region==1 && deckIndex==DistrictPlan.BASEMENT) Text("Underworks · two access shafts",color=Color.LightGray,fontSize=11.sp)
        Canvas(Modifier.weight(1f).fillMaxWidth().background(Color.Black)) {
            val margin=if(region==-1) 5f else 8f
            val selected=GenesisLayout.districts.firstOrNull { it.id==region }?.bounds
            val minX=(selected?.x1 ?: GenesisLayout.minCoordinate.toFloat())-margin
            val maxX=(selected?.x2 ?: GenesisLayout.maxCoordinate.toFloat())+margin
            val minZ=(selected?.z1 ?: GenesisLayout.minCoordinate.toFloat())-margin
            val maxZ=(selected?.z2 ?: GenesisLayout.maxCoordinate.toFloat())+margin
            val cx=(minX+maxX)*0.5f; val cz=(minZ+maxZ)*0.5f
            val scale=minOf(size.width/(maxX-minX),size.height/(maxZ-minZ))
            val origin=Offset(size.width/2,size.height/2)
            fun p(x:Float,z:Float)=Offset(origin.x+(x-cx)*scale,origin.y-(z-cz)*scale)
            fun pointVisible(x:Float,z:Float)=x in minX..maxX && z in minZ..maxZ
            clipRect {
                for(deck in GenesisLayout.platforms[deckIndex]) {
                    val pos=p(deck.x1,deck.z2); val sz=Size((deck.x2-deck.x1)*scale,(deck.z2-deck.z1)*scale)
                    val baseline=world.network.baselineAt((deck.x1+deck.x2)*0.5f,(deck.z1+deck.z2)*0.5f)
                    drawRect(Color(0xFF18333A),pos,sz)
                    if(baseline>0f) drawRect(CyberGreen.copy(alpha=baseline*0.18f),pos,sz)
                    drawRect(CyberCyan.copy(alpha=0.55f),pos,sz,style=Stroke(1f))
                }
                for(source in GenesisLayout.sources) {
                    val radius=world.radius(source.id)
                    if(radius<=0f) continue
                    // Iterate only the visible intersection of this source's field and the map.
                    val x0=floor(maxOf(minX,source.x-radius)/2f).toInt()*2
                    val x1=ceil(minOf(maxX,source.x+radius)/2f).toInt()*2
                    val z0=floor(maxOf(minZ,source.z-radius)/2f).toInt()*2
                    val z1=ceil(minOf(maxZ,source.z+radius)/2f).toInt()*2
                    for(x in x0..x1 step 2) for(z in z0..z1 step 2) {
                        val dx=x-source.x; val dz=z-source.z
                        if(dx*dx+dz*dz<=radius*radius && !GenesisLayout.isBlocked(x.toFloat(),z.toFloat(),deckIndex))
                            drawRect(CyberGreen.copy(alpha=0.22f),p(x-0.9f,z+0.9f),Size(1.8f*scale,1.8f*scale))
                    }
                    if(source.floor==deckIndex && pointVisible(source.x,source.z))
                        drawCircle(CyberGreen,3.dp.toPx(),p(source.x,source.z))
                }
                for(wall in GenesisLayout.walls) if(wall.floor==deckIndex)
                    drawLine(Color.LightGray,p(wall.x1,wall.z1),p(wall.x2,wall.z2),1.6f)
                for(i in 0 until ShiftGateField.count()) {
                    val gate=ShiftGateField.gate(i)
                    if(gate.floor!=deckIndex)continue
                    val tone=if(engine.shiftGates.passable(i)) CyberCyan else CyberAmber
                    drawLine(tone,p(gate.x1,gate.z1),p(gate.x2,gate.z2),2.4.dp.toPx())
                }
                for(c in GenesisTraversal.connectors) if(c.lower==deckIndex || c.upper==deckIndex) {
                    val a=c.point(0f); val b=c.point(c.length)
                    // Solid base/shaft footprint, with only the appropriate
                    // entrance lip left open at this elevation.
                    for(side in listOf(-c.halfWidth,c.halfWidth)) {
                        val lo=c.point(0f,side);val hi=c.point(c.length,side)
                        drawLine(CyberMagenta.copy(alpha=0.65f),p(lo.x,lo.z),p(hi.x,hi.z),1.5.dp.toPx())
                    }
                    val closed=if(deckIndex==c.lower)c.length else 0f
                    val l=c.point(closed,-c.halfWidth);val r=c.point(closed,c.halfWidth)
                    drawLine(CyberMagenta.copy(alpha=0.65f),p(l.x,l.z),p(r.x,r.z),1.5.dp.toPx())
                    drawLine(CyberMagenta.copy(alpha=0.75f),p(a.x,a.z),p(b.x,b.z),1.dp.toPx())
                    val landing=if(deckIndex==c.lower) a else b
                    drawCircle(CyberMagenta,2.5.dp.toPx(),p(landing.x,landing.z))
                }
                for(lift in GenesisLayout.allLifts) if(lift.floor==deckIndex && world.available(lift.id)) {
                    val at=p(lift.x,lift.z)
                    drawRect(if(GenesisLayout.memoryDistrict(lift.id)!=null) CyberMagenta else CyberCyan,at-Offset(3.dp.toPx(),3.dp.toPx()),Size(6.dp.toPx(),6.dp.toPx()),style=Stroke(1.5f))
                }
                for(log in GenesisLayout.allRecords) if(log.floor==deckIndex && log.id in world.journal)
                    drawCircle(CyberAmber,2.5.dp.toPx(),p(log.x,log.z))
                if(region==-1) {
                    paint.textSize=10.dp.toPx()
                    for(d in GenesisLayout.districts) {
                        val at=p((d.bounds.x1+d.bounds.x2)*0.5f,(d.bounds.z1+d.bounds.z2)*0.5f)
                        drawContext.canvas.nativeCanvas.drawText(d.name.uppercase(),at.x,at.y,paint)
                    }
                }
                if(deckIndex==engine.currentFloorIndex && pointVisible(engine.camera.x,engine.camera.z)) {
                    val at=p(engine.camera.x,engine.camera.z)
                    drawCircle(Color.White,4.dp.toPx(),at)
                    val dx=kotlin.math.sin(engine.camera.yaw)*12.dp.toPx()
                    val dz=kotlin.math.cos(engine.camera.yaw)*12.dp.toPx()
                    drawLine(Color.White,at,at+Offset(dx,-dz),1.5.dp.toPx())
                }
            }
        }
        Text("White: you · Cyan: lift · Pink: ramp/stair or memory lift · Green: restored · Amber: read log",color=Color.LightGray,fontSize=10.sp)
    }
}
