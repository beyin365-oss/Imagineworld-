package com.example.engine

import android.graphics.Color
import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class MeshData(
    vertices: FloatArray,
    normals: FloatArray,
    colors: FloatArray,
) {
    val vertexCount: Int = vertices.size / 3
    val vertexBuffer: FloatBuffer = toFloatBuffer(vertices)
    val normalBuffer: FloatBuffer = toFloatBuffer(normals)
    val colorBuffer: FloatBuffer = toFloatBuffer(colors)

    fun draw(posHandle: Int, normalHandle: Int, colorHandle: Int) {
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        GLES20.glEnableVertexAttribArray(normalHandle)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 0, normalBuffer)

        GLES20.glEnableVertexAttribArray(colorHandle)
        GLES20.glVertexAttribPointer(colorHandle, 3, GLES20.GL_FLOAT, false, 0, colorBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    companion object {
        private fun toFloatBuffer(arr: FloatArray): FloatBuffer =
            ByteBuffer.allocateDirect(arr.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply {
                    put(arr)
                    position(0)
                }
    }
}

class MeshBuilder {
    private val verts = ArrayList<Float>(2048)
    private val norms = ArrayList<Float>(2048)
    private val cols = ArrayList<Float>(2048)

    fun addVertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, r: Float, g: Float, b: Float) {
        verts.add(x); verts.add(y); verts.add(z)
        norms.add(nx); norms.add(ny); norms.add(nz)
        cols.add(r); cols.add(g); cols.add(b)
    }

    fun addTri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float,
        nx: Float? = null, ny: Float? = null, nz: Float? = null,
    ) {
        val fnx: Float
        val fny: Float
        val fnz: Float
        if (nx != null && ny != null && nz != null) {
            fnx = nx; fny = ny; fnz = nz
        } else {
            val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
            val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
            val cx = uy * vz - uz * vy
            val cy = uz * vx - ux * vz
            val cz = ux * vy - uy * vx
            val len = sqrt(cx * cx + cy * cy + cz * cz).coerceAtLeast(0.0001f)
            fnx = cx / len; fny = cy / len; fnz = cz / len
        }
        addVertex(x1, y1, z1, fnx, fny, fnz, r, g, b)
        addVertex(x2, y2, z2, fnx, fny, fnz, r, g, b)
        addVertex(x3, y3, z3, fnx, fny, fnz, r, g, b)
    }

    fun addQuad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        r: Float, g: Float, b: Float,
    ) {
        addTri(x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b)
        addTri(x1, y1, z1, x3, y3, z3, x4, y4, z4, r, g, b)
    }

    fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b)
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b)
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b)
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r * 0.85f, g * 0.85f, b * 0.85f)
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b)
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b)
    }

    fun addCone(cx: Float, by: Float, cz: Float, radius: Float, height: Float, segments: Int, r: Float, g: Float, b: Float) {
        val topY = by + height
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val x0 = cx + cos(a0) * radius
            val z0 = cz + sin(a0) * radius
            val x1 = cx + cos(a1) * radius
            val z1 = cz + sin(a1) * radius
            addTri(x0, by, z0, x1, by, z1, cx, topY, cz, r, g, b)
            addTri(cx, by, cz, x1, by, z1, x0, by, z0, r * 0.72f, g * 0.72f, b * 0.72f)
        }
    }

    fun addTaperedCylinder(
        cx: Float, by: Float, cz: Float,
        bottomRadius: Float, topRadius: Float,
        height: Float, segments: Int,
        r: Float, g: Float, b: Float,
    ) {
        val topY = by + height
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
            val bx0 = cx + cos(a0) * bottomRadius; val bz0 = cz + sin(a0) * bottomRadius
            val bx1 = cx + cos(a1) * bottomRadius; val bz1 = cz + sin(a1) * bottomRadius
            val tx0 = cx + cos(a0) * topRadius; val tz0 = cz + sin(a0) * topRadius
            val tx1 = cx + cos(a1) * topRadius; val tz1 = cz + sin(a1) * topRadius
            addQuad(bx0, by, bz0, bx1, by, bz1, tx1, topY, tz1, tx0, topY, tz0, r, g, b)
            addTri(cx, topY, cz, tx0, topY, tz0, tx1, topY, tz1, r * 1.05f, g * 1.05f, b * 1.05f)
            addTri(cx, by, cz, bx1, by, bz1, bx0, by, bz0, r * 0.75f, g * 0.75f, b * 0.75f)
        }
    }

    fun addCylinder(cx: Float, by: Float, cz: Float, radius: Float, height: Float, segments: Int, r: Float, g: Float, b: Float) {
        addTaperedCylinder(cx, by, cz, radius, radius, height, segments, r, g, b)
    }

    fun addSmoothSphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, stacks: Int, slices: Int, r: Float, g: Float, b: Float) {
        for (st in 0 until stacks) {
            val phi0 = (PI * st / stacks - PI / 2).toFloat()
            val phi1 = (PI * (st + 1) / stacks - PI / 2).toFloat()
            for (sl in 0 until slices) {
                val th0 = (2.0 * PI * sl / slices).toFloat()
                val th1 = (2.0 * PI * (sl + 1) / slices).toFloat()
                val n00 = sphereNormal(phi0, th0)
                val n10 = sphereNormal(phi0, th1)
                val n11 = sphereNormal(phi1, th1)
                val n01 = sphereNormal(phi1, th0)
                addVertex(cx + n00.x * rx, cy + n00.y * ry, cz + n00.z * rz, n00.x, n00.y, n00.z, r, g, b)
                addVertex(cx + n10.x * rx, cy + n10.y * ry, cz + n10.z * rz, n10.x, n10.y, n10.z, r, g, b)
                addVertex(cx + n11.x * rx, cy + n11.y * ry, cz + n11.z * rz, n11.x, n11.y, n11.z, r, g, b)

                addVertex(cx + n00.x * rx, cy + n00.y * ry, cz + n00.z * rz, n00.x, n00.y, n00.z, r, g, b)
                addVertex(cx + n11.x * rx, cy + n11.y * ry, cz + n11.z * rz, n11.x, n11.y, n11.z, r, g, b)
                addVertex(cx + n01.x * rx, cy + n01.y * ry, cz + n01.z * rz, n01.x, n01.y, n01.z, r, g, b)
            }
        }
    }

    fun addCraggyRock(cx: Float, cy: Float, cz: Float, radius: Float, stacks: Int, slices: Int, r: Float, g: Float, b: Float, seed: Float) {
        fun displace(phi: Float, th: Float): Vec3 {
            val n = sphereNormal(phi, th)
            val wobble = 1f +
                0.18f * sin(n.x * 3.7f + seed) * cos(n.z * 4.1f - seed) +
                0.12f * sin(n.y * 5.2f + n.x * 2.8f + seed * 1.3f)
            val flatY = if (n.y < -0.25f) 0.72f else 0.92f
            return Vec3(cx + n.x * radius * wobble, cy + n.y * radius * wobble * flatY, cz + n.z * radius * wobble)
        }
        for (st in 0 until stacks) {
            val phi0 = (PI * st / stacks - PI / 2).toFloat()
            val phi1 = (PI * (st + 1) / stacks - PI / 2).toFloat()
            for (sl in 0 until slices) {
                val th0 = (2.0 * PI * sl / slices).toFloat()
                val th1 = (2.0 * PI * (sl + 1) / slices).toFloat()
                val p00 = displace(phi0, th0)
                val p10 = displace(phi0, th1)
                val p11 = displace(phi1, th1)
                val p01 = displace(phi1, th0)
                val shade = 0.88f + 0.18f * sin(phi0 * 2f + th0)
                addTri(p00.x, p00.y, p00.z, p10.x, p10.y, p10.z, p11.x, p11.y, p11.z, r * shade, g * shade, b * shade)
                addTri(p00.x, p00.y, p00.z, p11.x, p11.y, p11.z, p01.x, p01.y, p01.z, r * shade, g * shade, b * shade)
            }
        }
    }

    fun addSphere(cx: Float, cy: Float, cz: Float, radius: Float, stacks: Int, slices: Int, r: Float, g: Float, b: Float) {
        addSmoothSphere(cx, cy, cz, radius, radius, radius, stacks, slices, r, g, b)
    }

    private fun sphereNormal(phi: Float, th: Float): Vec3 =
        Vec3(cos(phi) * cos(th), sin(phi), cos(phi) * sin(th))

    fun build(): MeshData = MeshData(
        vertices = verts.toFloatArray(),
        normals = norms.toFloatArray(),
        colors = cols.toFloatArray(),
    )
}

object GlMeshLibrary {
    fun parseHexRgb(hex: String): FloatArray {
        return try {
            val c = Color.parseColor(hex)
            floatArrayOf(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
        } catch (_: Exception) {
            floatArrayOf(0.96f, 0.65f, 0.14f)
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    private fun mixColor(a: FloatArray, b: FloatArray, t: Float): FloatArray {
        val k = t.coerceIn(0f, 1f)
        return floatArrayOf(lerp(a[0], b[0], k), lerp(a[1], b[1], k), lerp(a[2], b[2], k))
    }

    private fun terrainColorAt(world: WorldDefinition, x: Float, y: Float, z: Float, n: Vec3): FloatArray {
        val p = world.palette
        val slope = (1f - abs(n.y)).coerceIn(0f, 1f)
        // Smooth elevation blending: sand -> low grass -> high grass -> peak
        val waterDiff = y - world.waterLevel
        var col = when {
            waterDiff < 0.05f -> mixColor(p.rockDark, p.sandColor, ((waterDiff + 0.8f) / 0.85f).coerceIn(0f, 1f))
            waterDiff < 0.75f -> mixColor(p.sandColor, p.grassLow, (waterDiff - 0.05f) / 0.70f)
            y < 3.4f -> mixColor(p.grassLow, p.grassHigh, (y - 0.75f) / 2.65f)
            y < 6.4f -> mixColor(p.grassHigh, p.peakColor, (y - 3.4f) / 3.0f)
            else -> p.peakColor
        }
        // Subtle trail dirt path leading from spawn toward north crossing
        val trailBand = if (z in 6f..25f) (1f - (abs(x) / 2.6f)).coerceIn(0f, 1f) else 0f
        if (trailBand > 0f) {
            col = mixColor(col, p.sandColor, trailBand * 0.55f)
        }
        // Cliff strata & rock blending by slope
        if (slope > 0.14f) {
            val rockBlend = ((slope - 0.14f) / 0.24f).coerceIn(0f, 1f)
            val strata = 0.5f + 0.5f * sin(y * 3.8f + x * 0.18f)
            val rockCol = mixColor(p.rockDark, p.rockColor, strata)
            col = mixColor(col, rockCol, rockBlend)
        }
        // Gentle organic world-space variation (no harsh checkerboard!)
        val patch = 0.94f + 0.10f * sin(x * 0.23f + z * 0.19f) * cos(x * 0.15f - z * 0.27f)
        // Subtle valley AO darkening near water edges
        val ao = if (waterDiff in -0.5f..0.4f) 0.90f else 1.0f
        return floatArrayOf(
            (col[0] * patch * ao).coerceIn(0f, 1f),
            (col[1] * patch * ao).coerceIn(0f, 1f),
            (col[2] * patch * ao).coerceIn(0f, 1f),
        )
    }

    fun buildTerrainMesh(world: WorldDefinition): MeshData {
        val builder = MeshBuilder()
        val half = world.worldHalfSize
        val grid = 72
        val step = (half * 2f) / grid

        // Precompute grid heights, normals, and smooth vertex colors
        val stride = grid + 1
        val heights = FloatArray(stride * stride)
        val normals = Array(stride * stride) { Vec3(0f, 1f, 0f) }
        val colors = Array(stride * stride) { floatArrayOf(0.5f, 0.5f, 0.5f) }

        for (gz in 0..grid) {
            val z = -half + gz * step
            for (gx in 0..grid) {
                val x = -half + gx * step
                val i = gz * stride + gx
                val y = world.getTerrainHeight(x, z)
                val n = world.getNormal(x, z)
                heights[i] = y
                normals[i] = n
                colors[i] = terrainColorAt(world, x, y, z, n)
            }
        }

        fun emit(gx: Int, gz: Int) {
            val i = gz * stride + gx
            val x = -half + gx * step
            val z = -half + gz * step
            val n = normals[i]
            val c = colors[i]
            builder.addVertex(x, heights[i], z, n.x, n.y, n.z, c[0], c[1], c[2])
        }

        for (gz in 0 until grid) {
            for (gx in 0 until grid) {
                emit(gx, gz); emit(gx, gz + 1); emit(gx + 1, gz + 1)
                emit(gx, gz); emit(gx + 1, gz + 1); emit(gx + 1, gz)
            }
        }
        return builder.build()
    }

    fun buildWaterMesh(world: WorldDefinition): MeshData {
        val builder = MeshBuilder()
        val half = world.worldHalfSize
        val grid = 28
        val step = (half * 2f) / grid
        val y = world.waterLevel
        val shallow = world.palette.waterShallow
        val deep = world.palette.waterDeep

        for (gz in 0 until grid) {
            for (gx in 0 until grid) {
                val x0 = -half + gx * step
                val z0 = -half + gz * step
                val x1 = x0 + step
                val z1 = z0 + step
                val cx = (x0 + x1) * 0.5f
                val cz = (z0 + z1) * 0.5f
                val depth = (y - world.getTerrainHeight(cx, cz)).coerceAtLeast(0f)
                val c = mixColor(shallow, deep, (depth / 2.2f).coerceIn(0f, 1f))
                builder.addQuad(x0, y, z0, x0, y, z1, x1, y, z1, x1, y, z0, c[0], c[1], c[2])
            }
        }
        return builder.build()
    }

    fun buildSkyDome(): MeshData {
        val builder = MeshBuilder()
        val stacks = 14
        val slices = 24
        val rad = 115f
        for (st in 0 until stacks) {
            val phi0 = (PI * st / stacks - PI / 2).toFloat()
            val phi1 = (PI * (st + 1) / stacks - PI / 2).toFloat()
            for (sl in 0 until slices) {
                val th0 = (2.0 * PI * sl / slices).toFloat()
                val th1 = (2.0 * PI * (sl + 1) / slices).toFloat()
                fun pt(phi: Float, th: Float) = Vec3(cos(phi) * cos(th) * rad, sin(phi) * rad, cos(phi) * sin(th) * rad)
                val p00 = pt(phi0, th0); val p10 = pt(phi0, th1); val p11 = pt(phi1, th1); val p01 = pt(phi1, th0)
                // Wind inward; shader uses vWorldPos direction for sky gradient
                builder.addVertex(p00.x, p00.y, p00.z, 0f, 1f, 0f, 1f, 1f, 1f)
                builder.addVertex(p11.x, p11.y, p11.z, 0f, 1f, 0f, 1f, 1f, 1f)
                builder.addVertex(p10.x, p10.y, p10.z, 0f, 1f, 0f, 1f, 1f, 1f)
                builder.addVertex(p00.x, p00.y, p00.z, 0f, 1f, 0f, 1f, 1f, 1f)
                builder.addVertex(p01.x, p01.y, p01.z, 0f, 1f, 0f, 1f, 1f, 1f)
                builder.addVertex(p11.x, p11.y, p11.z, 0f, 1f, 0f, 1f, 1f, 1f)
            }
        }
        return builder.build()
    }

    fun buildCloudCluster(): MeshData = MeshBuilder().apply {
        addSmoothSphere(0f, 0f, 0f, 3.6f, 1.5f, 2.5f, 5, 8, 1f, 1f, 1f)
        addSmoothSphere(2.8f, -0.25f, 0.5f, 2.5f, 1.15f, 2.0f, 5, 8, 0.96f, 0.96f, 0.98f)
        addSmoothSphere(-2.6f, -0.3f, -0.4f, 2.6f, 1.1f, 2.1f, 5, 8, 0.95f, 0.96f, 0.98f)
        addSmoothSphere(0.8f, 0.8f, -0.4f, 2.2f, 1.2f, 1.8f, 5, 8, 1f, 1f, 1f)
    }.build()

    fun buildShadowDisc(): MeshData = MeshBuilder().apply {
        val segs = 16
        for (i in 0 until segs) {
            val a0 = (2.0 * PI * i / segs).toFloat()
            val a1 = (2.0 * PI * (i + 1) / segs).toFloat()
            // Store UV radius factor in color.r (0 center -> 1 edge) for soft radial fade!
            addVertex(0f, 0.04f, 0f, 0f, 1f, 0f, 0f, 0f, 0f)
            addVertex(cos(a0) * 1f, 0.04f, sin(a0) * 1f, 0f, 1f, 0f, 1f, 0f, 0f)
            addVertex(cos(a1) * 1f, 0.04f, sin(a1) * 1f, 0f, 1f, 0f, 1f, 0f, 0f)
        }
    }.build()

    fun buildUnitCube(): MeshData = MeshBuilder().apply {
        addBox(0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f)
    }.build()

    fun buildUnitCylinder(): MeshData = MeshBuilder().apply {
        addCylinder(0f, -0.5f, 0f, 0.5f, 1f, 14, 1f, 1f, 1f)
    }.build()

    fun buildUnitCone(): MeshData = MeshBuilder().apply {
        addCone(0f, -0.5f, 0f, 0.5f, 1f, 12, 1f, 1f, 1f)
    }.build()

    fun buildUnitSphere(): MeshData = MeshBuilder().apply {
        addSmoothSphere(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, 8, 12, 1f, 1f, 1f)
    }.build()

    fun buildRotorMesh(): MeshData = MeshBuilder().apply {
        addCylinder(0f, -0.2f, 0f, 0.18f, 0.45f, 10, 0.25f, 0.28f, 0.32f)
        addBox(0f, 0.15f, 0f, 2.2f, 0.06f, 0.18f, 1f, 1f, 1f)
        addBox(0f, 0.15f, 0f, 0.18f, 0.06f, 2.2f, 0.92f, 0.94f, 0.98f)
    }.build()

    fun buildWheelMesh(): MeshData = MeshBuilder().apply {
        // Tire aligned horizontally around X axis via rotated cylinders approximated by layered octagons
        addCylinder(0f, -0.5f, 0f, 0.5f, 1f, 14, 0.18f, 0.20f, 0.24f)
        addCylinder(0f, -0.54f, 0f, 0.28f, 1.08f, 10, 1f, 1f, 1f)
        addBox(0f, 0f, 0f, 0.65f, 1.12f, 0.14f, 0.9f, 0.92f, 0.96f)
        addBox(0f, 0f, 0f, 0.14f, 1.12f, 0.65f, 0.9f, 0.92f, 0.96f)
    }.build()

    fun buildBridgeDeckMesh(): MeshData = MeshBuilder().apply {
        // Main plank deck + side safety rails + truss crossbeams
        addBox(0f, 0f, 0f, 1.0f, 0.22f, 1.0f, 1f, 1f, 1f)
        addBox(-0.46f, 0.32f, 0f, 0.08f, 0.45f, 1.0f, 0.85f, 0.78f, 0.66f)
        addBox(0.46f, 0.32f, 0f, 0.08f, 0.45f, 1.0f, 0.85f, 0.78f, 0.66f)
        addBox(0f, -0.18f, -0.32f, 0.96f, 0.16f, 0.08f, 0.68f, 0.60f, 0.50f)
        addBox(0f, -0.18f, 0.32f, 0.96f, 0.16f, 0.08f, 0.68f, 0.60f, 0.50f)
    }.build()

    fun buildPineTree(): MeshData = MeshBuilder().apply {
        // Tapered bark trunk with flared roots
        addTaperedCylinder(0f, 0f, 0f, 0.36f, 0.16f, 1.9f, 8, 0.36f, 0.22f, 0.13f)
        // 4 layered shaded pine tiers
        addCone(0f, 1.05f, 0f, 1.85f, 1.9f, 9, 0.78f, 0.84f, 0.80f)
        addCone(0f, 2.05f, 0f, 1.48f, 1.8f, 9, 0.90f, 0.95f, 0.90f)
        addCone(0f, 3.05f, 0f, 1.12f, 1.6f, 8, 1.0f, 1.0f, 0.95f)
        addCone(0f, 3.95f, 0f, 0.72f, 1.35f, 7, 1.06f, 1.05f, 0.98f)
    }.build()

    fun buildRoundTree(): MeshData = MeshBuilder().apply {
        // Flared trunk + branching limbs + multi-cluster crown
        addTaperedCylinder(0f, 0f, 0f, 0.40f, 0.22f, 2.1f, 8, 0.40f, 0.24f, 0.15f)
        addSmoothSphere(0f, 2.95f, 0f, 1.5f, 1.25f, 1.45f, 6, 9, 0.88f, 0.94f, 0.86f)
        addSmoothSphere(0.95f, 2.65f, 0.5f, 1.0f, 0.9f, 1.0f, 5, 8, 0.98f, 1.0f, 0.92f)
        addSmoothSphere(-0.9f, 2.75f, -0.45f, 1.05f, 0.95f, 0.98f, 5, 8, 0.82f, 0.88f, 0.80f)
        addSmoothSphere(0.15f, 3.7f, -0.2f, 0.95f, 0.85f, 0.92f, 5, 8, 1.05f, 1.06f, 0.94f)
    }.build()

    fun buildShrub(): MeshData = MeshBuilder().apply {
        addSmoothSphere(0f, 0.35f, 0f, 0.72f, 0.5f, 0.68f, 5, 7, 0.90f, 0.95f, 0.88f)
        addSmoothSphere(0.45f, 0.26f, 0.28f, 0.48f, 0.38f, 0.46f, 4, 6, 1.0f, 1.04f, 0.92f)
        addSmoothSphere(-0.4f, 0.24f, -0.25f, 0.44f, 0.34f, 0.44f, 4, 6, 0.82f, 0.88f, 0.82f)
    }.build()

    fun buildPillar(): MeshData = MeshBuilder().apply {
        // Stepped base plinth
        addBox(0f, 0.22f, 0f, 1.65f, 0.44f, 1.65f, 0.82f, 0.80f, 0.76f)
        addBox(0f, 0.54f, 0f, 1.32f, 0.24f, 1.32f, 0.90f, 0.88f, 0.84f)
        // Tapered fluted shaft
        addTaperedCylinder(0f, 0.66f, 0f, 0.52f, 0.44f, 3.6f, 10, 1f, 1f, 1f)
        // Neck ring & ornate capital
        addCylinder(0f, 4.2f, 0f, 0.54f, 0.16f, 10, 0.94f, 0.90f, 0.82f)
        addBox(0f, 4.52f, 0f, 1.44f, 0.36f, 1.44f, 0.96f, 0.93f, 0.86f)
        addBox(0f, 4.78f, 0f, 1.1f, 0.18f, 1.1f, 0.86f, 0.84f, 0.78f)
    }.build()

    fun buildRuinWall(): MeshData = MeshBuilder().apply {
        addBox(0f, 0.28f, 0f, 6.2f, 0.56f, 1.3f, 0.82f, 0.80f, 0.76f)
        addBox(-1.4f, 1.55f, 0f, 3.1f, 2.0f, 0.96f, 0.96f, 0.94f, 0.90f)
        addBox(1.8f, 1.05f, 0f, 2.2f, 1.05f, 0.96f, 0.92f, 0.90f, 0.86f)
        addBox(-2.2f, 2.85f, 0f, 1.2f, 0.8f, 1.02f, 1f, 0.96f, 0.90f)
    }.build()

    fun buildArch(): MeshData = MeshBuilder().apply {
        // Stepped left/right tower bases
        addBox(-2.9f, 0.3f, 0f, 1.65f, 0.6f, 1.65f, 0.82f, 0.80f, 0.76f)
        addBox(2.9f, 0.3f, 0f, 1.65f, 0.6f, 1.65f, 0.82f, 0.80f, 0.76f)
        // Buttressed pillars
        addBox(-2.9f, 2.75f, 0f, 1.2f, 4.4f, 1.2f, 1f, 1f, 1f)
        addBox(2.9f, 2.75f, 0f, 1.2f, 4.4f, 1.2f, 1f, 1f, 1f)
        // Capitals
        addBox(-2.9f, 5.05f, 0f, 1.5f, 0.35f, 1.5f, 0.92f, 0.88f, 0.82f)
        addBox(2.9f, 5.05f, 0f, 1.5f, 0.35f, 1.5f, 0.92f, 0.88f, 0.82f)
        // Lintel beam & keystone crown
        addBox(0f, 5.55f, 0f, 7.6f, 0.86f, 1.48f, 0.96f, 0.93f, 0.88f)
        addBox(0f, 6.28f, 0f, 3.6f, 0.62f, 1.68f, 1f, 0.91f, 0.74f)
        addBox(0f, 6.72f, 0f, 1.4f, 0.42f, 1.8f, 1f, 0.82f, 0.42f)
    }.build()

    fun buildCampPlatform(): MeshData = MeshBuilder().apply {
        addCylinder(0f, -0.25f, 0f, 4.5f, 0.42f, 12, 0.78f, 0.56f, 0.36f)
        addCylinder(0f, 0.17f, 0f, 4.1f, 0.08f, 12, 0.96f, 0.78f, 0.52f)
        // Inner compass inlay ring
        addCylinder(0f, 0.22f, 0f, 1.8f, 0.05f, 12, 0.24f, 0.78f, 0.74f)
        addBox(0f, 0.24f, 0f, 0.24f, 0.04f, 2.8f, 0.98f, 0.82f, 0.34f)
        addBox(0f, 0.24f, 0f, 2.8f, 0.04f, 0.24f, 0.98f, 0.82f, 0.34f)
    }.build()

    fun buildBridgeStub(): MeshData = MeshBuilder().apply {
        // Two thick wooden pilings + plank deck stub + side rails overhanging water
        addTaperedCylinder(-1.6f, -2.0f, 0.5f, 0.28f, 0.24f, 3.2f, 8, 0.48f, 0.34f, 0.22f)
        addTaperedCylinder(1.6f, -2.0f, 0.5f, 0.28f, 0.24f, 3.2f, 8, 0.48f, 0.34f, 0.22f)
        addBox(0f, 0.15f, -0.2f, 3.8f, 0.26f, 3.4f, 0.86f, 0.64f, 0.42f)
        addBox(-1.75f, 0.75f, 0.35f, 0.2f, 0.18f, 2.5f, 0.76f, 0.54f, 0.34f)
        addBox(1.75f, 0.75f, 0.35f, 0.2f, 0.18f, 2.5f, 0.76f, 0.54f, 0.34f)
    }.build()

    fun buildLanternPost(): MeshData = MeshBuilder().apply {
        addCylinder(0f, 0f, 0f, 0.3f, 0.35f, 6, 0.42f, 0.42f, 0.44f)
        addTaperedCylinder(0f, 0.35f, 0f, 0.14f, 0.1f, 2.6f, 6, 0.32f, 0.24f, 0.18f)
        addBox(0f, 2.85f, 0.25f, 0.12f, 0.12f, 0.7f, 0.28f, 0.24f, 0.22f)
        addBox(0f, 2.52f, 0.52f, 0.36f, 0.44f, 0.36f, 1.0f, 0.90f, 0.52f)
    }.build()

    fun buildCrystal(): MeshData = MeshBuilder().apply {
        addCraggyRock(0f, 0.1f, 0f, 0.9f, 4, 6, 0.28f, 0.32f, 0.38f, 1.4f)
        addCone(0f, 0.15f, 0f, 0.72f, 3.3f, 6, 1f, 1f, 1f)
        addCone(0.62f, 0.15f, 0.32f, 0.44f, 2.1f, 5, 0.88f, 0.96f, 1f)
        addCone(-0.55f, 0.15f, -0.25f, 0.48f, 2.4f, 5, 0.82f, 0.94f, 1f)
        addCone(-0.15f, 0.15f, 0.55f, 0.34f, 1.6f, 5, 0.95f, 0.98f, 1f)
    }.build()

    fun buildTreasureChest(): MeshData = MeshBuilder().apply {
        // Ornate pedestal ring
        addCylinder(0f, -0.15f, 0f, 1.05f, 0.22f, 10, 0.36f, 0.34f, 0.30f)
        // Chest base + iron bands
        addBox(0f, 0.42f, 0f, 1.42f, 0.78f, 1.0f, 0.56f, 0.30f, 0.12f)
        addBox(-0.52f, 0.44f, 0f, 0.14f, 0.82f, 1.06f, 0.94f, 0.74f, 0.24f)
        addBox(0.52f, 0.44f, 0f, 0.14f, 0.82f, 1.06f, 0.94f, 0.74f, 0.24f)
        // Stepped gold-trimmed lid
        addBox(0f, 0.92f, 0f, 1.48f, 0.30f, 1.06f, 0.72f, 0.42f, 0.16f)
        addBox(0f, 1.10f, 0f, 1.32f, 0.16f, 0.82f, 0.98f, 0.78f, 0.24f)
        // Glowing seam & brass clasp
        addBox(0f, 0.78f, 0.54f, 0.32f, 0.36f, 0.14f, 1f, 0.90f, 0.32f)
        // Floating faceted golden relic diamond above chest
        addCone(0f, 1.65f, 0f, 0.38f, 0.56f, 4, 1f, 0.92f, 0.34f)
        addCone(0f, 1.65f, 0f, 0.38f, -0.44f, 4, 1f, 0.74f, 0.16f)
    }.build()

    fun buildClueHolocron(): MeshData = MeshBuilder().apply {
        addCylinder(0f, 0f, 0f, 0.72f, 0.22f, 8, 0.36f, 0.40f, 0.48f)
        addTaperedCylinder(0f, 0.22f, 0f, 0.48f, 0.38f, 0.9f, 8, 0.42f, 0.48f, 0.58f)
        // Floating glowing octahedron core
        addCone(0f, 1.72f, 0f, 0.44f, 0.62f, 4, 0.20f, 0.96f, 0.88f)
        addCone(0f, 1.72f, 0f, 0.44f, -0.62f, 4, 0.16f, 0.82f, 0.96f)
    }.build()

    fun buildBoulder(): MeshData = MeshBuilder().apply {
        addCraggyRock(0f, 0f, 0f, 1.02f, 6, 9, 0.52f, 0.44f, 0.37f, 2.7f)
    }.build()
}
