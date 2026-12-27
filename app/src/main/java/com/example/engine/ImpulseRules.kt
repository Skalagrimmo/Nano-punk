package com.example.engine

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.ceil

/** Non-damaging directional interference. Time is fixed simulation-time, not wall-clock. */
object ImpulseRules {
    const val COST=12
    const val BASE_RANGE=18f
    const val COOLDOWN=4f
    const val FREEZE=2.5f
    const val SLOW=8f
    const val SLOW_MULTIPLIER=0.35f
    const val WAVE_DURATION=0.45f
    private const val CONE_COS=0.90f // ~26 degrees

    fun direction(yaw:Float,pitch:Float)=Vector3D(sin(yaw)*cos(pitch),sin(pitch),cos(yaw)*cos(pitch))
    fun inCone(origin:Vector3D,aim:Vector3D,target:Vector3D,range:Float):Boolean {
        val d=target-origin
        val len=d.length()
        if(len>range || len<0.05f) return false
        return (d.x*aim.x+d.y*aim.y+d.z*aim.z)/len>=CONE_COS
    }

    fun clearWalls(origin:Vector3D,target:Vector3D,floor:Int):Boolean {
        val d=target-origin
        val length=sqrt(d.x*d.x+d.z*d.z)
        val samples=ceil(length/0.18f).toInt().coerceAtLeast(1)
        for(i in 1 until samples) {
            val t=i.toFloat()/samples
            val x=origin.x+d.x*t; val z=origin.z+d.z*t
            val y=origin.y+d.y*t
            if(y>=DistrictPlan.height(floor) && y<=DistrictPlan.height(floor)+DistrictPlan.wallHeight(floor) &&
                GenesisLayout.walls.any { it.floor==floor && it.blocks(x,z,0.15f) }) return false
        }
        return true
    }
}
