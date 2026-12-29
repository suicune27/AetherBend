package com.example.game

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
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

    fun buildCylinder(segments: Int = 36): MeshHandle {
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

    /** Tapered cone/spire (y from -0.5 base to +0.5 tip) for flame tongues, ice spikes, rock shards, and repulsor jets. */
    fun buildCone(segments: Int = 12): MeshHandle {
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
            // Side face
            pushVert(v, c0, -0.5f, s0, c0 * slopeInv, ny, s0 * slopeInv)
            pushVert(v, c1, -0.5f, s1, c1 * slopeInv, ny, s1 * slopeInv)
            pushVert(v, 0f, 0.5f, 0f, cm * slopeInv, ny, sm * slopeInv)
            // Base cap
            pushVert(v, 0f, -0.5f, 0f, 0f, -1f, 0f)
            pushVert(v, c1, -0.5f, s1, 0f, -1f, 0f)
            pushVert(v, c0, -0.5f, s0, 0f, -1f, 0f)
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** Tapered hexagonal crystal/rock prism for jagged earth boulders and faceted ice shields. */
    fun buildCrystalSpire(segments: Int = 6): MeshHandle {
        val v = mutableListOf<Float>()
        val step = (2.0 * PI / segments).toFloat()
        val midY = 0.14f
        val midR = 0.72f
        val baseR = 0.92f
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val nmX = (c0 + c1) * 0.5f
            val nmZ = (s0 + s1) * 0.5f
            // Lower tapered slab
            pushVert(v, c0 * baseR, -0.5f, s0 * baseR, c0, 0.12f, s0)
            pushVert(v, c1 * baseR, -0.5f, s1 * baseR, c1, 0.12f, s1)
            pushVert(v, c1 * midR, midY, s1 * midR, c1, 0.18f, s1)
            pushVert(v, c0 * baseR, -0.5f, s0 * baseR, c0, 0.12f, s0)
            pushVert(v, c1 * midR, midY, s1 * midR, c1, 0.18f, s1)
            pushVert(v, c0 * midR, midY, s0 * midR, c0, 0.18f, s0)
            // Faceted upper point
            pushVert(v, c0 * midR, midY, s0 * midR, nmX, 0.55f, nmZ)
            pushVert(v, c1 * midR, midY, s1 * midR, nmX, 0.55f, nmZ)
            pushVert(v, 0f, 0.5f, 0f, nmX, 0.65f, nmZ)
            // Base
            pushVert(v, 0f, -0.5f, 0f, 0f, -1f, 0f)
            pushVert(v, c1 * baseR, -0.5f, s1 * baseR, 0f, -1f, 0f)
            pushVert(v, c0 * baseR, -0.5f, s0 * baseR, 0f, -1f, 0f)
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** Curved flame / wave ribbon fin (flat crescent vertical sheet) for flame curtains & water wave crests. */
    fun buildWaveArc(segments: Int = 10): MeshHandle {
        val v = mutableListOf<Float>()
        for (i in 0 until segments) {
            val t0 = i.toFloat() / segments
            val t1 = (i + 1).toFloat() / segments
            val a0 = (t0 - 0.5f) * 2.2f
            val a1 = (t1 - 0.5f) * 2.2f
            val r0 = 0.85f
            val x0 = sin(a0) * r0; val z0 = cos(a0) * 0.25f
            val x1 = sin(a1) * r0; val z1 = cos(a1) * 0.25f
            val h0 = 0.55f + (1f - kotlin.math.abs(t0 - 0.5f) * 2f) * 0.45f
            val h1 = 0.55f + (1f - kotlin.math.abs(t1 - 0.5f) * 2f) * 0.45f
            val nx = 0f; val ny = 0.25f; val nz = 0.96f
            // Front
            pushVert(v, x0, -0.5f, z0, nx, ny, nz)
            pushVert(v, x1, -0.5f, z1, nx, ny, nz)
            pushVert(v, x1, h1 - 0.5f, z1 - 0.14f, nx, ny, nz)
            pushVert(v, x0, -0.5f, z0, nx, ny, nz)
            pushVert(v, x1, h1 - 0.5f, z1 - 0.14f, nx, ny, nz)
            pushVert(v, x0, h0 - 0.5f, z0 - 0.14f, nx, ny, nz)
            // Back
            pushVert(v, x1, -0.5f, z1, -nx, ny, -nz)
            pushVert(v, x0, -0.5f, z0, -nx, ny, -nz)
            pushVert(v, x0, h0 - 0.5f, z0 - 0.14f, -nx, ny, -nz)
            pushVert(v, x1, -0.5f, z1, -nx, ny, -nz)
            pushVert(v, x0, h0 - 0.5f, z0 - 0.14f, -nx, ny, -nz)
            pushVert(v, x1, h1 - 0.5f, z1 - 0.14f, -nx, ny, -nz)
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /** Tapered rounded segment (forearm/bracer/finger) aligned along +Z from -0.5 to +0.5. */
    fun buildTaperedLimb(baseR: Float = 0.58f, tipR: Float = 0.42f, segments: Int = 12): MeshHandle {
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
            // Front tip cap
            pushVert(v, 0f, 0f, 0.5f, 0f, 0f, 1f)
            pushVert(v, c0 * tipR, s0 * tipR, 0.5f, 0f, 0f, 1f)
            pushVert(v, c1 * tipR, s1 * tipR, 0.5f, 0f, 0f, 1f)
            // Back cap
            pushVert(v, 0f, 0f, -0.5f, 0f, 0f, -1f)
            pushVert(v, c1 * baseR, s1 * baseR, -0.5f, 0f, 0f, -1f)
            pushVert(v, c0 * baseR, s0 * baseR, -0.5f, 0f, 0f, -1f)
        }
        return uploadPosNormal(v.toFloatArray())
    }

    fun buildRing(innerR: Float = 0.86f, outerR: Float = 1.0f, height: Float = 0.08f, segments: Int = 40): MeshHandle {
        val v = mutableListOf<Float>()
        val hy = height * 0.5f
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            // Top cap (+Y)
            pushVert(v, c0 * innerR, hy, s0 * innerR, 0f, 1f, 0f)
            pushVert(v, c1 * outerR, hy, s1 * outerR, 0f, 1f, 0f)
            pushVert(v, c0 * outerR, hy, s0 * outerR, 0f, 1f, 0f)
            pushVert(v, c0 * innerR, hy, s0 * innerR, 0f, 1f, 0f)
            pushVert(v, c1 * innerR, hy, s1 * innerR, 0f, 1f, 0f)
            pushVert(v, c1 * outerR, hy, s1 * outerR, 0f, 1f, 0f)
            // Bottom cap (-Y)
            pushVert(v, c0 * innerR, -hy, s0 * innerR, 0f, -1f, 0f)
            pushVert(v, c0 * outerR, -hy, s0 * outerR, 0f, -1f, 0f)
            pushVert(v, c1 * outerR, -hy, s1 * outerR, 0f, -1f, 0f)
            pushVert(v, c0 * innerR, -hy, s0 * innerR, 0f, -1f, 0f)
            pushVert(v, c1 * outerR, -hy, s1 * outerR, 0f, -1f, 0f)
            pushVert(v, c1 * innerR, -hy, s1 * innerR, 0f, -1f, 0f)
            // Outer wall
            pushVert(v, c0 * outerR, -hy, s0 * outerR, c0, 0f, s0)
            pushVert(v, c1 * outerR, -hy, s1 * outerR, c1, 0f, s1)
            pushVert(v, c1 * outerR, hy, s1 * outerR, c1, 0f, s1)
            pushVert(v, c0 * outerR, -hy, s0 * outerR, c0, 0f, s0)
            pushVert(v, c1 * outerR, hy, s1 * outerR, c1, 0f, s1)
            pushVert(v, c0 * outerR, hy, s0 * outerR, c0, 0f, s0)
            // Inner wall
            pushVert(v, c1 * innerR, -hy, s1 * innerR, -c1, 0f, -s1)
            pushVert(v, c0 * innerR, -hy, s0 * innerR, -c0, 0f, -s0)
            pushVert(v, c0 * innerR, hy, s0 * innerR, -c0, 0f, -s0)
            pushVert(v, c1 * innerR, -hy, s1 * innerR, -c1, 0f, -s1)
            pushVert(v, c0 * innerR, hy, s0 * innerR, -c0, 0f, -s0)
            pushVert(v, c1 * innerR, hy, s1 * innerR, -c1, 0f, -s1)
        }
        return uploadPosNormal(v.toFloatArray())
    }

    /**
     * Wedge ramp spanning x=[-0.5, 0.5], z=[-0.5 (low floor), +0.5 (high platform)], y=[0, 1].
     * Strictly outward CCW triangle winding so the sloped deck is always visible and solid.
     */
    fun buildRamp(): MeshHandle {
        val v = mutableListOf<Float>()
        val hx = 0.5f
        val hz = 0.5f
        val ny = 0.7071f
        val nz = -0.7071f
        // Top sloped walking deck (normal points +Y, -Z)
        pushQuad(v, -hx, 0f, -hz, -hx, 1f, hz, hx, 1f, hz, hx, 0f, -hz, 0f, ny, nz)
        // Back vertical wall abutting the central platform (normal +Z)
        pushQuad(v, -hx, 0f, hz, hx, 0f, hz, hx, 1f, hz, -hx, 1f, hz, 0f, 0f, 1f)
        // Right side triangle (normal +X): CCW when viewed from +X
        pushVert(v, hx, 0f, -hz, 1f, 0f, 0f)
        pushVert(v, hx, 1f, hz, 1f, 0f, 0f)
        pushVert(v, hx, 0f, hz, 1f, 0f, 0f)
        // Left side triangle (normal -X): CCW when viewed from -X
        pushVert(v, -hx, 0f, hz, -1f, 0f, 0f)
        pushVert(v, -hx, 1f, hz, -1f, 0f, 0f)
        pushVert(v, -hx, 0f, -hz, -1f, 0f, 0f)
        // Bottom cap (normal -Y)
        pushQuad(v, -hx, 0f, -hz, hx, 0f, -hz, hx, 0f, hz, -hx, 0f, hz, 0f, -1f, 0f)
        return uploadPosNormal(v.toFloatArray())
    }

    /**
     * Smooth organic tapered capsule bone anchored strictly at its base joint (z = 0)
     * and extending forward along -Z to (z = -1), with hemispherical caps at both joints.
     * Eliminates gaps, twigs, and off-pivot rotation in hierarchical finger/arm rigs!
     */
    fun buildCapsuleBone(baseR: Float = 0.56f, tipR: Float = 0.44f, rings: Int = 10, slices: Int = 14): MeshHandle {
        val v = mutableListOf<Float>()
        val stations = ArrayList<Triple<Float, Float, Float>>() // z, radius, nzBias
        // Base hemisphere (z > 0 -> 0)
        for (i in 0..2) {
            val a = (PI * 0.5 * (1.0 - i / 2.0)).toFloat()
            stations.add(Triple(sin(a) * baseR * 0.38f, cos(a) * baseR, sin(a)))
        }
        // Tapered muscular shaft (z from -0.05 to -0.95) with subtle mid-swell
        for (i in 1 until rings) {
            val t = i.toFloat() / rings
            val z = -t
            val swell = sin(t * PI.toFloat()) * 0.06f
            val r = baseR + (tipR - baseR) * t + swell
            stations.add(Triple(z, r, 0f))
        }
        // Distal hemisphere tip (z = -1 -> beyond)
        for (i in 0..2) {
            val a = (PI * 0.5 * (i / 2.0)).toFloat()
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

                // Outward CCW winding when advancing along -Z (z1 < z0)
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

    /**
     * Sculpted anatomical palm anchored at wrist pivot (z = 0) extending to knuckle ridge (z = -1).
     * Narrower & thicker at the wrist, broader & subtly arched across the knuckles with soft organic curvature.
     */
    fun buildSculptedPalm(zSteps: Int = 8, slices: Int = 18): MeshHandle {
        val v = mutableListOf<Float>()
        val stations = ArrayList<FloatArray>() // z, rx, ry, archY, nzBias
        for (i in 0..zSteps) {
            val t = i.toFloat() / zSteps // 0 = wrist, 1 = knuckles
            val z = -t
            // Smooth organic width flare from wrist (0.34) to knuckle arch (0.58)
            val endCap = when (i) {
                0 -> 0.45f
                zSteps -> 0.62f
                else -> 1.0f
            }
            val rx = (0.34f + 0.25f * sin(t * PI.toFloat() * 0.72f)) * endCap
            val ry = (0.20f - 0.04f * t + 0.04f * sin(t * PI.toFloat())) * endCap
            val archY = 0.025f * sin(t * PI.toFloat())
            val nzBias = when (i) {
                0 -> 0.85f
                zSteps -> -0.82f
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
            for (j in 0 until slices) {
                val th0 = j * step
                val th1 = (j + 1) * step
                val c0 = cos(th0); val s0 = sin(th0)
                val c1 = cos(th1); val s1 = sin(th1)

                // Slight transverse dorsal arch across the back of the hand
                val arch0 = if (s0 > 0f) (1f - kotlin.math.abs(c0)) * 0.03f else 0f
                val arch1 = if (s1 > 0f) (1f - kotlin.math.abs(c1)) * 0.03f else 0f

                // Outward CCW winding when advancing along -Z (b[0] < a[0])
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

    fun buildSphere(stacks: Int = 10, slices: Int = 14): MeshHandle {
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

    fun buildSkyDome(stacks: Int = 10, slices: Int = 18): MeshHandle {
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
