package com.example.spatial

import com.example.engine.Camera
import com.example.engine.Line3D
import com.example.engine.Vector3D
import kotlin.math.max
import kotlin.math.min

/**
 * 2D Screen-space Bounding Box for portal clipping window.
 */
data class ScreenRect(
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float
) {
    fun intersects(other: ScreenRect): Boolean {
        return !(other.minX > maxX || other.maxX < minX ||
                 other.minY > maxY || other.maxY < minY)
    }

    fun intersection(other: ScreenRect): ScreenRect {
        return ScreenRect(
            minX = max(minX, other.minX),
            minY = max(minY, other.minY),
            maxX = min(maxX, other.maxX),
            maxY = min(maxY, other.maxY)
        )
    }

    val isValid: Boolean
        get() = maxX > minX && maxY > minY
}

/**
 * Polygonal Aperture Doorway / Window Portal connecting two sectors.
 */
data class Portal(
    val id: String,
    val fromSectorId: String,
    val toSectorId: String,
    val vertices: List<Vector3D>, // 4 vertices defining doorway aperture (e.g. BL, TL, TR, BR)
    val colorType: Int = 3 // Cyan wireframe portal gate
) {
    /**
     * Projects 3D portal vertices into 2D viewport coordinates and computes bounding rect.
     */
    fun computeScreenWindow(camera: Camera, viewportW: Float, viewportH: Float): ScreenRect? {
        var minX = viewportW
        var minY = viewportH
        var maxX = 0f
        var maxY = 0f
        var validCount = 0

        for (v in vertices) {
            val proj = camera.project(v, viewportW, viewportH)
            if (proj != null) {
                validCount++
                if (proj.x < minX) minX = proj.x
                if (proj.y < minY) minY = proj.y
                if (proj.x > maxX) maxX = proj.x
                if (proj.y > maxY) maxY = proj.y
            }
        }

        if (validCount < 2) return null
        val rect = ScreenRect(
            minX = minX.coerceIn(0f, viewportW),
            minY = minY.coerceIn(0f, viewportH),
            maxX = maxX.coerceIn(0f, viewportW),
            maxY = maxY.coerceIn(0f, viewportH)
        )
        return if (rect.isValid) rect else null
    }

    /**
     * Generates wireframe frame lines for the portal gate.
     */
    fun toLines(): List<Line3D> {
        val lines = mutableListOf<Line3D>()
        for (i in vertices.indices) {
            val next = (i + 1) % vertices.size
            lines.add(Line3D(vertices[i], vertices[next], colorType))
        }
        return lines
    }
}

/**
 * Sector Room/Corridor Cell containing geometry and connected portals.
 */
class Sector(
    val id: String,
    val bounds: AABB3D,
    val lines: List<Line3D>,
    val portals: List<Portal> = emptyList()
) {
    fun containsPoint(p: Vector3D): Boolean {
        return bounds.contains(p)
    }
}

/**
 * Cell-Portal Rendering Engine.
 * Implements recursive sector-portal frustum window clipping.
 */
class PortalEngine {
    val sectors = mutableMapOf<String, Sector>()
    var traversedSectorsCount = 0
    var activePortalsCount = 0

    fun clear() {
        sectors.clear()
        traversedSectorsCount = 0
        activePortalsCount = 0
    }

    fun addSector(sector: Sector) {
        sectors[sector.id] = sector
    }

    /**
     * Determines which sector the camera is currently inside.
     */
    fun findCurrentSector(cameraPos: Vector3D): Sector? {
        return sectors.values.firstOrNull { it.containsPoint(cameraPos) }
            ?: sectors.values.firstOrNull() // Fallback to primary sector
    }

    /**
     * Renders visible sector geometry by recursively clipping frustum through portals.
     */
    fun queryVisiblePortalLines(
        camera: Camera,
        viewportW: Float,
        viewportH: Float,
        maxDepth: Int = 6
    ): List<Line3D> {
        traversedSectorsCount = 0
        activePortalsCount = 0

        val cameraPos = Vector3D(camera.x, camera.y, camera.z)
        val initialSector = findCurrentSector(cameraPos) ?: return emptyList()

        val visibleLines = mutableSetOf<Line3D>()
        val initialWindow = ScreenRect(0f, 0f, viewportW, viewportH)
        val visitedSectors = mutableSetOf<String>()

        renderSectorRecursive(
            sector = initialSector,
            clipWindow = initialWindow,
            camera = camera,
            viewportW = viewportW,
            viewportH = viewportH,
            depth = 0,
            maxDepth = maxDepth,
            visitedSectors = visitedSectors,
            visibleLines = visibleLines
        )

        return visibleLines.toList()
    }

    private fun renderSectorRecursive(
        sector: Sector,
        clipWindow: ScreenRect,
        camera: Camera,
        viewportW: Float,
        viewportH: Float,
        depth: Int,
        maxDepth: Int,
        visitedSectors: MutableSet<String>,
        visibleLines: MutableSet<Line3D>
    ) {
        if (depth > maxDepth || !clipWindow.isValid) return
        visitedSectors.add(sector.id)
        traversedSectorsCount++

        // 1. Add sector geometry lines that project inside the current clip window
        for (line in sector.lines) {
            val p1 = camera.project(line.start, viewportW, viewportH)
            val p2 = camera.project(line.end, viewportW, viewportH)
            if (p1 != null || p2 != null) {
                visibleLines.add(line)
            }
        }

        // 2. Traversal through portals to adjacent sectors
        for (portal in sector.portals) {
            activePortalsCount++

            // Add portal wireframe frame lines
            visibleLines.addAll(portal.toLines())

            val targetSectorId = portal.toSectorId
            if (visitedSectors.contains(targetSectorId)) continue

            val portalWindow = portal.computeScreenWindow(camera, viewportW, viewportH) ?: continue
            val clippedWindow = clipWindow.intersection(portalWindow)

            if (clippedWindow.isValid) {
                val nextSector = sectors[targetSectorId] ?: continue
                renderSectorRecursive(
                    sector = nextSector,
                    clipWindow = clippedWindow,
                    camera = camera,
                    viewportW = viewportW,
                    viewportH = viewportH,
                    depth = depth + 1,
                    maxDepth = maxDepth,
                    visitedSectors = visitedSectors,
                    visibleLines = visibleLines
                )
            }
        }
    }
}
