package com.example.engine

import kotlin.math.cos
import kotlin.math.sin

data class Vector3D(val x: Float, val y: Float, val z: Float) {
    operator fun plus(other: Vector3D) = Vector3D(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vector3D) = Vector3D(x - other.x, y - other.y, z - other.z)
    operator fun times(factor: Float) = Vector3D(x * factor, y * factor, z * factor)
    
    fun length() = kotlin.math.sqrt(x * x + y * y + z * z)
    fun normalized(): Vector3D {
        val len = length()
        return if (len > 0) Vector3D(x / len, y / len, z / len) else this
    }
}

data class Line3D(val start: Vector3D, val end: Vector3D, val colorType: Int, val chunkX: Int = 999, val chunkZ: Int = 999) // colorType: 0=Green, 1=Amber, 2=Red, 3=Blue

class Camera(
    var x: Float = 0f,
    var y: Float = 1.7f, // Eye level
    var z: Float = 0f,
    var yaw: Float = 0f, // horizontal rotation in radians
    var pitch: Float = 0f, // vertical rotation in radians
    var isQuantumStabilized: Boolean = true
) {
    private var cachedYaw = Float.NaN
    private var cachedPitch = Float.NaN
    private var cosY = 0f
    private var sinY = 0f
    private var cosP = 0f
    private var sinP = 0f

    private fun updateCache() {
        if (yaw != cachedYaw || pitch != cachedPitch) {
            cachedYaw = yaw
            cachedPitch = pitch
            cosY = cos(yaw)
            sinY = sin(yaw)
            cosP = cos(pitch)
            sinP = sin(pitch)
        }
    }

    /**
     * Computes the standard OpenGL Model-View-Projection (MVP) matrix for Coordinate Space transformations.
     */
    fun getMVPMatrix(aspectRatio: Float, fovYRad: Float = 1.047f): Matrix4x4 {
        updateCache()

        // 1. View Matrix (Camera Eye Space)
        val eye = Vector3D(x, y, z)
        val lookDir = Vector3D(
            sinY * cosP,
            sinP,
            cosY * cosP
        ).normalized()
        val center = eye + lookDir
        val up = Vector3D(0f, 1f, 0f)

        val viewMatrix = Matrix4x4.lookAt(eye, center, up)

        // 2. Projection Matrix (Clip Space)
        val projMatrix = Matrix4x4.perspective(fovYRad, aspectRatio, 0.1f, 500f)

        // MVP = Projection * View
        return projMatrix * viewMatrix
    }

    // Project world space vertex to camera space, then screen space
    fun project(
        vertex: Vector3D,
        width: Float,
        height: Float,
        fov: Float = 400f
    ): Point2D? {
        updateCache()

        // Ultra-dampened quantum fluctuation for rock-solid, stable world building
        val dampening = if (isQuantumStabilized) 0.0005f else 0.008f
        val t = System.currentTimeMillis() / 1000.0
        val qPhase = t * 4.2

        val ampX = dampening * (sin(qPhase + vertex.x * 0.4) * cos(qPhase * 1.3 + vertex.z * 0.6)).toFloat()
        val ampY = dampening * (cos(qPhase * 0.8 + vertex.y * 0.5) * sin(qPhase * 1.7 + vertex.x * 0.4)).toFloat()
        val ampZ = dampening * (sin(qPhase * 1.1 + vertex.z * 0.5) * cos(qPhase * 0.9 + vertex.y * 0.7)).toFloat()

        val qX = vertex.x + ampX
        val qY = vertex.y + ampY
        val qZ = vertex.z + ampZ

        // Translate relative to camera
        val tx = qX - x
        val ty = qY - y
        val tz = qZ - z

        // Rotate horizontal (yaw)
        val x1 = tx * cosY - tz * sinY
        val z1 = tx * sinY + tz * cosY

        // Rotate vertical (pitch)
        val y2 = ty * cosP - z1 * sinP
        val z2 = ty * sinP + z1 * cosP

        // Behind camera clipping
        if (z2 < 0.1f) return null

        // Perspective projection
        val sx = (width / 2f) + (x1 / z2) * fov
        val sy = (height / 2f) - (y2 / z2) * fov

        return Point2D(sx, sy, z2)
    }

    /** Genesis photonics already deforms each shared lattice vertex locally.
     * Project its true position without the legacy per-call wall-clock jitter. */
    fun projectCoherent(vertex: Vector3D, width: Float, height: Float, fov: Float = 400f): Point2D? {
        updateCache()
        val tx = vertex.x - x
        val ty = vertex.y - y
        val tz = vertex.z - z
        val x1 = tx * cosY - tz * sinY
        val z1 = tx * sinY + tz * cosY
        val y2 = ty * cosP - z1 * sinP
        val z2 = ty * sinP + z1 * cosP
        if (z2 < 0.1f) return null
        return Point2D(width * 0.5f + x1 / z2 * fov, height * 0.5f - y2 / z2 * fov, z2)
    }

    /** True camera-space position, including vertices behind the near plane. */
    fun viewInto(vx:Float,vy:Float,vz:Float,out:FloatArray,offset:Int) {
        updateCache()
        val tx=vx-x; val ty=vy-y; val tz=vz-z
        val x1=tx*cosY-tz*sinY
        val z1=tx*sinY+tz*cosY
        out[offset]=x1
        out[offset+1]=ty*cosP-z1*sinP
        out[offset+2]=ty*sinP+z1*cosP
    }

    /** Primitive projection buffer for the deforming lattice, avoids per-vertex
     * objects. The depth slot is populated even behind the near plane. */
    fun projectCoherentInto(vx:Float,vy:Float,vz:Float,width:Float,height:Float,
                            out:FloatArray,offset:Int,fov:Float=400f):Boolean {
        updateCache()
        val tx=vx-x; val ty=vy-y; val tz=vz-z
        val x1=tx*cosY-tz*sinY
        val z1=tx*sinY+tz*cosY
        val y2=ty*cosP-z1*sinP
        val z2=ty*sinP+z1*cosP
        out[offset+2]=z2
        if(z2<0.1f) return false
        out[offset]=width*0.5f+x1/z2*fov
        out[offset+1]=height*0.5f-y2/z2*fov
        return true
    }

    // Frustum culling sphere intersection check
    fun isSphereInFrustum(
        center: Vector3D,
        radius: Float,
        width: Float,
        height: Float,
        fov: Float = 400f
    ): Boolean {
        updateCache()

        // Translate relative to camera
        val tx = center.x - x
        val ty = center.y - y
        val tz = center.z - z

        // Rotate horizontal (yaw)
        val x1 = tx * cosY - tz * sinY
        val z1 = tx * sinY + tz * cosY

        // Rotate vertical (pitch)
        val y2 = ty * cosP - z1 * sinP
        val z2 = ty * sinP + z1 * cosP

        // Near plane check (with sphere radius)
        if (z2 < 0.1f - radius) return false

        // Compute frustum slopes (half-width / half-height at depth 1)
        val slopeX = width / (2f * fov)
        val slopeY = height / (2f * fov)

        // Sphere-plane intersection checks in camera space
        if (kotlin.math.abs(x1) > slopeX * z2 + radius) return false
        if (kotlin.math.abs(y2) > slopeY * z2 + radius) return false

        return true
    }
}

data class Point2D(val x: Float, val y: Float, val depth: Float)
