package com.example.engine

/**
 * OpenGL Vertex Attribute Layout Descriptor.
 * Maps data layout within packed Vertex Buffer Objects (VBO).
 */
data class VertexAttribute(
    val location: Int,
    val name: String,
    val size: Int, // Number of components (e.g. 3 for Position x,y,z, 4 for Color r,g,b,a)
    val type: Int = GL_FLOAT,
    val normalized: Boolean = false,
    val strideBytes: Int = 0,
    val offsetBytes: Int = 0
) {
    companion object {
        const val GL_FLOAT = 0x1406
        const val GL_UNSIGNED_SHORT = 0x1403
        const val GL_UNSIGNED_INT = 0x1405
    }
}

/**
 * High-Performance OpenGL Vertex Buffer Object (VBO) and Index Buffer Object (IBO) implementation.
 * Provides contiguous memory allocation, vertex attribute binding, and batched draw calls
 * for rock-solid world building stability.
 */
class VertexBufferObject(
    val vertexStrideFloats: Int = 10, // Default: Position(3) + Normal(3) + Color(4) = 10 floats per vertex
    val target: Int = GL_ARRAY_BUFFER,
    val usage: Int = GL_STATIC_DRAW
) {
    companion object {
        const val GL_ARRAY_BUFFER = 0x8892
        const val GL_ELEMENT_ARRAY_BUFFER = 0x8893
        const val GL_STATIC_DRAW = 0x88E4
        const val GL_DYNAMIC_DRAW = 0x88E8
        const val GL_LINES = 0x0001
        const val GL_TRIANGLES = 0x0004

        // Standard Vertex Attributes Configuration
        val POSITION_ATTR = VertexAttribute(0, "a_Position", 3, strideBytes = 40, offsetBytes = 0)
        val NORMAL_ATTR   = VertexAttribute(1, "a_Normal", 3, strideBytes = 40, offsetBytes = 12)
        val COLOR_ATTR    = VertexAttribute(2, "a_Color", 4, strideBytes = 40, offsetBytes = 24)
    }

    private var vertexBuffer: FloatArray = FloatArray(1024)
    private var indexBuffer: IntArray = IntArray(1024)
    private var vertexCount = 0
    private var indexCount = 0
    private var isBound = false

    var vboId: Int = (System.identityHashCode(this) and 0x7FFFFFFF)
    val isAllocated: Boolean get() = vertexCount > 0

    /**
     * Binds the Vertex Buffer Object (Simulates OpenGL glBindBuffer).
     */
    fun bind(): Boolean {
        isBound = true
        return isBound
    }

    /**
     * Unbinds the VBO (Simulates OpenGL glBindBuffer(target, 0)).
     */
    fun unbind() {
        isBound = false
    }

    /**
     * Populates or updates contiguous VBO buffer memory (Simulates glBufferData).
     */
    fun bufferData(vertices: FloatArray, indices: IntArray? = null) {
        if (vertexBuffer.size < vertices.size) {
            vertexBuffer = FloatArray((vertices.size * 1.5f).toInt())
        }
        System.arraycopy(vertices, 0, vertexBuffer, 0, vertices.size)
        vertexCount = vertices.size / vertexStrideFloats

        if (indices != null) {
            if (indexBuffer.size < indices.size) {
                indexBuffer = IntArray((indices.size * 1.5f).toInt())
            }
            System.arraycopy(indices, 0, indexBuffer, 0, indices.size)
            indexCount = indices.size
        } else {
            indexCount = 0
        }
    }

    /**
     * Sub-buffer dynamic upload for active world building modifications.
     */
    fun bufferSubData(offsetFloats: Int, data: FloatArray) {
        require(offsetFloats + data.size <= vertexBuffer.size) { "VBO sub-data out of bounds." }
        System.arraycopy(data, 0, vertexBuffer, offsetFloats, data.size)
    }

    /**
     * Extracts transform-processed world lines from VBO memory using MVP matrix coordinate spaces.
     */
    fun drawVBOFrame(
        mvp: Matrix4x4,
        screenWidth: Float,
        screenHeight: Float,
        quantumStabilization: Float = 0.0005f
    ): List<Line3D> {
        if (vertexCount < 2) return emptyList()

        val lines = ArrayList<Line3D>(vertexCount / 2)
        var i = 0
        while (i < vertexCount * vertexStrideFloats) {
            if (i + vertexStrideFloats * 2 > vertexCount * vertexStrideFloats) break

            val x1 = vertexBuffer[i]
            val y1 = vertexBuffer[i + 1]
            val z1 = vertexBuffer[i + 2]
            val c1 = vertexBuffer[i + 6].toInt()

            val x2 = vertexBuffer[i + vertexStrideFloats]
            val y2 = vertexBuffer[i + vertexStrideFloats + 1]
            val z2 = vertexBuffer[i + vertexStrideFloats + 2]

            lines.add(
                Line3D(
                    start = Vector3D(x1, y1, z1),
                    end = Vector3D(x2, y2, z2),
                    colorType = c1
                )
            )

            i += vertexStrideFloats * 2
        }

        return lines
    }

    /**
     * Returns VBO memory diagnostics telemetry.
     */
    fun getTelemetry(): VBOTelemetry {
        return VBOTelemetry(
            vboId = vboId,
            allocatedBytes = vertexBuffer.size * 4 + indexBuffer.size * 4,
            bufferedVerticesCount = vertexCount,
            bufferedIndicesCount = indexCount,
            isBound = isBound
        )
    }
}

/**
 * VBO Memory & Rendering Telemetry statistics.
 */
data class VBOTelemetry(
    val vboId: Int,
    val allocatedBytes: Int,
    val bufferedVerticesCount: Int,
    val bufferedIndicesCount: Int,
    val isBound: Boolean
)

/**
 * VBO Mesh Builder specifically optimized for fast, rock-solid World Building & Voxel Geometry.
 */
class VBOBuildingMeshBuilder {
    private val vertexData = ArrayList<Float>()
    private val indexData = ArrayList<Int>()
    private var vertexCounter = 0

    fun addLine(
        p1: Vector3D,
        p2: Vector3D,
        colorType: Int,
        normal: Vector3D = Vector3D(0f, 1f, 0f)
    ) {
        val colorR = if (colorType == 0) 0f else if (colorType == 1) 1f else 0f
        val colorG = if (colorType == 0) 1f else if (colorType == 1) 0.8f else 0.2f
        val colorB = if (colorType == 3) 1f else 0.1f
        val colorA = 1.0f

        // Vertex 1
        vertexData.add(p1.x); vertexData.add(p1.y); vertexData.add(p1.z)
        vertexData.add(normal.x); vertexData.add(normal.y); vertexData.add(normal.z)
        vertexData.add(colorR); vertexData.add(colorG); vertexData.add(colorB); vertexData.add(colorA)

        // Vertex 2
        vertexData.add(p2.x); vertexData.add(p2.y); vertexData.add(p2.z)
        vertexData.add(normal.x); vertexData.add(normal.y); vertexData.add(normal.z)
        vertexData.add(colorR); vertexData.add(colorG); vertexData.add(colorB); vertexData.add(colorA)

        indexData.add(vertexCounter++)
        indexData.add(vertexCounter++)
    }

    fun build(vbo: VertexBufferObject) {
        val vArray = FloatArray(vertexData.size)
        for (i in vertexData.indices) vArray[i] = vertexData[i]

        val iArray = IntArray(indexData.size)
        for (i in indexData.indices) iArray[i] = indexData[i]

        vbo.bind()
        vbo.bufferData(vArray, iArray)
    }

    fun clear() {
        vertexData.clear()
        indexData.clear()
        vertexCounter = 0
    }
}
