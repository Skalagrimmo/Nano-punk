package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.GameEngine
import com.example.ui.components.ControlButton

@Composable
fun GenesisOnboarding(engine:GameEngine,onStartGame:()->Unit) {
    Box(Modifier.fillMaxSize().background(DarkSpace).windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment=Alignment.Center) {
        Column(Modifier.widthIn(max=500.dp).padding(24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement=Arrangement.spacedBy(14.dp),horizontalAlignment=Alignment.Start) {
            Text("NANO-PUNK",color=CyberGreen,fontSize=36.sp,fontWeight=FontWeight.Bold,fontFamily=FontFamily.Monospace)
            Text("GOD TECH — NO LIFE",color=CyberAmber,fontSize=16.sp,fontFamily=FontFamily.Monospace)
            Text("The nanoplague dissolved the city. Explore Genesis, Foundry and Nursery, restore structure, and bring life back.",
                color=Color.LightGray,fontSize=15.sp)
            val count=engine.genesis?.activatedCount ?: 0
            Text("SOURCES RESTORED  $count / ${engine.genesis?.totalSources ?: 0}",color=CyberCyan,fontSize=13.sp)
            ControlButton(if(count>0) "CONTINUE WORLD" else "ENTER WORLD",CyberGreen,Modifier.fillMaxWidth(),onClick=onStartGame)
        }
    }
}
