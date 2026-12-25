package com.example.game.engine

import com.example.game.model.Aabb
import com.example.game.model.WorldBox
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interleaved vertex format: pos(3) + normal(3) + color(3) + gloss(1) = 10 floats per vertex.
 * Supports grounded vertical ambient occlusion, beveled/sculpted furniture, organic foliage,
 * and smooth ellipsoids/capsules for high-end mobile OpenGL ES 2.0 rendering.
 */
class MeshData(private val floats: FloatArray, val vertexCount: Int) {
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(floats.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(floats)
            position(0)
        }

    companion object {
        const val STRIDE_FLOATS = 10
        const val STRIDE_BYTES = STRIDE_FLOATS * 4
    }
}

class MeshBuilder(initialCapacityFloats: Int = 4096) {
    private var data = FloatArray(initialCapacityFloats)
    private var size = 0

    private fun ensure(extra: Int) {
        if (size + extra > data.size) {
            var newCap = data.size * 2
            while (newCap < size + extra) newCap *= 2
            data = data.copyOf(newCap)
        }
    }

    fun vertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, r: Float, g: Float, b: Float, gloss: Float) {
        ensure(10)
        data[size++] = x
        data[size++] = y
        data[size++] = z
        data[size++] = nx
        data[size++] = ny
        data[size++] = nz
        data[size++] = r
        data[size++] = g
        data[size++] = b
        data[size++] = gloss
    }

    fun quad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, gloss: Float,
        bottomAo: Float = 1f,
    ) {
        // Bottom two vertices receive optional contact ambient occlusion shading
        vertex(x0, y0, z0, nx, ny, nz, r * bottomAo, g * bottomAo, b * bottomAo, gloss)
        vertex(x1, y1, z1, nx, ny, nz, r * bottomAo, g * bottomAo, b * bottomAo, gloss)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b, gloss)
        vertex(x0, y0, z0, nx, ny, nz, r * bottomAo, g * bottomAo, b * bottomAo, gloss)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b, gloss)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b, gloss)
    }

    fun addBox(
        aabb: Aabb,
        rgb: Int,
        gloss: Float = 0.08f,
        checkered: Boolean = false,
        altRgb: Int = rgb,
        groundedAo: Boolean = false,
    ) {
        val x0 = aabb.minX; val y0 = aabb.minY; val z0 = aabb.minZ
        val x1 = aabb.maxX; val y1 = aabb.maxY; val z1 = aabb.maxZ
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        val ao = if (groundedAo && aabb.sizeY >= 0.45f) 0.72f else 0.90f

        // Top face (with refined multi-tile grid for floors/decks/patios)
        if (checkered && (aabb.sizeX > 2.2f || aabb.sizeZ > 2.2f)) {
            val ar = ((altRgb shr 16) and 0xFF) / 255f
            val ag = ((altRgb shr 8) and 0xFF) / 255f
            val ab = (altRgb and 0xFF) / 255f
            val tile = 2.0f
            val cols = ((x1 - x0) / tile).toInt().coerceIn(1, 22)
            val rows = ((z1 - z0) / tile).toInt().coerceIn(1, 22)
            val dx = (x1 - x0) / cols
            val dz = (z1 - z0) / rows
            for (ix in 0 until cols) {
                for (iz in 0 until rows) {
                    val tx0 = x0 + ix * dx
                    val tx1 = tx0 + dx
                    val tz0 = z0 + iz * dz
                    val tz1 = tz0 + dz
                    val odd = (ix + iz) % 2 == 1
                    val jitter = 0.97f + (((ix * 13 + iz * 29) % 7) * 0.01f)
                    quad(
                        tx0, y1, tz0, tx0, y1, tz1, tx1, y1, tz1, tx1, y1, tz0,
                        0f, 1f, 0f,
                        (if (odd) ar else r) * jitter,
                        (if (odd) ag else g) * jitter,
                        (if (odd) ab else b) * jitter,
                        gloss,
                    )
                }
            }
        } else {
            quad(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0f, 1f, 0f, r, g, b, gloss)
        }
        // Bottom
        quad(x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0f, -1f, 0f, r * 0.65f, g * 0.65f, b * 0.65f, gloss)
        // Front (+Z)
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, r, g, b, gloss, bottomAo = ao)
        // Back (-Z)
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, r, g, b, gloss, bottomAo = ao)
        // Right (+X)
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, r * 0.93f, g * 0.93f, b * 0.93f, gloss, bottomAo = ao)
        // Left (-X)
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, r * 0.93f, g * 0.93f, b * 0.93f, gloss, bottomAo = ao)
    }

    fun addWorldBox(box: WorldBox) {
        if (!box.isSlopeX && !box.isSlopeZ) {
            addBox(box.aabb, box.colorRgb, box.gloss, box.checkered, box.altColorRgb, groundedAo = box.solid)
            return
        }
        val a = box.aabb
        val steps = 10
        val stepH = a.sizeY / steps
        if (box.isSlopeZ) {
            val stepD = a.sizeZ / steps
            for (i in 0 until steps) {
                val hIdx = if (box.slopeAscending) i + 1 else steps - i
                val sy1 = a.minY + hIdx * stepH
                val sz0 = a.minZ + i * stepD
                val sz1 = sz0 + stepD
                val rgb = if (i % 2 == 0) box.colorRgb else box.altColorRgb
                addBox(Aabb(a.minX, a.minY, sz0, a.maxX, sy1, sz1), rgb, box.gloss, groundedAo = true)
            }
        } else {
            val stepW = a.sizeX / steps
            for (i in 0 until steps) {
                val hIdx = if (box.slopeAscending) i + 1 else steps - i
                val sy1 = a.minY + hIdx * stepH
                val sx0 = a.minX + i * stepW
                val sx1 = sx0 + stepW
                val rgb = if (i % 2 == 0) box.colorRgb else box.altColorRgb
                addBox(Aabb(sx0, a.minY, a.minZ, sx1, sy1, a.maxZ), rgb, box.gloss, groundedAo = true)
            }
        }
    }

    fun addSphere(
        cx: Float, cy: Float, cz: Float,
        radius: Float, rgb: Int,
        segments: Int = 12, rings: Int = 8, gloss: Float = 0.25f,
    ) {
        addEllipsoid(cx, cy, cz, radius, radius, radius, rgb, segments, rings, gloss)
    }

    fun addEllipsoid(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        rgb: Int,
        segments: Int = 14, rings: Int = 10, gloss: Float = 0.25f,
    ) {
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        val invRx = 1f / rx.coerceAtLeast(0.001f)
        val invRy = 1f / ry.coerceAtLeast(0.001f)
        val invRz = 1f / rz.coerceAtLeast(0.001f)

        for (iy in 0 until rings) {
            val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * (iy.toFloat() / rings)
            val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * ((iy + 1).toFloat() / rings)
            val cp0 = cos(p0); val sp0 = sin(p0)
            val cp1 = cos(p1); val sp1 = sin(p1)
            for (ix in 0 until segments) {
                val t0 = 2f * PI.toFloat() * (ix.toFloat() / segments)
                val t1 = 2f * PI.toFloat() * ((ix + 1).toFloat() / segments)
                val ct0 = cos(t0); val st0 = sin(t0)
                val ct1 = cos(t1); val st1 = sin(t1)

                val p0x = cp0 * ct0; val p0y = sp0; val p0z = cp0 * st0
                val p1x = cp0 * ct1; val p1y = sp0; val p1z = cp0 * st1
                val p2x = cp1 * ct1; val p2y = sp1; val p2z = cp1 * st1
                val p3x = cp1 * ct0; val p3y = sp1; val p3z = cp1 * st0

                fun emit(px: Float, py: Float, pz: Float) {
                    val nx = px * invRx; val ny = py * invRy; val nz = pz * invRz
                    val nl = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)
                    vertex(cx + px * rx, cy + py * ry, cz + pz * rz, nx / nl, ny / nl, nz / nl, r, g, b, gloss)
                }

                emit(p0x, p0y, p0z); emit(p1x, p1y, p1z); emit(p2x, p2y, p2z)
                emit(p0x, p0y, p0z); emit(p2x, p2y, p2z); emit(p3x, p3y, p3z)
            }
        }
    }

    fun addCylinder(
        cx: Float, y0: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float,
        rgb: Int, segments: Int = 12, gloss: Float = 0.2f,
    ) {
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        val y1 = y0 + height
        for (i in 0 until segments) {
            val a0 = 2f * PI.toFloat() * (i.toFloat() / segments)
            val a1 = 2f * PI.toFloat() * ((i + 1).toFloat() / segments)
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val xb0 = cx + c0 * radiusBottom; val zb0 = cz + s0 * radiusBottom
            val xb1 = cx + c1 * radiusBottom; val zb1 = cz + s1 * radiusBottom
            val xt0 = cx + c0 * radiusTop; val zt0 = cz + s0 * radiusTop
            val xt1 = cx + c1 * radiusTop; val zt1 = cz + s1 * radiusTop

            vertex(xb0, y0, zb0, c0, 0f, s0, r, g, b, gloss)
            vertex(xb1, y0, zb1, c1, 0f, s1, r, g, b, gloss)
            vertex(xt1, y1, zt1, c1, 0f, s1, r, g, b, gloss)
            vertex(xb0, y0, zb0, c0, 0f, s0, r, g, b, gloss)
            vertex(xt1, y1, zt1, c1, 0f, s1, r, g, b, gloss)
            vertex(xt0, y1, zt0, c0, 0f, s0, r, g, b, gloss)

            vertex(cx, y1, cz, 0f, 1f, 0f, r, g, b, gloss)
            vertex(xt0, y1, zt0, 0f, 1f, 0f, r, g, b, gloss)
            vertex(xt1, y1, zt1, 0f, 1f, 0f, r, g, b, gloss)

            vertex(cx, y0, cz, 0f, -1f, 0f, r * 0.7f, g * 0.7f, b * 0.7f, gloss)
            vertex(xb1, y0, zb1, 0f, -1f, 0f, r * 0.7f, g * 0.7f, b * 0.7f, gloss)
            vertex(xb0, y0, zb0, 0f, -1f, 0f, r * 0.7f, g * 0.7f, b * 0.7f, gloss)
        }
    }

    fun addCylinder(cx: Float, y0: Float, cz: Float, radius: Float, height: Float, rgb: Int, segments: Int = 12, gloss: Float = 0.2f) {
        addCylinder(cx, y0, cz, radius, radius, height, rgb, segments, gloss)
    }

    fun addDisc(cx: Float, cy: Float, cz: Float, radius: Float, rgb: Int, segments: Int = 18) {
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        for (i in 0 until segments) {
            val a0 = 2f * PI.toFloat() * (i.toFloat() / segments)
            val a1 = 2f * PI.toFloat() * ((i + 1).toFloat() / segments)
            vertex(cx, cy, cz, 0f, 1f, 0f, r, g, b, 0f)
            vertex(cx + cos(a0) * radius, cy, cz + sin(a0) * radius, 0f, 1f, 0f, r, g, b, 0f)
            vertex(cx + cos(a1) * radius, cy, cz + sin(a1) * radius, 0f, 1f, 0f, r, g, b, 0f)
        }
    }

    fun addRing(cx: Float, cy: Float, cz: Float, innerR: Float, outerR: Float, rgb: Int, segments: Int = 24) {
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        for (i in 0 until segments) {
            val a0 = 2f * PI.toFloat() * (i.toFloat() / segments)
            val a1 = 2f * PI.toFloat() * ((i + 1).toFloat() / segments)
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            vertex(cx + c0 * innerR, cy, cz + s0 * innerR, 0f, 1f, 0f, r, g, b, 0.35f)
            vertex(cx + c0 * outerR, cy, cz + s0 * outerR, 0f, 1f, 0f, r, g, b, 0.35f)
            vertex(cx + c1 * outerR, cy, cz + s1 * outerR, 0f, 1f, 0f, r, g, b, 0.35f)

            vertex(cx + c0 * innerR, cy, cz + s0 * innerR, 0f, 1f, 0f, r, g, b, 0.35f)
            vertex(cx + c1 * outerR, cy, cz + s1 * outerR, 0f, 1f, 0f, r, g, b, 0.35f)
            vertex(cx + c1 * innerR, cy, cz + s1 * innerR, 0f, 1f, 0f, r, g, b, 0.35f)
        }
    }

    fun addCone(cx: Float, y0: Float, cz: Float, radius: Float, height: Float, rgb: Int, segments: Int = 10, gloss: Float = 0.2f) {
        val r = ((rgb shr 16) and 0xFF) / 255f
        val g = ((rgb shr 8) and 0xFF) / 255f
        val b = (rgb and 0xFF) / 255f
        val apexY = y0 + height
        for (i in 0 until segments) {
            val a0 = 2f * PI.toFloat() * (i.toFloat() / segments)
            val a1 = 2f * PI.toFloat() * ((i + 1).toFloat() / segments)
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            vertex(cx, apexY, cz, (c0 + c1) * 0.4f, 0.55f, (s0 + s1) * 0.4f, r, g, b, gloss)
            vertex(cx + c1 * radius, y0, cz + s1 * radius, c1, 0.4f, s1, r, g, b, gloss)
            vertex(cx + c0 * radius, y0, cz + s0 * radius, c0, 0.4f, s0, r, g, b, gloss)
        }
    }

    /** Multi-cluster sculpted foliage bush instead of boxy cubes */
    fun addOrganicBush(cx: Float, y0: Float, cz: Float, baseRgb: Int) {
        val light = brighten(baseRgb, 1.18f)
        val dark = brighten(baseRgb, 0.80f)
        addEllipsoid(cx, y0 + 0.62f, cz, 0.92f, 0.68f, 0.90f, baseRgb, segments = 10, rings = 6, gloss = 0.06f)
        addEllipsoid(cx - 0.48f, y0 + 0.48f, cz + 0.34f, 0.58f, 0.52f, 0.55f, dark, segments = 8, rings = 5, gloss = 0.05f)
        addEllipsoid(cx + 0.45f, y0 + 0.52f, cz - 0.30f, 0.60f, 0.55f, 0.56f, light, segments = 8, rings = 5, gloss = 0.07f)
        addEllipsoid(cx + 0.14f, y0 + 1.05f, cz + 0.12f, 0.64f, 0.50f, 0.60f, light, segments = 9, rings = 5, gloss = 0.07f)
        addEllipsoid(cx - 0.25f, y0 + 0.92f, cz - 0.22f, 0.52f, 0.44f, 0.50f, baseRgb, segments = 8, rings = 5, gloss = 0.06f)
    }

    /** Tapered realistic tree trunk + multi-sphere leafy canopy */
    fun addOrganicTree(cx: Float, y0: Float, cz: Float, trunkRgb: Int, leafRgb: Int) {
        val canopyLight = brighten(leafRgb, 1.22f)
        val canopyDark = brighten(leafRgb, 0.78f)
        addCylinder(cx, y0, cz, 0.42f, 0.24f, 3.25f, trunkRgb, segments = 10, gloss = 0.08f)
        addEllipsoid(cx, y0 + 3.85f, cz, 1.72f, 1.18f, 1.65f, leafRgb, segments = 12, rings = 7, gloss = 0.06f)
        addEllipsoid(cx - 0.95f, y0 + 3.35f, cz + 0.65f, 1.05f, 0.85f, 1.02f, canopyDark, segments = 9, rings = 6, gloss = 0.05f)
        addEllipsoid(cx + 0.92f, y0 + 3.50f, cz - 0.58f, 1.08f, 0.88f, 1.00f, leafRgb, segments = 9, rings = 6, gloss = 0.06f)
        addEllipsoid(cx + 0.22f, y0 + 4.78f, cz + 0.20f, 1.22f, 0.92f, 1.18f, canopyLight, segments = 10, rings = 6, gloss = 0.08f)
    }

    fun build(): MeshData = MeshData(data.copyOf(size), size / MeshData.STRIDE_FLOATS)

    companion object {
        fun brighten(rgb: Int, factor: Float): Int {
            val r = (((rgb shr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
            val g = (((rgb shr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
            val b = ((rgb and 0xFF) * factor).toInt().coerceIn(0, 255)
            return (r shl 16) or (g shl 8) or b
        }
    }
}
