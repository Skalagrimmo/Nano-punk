package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.GameEngine
import com.example.engine.GenesisLayout
import com.example.engine.GenesisTraversal
import com.example.ui.components.ControlButton

/** Offline district overview: deck contours, lift links, restored areas, and player.
 * Unrestored source positions are discovered through exploration, not spoiled here. */
@Composable
fun GenesisMap(engine: GameEngine, modifier: Modifier = Modifier) {
    var floor by remember { mutableIntStateOf(engine.currentFloorIndex) }
    val world=engine.genesis ?: return
    Column(modifier,verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            for(i in 0..2) ControlButton("F$i",if(i==floor) CyberGreen else CyberCyan,Modifier.weight(1f)) { floor=i }
        }
        Canvas(Modifier.weight(1f).fillMaxWidth().background(Color.Black)) {
            val scale=minOf(size.width,size.height)/70f
            val origin=Offset(size.width/2,size.height/2)
            fun p(x:Float,z:Float)=Offset(origin.x+x*scale,origin.y-z*scale)
            for(deck in GenesisLayout.platforms[floor]) {
                val pos=p(deck.x1,deck.z2); val sz=Size((deck.x2-deck.x1)*scale,(deck.z2-deck.z1)*scale)
                drawRect(Color(0xFF18333A),pos,sz)
                drawRect(CyberCyan.copy(alpha=0.6f),pos,sz,style=Stroke(1f))
            }
            for(source in GenesisLayout.sources) {
                val radius=world.radius(source.id)
                if(radius>0f) {
                    // Limit shading to walkable platforms by drawing only supported coarse cells.
                    for(x in -31..31 step 2) for(z in -31..31 step 2) {
                        val dx=x-source.x; val dz=z-source.z
                        if(dx*dx+dz*dz<=radius*radius && !GenesisLayout.isBlocked(x.toFloat(),z.toFloat(),floor)) {
                            drawRect(CyberGreen.copy(alpha=0.22f),p(x-0.9f,z+0.9f),Size(1.8f*scale,1.8f*scale))
                        }
                    }
                    if(source.floor==floor) drawCircle(CyberGreen,4.dp.toPx(),p(source.x,source.z))
                }
            }
            for(wall in GenesisLayout.walls.filter { it.floor==floor }) drawLine(Color.LightGray,p(wall.x1,wall.z1),p(wall.x2,wall.z2),2f)
            for(c in GenesisTraversal.connectors.filter { it.lower==floor || it.upper==floor }) {
                val a=c.point(0f); val b=c.point(c.length)
                drawLine(CyberMagenta.copy(alpha=0.75f),p(a.x,a.z),p(b.x,b.z),4.dp.toPx())
                val landing=if(floor==c.lower) a else b
                drawCircle(CyberMagenta,3.dp.toPx(),p(landing.x,landing.z))
            }
            for(lift in GenesisLayout.lifts.filter { it.floor==floor }) {
                val at=p(lift.x,lift.z)
                drawRect(CyberCyan,at-Offset(4.dp.toPx(),4.dp.toPx()),Size(8.dp.toPx(),8.dp.toPx()),style=Stroke(2f))
            }
            for(log in GenesisLayout.records.filter { it.floor==floor && it.id in world.journal })
                drawCircle(CyberAmber,3.dp.toPx(),p(log.x,log.z))
            if(floor==engine.currentFloorIndex) drawCircle(Color.White,4.dp.toPx(),p(engine.camera.x,engine.camera.z))
        }
        Text("White: you  ·  Cyan: lift  ·  Pink: stairs/ramp  ·  Green: restored  ·  Amber: log",color=Color.LightGray,fontSize=11.sp)
    }
}
