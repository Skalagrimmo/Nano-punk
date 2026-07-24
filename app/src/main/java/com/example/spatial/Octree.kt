package com.example.spatial

import com.example.engine.Camera
import com.example.engine.Line3D
import com.example.engine.Vector3D

/**
 * 3D Octree Volumetric Spatial Partitioning Tree for huge open-world structures,
 * multi-story buildings, vertical towers, and 3D frustum culling.
 */
class Octree(
    val bounds: AABB3D,
    val capacity: Int = 16,
    val maxDepth: Int = 5,
    val depth: Int = 0
) {
    val items = mutableListOf<Line3D>()
    var children: Array<Octree>? = null
    private var isDivided = false

    fun clear() {
        items.clear()
        if (isDivided && children != null) {
            for (child in children!!) {
                child.clear()
            }
            children = null
            isDivided = false
        }
    }

    /**
     * Subdivides current node into 8 octants.
     */
    private fun subdivide() {
        val midX = (bounds.minX + bounds.maxX) / 2f
        val midY = (bounds.minY + bounds.maxY) / 2f
        val midZ = (bounds.minZ + bounds.maxZ) / 2f

        val nextDepth = depth + 1

        children = arrayOf(
            // Bottom 4 octants
            Octree(AABB3D(bounds.minX, bounds.minY, bounds.minZ, midX, midY, midZ), capacity, maxDepth, nextDepth),
            Octree(AABB3D(midX, bounds.minY, bounds.minZ, bounds.maxX, midY, midZ), capacity, maxDepth, nextDepth),
            Octree(AABB3D(bounds.minX, bounds.minY, midZ, midX, midY, bounds.maxZ), capacity, maxDepth, nextDepth),
            Octree(AABB3D(midX, bounds.minY, midZ, bounds.maxX, midY, bounds.maxZ), capacity, maxDepth, nextDepth),
            // Top 4 octants
            Octree(AABB3D(bounds.minX, midY, bounds.minZ, midX, bounds.maxY, midZ), capacity, maxDepth, nextDepth),
            Octree(AABB3D(midX, midY, bounds.minZ, bounds.maxX, bounds.maxY, midZ), capacity, maxDepth, nextDepth),
            Octree(AABB3D(bounds.minX, midY, midZ, midX, bounds.maxY, bounds.maxZ), capacity, maxDepth, nextDepth),
            Octree(AABB3D(midX, midY, midZ, bounds.maxX, bounds.maxY, bounds.maxZ), capacity, maxDepth, nextDepth)
        )

        isDivided = true

        val existing = ArrayList(items)
        items.clear()
        for (item in existing) {
            insertInternal(item)
        }
    }

    fun insert(line: Line3D): Boolean {
        if (!bounds.intersects(line)) return false
        return insertInternal(line)
    }

    private fun insertInternal(line: Line3D): Boolean {
        if (isDivided && children != null) {
            var inserted = false
            for (child in children!!) {
                if (child.insert(line)) inserted = true
            }
            return inserted
        }

        items.add(line)

        if (items.size > capacity && depth < maxDepth) {
            subdivide()
        }
        return true
    }

    /**
     * 3D Range query returning lines intersecting rangeAABB.
     */
    fun queryRange(rangeAABB: AABB3D, result: MutableSet<Line3D>) {
        if (!bounds.intersects(rangeAABB)) return

        for (item in items) {
            if (rangeAABB.intersects(item)) {
                result.add(item)
            }
        }

        if (isDivided && children != null) {
            for (child in children!!) {
                child.queryRange(rangeAABB, result)
            }
        }
    }

    /**
     * 3D Volumetric frustum culling query using camera position & sphere checks.
     */
    fun queryFrustum(
        camera: Camera,
        width: Float,
        height: Float,
        fov: Float = 400f,
        viewDistance: Float = 100f,
        result: MutableSet<Line3D>
    ) {
        // Quick 3D distance check from camera to octree center
        val centerX = (bounds.minX + bounds.maxX) / 2f
        val centerY = (bounds.minY + bounds.maxY) / 2f
        val centerZ = (bounds.minZ + bounds.maxZ) / 2f

        val extX = (bounds.maxX - bounds.minX) / 2f
        val extY = (bounds.maxY - bounds.minY) / 2f
        val extZ = (bounds.maxZ - bounds.minZ) / 2f
        val boundingRadius = kotlin.math.sqrt(extX * extX + extY * extY + extZ * extZ)

        val centerPos = Vector3D(centerX, centerY, centerZ)

        // Frustum check for node bounding sphere
        if (!camera.isSphereInFrustum(centerPos, boundingRadius, width, height, fov)) {
            return
        }

        for (item in items) {
            result.add(item)
        }

        if (isDivided && children != null) {
            for (child in children!!) {
                child.queryFrustum(camera, width, height, fov, viewDistance, result)
            }
        }
    }

    /**
     * Volumetric Ray-Octree traversal query to collect candidate lines along a ray.
     */
    fun queryRay(rayOrigin: Vector3D, rayDir: Vector3D, result: MutableSet<Line3D>) {
        if (bounds.rayIntersection(rayOrigin, rayDir) == null) return

        for (item in items) {
            result.add(item)
        }

        if (isDivided && children != null) {
            for (child in children!!) {
                child.queryRay(rayOrigin, rayDir, result)
            }
        }
    }

    fun getNodeCount(): Int {
        var count = 1
        if (isDivided && children != null) {
            for (child in children!!) {
                count += child.getNodeCount()
            }
        }
        return count
    }

    fun getItemCount(): Int {
        var count = items.size
        if (isDivided && children != null) {
            for (child in children!!) {
                count += child.getItemCount()
            }
        }
        return count
    }
}
