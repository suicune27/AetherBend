package com.example.game

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

data class PillarSpec(
    val x: Float,
    val z: Float,
    val radius: Float,
    val height: Float,
    val element: ElementType,
)

object ArenaGeometry {
    const val ARENA_RADIUS = 17.0f
    const val PLAYER_RADIUS = 0.62f
    const val PLATFORM_RADIUS = 4.6f
    const val PLATFORM_HEIGHT = 1.6f
    const val RAMP_HALF_WIDTH = 1.55f
    const val RAMP_START_R = 4.35f
    const val RAMP_END_R = 8.4f

    val pillars = arrayOf(
        PillarSpec(x = -8.9f, z = -8.9f, radius = 1.25f, height = 8.6f, element = ElementType.FIRE),
        PillarSpec(x = 8.9f, z = -8.9f, radius = 1.25f, height = 8.6f, element = ElementType.WATER),
        PillarSpec(x = -8.9f, z = 8.9f, radius = 1.25f, height = 8.6f, element = ElementType.EARTH),
        PillarSpec(x = 8.9f, z = 8.9f, radius = 1.25f, height = 8.6f, element = ElementType.AIR),
    )

    /** Continuous ground height including elevated central platform and 4 cardinal stone ramps. */
    fun getArenaHeight(x: Float, z: Float): Float {
        val r = hypot(x, z)
        if (r <= PLATFORM_RADIUS) return PLATFORM_HEIGHT

        val ax = abs(x)
        val az = abs(z)
        // North / South ramps along Z axis
        if (ax <= RAMP_HALF_WIDTH && az in RAMP_START_R..RAMP_END_R) {
            val t = ((RAMP_END_R - az) / (RAMP_END_R - RAMP_START_R)).coerceIn(0f, 1f)
            return PLATFORM_HEIGHT * t
        }
        // East / West ramps along X axis
        if (az <= RAMP_HALF_WIDTH && ax in RAMP_START_R..RAMP_END_R) {
            val t = ((RAMP_END_R - ax) / (RAMP_END_R - RAMP_START_R)).coerceIn(0f, 1f)
            return PLATFORM_HEIGHT * t
        }
        return 0f
    }

    /** Returns true if a point is blocked by static pillars or outer ring boundary. */
    fun isStaticBlocked(x: Float, z: Float, margin: Float = PLAYER_RADIUS): Boolean {
        if (hypot(x, z) > ARENA_RADIUS - margin) return true
        for (i in pillars.indices) {
            val p = pillars[i]
            if (hypot(x - p.x, z - p.z) < p.radius + margin) return true
        }
        return false
    }

    /** Clamps actor position inside arena and pushes smoothly out of stone pillars. */
    fun resolveStaticCollision(outPos: FloatArray, radius: Float = PLAYER_RADIUS) {
        var x = outPos[0]
        var z = outPos[2]

        val dist = hypot(x, z)
        val maxR = ARENA_RADIUS - radius
        if (dist > maxR && dist > 0.0001f) {
            val s = maxR / dist
            x *= s
            z *= s
        }

        for (i in pillars.indices) {
            val p = pillars[i]
            val dx = x - p.x
            val dz = z - p.z
            val d = sqrt(dx * dx + dz * dz)
            val minD = p.radius + radius
            if (d < minD) {
                if (d > 0.0001f) {
                    val inv = minD / d
                    x = p.x + dx * inv
                    z = p.z + dz * inv
                } else {
                    x = p.x + minD
                }
            }
        }

        // Prevent abruptly clipping through the vertical side wall of the elevated center platform
        // unless on a ramp.
        val currentY = outPos[1]
        val targetH = getArenaHeight(x, z)
        if (targetH - currentY > 0.72f) {
            val r = hypot(x, z)
            if (r > 0.001f) {
                val pushR = PLATFORM_RADIUS + radius * 0.65f
                if (r < pushR) {
                    val s = pushR / r
                    x *= s
                    z *= s
                }
            }
        }

        outPos[0] = x
        outPos[2] = z
        outPos[1] = getArenaHeight(x, z)
    }

    fun hitsPillar(x: Float, y: Float, z: Float, projRadius: Float): Boolean {
        for (i in pillars.indices) {
            val p = pillars[i]
            if (y <= p.height && hypot(x - p.x, z - p.z) <= p.radius + projRadius) {
                return true
            }
        }
        return false
    }
}
