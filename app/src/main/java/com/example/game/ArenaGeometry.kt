package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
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

    // Frost Peak twin glacier ridge dimensions
    const val FROST_RIDGE_MIN_X = 5.4f
    const val FROST_RIDGE_MAX_X = 11.4f
    const val FROST_RIDGE_HALF_Z = 4.2f
    const val FROST_RAMP_END_Z = 7.6f
    const val FROST_RIDGE_HEIGHT = 1.45f

    // Magma Forge central hexagonal anvil dimensions
    const val FORGE_ANVIL_RADIUS = 5.8f
    const val FORGE_SKIRT_END_R = 8.6f
    const val FORGE_ANVIL_HEIGHT = 1.25f

    @Volatile
    var activeTheme: ArenaTheme = ArenaTheme.SKY_TEMPLE

    private val skyTemplePillars = arrayOf(
        PillarSpec(x = -8.9f, z = -8.9f, radius = 1.25f, height = 8.6f, element = ElementType.FIRE),
        PillarSpec(x = 8.9f, z = -8.9f, radius = 1.25f, height = 8.6f, element = ElementType.WATER),
        PillarSpec(x = -8.9f, z = 8.9f, radius = 1.25f, height = 8.6f, element = ElementType.EARTH),
        PillarSpec(x = 8.9f, z = 8.9f, radius = 1.25f, height = 8.6f, element = ElementType.AIR),
    )

    private val frostPeakPillars = arrayOf(
        PillarSpec(x = -4.6f, z = -6.4f, radius = 1.15f, height = 8.8f, element = ElementType.WATER),
        PillarSpec(x = 4.6f, z = 6.4f, radius = 1.15f, height = 8.8f, element = ElementType.AIR),
        PillarSpec(x = -11.4f, z = 6.6f, radius = 1.25f, height = 9.4f, element = ElementType.WATER),
        PillarSpec(x = 11.4f, z = -6.6f, radius = 1.25f, height = 9.4f, element = ElementType.AIR),
    )

    private val magmaForgePillars: Array<PillarSpec> = Array(6) { idx ->
        val angleRad = (idx * 60.0 + 30.0) * PI / 180.0
        val r = 11.8f
        val el = if (idx % 2 == 0) ElementType.FIRE else ElementType.EARTH
        PillarSpec(
            x = (cos(angleRad) * r).toFloat(),
            z = (sin(angleRad) * r).toFloat(),
            radius = 1.15f,
            height = 9.2f,
            element = el,
        )
    }

    val pillars: Array<PillarSpec>
        get() = pillarsFor(activeTheme)

    fun pillarsFor(theme: ArenaTheme = activeTheme): Array<PillarSpec> = when (theme) {
        ArenaTheme.SKY_TEMPLE -> skyTemplePillars
        ArenaTheme.FROST_PEAK -> frostPeakPillars
        ArenaTheme.MAGMA_FORGE -> magmaForgePillars
    }

    /** Continuous ground height parameterized per 3D arena layout. */
    fun getArenaHeight(x: Float, z: Float, theme: ArenaTheme = activeTheme): Float = when (theme) {
        ArenaTheme.SKY_TEMPLE -> {
            val r = hypot(x, z)
            if (r <= PLATFORM_RADIUS) {
                PLATFORM_HEIGHT
            } else {
                val ax = abs(x)
                val az = abs(z)
                when {
                    ax <= RAMP_HALF_WIDTH && az in RAMP_START_R..RAMP_END_R -> {
                        val t = ((RAMP_END_R - az) / (RAMP_END_R - RAMP_START_R)).coerceIn(0f, 1f)
                        PLATFORM_HEIGHT * t
                    }
                    az <= RAMP_HALF_WIDTH && ax in RAMP_START_R..RAMP_END_R -> {
                        val t = ((RAMP_END_R - ax) / (RAMP_END_R - RAMP_START_R)).coerceIn(0f, 1f)
                        PLATFORM_HEIGHT * t
                    }
                    else -> 0f
                }
            }
        }

        ArenaTheme.FROST_PEAK -> {
            val ax = abs(x)
            val az = abs(z)
            if (ax in FROST_RIDGE_MIN_X..FROST_RIDGE_MAX_X) {
                when {
                    az <= FROST_RIDGE_HALF_Z -> FROST_RIDGE_HEIGHT
                    az <= FROST_RAMP_END_Z -> {
                        val t = ((FROST_RAMP_END_Z - az) / (FROST_RAMP_END_Z - FROST_RIDGE_HALF_Z)).coerceIn(0f, 1f)
                        FROST_RIDGE_HEIGHT * t
                    }
                    else -> 0f
                }
            } else {
                0f
            }
        }

        ArenaTheme.MAGMA_FORGE -> {
            val r = hypot(x, z)
            when {
                r <= FORGE_ANVIL_RADIUS -> FORGE_ANVIL_HEIGHT
                r <= FORGE_SKIRT_END_R -> {
                    val t = ((FORGE_SKIRT_END_R - r) / (FORGE_SKIRT_END_R - FORGE_ANVIL_RADIUS)).coerceIn(0f, 1f)
                    FORGE_ANVIL_HEIGHT * t
                }
                else -> 0f
            }
        }
    }

    /** Returns true if a point is blocked by static pillars or outer ring boundary. */
    fun isStaticBlocked(
        x: Float,
        z: Float,
        margin: Float = PLAYER_RADIUS,
        theme: ArenaTheme = activeTheme,
    ): Boolean {
        if (hypot(x, z) > ARENA_RADIUS - margin) return true
        val activePillars = pillarsFor(theme)
        for (i in activePillars.indices) {
            val p = activePillars[i]
            if (hypot(x - p.x, z - p.z) < p.radius + margin) return true
        }
        return false
    }

    /** Clamps actor position inside arena and pushes smoothly out of stone/crystal/basalt pillars. */
    fun resolveStaticCollision(
        outPos: FloatArray,
        radius: Float = PLAYER_RADIUS,
        theme: ArenaTheme = activeTheme,
    ) {
        var x = outPos[0]
        var z = outPos[2]

        val dist = hypot(x, z)
        val maxR = ARENA_RADIUS - radius
        if (dist > maxR && dist > 0.0001f) {
            val s = maxR / dist
            x *= s
            z *= s
        }

        val activePillars = pillarsFor(theme)
        for (i in activePillars.indices) {
            val p = activePillars[i]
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

        // Prevent abruptly clipping through vertical platform walls unless ascending ramps
        val currentY = outPos[1]
        val targetH = getArenaHeight(x, z, theme)
        if (targetH - currentY > 0.72f) {
            when (theme) {
                ArenaTheme.SKY_TEMPLE -> {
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
                ArenaTheme.FROST_PEAK -> {
                    val signX = if (x >= 0f) 1f else -1f
                    val ax = abs(x)
                    if (ax in FROST_RIDGE_MIN_X..FROST_RIDGE_MAX_X && abs(z) <= FROST_RIDGE_HALF_Z) {
                        val mid = (FROST_RIDGE_MIN_X + FROST_RIDGE_MAX_X) * 0.5f
                        x = if (ax < mid) {
                            signX * (FROST_RIDGE_MIN_X - radius * 0.55f)
                        } else {
                            signX * (FROST_RIDGE_MAX_X + radius * 0.55f)
                        }
                    }
                }
                ArenaTheme.MAGMA_FORGE -> {
                    // Radial bevel ramp around entire anvil allows smooth ascent from all directions
                }
            }
        }

        outPos[0] = x
        outPos[2] = z
        outPos[1] = getArenaHeight(x, z, theme)
    }

    fun hitsPillar(
        x: Float,
        y: Float,
        z: Float,
        projRadius: Float,
        theme: ArenaTheme = activeTheme,
    ): Boolean {
        val activePillars = pillarsFor(theme)
        for (i in activePillars.indices) {
            val p = activePillars[i]
            if (y <= p.height && hypot(x - p.x, z - p.z) <= p.radius + projRadius) {
                return true
            }
        }
        return false
    }
}
