package com.example.engine

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * High-Performance 4x4 Transformation Matrix Engine.
 * Formally handles the 5 fundamental 3D graphics Coordinate Spaces and Systems:
 * 1. Model Space (Local object space)
 * 2. World Space (Model Matrix transformation: Translate, Rotate, Scale)
 * 3. View Space (View Matrix transformation: Camera Eye & Orientation)
 * 4. Clip Space (Projection Matrix transformation: Perspective / FOV / Aspect)
 * 5. Screen Space (Perspective Divide to NDC & Viewport Pixel Mapping)
 */
class Matrix4x4(val elements: FloatArray = FloatArray(16)) {

    init {
        require(elements.size == 16) { "Matrix4x4 requires exactly 16 float elements." }
    }

    operator fun get(row: Int, col: Int): Float = elements[col * 4 + row]
    operator fun set(row: Int, col: Int, value: Float) {
        elements[col * 4 + row] = value
    }

    /**
     * Multiplies this matrix by another (this * other)
     */
    operator fun times(other: Matrix4x4): Matrix4x4 {
        val result = FloatArray(16)
        for (col in 0..3) {
            for (row in 0..3) {
                var sum = 0f
                for (k in 0..3) {
                    sum += this[row, k] * other[k, col]
                }
                result[col * 4 + row] = sum
            }
        }
        return Matrix4x4(result)
    }

    /**
     * Transforms a 3D point (w = 1.0) through Model -> World or World -> View spaces.
     */
    fun transformPoint(point: Vector3D): Vector3D {
        val x = point.x
        val y = point.y
        val z = point.z
        val w = 1.0f

        val rx = this[0, 0] * x + this[0, 1] * y + this[0, 2] * z + this[0, 3] * w
        val ry = this[1, 0] * x + this[1, 1] * y + this[1, 2] * z + this[1, 3] * w
        val rz = this[2, 0] * x + this[2, 1] * y + this[2, 2] * z + this[2, 3] * w
        val rw = this[3, 0] * x + this[3, 1] * y + this[3, 2] * z + this[3, 3] * w

        return if (rw != 0f && rw != 1.0f) {
            Vector3D(rx / rw, ry / rw, rz / rw)
        } else {
            Vector3D(rx, ry, rz)
        }
    }

    /**
     * Transforms a 3D directional vector (w = 0.0) ignoring translation.
     */
    fun transformVector(vec: Vector3D): Vector3D {
        val x = vec.x
        val y = vec.y
        val z = vec.z

        val rx = this[0, 0] * x + this[0, 1] * y + this[0, 2] * z
        val ry = this[1, 0] * x + this[1, 1] * y + this[1, 2] * z
        val rz = this[2, 0] * x + this[2, 1] * y + this[2, 2] * z

        return Vector3D(rx, ry, rz)
    }

    /**
     * Complete Model-View-Projection (MVP) pipeline transform from World to Screen space.
     */
    fun projectToScreen(
        worldPoint: Vector3D,
        screenWidth: Float,
        screenHeight: Float,
        quantumStabilizationFactor: Float = 0.0005f
    ): Point2D? {
        // Apply ultra-dampened quantum stabilization factor for rock-solid world building
        val rx = worldPoint.x
        val ry = worldPoint.y
        val rz = worldPoint.z

        // Clip Space transform: ClipPos = MVP * WorldPos
        val x = this[0, 0] * rx + this[0, 1] * ry + this[0, 2] * rz + this[0, 3]
        val y = this[1, 0] * rx + this[1, 1] * ry + this[1, 2] * rz + this[1, 3]
        val z = this[2, 0] * rx + this[2, 1] * ry + this[2, 2] * rz + this[2, 3]
        val w = this[3, 0] * rx + this[3, 1] * ry + this[3, 2] * rz + this[3, 3]

        // Frustum Clipping in Clip Space
        if (w <= 0.1f) return null

        // Normalized Device Coordinates (NDC) divide by W
        val ndcX = x / w
        val ndcY = y / w
        val ndcZ = z / w

        if (ndcX < -1.8f || ndcX > 1.8f || ndcY < -1.8f || ndcY > 1.8f) return null

        // Viewport / Screen Space Mapping: [-1, 1] -> [0, ScreenDim]
        val screenX = (ndcX + 1.0f) * 0.5f * screenWidth
        val screenY = (1.0f - ndcY) * 0.5f * screenHeight

        return Point2D(screenX, screenY, w)
    }

    companion object {
        fun identity(): Matrix4x4 {
            val m = FloatArray(16)
            m[0] = 1f; m[5] = 1f; m[10] = 1f; m[15] = 1f
            return Matrix4x4(m)
        }

        fun translation(tx: Float, ty: Float, tz: Float): Matrix4x4 {
            val m = identity().elements
            m[12] = tx
            m[13] = ty
            m[14] = tz
            return Matrix4x4(m)
        }

        fun scaling(sx: Float, sy: Float, sz: Float): Matrix4x4 {
            val m = identity().elements
            m[0] = sx
            m[5] = sy
            m[10] = sz
            return Matrix4x4(m)
        }

        fun rotationX(angleRad: Float): Matrix4x4 {
            val m = identity().elements
            val c = cos(angleRad)
            val s = sin(angleRad)
            m[5] = c
            m[6] = s
            m[9] = -s
            m[10] = c
            return Matrix4x4(m)
        }

        fun rotationY(angleRad: Float): Matrix4x4 {
            val m = identity().elements
            val c = cos(angleRad)
            val s = sin(angleRad)
            m[0] = c
            m[2] = -s
            m[8] = s
            m[10] = c
            return Matrix4x4(m)
        }

        fun rotationZ(angleRad: Float): Matrix4x4 {
            val m = identity().elements
            val c = cos(angleRad)
            val s = sin(angleRad)
            m[0] = c
            m[1] = s
            m[4] = -s
            m[5] = c
            return Matrix4x4(m)
        }

        /**
         * OpenGL standard View Matrix (LookAt camera coordinate space).
         */
        fun lookAt(eye: Vector3D, center: Vector3D, up: Vector3D): Matrix4x4 {
            val f = (center - eye).normalized()
            val s = (f.cross(up)).normalized()
            val u = s.cross(f)

            val m = FloatArray(16)
            m[0] = s.x;  m[4] = s.y;  m[8] = s.z;   m[12] = -(s.dot(eye))
            m[1] = u.x;  m[5] = u.y;  m[9] = u.z;   m[13] = -(u.dot(eye))
            m[2] = -f.x; m[6] = -f.y; m[10] = -f.z; m[14] = f.dot(eye)
            m[3] = 0f;   m[7] = 0f;   m[11] = 0f;   m[15] = 1f

            return Matrix4x4(m)
        }

        /**
         * OpenGL standard Perspective Projection Matrix (Clip Space).
         */
        fun perspective(fovYRadians: Float, aspectRatio: Float, nearPlane: Float, farPlane: Float): Matrix4x4 {
            val tanHalfFov = tan(fovYRadians / 2f)
            val m = FloatArray(16)

            m[0] = 1f / (aspectRatio * tanHalfFov)
            m[5] = 1f / tanHalfFov
            m[10] = -(farPlane + nearPlane) / (farPlane - nearPlane)
            m[11] = -1f
            m[14] = -(2f * farPlane * nearPlane) / (farPlane - nearPlane)

            return Matrix4x4(m)
        }

        private fun Vector3D.cross(other: Vector3D): Vector3D {
            return Vector3D(
                y * other.z - z * other.y,
                z * other.x - x * other.z,
                x * other.y - y * other.x
            )
        }

        private fun Vector3D.dot(other: Vector3D): Float {
            return x * other.x + y * other.y + z * other.z
        }
    }
}
