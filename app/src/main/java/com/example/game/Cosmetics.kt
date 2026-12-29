package com.example.game

import androidx.compose.ui.graphics.Color

enum class RobeStyle(
    val displayName: String,
    val reqWins: Long,
    val reqXp: Long,
    val tunicR: Float, val tunicG: Float, val tunicB: Float,
    val trimR: Float, val trimG: Float, val trimB: Float,
    val swatch: Color,
    val trimSwatch: Color,
) {
    INDIGO(
        displayName = "Temple Indigo",
        reqWins = 0L, reqXp = 0L,
        tunicR = 0.13f, tunicG = 0.16f, tunicB = 0.25f,
        trimR = 0.92f, trimG = 0.72f, trimB = 0.24f,
        swatch = Color(0xFF212940),
        trimSwatch = Color(0xFFEBB83D),
    ),
    CRIMSON(
        displayName = "Crimson Ember",
        reqWins = 1L, reqXp = 150L,
        tunicR = 0.36f, tunicG = 0.08f, tunicB = 0.10f,
        trimR = 0.98f, trimG = 0.62f, trimB = 0.20f,
        swatch = Color(0xFF5C141A),
        trimSwatch = Color(0xFFFA9E33),
    ),
    JADE(
        displayName = "Jade Sovereign",
        reqWins = 3L, reqXp = 450L,
        tunicR = 0.08f, tunicG = 0.26f, tunicB = 0.22f,
        trimR = 0.88f, trimG = 0.92f, trimB = 0.68f,
        swatch = Color(0xFF144238),
        trimSwatch = Color(0xFFE0EBAD),
    ),
    GILDED(
        displayName = "Gilded Avatar",
        reqWins = 6L, reqXp = 900L,
        tunicR = 0.11f, tunicG = 0.10f, tunicB = 0.14f,
        trimR = 1.0f, trimG = 0.86f, trimB = 0.32f,
        swatch = Color(0xFF1C1A24),
        trimSwatch = Color(0xFFFFDB52),
    );

    fun isUnlocked(wins: Long, totalXp: Long): Boolean = wins >= reqWins || totalXp >= reqXp

    val requirementLabel: String
        get() = if (reqWins == 0L) "Unlocked" else "$reqWins Win${if (reqWins > 1) "s" else ""} or $reqXp XP"

    companion object {
        fun fromRaw(raw: String?): RobeStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: INDIGO
    }
}

enum class HandGlowStyle(
    val displayName: String,
    val reqWins: Long,
    val reqXp: Long,
    val overrideColor: Boolean,
    val r: Float, val g: Float, val b: Float,
    val swatch: Color,
) {
    ELEMENTAL(
        displayName = "Elemental Pure",
        reqWins = 0L, reqXp = 0L,
        overrideColor = false,
        r = 1f, g = 0.8f, b = 0.4f,
        swatch = Color(0xFF56CCF2),
    ),
    SOLAR(
        displayName = "Solar Gold",
        reqWins = 2L, reqXp = 250L,
        overrideColor = true,
        r = 1.0f, g = 0.84f, b = 0.28f,
        swatch = Color(0xFFFFD647),
    ),
    SAKURA(
        displayName = "Sakura Crimson",
        reqWins = 4L, reqXp = 600L,
        overrideColor = true,
        r = 1.0f, g = 0.34f, b = 0.56f,
        swatch = Color(0xFFFF578F),
    ),
    SPIRIT(
        displayName = "Spirit Violet",
        reqWins = 7L, reqXp = 1100L,
        overrideColor = true,
        r = 0.72f, g = 0.42f, b = 1.0f,
        swatch = Color(0xFFB86BFF),
    );

    fun isUnlocked(wins: Long, totalXp: Long): Boolean = wins >= reqWins || totalXp >= reqXp

    val requirementLabel: String
        get() = if (reqWins == 0L) "Unlocked" else "$reqWins Wins or $reqXp XP"

    fun resolveR(el: ElementType): Float = if (overrideColor) r else el.glGlowR
    fun resolveG(el: ElementType): Float = if (overrideColor) g else el.glGlowG
    fun resolveB(el: ElementType): Float = if (overrideColor) b else el.glGlowB

    companion object {
        fun fromRaw(raw: String?): HandGlowStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ELEMENTAL
    }
}

enum class BenderTitle(
    val displayName: String,
    val reqWins: Long,
    val reqXp: Long,
) {
    INITIATE("Initiate", 0L, 0L),
    FLAME_WALKER("Flame Walker", 1L, 150L),
    WAVE_DANCER("Wave Dancer", 3L, 400L),
    STONE_BREAKER("Stone Breaker", 5L, 750L),
    SKY_SOVEREIGN("Sky Sovereign", 8L, 1200L);

    fun isUnlocked(wins: Long, totalXp: Long): Boolean = wins >= reqWins || totalXp >= reqXp

    val requirementLabel: String
        get() = if (reqWins == 0L) "Unlocked" else "$reqWins Win${if (reqWins > 1) "s" else ""} or $reqXp XP"

    companion object {
        fun fromRaw(raw: String?): BenderTitle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: INITIATE
    }
}

enum class ElementReaction(
    val kanji: String,
    val title: String,
    val subtitle: String,
    val bonusDamage: Int,
    val accentR: Float,
    val accentG: Float,
    val accentB: Float,
    val secondaryStatus: ElementStatus,
    val knockbackBoost: Float,
) {
    STEAM(
        kanji = "蒸",
        title = "STEAM BURST",
        subtitle = "SCALDING MIST",
        bonusDamage = 11,
        accentR = 0.88f, accentG = 0.96f, accentB = 1.0f,
        secondaryStatus = ElementStatus.CHILL,
        knockbackBoost = 1.15f,
    ),
    MAGMA(
        kanji = "溶",
        title = "MAGMA ERUPT",
        subtitle = "MOLTEN FISSURE",
        bonusDamage = 14,
        accentR = 1.0f, accentG = 0.36f, accentB = 0.08f,
        secondaryStatus = ElementStatus.BURN,
        knockbackBoost = 1.28f,
    ),
    SHATTER(
        kanji = "砕",
        title = "ICE SHATTER",
        subtitle = "FRACTURE IMPACT",
        bonusDamage = 15,
        accentR = 0.36f, accentG = 0.94f, accentB = 0.88f,
        secondaryStatus = ElementStatus.NONE,
        knockbackBoost = 1.55f,
    ),
    INFERNO(
        kanji = "焔",
        title = "INFERNO GALE",
        subtitle = "BLAZING CYCLONE",
        bonusDamage = 13,
        accentR = 1.0f, accentG = 0.56f, accentB = 0.14f,
        secondaryStatus = ElementStatus.BURN,
        knockbackBoost = 1.62f,
    ),
    TEMPEST(
        kanji = "嵐",
        title = "TEMPEST MIST",
        subtitle = "FROZEN SQUALL",
        bonusDamage = 12,
        accentR = 0.42f, accentG = 0.88f, accentB = 1.0f,
        secondaryStatus = ElementStatus.CHILL,
        knockbackBoost = 1.40f,
    ),
    DUSTDEVIL(
        kanji = "轟",
        title = "DUST DEVIL",
        subtitle = "RAZOR SANDSTORM",
        bonusDamage = 12,
        accentR = 0.84f, accentG = 0.82f, accentB = 0.36f,
        secondaryStatus = ElementStatus.CRACK,
        knockbackBoost = 1.35f,
    );

    val accentColor: Color get() = Color(accentR, accentG, accentB)

    companion object {
        fun fromElements(a: ElementType, b: ElementType): ElementReaction? {
            if (a == b) return null
            val hasFire = a == ElementType.FIRE || b == ElementType.FIRE
            val hasWater = a == ElementType.WATER || b == ElementType.WATER
            val hasEarth = a == ElementType.EARTH || b == ElementType.EARTH
            val hasAir = a == ElementType.AIR || b == ElementType.AIR
            return when {
                hasFire && hasWater -> STEAM
                hasFire && hasEarth -> MAGMA
                hasWater && hasEarth -> SHATTER
                hasFire && hasAir -> INFERNO
                hasWater && hasAir -> TEMPEST
                hasEarth && hasAir -> DUSTDEVIL
                else -> null
            }
        }

        fun fromHitAndStatus(hit: ElementType, status: ElementStatus): ElementReaction? = when (status) {
            ElementStatus.BURN -> fromElements(hit, ElementType.FIRE)
            ElementStatus.CHILL -> fromElements(hit, ElementType.WATER)
            ElementStatus.CRACK -> fromElements(hit, ElementType.EARTH)
            ElementStatus.LIFT -> fromElements(hit, ElementType.AIR)
            ElementStatus.NONE -> null
        }
    }
}

data class CutInBanner(
    val id: Long,
    val kanji: String,
    val title: String,
    val subtitle: String,
    val color: Color,
    val isUltimate: Boolean,
)
