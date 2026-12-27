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
    val connectors=DistrictPlan.connectors().map { c ->
        GenesisConnector(c.id,c.label,c.lower,c.upper,c.x0,c.z0,c.x1,c.z1,c.halfWidth,c.stairs)
    }

    private fun landingApron(c:GenesisConnector,x:Float,z:Float):Boolean =
        DistrictPlan.supported(x,z,c.upper) && !DistrictPlan.wallBlocked(x,z,c.upper,playerRadius)

    /** Entry only from the matching end/deck. A player cannot enter a ramp through a side
     * or walk out into air; a move that is refused leaves the entire previous pose intact. */
    fun step(floor: Int, connector: String?, fromX: Float, fromZ: Float, x: Float,z: Float): GenesisSurface? {
        val current=connectors.firstOrNull { it.id==connector }
        if(current!=null) {
            val d=current.along(x,z)
            if(abs(current.lateral(x,z))>current.halfWidth-playerRadius) return null
            if(d<=0f || d>=current.length) {
                val end=if(d<=0f) current.lower else current.upper
                if(!GenesisLayout.isBlocked(x,z,end,playerRadius)) return GenesisSurface(end,end*6f)
                // The exact top seam is adjacent to the shaft. The ramp still
                // supports the player's trailing radius until its centre is
                // far enough onto the real landing. Never invent a platform.
                if(d>=current.length && d<=current.length+playerRadius+0.001f &&
                    landingApron(current,x,z)) return onConnector(current,d)
                return null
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
            // Descending must take ownership of the trailing-radius apron
            // before ordinary deck collision would stop us at the hole's lip.
            if(floor==c.upper && side<=c.halfWidth-playerRadius &&
                old>=c.length-0.001f && next<old && next>=0f && next<=c.length+playerRadius+0.001f &&
                (next<c.length || landingApron(c,x,z))) return onConnector(c,next)
            if(next in 0f..c.length && side<=c.halfWidth-playerRadius) {
                if(floor==c.lower && old<=0.08f && next>old) return onConnector(c,next)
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
