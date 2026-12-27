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
    fun height(distance: Float) = DistrictPlan.height(lower)+(DistrictPlan.height(upper)-DistrictPlan.height(lower))*(distance/length).coerceIn(0f,1f)
    fun point(distance: Float, side: Float=0f, y: Float=height(distance)) =
        Vector3D(x0+ux*distance+uz*side,y,z0+uz*distance-ux*side)
}
data class GenesisSurface(val floor: Int, val height: Float, val connector: String? = null)

object GenesisTraversal {
    const val playerRadius=0.25f
    val connectors=DistrictPlan.connectors().map { c ->
        GenesisConnector(c.id,c.label,c.lower,c.upper,c.x0,c.z0,c.x1,c.z1,c.halfWidth,c.stairs)
    }

    /** Shared continuous collision, also used by the standalone JVM regression suite. */
    fun step(floor: Int, connector: String?, fromX: Float, fromZ: Float, x: Float,z: Float, obstacle:GenesisCollision.Obstacle?=null): GenesisSurface? {
        val pose=GenesisCollision.step(floor,connector,fromX,fromZ,x,z,obstacle) ?: return null
        return GenesisSurface(pose.floor,pose.height,pose.connector)
    }
}
