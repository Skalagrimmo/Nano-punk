package com.example.spatial

import com.example.engine.Camera
import com.example.engine.Line3D
import com.example.engine.Vector3D
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3D Ray definition with normalized direction vector.
 */
data class Ray3D(
    val origin: Vector3D,
    val direction: Vector3D
) {
    val dirNormalized: Vector3D = direction.normalized()

    fun pointAt(distance: Float): Vector3D {
        return Vector3D(
            origin.x + dirNormalized.x * distance,
            origin.y + dirNormalized.y * distance,
            origin.z + dirNormalized.z * distance
        )
    }

    companion object {
        fun fromCamera(camera: Camera, yawOffsetRad: Float = 0f, pitchOffsetRad: Float = 0f): Ray3D {
            val yaw = camera.yaw + yawOffsetRad
            val pitch = camera.pitch + pitchOffsetRad

            val dx = sin(yaw) * cos(pitch)
            val dy = sin(pitch)
            val dz = cos(yaw) * cos(pitch)

            return Ray3D(
                origin = Vector3D(camera.x, camera.y, camera.z),
                direction = Vector3D(dx, dy, dz)
            )
        }
    }
}

/**
 * Structure containing Ray-Cast intersection hit details.
 */
data class RayHit3D(
    val point: Vector3D,
    val distance: Float,
    val normal: Vector3D,
    val line: Line3D? = null,
    val entityId: String? = null
)

/**
 * High-performance 2D/3D Ray-Casting & Line-of-Sight (LOS) Engine.
 * Integrates Octree and BSP tree spatial acceleration for O(log N) ray traversal.
 */
class RayCaster {

    /**
     * Casts a ray against a single 3D line segment.
     */
    fun castRayAgainstLine(ray: Ray3D, line: Line3D, maxDist: Float = 150f): RayHit3D? {
        // Project onto XZ 2D plane for vertical wall lines
        val x1 = line.start.x
        val z1 = line.start.z
        val x2 = line.end.x
        val z2 = line.end.z

        val rx = ray.origin.x
        val rz = ray.origin.z
        val rdx = ray.dirNormalized.x
        val rdz = ray.dirNormalized.z

        val denom = (x1 - x2) * rdz - (z1 - z2) * rdx
        if (abs(denom) < 1e-6f) return null

        val t = ((x1 - rx) * (z1 - z2) - (z1 - rz) * (x1 - x2)) / denom
        val u = -((x1 - x2) * (z1 - rz) - (z1 - z2) * (x1 - rx)) / denom

        if (t > 0.05f && t <= maxDist && u in 0.0f..1.0f) {
            val hitPt = ray.pointAt(t)

            // Check Y coordinate bounds
            val minY = min(line.start.y, line.end.y) - 0.5f
            val maxY = max(line.start.y, line.end.y) + 6.5f

            if (hitPt.y in minY..maxY) {
                // Compute 2D normal
                val lineDx = x2 - x1
                val lineDz = z2 - z1
                val len = sqrt(lineDx * lineDx + lineDz * lineDz)
                val nx = if (len > 1e-5f) -lineDz / len else 0f
                val nz = if (len > 1e-5f) lineDx / len else 1f

                return RayHit3D(
                    point = hitPt,
                    distance = t,
                    normal = Vector3D(nx, 0f, nz),
                    line = line
                )
            }
        }
        return null
    }

    /**
     * Finds the closest line hit along a ray using candidate lines from spatial acceleration.
     */
    fun castRay(ray: Ray3D, candidateLines: Collection<Line3D>, maxDist: Float = 150f): RayHit3D? {
        var closestHit: RayHit3D? = null
        var minDist = maxDist

        for (line in candidateLines) {
            val hit = castRayAgainstLine(ray, line, minDist)
            if (hit != null && hit.distance < minDist) {
                minDist = hit.distance
                closestHit = hit
            }
        }

        return closestHit
    }

    /**
     * Casts horizontal FOV rays across screen width columns to create a raytraced wireframe depth array.
     */
    fun castFOVRays(
        camera: Camera,
        fovDegrees: Float = 60f,
        numRays: Int = 32,
        candidateLines: Collection<Line3D>
    ): FloatArray {
        val depths = FloatArray(numRays)
        val fovRad = Math.toRadians(fovDegrees.toDouble()).toFloat()
        val halfFov = fovRad / 2f

        for (i in 0 until numRays) {
            val fraction = (i.toFloat() / (numRays - 1)) - 0.5f
            val rayYawOffset = fraction * fovRad
            val ray = Ray3D.fromCamera(camera, yawOffsetRad = rayYawOffset)

            val hit = castRay(ray, candidateLines, maxDist = 80f)
            depths[i] = hit?.distance ?: 80f
        }

        return depths
    }

    /**
     * 3D DDA (Digital Differential Analyzer) Voxel Raycasting.
     * Steps through 3D integer voxel coordinates in O(1) time per step to test voxel hits.
     */
    fun castDDAVoxelRay(
        ray: Ray3D,
        voxelGrid: VoxelGrid,
        maxDistance: Float = 100f
    ): RayHit3D? {
        val size = voxelGrid.voxelSize
        var mapX = kotlin.math.floor(ray.origin.x / size).toInt()
        var mapY = kotlin.math.floor(ray.origin.y / size).toInt()
        var mapZ = kotlin.math.floor(ray.origin.z / size).toInt()

        val dirX = ray.dirNormalized.x
        val dirY = ray.dirNormalized.y
        val dirZ = ray.dirNormalized.z

        val deltaDistX = if (abs(dirX) < 1e-6f) 1e30f else abs(1.0f / dirX)
        val deltaDistY = if (abs(dirY) < 1e-6f) 1e30f else abs(1.0f / dirY)
        val deltaDistZ = if (abs(dirZ) < 1e-6f) 1e30f else abs(1.0f / dirZ)

        var stepX: Int
        var sideDistX: Float
        if (dirX < 0) {
            stepX = -1
            sideDistX = (ray.origin.x / size - mapX) * deltaDistX
        } else {
            stepX = 1
            sideDistX = (mapX + 1.0f - ray.origin.x / size) * deltaDistX
        }

        var stepY: Int
        var sideDistY: Float
        if (dirY < 0) {
            stepY = -1
            sideDistY = (ray.origin.y / size - mapY) * deltaDistY
        } else {
            stepY = 1
            sideDistY = (mapY + 1.0f - ray.origin.y / size) * deltaDistY
        }

        var stepZ: Int
        var sideDistZ: Float
        if (dirZ < 0) {
            stepZ = -1
            sideDistZ = (ray.origin.z / size - mapZ) * deltaDistZ
        } else {
            stepZ = 1
            sideDistZ = (mapZ + 1.0f - ray.origin.z / size) * deltaDistZ
        }

        var hitDistance = 0f
        var hitSide = 0 // 0=X, 1=Y, 2=Z
        var steps = 0
        val maxSteps = (maxDistance / (size * 0.5f)).toInt()

        while (steps < maxSteps) {
            steps++
            if (sideDistX < sideDistY && sideDistX < sideDistZ) {
                sideDistX += deltaDistX
                mapX += stepX
                hitDistance = (sideDistX - deltaDistX) * size
                hitSide = 0
            } else if (sideDistY < sideDistZ) {
                sideDistY += deltaDistY
                mapY += stepY
                hitDistance = (sideDistY - deltaDistY) * size
                hitSide = 1
            } else {
                sideDistZ += deltaDistZ
                mapZ += stepZ
                hitDistance = (sideDistZ - deltaDistZ) * size
                hitSide = 2
            }

            if (hitDistance > maxDistance) break

            val voxelType = voxelGrid.getVoxel(mapX, mapY, mapZ)
            if (voxelType != VoxelType.AIR) {
                val normal = when (hitSide) {
                    0 -> Vector3D(if (stepX < 0) 1f else -1f, 0f, 0f)
                    1 -> Vector3D(0f, if (stepY < 0) 1f else -1f, 0f)
                    else -> Vector3D(0f, 0f, if (stepZ < 0) 1f else -1f)
                }
                val hitPt = ray.pointAt(hitDistance)
                return RayHit3D(point = hitPt, distance = hitDistance, normal = normal)
            }
        }

        return null
    }
}

