package com.example.game

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class MeshHandle(
    val vao: Int,
    val vbo: Int,
    val vertexCount: Int,
) {
    fun bindAndDraw() {
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
    }

    fun release() {
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
        GLES30.glDeleteBuffers(1, intArrayOf(vbo), 0)
    }
}

object MeshBuffers {
    private fun uploadPosNormal(data: FloatArray): MeshHandle {
        val bb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
        val fb: FloatBuffer = bb.asFloatBuffer().apply {
            put(data)
            position(0)
        }
        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)

        GLES30.glBindVertexArray(vaos[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, fb, GLES30.GL_STATIC_DRAW)
        val stride = 6 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glBindVertexArray(0)
        return MeshHandle(vaos[0], vbos[0], data.size / 6)
    }

    private fun pushVert(out: MutableList<Float>, x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) {
        out.add(x); out.add(y); out.add(z)
        out.add(nx); out.add(ny); out.add(nz)
    }

    private fun pushTriFlat(out: MutableList<Float>, a: FloatArray, b: FloatArray, c: FloatArray) {
        val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
        val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
        nx /= len; ny /= len; nz /= len
        pushVert(out, a[0], a[1], a[2], nx, ny, nz)
        pushVert(out, b[0], b[1], b[2], nx, ny, nz)
        pushVert(out, c[0], c[1], c[2], nx, ny, nz)
    }

    private fun pushQuad(
        out: MutableList<Float>,
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        nx: Float, ny: Float, nz: Float,
    ) {
        pushVert(out, ax, ay, az, nx, ny, nz)
        pushVert(out, bx, by, bz, nx, ny, nz)
        pushVert(out, cx, cy, cz, nx, ny, nz)
        pushVert(out, ax, ay, az, nx, ny, nz)
        pushVert(out, cx, cy, cz, nx, ny, nz)
        pushVert(out, dx, dy, dz, nx, ny, nz)
    }

    /**
     * Smoothly shaded grid helper for closed radial lofts where ring index advances upward (+Y)
     * and angular index advances (cos a, sin a) clockwise from +Y. Computes exact averaged smooth normals
     * with strictly outward CCW triangle winding.
     */
    private fun emitSmoothRadialLoft(
        out: MutableList<Float>,
        pts: Array<Array<FloatArray>>, // [ring][slice][3]
        bottomCapCenter: FloatArray? = null,
        topCapCenter: FloatArray? = null,
    ) {
        val rings = pts.size
        val slices = pts[0].size
        val norms = Array(rings) { Array(slices) { FloatArray(3) } }

        fun addTriNormal(r0: Int, s0: Int, r1: Int, s1: Int, r2: Int, s2: Int) {
            val a = pts[r0][s0]
            val b = pts[r1][s1]
            val c = pts[r2][s2]
            val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
            val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
            val nx = uy * vz - uz * vy
            val ny = uz * vx - ux * vz
            val nz = ux * vy - uy * vx
            norms[r0][s0][0] += nx; norms[r0][s0][1] += ny; norms[r0][s0][2] += nz
            norms[r1][s1][0] += nx; norms[r1][s1][1] += ny; norms[r1][s1][2] += nz
            norms[r2][s2][0] += nx; norms[r2][s2][1] += ny; norms[r2][s2][2] += nz
        }

        for (r in 0 until rings - 1) {
            for (s in 0 until slices) {
                val sn = (s + 1) % slices
                // Outward CCW winding for (cos a, y, sin a) advancing +Y
                addTriNormal(r, s, r + 1, sn, r, sn)
                addTriNormal(r, s, r + 1, s, r + 1, sn)
            }
        }
        for (r in 0 until rings) {
            for (s in 0 until slices) {
                val n = norms[r][s]
                val len = sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]).coerceAtLeast(0.0001f)
                n[0] /= len; n[1] /= len; n[2] /= len
            }
        }
        for (r in 0 until rings - 1) {
            for (s in 0 until slices) {
                val sn = (s + 1) % slices
                val p00 = pts[r][s]; val n00 = norms[r][s]
                val p10 = pts[r][sn]; val n10 = norms[r][sn]
                val p11 = pts[r + 1][sn]; val n11 = norms[r + 1][sn]
                val p01 = pts[r + 1][s]; val n01 = norms[r + 1][s]
                pushVert(out, p00[0], p00[1], p00[2], n00[0], n00[1], n00[2])
                pushVert(out, p11[0], p11[1], p11[2], n11[0], n11[1], n11[2])
                pushVert(out, p10[0], p10[1], p10[2], n10[0], n10[1], n10[2])

                pushVert(out, p00[0], p00[1], p00[2], n00[0], n00[1], n00[2])
                pushVert(out, p01[0], p01[1], p01[2], n01[0], n01[1], n01[2])
                pushVert(out, p11[0], p11[1], p11[2], n11[0], n11[1], n11[2])
            }
        }
        if (topCapCenter != null) {
            val topR = rings - 1
            for (s in 0 until slices) {
                val sn = (s + 1) % slices
                pushTriFlat(out, pts[topR][s], topCapCenter, pts[topR][sn])
            }
        }
        if (bottomCapCenter != null) {
            for (s in 0 until slices) {
                val sn = (s + 1) % slices
                pushTriFlat(out, bottomCapCenter, pts[0][s], pts[0][sn])
            }
        }
    }

    fun buildCube(): MeshHandle {
        val v = mutableListOf<Float>()
        val s = 0.5f
        pushQuad(v, -s, -s, s, s, -s, s, s, s, s, -s, s, s, 0f, 0f, 1f)
        pushQuad(v, s, -s, -s, -s, -s, -s, -s, s, -s, s, s, -s, 0f, 0f, -1f)
        pushQuad(v, s, -s, s, s, -s, -s, s, s, -s, s, s, s, 1f, 0f, 0f)
        pushQuad(v, -s, -s, -s, -s, -s, s, -s, s, s, -s, s, -s, -1f, 0f, 0f)
        pushQuad(v, -s, s, s, s, s, s, s, s, -s, -s, s, -s, 0f, 1f, 0f)
        pushQuad(v, -s, -s, -s, s, -s, -s, s, -s, s, -s, -s, s, 0f, -1f, 0f)
        return uploadPosNormal(v.toFloatArray())
    }

    fun buildCylinder(segments: Int = 48): MeshHandle {
        val v = mutableListOf<Float>()
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            pushVert(v, c0, -0.5f, s0, c0, 0f, s0)
            pushVert(v, c1, -0.5f, s1, c1, 0f, s1)
            pushVert(v, c1, 0.5f, s1, c1, 0f, s1)
            pushVert(v, c0, -0.5f, s0, c0, 0f, s0)
            pushVert(v, c1, 0.5f, s1, c1, 0f, s1)
            pushVert(v, c0, 0.5f, s0, c0, 0f, s0)
            pushVert(v, 0f, 0.5f, 0f, 0f, 1f, 0f)
            pushVert(v, c1, 0.5f, s1, 0f, 1f, 0f)
            pushVert(v, c0, 0.5f, s0, 0f, 1f, 0f)
            pushVert(v, 0f, -0.5f, 0f, 0f, -1f, 0f)
            pushVert(v, c0, -0.5f, s0, 0f, -1f, 0f)
            pushVert(v, c1, -0.5f, s1, 0f, -1f, 0f)
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** High-poly tapered cone/spire (y from -0.5 base to +0.5 tip). */
    fun buildCone(segments: Int = 24): MeshHandle {
        val v = mutableListOf<Float>()
        val step = (2.0 * PI / segments).toFloat()
        val slopeInv = 1f / sqrt(1.25f)
        val ny = 0.5f * slopeInv
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val cm = cos((a0 + a1) * 0.5f)
            val sm = sin((a0 + a1) * 0.5f)
            pushVert(v, c0, -0.5f, s0, c0 * slopeInv, ny, s0 * slopeInv)
            pushVert(v, c1, -0.5f, s1, c1 * slopeInv, ny, s1 * slopeInv)
            pushVert(v, 0f, 0.5f, 0f, cm * slopeInv, ny, sm * slopeInv)
            pushVert(v, 0f, -0.5f, 0f, 0f, -1f, 0f)
            pushVert(v, c1, -0.5f, s1, 0f, -1f, 0f)
            pushVert(v, c0, -0.5f, s0, 0f, -1f, 0f)
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** Multi-tiered faceted crystal/rock spire for pillars, shards, and jagged earth/ice outcrops. */
    fun buildCrystalSpire(segments: Int = 8): MeshHandle {
        val v = mutableListOf<Float>()
        val step = (2.0 * PI / segments).toFloat()
        val rings = floatArrayOf(-0.50f, -0.14f, 0.22f)
        val radii = floatArrayOf(0.94f, 0.84f, 0.56f)
        val pts = Array(rings.size) { r ->
            Array(segments) { s ->
                val a = s * step + r * 0.08f
                val wobble = if (s % 2 == 0) 1.04f else 0.90f
                floatArrayOf(cos(a) * radii[r] * wobble, rings[r], sin(a) * radii[r] * wobble)
            }
        }
        val apex = floatArrayOf(0.03f, 0.50f, -0.02f)
        val base = floatArrayOf(0f, -0.50f, 0f)
        for (r in 0 until rings.size - 1) {
            for (s in 0 until segments) {
                val sn = (s + 1) % segments
                pushTriFlat(v, pts[r][s], pts[r + 1][sn], pts[r][sn])
                pushTriFlat(v, pts[r][s], pts[r + 1][s], pts[r + 1][sn])
            }
        }
        for (s in 0 until segments) {
            val sn = (s + 1) % segments
            pushTriFlat(v, pts[rings.size - 1][s], apex, pts[rings.size - 1][sn])
            pushTriFlat(v, base, pts[0][s], pts[0][sn])
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** High-poly sculpted twisting flame plume/teardrop (Y in [-0.5, 0.5]) for real fire bolts & tongues. */
    fun buildFlameSculpt(rings: Int = 18, slices: Int = 24): MeshHandle {
        val v = mutableListOf<Float>()
        val step = (2.0 * PI / slices).toFloat()
        val pts = Array(rings) { r ->
            val t = r.toFloat() / (rings - 1) // 0 = base, 1 = flame tip
            val y = -0.5f + t
            val profile = sin(t * PI.toFloat()).let { s ->
                if (t < 0.35f) 0.48f + 0.52f * sin((t / 0.35f) * PI.toFloat() * 0.5f)
                else (1f - ((t - 0.35f) / 0.65f)).let { u -> u * u * 0.95f + 0.05f * s }
            }.coerceAtLeast(0.02f)
            val twist = t * 2.85f
            val leanX = sin(t * PI.toFloat() * 1.4f) * 0.14f * t
            val leanZ = cos(t * PI.toFloat() * 1.1f) * 0.10f * t
            Array(slices) { s ->
                val a = s * step
                val lobes = 1.0f + 0.24f * sin(a * 3f + twist) + 0.14f * cos(a * 5f - twist * 1.6f)
                val rad = profile * 0.56f * lobes
                floatArrayOf(cos(a) * rad + leanX, y, sin(a) * rad + leanZ)
            }
        }
        emitSmoothRadialLoft(
            out = v,
            pts = pts,
            bottomCapCenter = floatArrayOf(0f, -0.52f, 0f),
            topCapCenter = floatArrayOf(0.08f, 0.54f, 0.04f),
        )
        return uploadPosNormal(v.toFloatArray())
    }

    /** High-poly sculpted volcanic basalt boulder (Y in [-0.5, 0.5]) with tectonic ridges & chiseled rock planes. */
    fun buildBoulderSculpt(stacks: Int = 14, slices: Int = 20): MeshHandle {
        val v = mutableListOf<Float>()
        fun rockPos(phi: Float, th: Float): FloatArray {
            val sx = sin(phi) * cos(th)
            val sy = cos(phi)
            val sz = sin(phi) * sin(th)
            // Multi-frequency angular geological displacement
            val ridge1 = abs(sin(sx * 3.1f + sy * 2.4f - sz * 2.8f))
            val ridge2 = abs(cos(sx * 5.2f - sy * 4.7f + sz * 4.1f))
            val strata = sin(sy * 6.5f + sx * 2.0f) * 0.07f
            val r = (0.76f + 0.20f * ridge1 + 0.11f * ridge2 + strata) * 0.58f
            return floatArrayOf(sx * r, sy * r * 0.94f, sz * r)
        }
        for (i in 0 until stacks) {
            val phi0 = (PI * i / stacks).toFloat()
            val phi1 = (PI * (i + 1) / stacks).toFloat()
            for (j in 0 until slices) {
                val th0 = (2.0 * PI * j / slices).toFloat()
                val th1 = (2.0 * PI * (j + 1) / slices).toFloat()
                val a = rockPos(phi0, th0)
                val b = rockPos(phi0, th1)
                val c = rockPos(phi1, th1)
                val d = rockPos(phi1, th0)
                // Flat-faceted crystalline basalt planes with outward CCW winding
                if (i > 0) pushTriFlat(v, a, b, c)
                if (i < stacks - 1) pushTriFlat(v, a, c, d)
            }
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** High-poly multi-shard sculpted crystalline ice cluster (Y in [-0.5, 0.5]) for ice spears & glacier walls. */
    fun buildIceCrystalSculpt(): MeshHandle {
        val v = mutableListOf<Float>()
        fun addCrystalProng(
            ox: Float, oy: Float, oz: Float,
            rx: Float, ry: Float, rz: Float,
            tiltX: Float, tiltZ: Float,
            segments: Int,
        ) {
            val step = (2.0 * PI / segments).toFloat()
            val ringY = floatArrayOf(-0.48f, -0.10f, 0.24f)
            val ringR = floatArrayOf(0.88f, 0.96f, 0.62f)
            fun xform(lx: Float, ly: Float, lz: Float): FloatArray {
                val x = lx * rx + (ly + 0.5f) * tiltX + ox
                val y = ly * ry + oy
                val z = lz * rz + (ly + 0.5f) * tiltZ + oz
                return floatArrayOf(x, y, z)
            }
            val pts = Array(ringY.size) { r ->
                Array(segments) { s ->
                    val a = s * step + r * 0.12f
                    val asym = if (s % 2 == 0) 1.06f else 0.86f
                    xform(cos(a) * ringR[r] * asym, ringY[r], sin(a) * ringR[r] * asym)
                }
            }
            val apex = xform(0.04f, 0.52f, -0.04f)
            val base = xform(0f, -0.50f, 0f)
            for (r in 0 until ringY.size - 1) {
                for (s in 0 until segments) {
                    val sn = (s + 1) % segments
                    pushTriFlat(v, pts[r][s], pts[r + 1][sn], pts[r][sn])
                    pushTriFlat(v, pts[r][s], pts[r + 1][s], pts[r + 1][sn])
                }
            }
            for (s in 0 until segments) {
                val sn = (s + 1) % segments
                pushTriFlat(v, pts[ringY.size - 1][s], apex, pts[ringY.size - 1][sn])
                pushTriFlat(v, base, pts[0][s], pts[0][sn])
            }
        }
        // Central razor glacier blade + 3 fused angled crystal sub-shards
        addCrystalProng(0f, 0f, 0f, 0.42f, 1.02f, 0.36f, 0.04f, -0.08f, 7)
        addCrystalProng(-0.22f, -0.14f, 0.06f, 0.24f, 0.64f, 0.22f, -0.18f, 0.06f, 5)
        addCrystalProng(0.24f, -0.16f, -0.05f, 0.23f, 0.58f, 0.21f, 0.20f, -0.08f, 5)
        addCrystalProng(0.02f, -0.20f, 0.18f, 0.22f, 0.50f, 0.20f, 0.04f, 0.18f, 5)
        return uploadPosNormal(v.toFloatArray())
    }

    /** High-poly helical triple-blade wind vortex sculpt (Y in [-0.5, 0.5]) for Air darts, arcs, and cyclones. */
    fun buildWindVortexSculpt(blades: Int = 3, steps: Int = 26): MeshHandle {
        val v = mutableListOf<Float>()
        for (b in 0 until blades) {
            val baseAng = (b * 2.0 * PI / blades).toFloat()
            for (i in 0 until steps) {
                val t0 = i.toFloat() / steps
                val t1 = (i + 1).toFloat() / steps
                val a0 = baseAng + t0 * 4.6f
                val a1 = baseAng + t1 * 4.6f
                val r0 = 0.22f + 0.52f * sin(t0 * PI.toFloat()).coerceAtLeast(0.10f)
                val r1 = 0.22f + 0.52f * sin(t1 * PI.toFloat()).coerceAtLeast(0.10f)
                val w0 = 0.14f * sin(t0 * PI.toFloat()).coerceAtLeast(0.02f)
                val w1 = 0.14f * sin(t1 * PI.toFloat()).coerceAtLeast(0.02f)
                val y0 = t0 - 0.5f
                val y1 = t1 - 0.5f
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val p00 = floatArrayOf(c0 * r0, y0 - w0, s0 * r0)
                val p01 = floatArrayOf(c0 * (r0 + w0 * 0.9f), y0 + w0, s0 * (r0 + w0 * 0.9f))
                val p10 = floatArrayOf(c1 * r1, y1 - w1, s1 * r1)
                val p11 = floatArrayOf(c1 * (r1 + w1 * 0.9f), y1 + w1, s1 * (r1 + w1 * 0.9f))
                // Double-sided aerodynamic blade ribbon
                pushTriFlat(v, p00, p10, p11)
                pushTriFlat(v, p00, p11, p01)
                pushTriFlat(v, p10, p00, p01)
                pushTriFlat(v, p10, p01, p11)
            }
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** High-poly athletic martial-arts torso mesh (Y in [-0.5, 0.5]) with broad shoulders, sculpted chest, and narrow waist. */
    fun buildSculptedTorso(rings: Int = 14, slices: Int = 24): MeshHandle {
        val v = mutableListOf<Float>()
        val step = (2.0 * PI / slices).toFloat()
        val pts = Array(rings) { r ->
            val t = r.toFloat() / (rings - 1) // 0 = waist hem, 1 = shoulder/collar line
            val y = -0.5f + t
            // Athletic V-taper silhouette: tapered waist -> muscular chest -> broad shoulders -> smooth collar taper
            val width = when {
                t < 0.78f -> 0.34f + 0.24f * sin((t / 0.78f) * PI.toFloat() * 0.5f)
                else -> 0.58f - ((t - 0.78f) / 0.22f).let { u -> u * u * 0.32f }
            }
            val depth = 0.26f + 0.12f * sin(t * PI.toFloat())
            Array(slices) { s ->
                val a = s * step
                val ca = cos(a)
                val sa = sin(a)
                // Subtle pectoral contour on front (-Z -> sa < 0) and shoulder blades on back (+Z -> sa > 0)
                val pecBulge = if (sa < 0f && t in 0.42f..0.82f) {
                    val vEnv = sin(((t - 0.42f) / 0.40f) * PI.toFloat())
                    val hEnv = sin(abs(ca) * PI.toFloat())
                    0.055f * vEnv * hEnv
                } else 0f
                val spineGroove = if (sa > 0.6f) -0.025f * (1f - abs(ca)) else 0f
                val rx = ca * width
                val rz = sa * (depth + pecBulge + spineGroove)
                floatArrayOf(rx, y, rz)
            }
        }
        emitSmoothRadialLoft(
            out = v,
            pts = pts,
            bottomCapCenter = floatArrayOf(0f, -0.52f, 0f),
            topCapCenter = floatArrayOf(0f, 0.52f, 0f),
        )
        return uploadPosNormal(v.toFloatArray())
    }

    /** High-poly draped cloth cape / haori sash panel (Y in [-0.5, 0.5]) with billowing vertical fabric folds. */
    fun buildSculptedCape(cols: Int = 16, rows: Int = 10): MeshHandle {
        val v = mutableListOf<Float>()
        val pts = Array(rows + 1) { r ->
            val vFrac = r.toFloat() / rows // 0 = bottom hem, 1 = shoulder/waist anchor
            val y = -0.5f + vFrac
            val flare = 1.18f - vFrac * 0.34f
            Array(cols + 1) { c ->
                val uFrac = c.toFloat() / cols
                val xNorm = uFrac * 2f - 1f
                val x = xNorm * 0.5f * flare
                val foldAmp = (1f - vFrac) * 0.085f
                val fold = sin(uFrac * PI.toFloat() * 5f) * foldAmp + cos(uFrac * PI.toFloat() * 3f) * foldAmp * 0.45f
                val arch = (1f - xNorm * xNorm) * 0.09f
                val z = arch + fold
                floatArrayOf(x, y, z)
            }
        }
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val p00 = pts[r][c]
                val p10 = pts[r][c + 1]
                val p11 = pts[r + 1][c + 1]
                val p01 = pts[r + 1][c]
                // Front & back faces with crisp folds
                pushTriFlat(v, p00, p10, p11)
                pushTriFlat(v, p00, p11, p01)
                pushTriFlat(v, p10, p00, p01)
                pushTriFlat(v, p10, p01, p11)
            }
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** High-poly curved layered samurai/bender shoulder pauldron shell. */
    fun buildSculptedPauldron(stacks: Int = 10, slices: Int = 20): MeshHandle {
        val v = mutableListOf<Float>()
        val pts = Array(stacks + 1) { i ->
            val t = i.toFloat() / stacks // 0 = outer rim, 1 = shoulder crown
            val phi = (1f - t) * (PI.toFloat() * 0.56f)
            val tierRidge = 1.0f + 0.055f * sin(t * PI.toFloat() * 6f)
            Array(slices) { j ->
                val th = (2.0 * PI * j / slices).toFloat()
                val r = sin(phi) * tierRidge
                val x = cos(th) * r * 0.62f
                val y = cos(phi) * 0.46f - 0.12f
                val z = sin(th) * r * 0.72f
                floatArrayOf(x, y, z)
            }
        }
        emitSmoothRadialLoft(
            out = v,
            pts = pts,
            bottomCapCenter = floatArrayOf(0f, -0.14f, 0f),
            topCapCenter = floatArrayOf(0f, 0.35f, 0f),
        )
        return uploadPosNormal(v.toFloatArray())
    }

    /** Curved high-poly flame / wave ribbon fin for wave crests & sweeping spell arcs. */
    fun buildWaveArc(segments: Int = 22): MeshHandle {
        val v = mutableListOf<Float>()
        for (i in 0 until segments) {
            val t0 = i.toFloat() / segments
            val t1 = (i + 1).toFloat() / segments
            val a0 = (t0 - 0.5f) * 2.35f
            val a1 = (t1 - 0.5f) * 2.35f
            val r0 = 0.88f
            val x0 = sin(a0) * r0; val z0 = cos(a0) * 0.28f
            val x1 = sin(a1) * r0; val z1 = cos(a1) * 0.28f
            val h0 = 0.50f + (1f - abs(t0 - 0.5f) * 2f) * 0.50f + sin(t0 * 18.8f) * 0.06f
            val h1 = 0.50f + (1f - abs(t1 - 0.5f) * 2f) * 0.50f + sin(t1 * 18.8f) * 0.06f
            val nx = sin((a0 + a1) * 0.5f) * 0.38f
            val ny = 0.25f
            val nz = 0.90f
            pushVert(v, x0, -0.5f, z0, nx, ny, nz)
            pushVert(v, x1, -0.5f, z1, nx, ny, nz)
            pushVert(v, x1, h1 - 0.5f, z1 - 0.16f, nx, ny, nz)
            pushVert(v, x0, -0.5f, z0, nx, ny, nz)
            pushVert(v, x1, h1 - 0.5f, z1 - 0.16f, nx, ny, nz)
            pushVert(v, x0, h0 - 0.5f, z0 - 0.16f, nx, ny, nz)

            pushVert(v, x1, -0.5f, z1, -nx, ny, -nz)
            pushVert(v, x0, -0.5f, z0, -nx, ny, -nz)
            pushVert(v, x0, h0 - 0.5f, z0 - 0.16f, -nx, ny, -nz)
            pushVert(v, x1, -0.5f, z1, -nx, ny, -nz)
            pushVert(v, x0, h0 - 0.5f, z0 - 0.16f, -nx, ny, -nz)
            pushVert(v, x1, h1 - 0.5f, z1 - 0.16f, -nx, ny, -nz)
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /**
     * High-poly undulating volumetric flame wall curtain (X in [-0.5, 0.5], Y in [-0.5, 0.5]) with
     * organic jagged flame crests and a grounded broad base — zero flat stick seam.
     */
    fun buildFlameCurtain(cols: Int = 32, rows: Int = 12): MeshHandle {
        val v = mutableListOf<Float>()
        fun profileY(u: Float, rowFrac: Float): Float {
            val edge = 1f - abs(u * 2f - 1f)
            val arch = 0.62f + 0.38f * sin(edge * (PI.toFloat() * 0.5f))
            val tongue = 0.16f * sin(u * 18.8f) + 0.11f * cos(u * 31.4f + 0.8f) + 0.06f * sin(u * 44.0f)
            val maxH = (arch + tongue * (0.35f + 0.65f * edge)).coerceIn(0.45f, 1.08f)
            return -0.5f + rowFrac * maxH
        }
        fun bowZ(u: Float, rowFrac: Float): Float {
            val xNorm = u * 2f - 1f
            val curve = (1f - xNorm * xNorm) * 0.18f
            val wave = sin(u * 15.7f + rowFrac * 4.2f) * 0.075f * rowFrac
            return curve + wave
        }
        fun thicknessZ(u: Float, rowFrac: Float): Float {
            val edge = (1f - abs(u * 2f - 1f)).coerceIn(0.15f, 1f)
            return (0.24f * (1f - rowFrac * 0.82f) + 0.025f) * edge
        }

        for (i in 0 until cols) {
            val u0 = i.toFloat() / cols
            val u1 = (i + 1).toFloat() / cols
            val x0 = u0 - 0.5f
            val x1 = u1 - 0.5f
            for (j in 0 until rows) {
                val r0 = j.toFloat() / rows
                val r1 = (j + 1).toFloat() / rows

                val y00 = profileY(u0, r0); val y10 = profileY(u1, r0)
                val y01 = profileY(u0, r1); val y11 = profileY(u1, r1)
                val cz00 = bowZ(u0, r0); val cz10 = bowZ(u1, r0)
                val cz01 = bowZ(u0, r1); val cz11 = bowZ(u1, r1)
                val t00 = thicknessZ(u0, r0); val t10 = thicknessZ(u1, r0)
                val t01 = thicknessZ(u0, r1); val t11 = thicknessZ(u1, r1)

                val nX = (u0 + u1 - 1f) * 0.35f
                val nY = r0 * 0.25f
                val nfLen = sqrt(nX * nX + nY * nY + 1f)
                val fnx = nX / nfLen; val fny = nY / nfLen; val fnz = 1f / nfLen

                pushVert(v, x0, y00, cz00 + t00, fnx, fny, fnz)
                pushVert(v, x1, y10, cz10 + t10, fnx, fny, fnz)
                pushVert(v, x1, y11, cz11 + t11, fnx, fny, fnz)
                pushVert(v, x0, y00, cz00 + t00, fnx, fny, fnz)
                pushVert(v, x1, y11, cz11 + t11, fnx, fny, fnz)
                pushVert(v, x0, y01, cz01 + t01, fnx, fny, fnz)

                pushVert(v, x1, y10, cz10 - t10, fnx, fny, -fnz)
                pushVert(v, x0, y00, cz00 - t00, fnx, fny, -fnz)
                pushVert(v, x0, y01, cz01 - t01, fnx, fny, -fnz)
                pushVert(v, x1, y10, cz10 - t10, fnx, fny, -fnz)
                pushVert(v, x0, y01, cz01 - t01, fnx, fny, -fnz)
                pushVert(v, x1, y11, cz11 - t11, fnx, fny, -fnz)
            }
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** High-poly craggy stratified basalt rock monolith slab (Y in [-0.5, 0.5]) with stepped geological ledges. */
    fun buildRockSlab(segments: Int = 11): MeshHandle {
        val v = mutableListOf<Float>()
        val rings = floatArrayOf(-0.50f, -0.26f, -0.02f, 0.22f, 0.42f)
        val radiiScale = floatArrayOf(1.22f, 1.08f, 0.96f, 0.80f, 0.54f)
        val step = (2.0 * PI / segments).toFloat()

        fun ringPt(ringIdx: Int, segIdx: Int): FloatArray {
            val s = segIdx % segments
            val ang = s * step
            val crag = 0.82f + 0.24f * sin(s * 2.7f + ringIdx * 1.9f) + 0.14f * cos(s * 4.3f - ringIdx * 1.3f)
            val rx = cos(ang) * radiiScale[ringIdx] * crag * 0.62f
            val rz = sin(ang) * radiiScale[ringIdx] * crag * 0.46f
            val ry = rings[ringIdx] + (if (ringIdx >= 2) 0.07f * sin(s * 3.1f + ringIdx) else 0f)
            return floatArrayOf(rx, ry, rz)
        }

        for (r in 0 until rings.size - 1) {
            for (s in 0 until segments) {
                val p00 = ringPt(r, s)
                val p10 = ringPt(r, s + 1)
                val p11 = ringPt(r + 1, s + 1)
                val p01 = ringPt(r + 1, s)
                pushTriFlat(v, p00, p11, p10)
                pushTriFlat(v, p00, p01, p11)
            }
        }
        val apex = floatArrayOf(0.05f, 0.50f, -0.04f)
        for (s in 0 until segments) {
            pushTriFlat(v, ringPt(rings.size - 1, s), apex, ringPt(rings.size - 1, s + 1))
        }
        val base = floatArrayOf(0f, -0.50f, 0f)
        for (s in 0 until segments) {
            pushTriFlat(v, base, ringPt(0, s), ringPt(0, s + 1))
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** Multi-faceted crystalline glacier shard wall chunk (Y in [-0.5, 0.5]) with razor cleavage planes. */
    fun buildIceGlacierShard(segments: Int = 7): MeshHandle {
        val v = mutableListOf<Float>()
        val step = (2.0 * PI / segments).toFloat()

        val botPts = Array(segments) { s ->
            val a = s * step
            val sx = if (s % 2 == 0) 0.74f else 0.58f
            val sz = if (s % 2 == 0) 0.46f else 0.36f
            floatArrayOf(cos(a) * sx, -0.50f, sin(a) * sz)
        }
        val lowMidPts = Array(segments) { s ->
            val a = s * step + 0.08f
            val sx = if (s % 2 == 0) 0.66f else 0.52f
            val sz = if (s % 2 == 0) 0.39f else 0.31f
            floatArrayOf(cos(a) * sx, -0.14f + 0.06f * sin(s * 2.1f), sin(a) * sz - 0.04f)
        }
        val highMidPts = Array(segments) { s ->
            val a = s * step + 0.18f
            val sx = if (s % 2 == 0) 0.52f else 0.42f
            val sz = if (s % 2 == 0) 0.30f else 0.23f
            floatArrayOf(cos(a) * sx, 0.18f + 0.10f * cos(s * 2.5f), sin(a) * sz - 0.10f)
        }
        val apex = floatArrayOf(0.08f, 0.50f, -0.18f)
        val base = floatArrayOf(0f, -0.50f, 0f)

        for (s in 0 until segments) {
            val n = (s + 1) % segments
            pushTriFlat(v, botPts[s], lowMidPts[n], botPts[n])
            pushTriFlat(v, botPts[s], lowMidPts[s], lowMidPts[n])
            pushTriFlat(v, lowMidPts[s], highMidPts[n], lowMidPts[n])
            pushTriFlat(v, lowMidPts[s], highMidPts[s], highMidPts[n])
            pushTriFlat(v, highMidPts[s], apex, highMidPts[n])
            pushTriFlat(v, base, botPts[s], botPts[n])
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** High-poly sweeping curved crescent wind-shear sheet for layered gale barriers. */
    fun buildWindRibbonWall(cols: Int = 28, rows: Int = 8): MeshHandle {
        val v = mutableListOf<Float>()
        for (i in 0 until cols) {
            val u0 = i.toFloat() / cols
            val u1 = (i + 1).toFloat() / cols
            val a0 = (u0 - 0.5f) * 2.55f
            val a1 = (u1 - 0.5f) * 2.55f
            for (j in 0 until rows) {
                val r0 = j.toFloat() / rows
                val r1 = (j + 1).toFloat() / rows
                val rad0 = 0.72f + 0.18f * sin(r0 * PI.toFloat())
                val rad1 = 0.72f + 0.18f * sin(r1 * PI.toFloat())
                val twist0 = r0 * 0.52f
                val twist1 = r1 * 0.52f
                val x00 = sin(a0 + twist0) * rad0; val z00 = cos(a0 + twist0) * 0.36f
                val x10 = sin(a1 + twist0) * rad0; val z10 = cos(a1 + twist0) * 0.36f
                val x01 = sin(a0 + twist1) * rad1; val z01 = cos(a0 + twist1) * 0.36f
                val x11 = sin(a1 + twist1) * rad1; val z11 = cos(a1 + twist1) * 0.36f
                val y0 = r0 - 0.5f
                val y1 = r1 - 0.5f
                val nx = sin((a0 + a1) * 0.5f) * 0.5f
                val nz = cos((a0 + a1) * 0.5f) * 0.85f
                pushVert(v, x00, y0, z00, nx, 0.1f, nz)
                pushVert(v, x10, y0, z10, nx, 0.1f, nz)
                pushVert(v, x11, y1, z11, nx, 0.1f, nz)
                pushVert(v, x00, y0, z00, nx, 0.1f, nz)
                pushVert(v, x11, y1, z11, nx, 0.1f, nz)
                pushVert(v, x01, y1, z01, nx, 0.1f, nz)

                pushVert(v, x10, y0, z10, -nx, 0.1f, -nz)
                pushVert(v, x00, y0, z00, -nx, 0.1f, -nz)
                pushVert(v, x01, y1, z01, -nx, 0.1f, -nz)
                pushVert(v, x10, y0, z10, -nx, 0.1f, -nz)
                pushVert(v, x01, y1, z01, -nx, 0.1f, -nz)
                pushVert(v, x11, y1, z11, -nx, 0.1f, -nz)
            }
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** Tapered rounded segment aligned along +Z from -0.5 to +0.5. */
    fun buildTaperedLimb(baseR: Float = 0.58f, tipR: Float = 0.42f, segments: Int = 20): MeshHandle {
        val v = mutableListOf<Float>()
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            pushVert(v, c0 * baseR, s0 * baseR, -0.5f, c0, s0, 0f)
            pushVert(v, c1 * baseR, s1 * baseR, -0.5f, c1, s1, 0f)
            pushVert(v, c1 * tipR, s1 * tipR, 0.5f, c1, s1, 0f)
            pushVert(v, c0 * baseR, s0 * baseR, -0.5f, c0, s0, 0f)
            pushVert(v, c1 * tipR, s1 * tipR, 0.5f, c1, s1, 0f)
            pushVert(v, c0 * tipR, s0 * tipR, 0.5f, c0, s0, 0f)
            pushVert(v, 0f, 0f, 0.5f, 0f, 0f, 1f)
            pushVert(v, c0 * tipR, s0 * tipR, 0.5f, 0f, 0f, 1f)
            pushVert(v, c1 * tipR, s1 * tipR, 0.5f, 0f, 0f, 1f)
            pushVert(v, 0f, 0f, -0.5f, 0f, 0f, -1f)
            pushVert(v, c1 * baseR, s1 * baseR, -0.5f, 0f, 0f, -1f)
            pushVert(v, c0 * baseR, s0 * baseR, -0.5f, 0f, 0f, -1f)
        }
        return uploadPosNormal(v.toFloatArray())
    }

    fun buildRing(innerR: Float = 0.86f, outerR: Float = 1.0f, height: Float = 0.08f, segments: Int = 56): MeshHandle {
        val v = mutableListOf<Float>()
        val hy = height * 0.5f
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            pushVert(v, c0 * innerR, hy, s0 * innerR, 0f, 1f, 0f)
            pushVert(v, c1 * outerR, hy, s1 * outerR, 0f, 1f, 0f)
            pushVert(v, c0 * outerR, hy, s0 * outerR, 0f, 1f, 0f)
            pushVert(v, c0 * innerR, hy, s0 * innerR, 0f, 1f, 0f)
            pushVert(v, c1 * innerR, hy, s1 * innerR, 0f, 1f, 0f)
            pushVert(v, c1 * outerR, hy, s1 * outerR, 0f, 1f, 0f)
            pushVert(v, c0 * innerR, -hy, s0 * innerR, 0f, -1f, 0f)
            pushVert(v, c0 * outerR, -hy, s0 * outerR, 0f, -1f, 0f)
            pushVert(v, c1 * outerR, -hy, s1 * outerR, 0f, -1f, 0f)
            pushVert(v, c0 * innerR, -hy, s0 * innerR, 0f, -1f, 0f)
            pushVert(v, c1 * outerR, -hy, s1 * outerR, 0f, -1f, 0f)
            pushVert(v, c1 * innerR, -hy, s1 * innerR, 0f, -1f, 0f)
            pushVert(v, c0 * outerR, -hy, s0 * outerR, c0, 0f, s0)
            pushVert(v, c1 * outerR, -hy, s1 * outerR, c1, 0f, s1)
            pushVert(v, c1 * outerR, hy, s1 * outerR, c1, 0f, s1)
            pushVert(v, c0 * outerR, -hy, s0 * outerR, c0, 0f, s0)
            pushVert(v, c1 * outerR, hy, s1 * outerR, c1, 0f, s1)
            pushVert(v, c0 * outerR, hy, s0 * outerR, c0, 0f, s0)
            pushVert(v, c1 * innerR, -hy, s1 * innerR, -c1, 0f, -s1)
            pushVert(v, c0 * innerR, -hy, s0 * innerR, -c0, 0f, -s0)
            pushVert(v, c0 * innerR, hy, s0 * innerR, -c0, 0f, -s0)
            pushVert(v, c1 * innerR, -hy, s1 * innerR, -c1, 0f, -s1)
            pushVert(v, c0 * innerR, hy, s0 * innerR, -c0, 0f, -s0)
            pushVert(v, c1 * innerR, hy, s1 * innerR, -c1, 0f, -s1)
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** Wedge ramp spanning x=[-0.5, 0.5], z=[-0.5 (low floor), +0.5 (high platform)], y=[0, 1]. */
    fun buildRamp(): MeshHandle {
        val v = mutableListOf<Float>()
        val hx = 0.5f
        val hz = 0.5f
        val ny = 0.7071f
        val nz = -0.7071f
        pushQuad(v, -hx, 0f, -hz, -hx, 1f, hz, hx, 1f, hz, hx, 0f, -hz, 0f, ny, nz)
        pushQuad(v, -hx, 0f, hz, hx, 0f, hz, hx, 1f, hz, -hx, 1f, hz, 0f, 0f, 1f)
        pushVert(v, hx, 0f, -hz, 1f, 0f, 0f)
        pushVert(v, hx, 1f, hz, 1f, 0f, 0f)
        pushVert(v, hx, 0f, hz, 1f, 0f, 0f)
        pushVert(v, -hx, 0f, hz, -1f, 0f, 0f)
        pushVert(v, -hx, 1f, hz, -1f, 0f, 0f)
        pushVert(v, -hx, 0f, -hz, -1f, 0f, 0f)
        pushQuad(v, -hx, 0f, -hz, hx, 0f, -hz, hx, 0f, hz, -hx, 0f, hz, 0f, -1f, 0f)
        return uploadPosNormal(v.toFloatArray())
    }

    /**
     * High-poly organic muscular capsule bone anchored at its base joint (z = 0)
     * extending forward along -Z to (z = -1) with smooth hemispherical caps and anatomical muscle contour.
     */
    fun buildCapsuleBone(baseR: Float = 0.56f, tipR: Float = 0.44f, rings: Int = 16, slices: Int = 24): MeshHandle {
        val v = mutableListOf<Float>()
        val stations = ArrayList<Triple<Float, Float, Float>>() // z, radius, nzBias
        for (i in 0..4) {
            val a = (PI * 0.5 * (1.0 - i / 4.0)).toFloat()
            stations.add(Triple(sin(a) * baseR * 0.40f, cos(a) * baseR, sin(a)))
        }
        for (i in 1 until rings) {
            val t = i.toFloat() / rings
            val z = -t
            // Subtle muscular brachioradialis/bicep swell near proximal third
            val swell = sin(t * PI.toFloat()) * 0.065f + sin(t * PI.toFloat() * 2f).coerceAtLeast(0f) * 0.025f
            val r = baseR + (tipR - baseR) * t + swell
            stations.add(Triple(z, r, 0f))
        }
        for (i in 0..4) {
            val a = (PI * 0.5 * (i / 4.0)).toFloat()
            stations.add(Triple(-1f - sin(a) * tipR * 0.42f, cos(a) * tipR, -sin(a)))
        }

        val step = (2.0 * PI / slices).toFloat()
        for (s in 0 until stations.size - 1) {
            val (z0, r0, nz0) = stations[s]
            val (z1, r1, nz1) = stations[s + 1]
            val radialScale0 = sqrt((1f - nz0 * nz0).coerceAtLeast(0.01f))
            val radialScale1 = sqrt((1f - nz1 * nz1).coerceAtLeast(0.01f))
            for (j in 0 until slices) {
                val a0 = j * step
                val a1 = (j + 1) * step
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val p0x = c0 * r0; val p0y = s0 * r0
                val p1x = c1 * r0; val p1y = s1 * r0
                val p2x = c1 * r1; val p2y = s1 * r1
                val p3x = c0 * r1; val p3y = s0 * r1

                val n0x = c0 * radialScale0; val n0y = s0 * radialScale0
                val n1x = c1 * radialScale0; val n1y = s1 * radialScale0
                val n2x = c1 * radialScale1; val n2y = s1 * radialScale1
                val n3x = c0 * radialScale1; val n3y = s0 * radialScale1

                pushVert(v, p0x, p0y, z0, n0x, n0y, nz0)
                pushVert(v, p2x, p2y, z1, n2x, n2y, nz1)
                pushVert(v, p1x, p1y, z0, n1x, n1y, nz0)
                pushVert(v, p0x, p0y, z0, n0x, n0y, nz0)
                pushVert(v, p3x, p3y, z1, n3x, n3y, nz1)
                pushVert(v, p2x, p2y, z1, n2x, n2y, nz1)
            }
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** High-poly sculpted anatomical palm anchored at wrist pivot (z = 0) extending to knuckle ridge (z = -1). */
    fun buildSculptedPalm(zSteps: Int = 14, slices: Int = 28): MeshHandle {
        val v = mutableListOf<Float>()
        val stations = ArrayList<FloatArray>() // z, rx, ry, archY, nzBias
        for (i in 0..zSteps) {
            val t = i.toFloat() / zSteps
            val z = -t
            val endCap = when (i) {
                0 -> 0.44f
                1 -> 0.86f
                zSteps - 1 -> 0.92f
                zSteps -> 0.56f
                else -> 1.0f
            }
            val rx = (0.34f + 0.26f * sin(t * PI.toFloat() * 0.72f)) * endCap
            val ry = (0.20f - 0.042f * t + 0.045f * sin(t * PI.toFloat())) * endCap
            val archY = 0.028f * sin(t * PI.toFloat())
            val nzBias = when (i) {
                0 -> 0.88f
                zSteps -> -0.85f
                else -> 0f
            }
            stations.add(floatArrayOf(z, rx, ry, archY, nzBias))
        }

        val step = (2.0 * PI / slices).toFloat()
        for (s in 0 until stations.size - 1) {
            val a = stations[s]
            val b = stations[s + 1]
            val rs0 = sqrt((1f - a[4] * a[4]).coerceAtLeast(0.05f))
            val rs1 = sqrt((1f - b[4] * b[4]).coerceAtLeast(0.05f))
            val t0 = -a[0]
            val t1 = -b[0]
            for (j in 0 until slices) {
                val th0 = j * step
                val th1 = (j + 1) * step
                val c0 = cos(th0); val s0 = sin(th0)
                val c1 = cos(th1); val s1 = sin(th1)

                // Subtle dorsal tendon ridges & palm hollow curve
                val arch0 = if (s0 > 0f) (1f - abs(c0)) * 0.032f + sin(c0 * 12f) * 0.004f * t0 else -0.014f * (1f - abs(c0)) * sin(t0 * PI.toFloat())
                val arch1 = if (s1 > 0f) (1f - abs(c1)) * 0.032f + sin(c1 * 12f) * 0.004f * t1 else -0.014f * (1f - abs(c1)) * sin(t1 * PI.toFloat())

                pushVert(v, c0 * a[1], s0 * a[2] + a[3] + arch0, a[0], c0 * rs0, s0 * rs0, a[4])
                pushVert(v, c1 * b[1], s1 * b[2] + b[3] + arch1, b[0], c1 * rs1, s1 * rs1, b[4])
                pushVert(v, c1 * a[1], s1 * a[2] + a[3] + arch1, a[0], c1 * rs0, s1 * rs0, a[4])

                pushVert(v, c0 * a[1], s0 * a[2] + a[3] + arch0, a[0], c0 * rs0, s0 * rs0, a[4])
                pushVert(v, c0 * b[1], s0 * b[2] + b[3] + arch0, b[0], c0 * rs1, s0 * rs1, b[4])
                pushVert(v, c1 * b[1], s1 * b[2] + b[3] + arch1, b[0], c1 * rs1, s1 * rs1, b[4])
            }
        }
        return uploadPosNormal(v.toFloatArray())
    }

    fun buildSphere(stacks: Int = 20, slices: Int = 28): MeshHandle {
        val v = mutableListOf<Float>()
        for (i in 0 until stacks) {
            val phi0 = (PI * i / stacks).toFloat()
            val phi1 = (PI * (i + 1) / stacks).toFloat()
            val y0 = cos(phi0); val r0 = sin(phi0)
            val y1 = cos(phi1); val r1 = sin(phi1)
            for (j in 0 until slices) {
                val th0 = (2.0 * PI * j / slices).toFloat()
                val th1 = (2.0 * PI * (j + 1) / slices).toFloat()
                val ax = r0 * cos(th0); val az = r0 * sin(th0)
                val bx = r0 * cos(th1); val bz = r0 * sin(th1)
                val cx = r1 * cos(th1); val cz = r1 * sin(th1)
                val dx = r1 * cos(th0); val dz = r1 * sin(th0)
                pushVert(v, ax, y0, az, ax, y0, az)
                pushVert(v, bx, y0, bz, bx, y0, bz)
                pushVert(v, cx, y1, cz, cx, y1, cz)
                pushVert(v, ax, y0, az, ax, y0, az)
                pushVert(v, cx, y1, cz, cx, y1, cz)
                pushVert(v, dx, y1, dz, dx, y1, dz)
            }
        }
        return uploadPosNormal(v.toFloatArray())
    }

    fun buildSkyDome(stacks: Int = 18, slices: Int = 32): MeshHandle {
        val v = mutableListOf<Float>()
        val radius = 78f
        for (i in 0 until stacks) {
            val phi0 = (PI * i / stacks).toFloat()
            val phi1 = (PI * (i + 1) / stacks).toFloat()
            val y0 = cos(phi0); val r0 = sin(phi0)
            val y1 = cos(phi1); val r1 = sin(phi1)
            for (j in 0 until slices) {
                val th0 = (2.0 * PI * j / slices).toFloat()
                val th1 = (2.0 * PI * (j + 1) / slices).toFloat()
                val ax = r0 * cos(th0) * radius; val ay = y0 * radius; val az = r0 * sin(th0) * radius
                val bx = r0 * cos(th1) * radius; val by = y0 * radius; val bz = r0 * sin(th1) * radius
                val cx = r1 * cos(th1) * radius; val cy = y1 * radius; val cz = r1 * sin(th1) * radius
                val dx = r1 * cos(th0) * radius; val dy = y1 * radius; val dz = r1 * sin(th0) * radius
                v.add(ax); v.add(ay); v.add(az)
                v.add(cx); v.add(cy); v.add(cz)
                v.add(bx); v.add(by); v.add(bz)
                v.add(ax); v.add(ay); v.add(az)
                v.add(dx); v.add(dy); v.add(dz)
                v.add(cx); v.add(cy); v.add(cz)
            }
        }
        val data = v.toFloatArray()
        val bb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer().apply { put(data); position(0) }
        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        GLES30.glBindVertexArray(vaos[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, fb, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 3 * 4, 0)
        GLES30.glBindVertexArray(0)
        return MeshHandle(vaos[0], vbos[0], data.size / 3)
    }
}
