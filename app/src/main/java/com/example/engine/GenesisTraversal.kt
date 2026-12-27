package com.example.engine

import kotlin.math.abs
import kotlin.math.sqrt

/** A continuous, two-way walkable surface between actual deck heights.
 * Its centreline and width are also used to generate the visible architecture. */
data class GenesisConnector(
    val id: String, val label: String, val lower: Int, val upper: Int,
    val x0: Float, val z0: Float, val x1: Float, val z1: Float,
    val halfWidth: Float, val stairs: Boolean
) {
    val length = sqrt((x1-x0)*(x1-x0)+(z1-z0)*(z1-z0))
    val ux = (x1-x0)/length
    val uz = (z1-z0)/length
    fun along(x: Float,z: Float) = (x-x0)*ux+(z-z0)*uz
    fun lateral(x: Float,z: Float) = (x-x0)*uz-(z-z0)*ux
    fun contains(x: Float,z: Float,margin: Float=0f): Boolean =
        along(x,z) in 0f..length && abs(lateral(x,z)) <= halfWidth-margin
    fun height(distance: Float) = lower*6f+(upper-lower)*6f*(distance/length).coerceIn(0f,1f)
    fun point(distance: Float, side: Float=0f, y: Float=height(distance)) =
        Vector3D(x0+ux*distance+uz*side,y,z0+uz*distance-ux*side)
}
data class GenesisSurface(val floor: Int, val height: Float, val connector: String? = null)

object GenesisTraversal {
    const val playerRadius=0.25f
    val connectors=listOf(
        GenesisConnector("west_ramp","West service ramp",0,1,-10.5f,-25f,-10.5f,-7f,1.5f,false),
        GenesisConnector("east_stairs","East maintenance stair",0,1,24.5f,-24f,24.5f,-7f,1.25f,true),
        GenesisConnector("crown_stairs","Crown access stair",1,2,2.3f,3f,2.3f,16.5f,1.3f,true),
        GenesisConnector("foundry_ramp","Foundry intake incline",0,1,42f,-11f,56f,-11f,1.5f,false),
        GenesisConnector("nursery_ramp","Nursery root ramp",0,1,-17f,50f,-17f,66f,1.5f,false),
        GenesisConnector("nursery_stairs","Canopy gallery stair",1,2,16f,58f,16f,74f,1.4f,true)
    )

    /** Entry only from the matching end/deck. A player cannot enter a ramp through a side
     * or walk out into air; a move that is refused leaves the entire previous pose intact. */
    fun step(floor: Int, connector: String?, fromX: Float, fromZ: Float, x: Float,z: Float): GenesisSurface? {
        val current=connectors.firstOrNull { it.id==connector }
        if(current!=null) {
            val d=current.along(x,z)
            if(abs(current.lateral(x,z))>current.halfWidth-playerRadius) return null
            if(d<=0f || d>=current.length) {
                val end=if(d<=0f) current.lower else current.upper
                if(GenesisLayout.isBlocked(x,z,end,playerRadius)) return null
                return GenesisSurface(end,end*6f)
            }
            return onConnector(current,d)
        }

        // Enter only by crossing an endpoint, never by projecting a player below
        // a ramp onto it. Movement is subdivided to <=0.15m by the dash caller.
        for(c in connectors) {
            if(floor!=c.lower && floor!=c.upper) continue
            val old=c.along(fromX,fromZ)
            val next=c.along(x,z)
            val side=abs(c.lateral(x,z))
            if(next in 0f..c.length && side<=c.halfWidth-playerRadius) {
                if((floor==c.lower && old<=0.08f && next>old) ||
                    (floor==c.upper && old>=c.length-0.08f && next<old)) return onConnector(c,next)
                // At the foot of the incline, its physical structure blocks side entry.
                if(floor==c.lower && c.height(next)-floor*6f<2.0f) return null
            }
        }
        if(GenesisLayout.isBlocked(x,z,floor,playerRadius)) return null
        return GenesisSurface(floor,floor*6f)
    }

    private fun onConnector(c: GenesisConnector,d: Float): GenesisSurface {
        val height=c.height(d)
        val floor=if(d<c.length*0.5f) c.lower else c.upper
        return GenesisSurface(floor,height,c.id)
    }
}
