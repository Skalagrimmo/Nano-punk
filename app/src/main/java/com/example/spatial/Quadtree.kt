package com.example.spatial

import com.example.engine.Camera
import com.example.engine.Line3D
import com.example.engine.Vector3D

/**
 * 2D Quadtree Spatial Partitioning Tree for huge open-world terrain,
 * macro sector culling, and 2D spatial queries.
 */
class Quadtree(
    val bounds: AABB2D,
    val capacity: Int = 16,
    val maxDepth: Int = 6,
    val depth: Int = 0
) {
    val items = mutableListOf<Line3D>()
    var nw: Quadtree? = null
    var ne: Quadtree? = null
    var sw: Quadtree? = null
    var se: Quadtree? = null

    private var isDivided = false

    fun clear() {
        items.clear()
        if (isDivided) {
            nw?.clear()
            ne?.clear()
            sw?.clear()
            se?.clear()
            isDivided = false
            nw = null
            ne = null
            sw = null
            se = null
        }
    }

    /**
     * Subdivides current node into 4 quadrant children.
     */
    private fun subdivide() {
        val midX = (bounds.minX + bounds.maxX) / 2f
        val midZ = (bounds.minZ + bounds.maxZ) / 2f

        nw = Quadtree(AABB2D(bounds.minX, midZ, midX, bounds.maxZ), capacity, maxDepth, depth + 1)
        ne = Quadtree(AABB2D(midX, midZ, bounds.maxX, bounds.maxZ), capacity, maxDepth, depth + 1)
        sw = Quadtree(AABB2D(bounds.minX, bounds.minZ, midX, midZ), capacity, maxDepth, depth + 1)
        se = Quadtree(AABB2D(midX, bounds.minZ, bounds.maxX, midZ), capacity, maxDepth, depth + 1)

        isDivided = true

        // Re-distribute existing items into children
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
        if (isDivided) {
            var inserted = false
            if (nw?.insert(line) == true) inserted = true
            if (ne?.insert(line) == true) inserted = true
            if (sw?.insert(line) == true) inserted = true
            if (se?.insert(line) == true) inserted = true
            return inserted
        }

        items.add(line)

        if (items.size > capacity && depth < maxDepth) {
            subdivide()
        }
        return true
    }

    /**
     * Queries all lines within a 2D range bounding box.
     */
    fun queryRange(range: AABB2D, result: MutableSet<Line3D>) {
        if (!bounds.intersects(range)) return

        for (item in items) {
            if (range.intersects(item)) {
                result.add(item)
            }
        }

        if (isDivided) {
            nw?.queryRange(range, result)
            ne?.queryRange(range, result)
            sw?.queryRange(range, result)
            se?.queryRange(range, result)
        }
    }

    /**
     * Queries lines visible within a camera frustum box.
     */
    fun queryFrustum(
        camera: Camera,
        viewDistance: Float = 80f,
        result: MutableSet<Line3D>
    ) {
        val minX = camera.x - viewDistance
        val maxX = camera.x + viewDistance
        val minZ = camera.z - viewDistance
        val maxZ = camera.z + viewDistance

        val searchAABB = AABB2D(minX, minZ, maxX, maxZ)
        queryRange(searchAABB, result)
    }

    /**
     * Counts active nodes across the quadtree for telemetry metrics.
     */
    fun getNodeCount(): Int {
        var count = 1
        if (isDivided) {
            count += (nw?.getNodeCount() ?: 0) +
                     (ne?.getNodeCount() ?: 0) +
                     (sw?.getNodeCount() ?: 0) +
                     (se?.getNodeCount() ?: 0)
        }
        return count
    }

    /**
     * Counts total line items across all nodes.
     */
    fun getItemCount(): Int {
        var count = items.size
        if (isDivided) {
            count += (nw?.getItemCount() ?: 0) +
                     (ne?.getItemCount() ?: 0) +
                     (sw?.getItemCount() ?: 0) +
                     (se?.getItemCount() ?: 0)
        }
        return count
    }
}
