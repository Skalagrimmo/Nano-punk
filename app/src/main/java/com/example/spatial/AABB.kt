package com.example.spatial

import com.example.engine.Line3D
import com.example.engine.Vector3D
import kotlin.math.max
import kotlin.math.min

/**
 * 2D Axis-Aligned Bounding Box (X and Z coordinates).
 */
data class AABB2D(
    val minX: Float,
    val minZ: Float,
    val maxX: Float,
    val maxZ: Float
) {
    fun contains(x: Float, z: Float): Boolean {
        return x in minX..maxX && z in minZ..maxZ
    }

    fun contains(point: Vector3D): Boolean {
        return contains(point.x, point.z)
    }

    fun intersects(other: AABB2D): Boolean {
        return !(other.minX > maxX || other.maxX < minX ||
                 other.minZ > maxZ || other.maxZ < minZ)
    }

    fun contains(other: AABB2D): Boolean {
        return other.minX >= minX && other.maxX <= maxX &&
               other.minZ >= minZ && other.maxZ <= maxZ
    }

    fun intersects(line: Line3D): Boolean {
        val lMinX = min(line.start.x, line.end.x)
        val lMaxX = max(line.start.x, line.end.x)
        val lMinZ = min(line.start.z, line.end.z)
        val lMaxZ = max(line.start.z, line.end.z)

        return !(lMinX > maxX || lMaxX < minX || lMinZ > maxZ || lMaxZ < minZ)
    }
}

/**
 * 3D Axis-Aligned Bounding Box (X, Y, Z coordinates).
 */
data class AABB3D(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float
) {
    fun contains(point: Vector3D): Boolean {
        return point.x in minX..maxX &&
               point.y in minY..maxY &&
               point.z in minZ..maxZ
    }

    fun intersects(other: AABB3D): Boolean {
        return !(other.minX > maxX || other.maxX < minX ||
                 other.minY > maxY || other.maxY < minY ||
                 other.minZ > maxZ || other.maxZ < minZ)
    }

    fun intersects(line: Line3D): Boolean {
        val lMinX = min(line.start.x, line.end.x)
        val lMaxX = max(line.start.x, line.end.x)
        val lMinY = min(line.start.y, line.end.y)
        val lMaxY = max(line.start.y, line.end.y)
        val lMinZ = min(line.start.z, line.end.z)
        val lMaxZ = max(line.start.z, line.end.z)

        return !(lMinX > maxX || lMaxX < minX ||
                 lMinY > maxY || lMaxY < minY ||
                 lMinZ > maxZ || lMaxZ < minZ)
    }

    /**
     * Slab method Ray-AABB 3D intersection test.
     * Returns entry distance tMin if ray intersects box, or null if no intersection.
     */
    fun rayIntersection(rayOrigin: Vector3D, rayDirNormalized: Vector3D): Float? {
        var tMin = -Float.MAX_VALUE
        var tMax = Float.MAX_VALUE

        // X slab
        if (kotlin.math.abs(rayDirNormalized.x) < 1e-7f) {
            if (rayOrigin.x < minX || rayOrigin.x > maxX) return null
        } else {
            val invD = 1.0f / rayDirNormalized.x
            var t1 = (minX - rayOrigin.x) * invD
            var t2 = (maxX - rayOrigin.x) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            if (tMin > tMax) return null
        }

        // Y slab
        if (kotlin.math.abs(rayDirNormalized.y) < 1e-7f) {
            if (rayOrigin.y < minY || rayOrigin.y > maxY) return null
        } else {
            val invD = 1.0f / rayDirNormalized.y
            var t1 = (minY - rayOrigin.y) * invD
            var t2 = (maxY - rayOrigin.y) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            if (tMin > tMax) return null
        }

        // Z slab
        if (kotlin.math.abs(rayDirNormalized.z) < 1e-7f) {
            if (rayOrigin.z < minZ || rayOrigin.z > maxZ) return null
        } else {
            val invD = 1.0f / rayDirNormalized.z
            var t1 = (minZ - rayOrigin.z) * invD
            var t2 = (maxZ - rayOrigin.z) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            if (tMin > tMax) return null
        }

        return if (tMax >= max(0f, tMin)) tMin else null
    }

    companion object {
        fun fromLine(line: Line3D): AABB3D {
            return AABB3D(
                minX = min(line.start.x, line.end.x),
                minY = min(line.start.y, line.end.y),
                minZ = min(line.start.z, line.end.z),
                maxX = max(line.start.x, line.end.x),
                maxY = max(line.start.y, line.end.y),
                maxZ = max(line.start.z, line.end.z)
            )
        }
    }
}
