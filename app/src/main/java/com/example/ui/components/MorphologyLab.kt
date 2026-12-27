package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.Camera
import com.example.engine.EntityType
import com.example.engine.GameEntity
import com.example.engine.ImpulseRules
import com.example.engine.Morphogenesis
import com.example.engine.Vector3D
import com.example.ui.CyberAmber
import com.example.ui.CyberCyan
import com.example.ui.render.GenesisMorphRenderer
import kotlinx.coroutines.delay

/** Optional diagnostics only. Never adds entities to, or changes progress in, the district. */
@Composable
internal fun MorphologyLab() {
    var selected by remember { mutableIntStateOf(0) }
    val specimen=remember(selected) {
        GameEntity("lab_morph_$selected",EntityType.DRONE,Vector3D(0f,1.5f,0f),morphVariant=selected)
    }
    val renderer=remember { GenesisMorphRenderer() }
    val camera=remember { Camera(x=0f,y=1.5f,z=-5f) }
    var frame by remember { mutableIntStateOf(0) }
    var status by remember(selected) { mutableStateOf("ACTIVE") }
    LaunchedEffect(specimen) {
        while(true) {
            if(specimen.stunTimer>0f) {
                specimen.stunTimer=(specimen.stunTimer-0.016f).coerceAtLeast(0f)
            } else {
                val slow=specimen.slowTimer>0f
                if(slow) specimen.slowTimer=(specimen.slowTimer-0.016f).coerceAtLeast(0f)
                specimen.morphState().advance(0.016f,if(slow) ImpulseRules.SLOW_MULTIPLIER else 1f,
                    false,0f,0f)
            }
            status=when {
                specimen.stunTimer>0f -> "FROZEN"
                specimen.slowTimer>0f -> "SLOW RECOVERY"
                else -> "ACTIVE"
            }
            frame++
            delay(16)
        }
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
        for(i in 0 until Morphogenesis.FORMS) {
            ControlButton(Morphogenesis.formName(i).uppercase(),
                if(selected==i) CyberCyan else Color.LightGray,Modifier.weight(1f)) { selected=i }
        }
    }
    Text(Morphogenesis.description(selected),color=Color.LightGray,fontSize=11.sp)
    Canvas(Modifier.fillMaxWidth().height(152.dp).background(Color(0xFF080910))) {
        // Reading frame here invalidates only the preview draw, not the modal layout.
        if(frame>=0) {
            camera.z=-maxOf(3.6f,1050f/size.height.coerceAtLeast(1f),1050f/size.width.coerceAtLeast(1f))
            renderer.render(this,camera,specimen,size.width,size.height)
        }
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        ControlButton("PULSE TEST",CyberCyan,Modifier.weight(1f),status=="ACTIVE") {
            specimen.stunTimer=ImpulseRules.FREEZE
            specimen.slowTimer=ImpulseRules.SLOW
            status="FROZEN"
        }
        Text(status,color=if(status=="FROZEN") CyberCyan else if(status=="SLOW RECOVERY") CyberAmber else Color.LightGray,
            fontSize=12.sp,modifier=Modifier.weight(1f).padding(top=14.dp))
    }
}
