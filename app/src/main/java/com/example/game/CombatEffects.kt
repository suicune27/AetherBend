package com.example.game

import androidx.compose.ui.graphics.Color

enum class PropKind {
    LANTERN,
    BRAZIER,
    URN,
}

class DestructiblePropSlot(
    val kind: PropKind,
    val x: Float,
    val z: Float,
    val yawDeg: Float,
    val radius: Float,
    val height: Float,
    val maxHp: Float,
    val index: Int,
) {
    val y: Float = ArenaGeometry.getArenaHeight(x, z)
    var hp: Float = maxHp
    var destroyed: Boolean = false
    var hitFlash: Float = 0f
    var shake: Float = 0f
}

class GroundDecalSlot {
    var active: Boolean = false
    var element: ElementType = ElementType.FIRE
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var radius: Float = 1.6f
    var yawDeg: Float = 0f
    var life: Float = 0f
    var maxLife: Float = 14f
    var isBig: Boolean = false
}

class UltimateSlot {
    var active: Boolean = false
    var fromPlayer: Boolean = true
    var element: ElementType = ElementType.FIRE
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var dirX: Float = 0f
    var dirY: Float = 0f
    var dirZ: Float = -1f
    var targetX: Float = 0f
    var targetZ: Float = 0f
    var startY: Float = 12f
    var speed: Float = 18f
    var life: Float = 0f
    var maxLife: Float = 2.1f
    var tickTimer: Float = 0f
    var hitCount: Int = 0
    var impacted: Boolean = false
    var decalTimer: Float = 0f

    // Ring-buffer spine trail for multi-segment Fire Dragon & Water Dragon bodies
    val spineX = FloatArray(SPINE_LEN)
    val spineY = FloatArray(SPINE_LEN)
    val spineZ = FloatArray(SPINE_LEN)
    var spineHead: Int = 0
    var spineCount: Int = 0
    var spineTimer: Float = 0f

    companion object {
        const val SPINE_LEN = 18
    }
}

class DamagePopSlot {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var vy: Float = 1.8f
    var text: String = ""
    var r: Float = 1f
    var g: Float = 1f
    var b: Float = 1f
    var isBig: Boolean = false
    var life: Float = 0f
    var maxLife: Float = 0.85f
}

data class ScreenDamagePop(
    val xFrac: Float,
    val yFrac: Float,
    val text: String,
    val color: Color,
    val alpha: Float,
    val scale: Float,
    val isBig: Boolean,
)

enum class ElementUltimateMeta(
    val kanji: String,
    val title: String,
    val subtitle: String,
) {
    FIRE("炎龍", "FLAME DRAGON", "HINOKAMI DRAGON HALO"),
    EARTH("隕石", "METEOR CRUSH", "STONE MONOLITH FALL"),
    WATER("水龍", "WATER DRAGON", "CONSTANT FLUX TORRENT"),
    AIR("烈風", "TYPHOON GALE", "CYCLONE VORTEX");

    companion object {
        fun forElement(el: ElementType): ElementUltimateMeta = when (el) {
            ElementType.FIRE -> FIRE
            ElementType.EARTH -> EARTH
            ElementType.WATER -> WATER
            ElementType.AIR -> AIR
        }
    }
}

object CombatGrading {
    fun comboGrade(combo: Int): String = when {
        combo >= 8 -> "SS"
        combo >= 6 -> "S"
        combo >= 4 -> "A"
        combo >= 2 -> "B"
        else -> "C"
    }

    fun matchRank(
        won: Boolean,
        playerHp: Int,
        damageDealt: Int,
        reactions: Int,
        clashes: Int,
        reflects: Int,
        propsBroken: Int,
        maxCombo: Int,
    ): String {
        val score =
            (if (won) 42 else 12) +
                (playerHp * 0.25f).toInt() +
                (damageDealt / 12) +
                reactions * 8 +
                clashes * 6 +
                reflects * 9 +
                propsBroken * 2 +
                maxCombo * 4
        return when {
            score >= 108 -> "S+"
            score >= 88 -> "S"
            score >= 68 -> "A"
            score >= 48 -> "B"
            else -> "C"
        }
    }

    fun rankColor(rank: String): Color = when (rank) {
        "S+", "S" -> Color(0xFFFFD84A)
        "A" -> Color(0xFF42E5FF)
        "B" -> Color(0xFF6EF07C)
        else -> Color(0xFFC8CDD8)
    }
}
