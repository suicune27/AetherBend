package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AirContainer
import com.example.ui.theme.AirGlow
import com.example.ui.theme.AirPrimary
import com.example.ui.theme.EarthContainer
import com.example.ui.theme.EarthGlow
import com.example.ui.theme.EarthPrimary
import com.example.ui.theme.FireContainer
import com.example.ui.theme.FireGlow
import com.example.ui.theme.FirePrimary
import com.example.ui.theme.WaterContainer
import com.example.ui.theme.WaterGlow
import com.example.ui.theme.WaterPrimary

enum class ElementType(
    val displayName: String,
    val boltName: String,
    val arcName: String,
    val wallName: String,
    val slamName: String,
    val boltSpeed: Float,
    val boltDamage: Int,
    val arcDamage: Int,
    val wallMaxHp: Float,
    val knockbackForce: Float,
    val dashDuration: Float,
    val boltCooldown: Float,
    val arcCooldown: Float,
    val wallCooldown: Float,
    val slamCooldown: Float,
    val primaryColor: Color,
    val glowColor: Color,
    val containerColor: Color,
    val glR: Float,
    val glG: Float,
    val glB: Float,
    val glGlowR: Float,
    val glGlowG: Float,
    val glGlowB: Float,
    val shaderKind: Float,
    val isFreeByDefault: Boolean = true,
    val unlockWinsRequired: Long = 0L,
    val unlockXpRequired: Long = 0L,
    val shortTag: String = "",
    val kanji: String = "",
) {
    FIRE(
        displayName = "Fire",
        boltName = "Ember Bolt",
        arcName = "Flame Whip",
        wallName = "Flame Curtain",
        slamName = "Blaze Nova",
        boltSpeed = 29f,
        boltDamage = 13,
        arcDamage = 18,
        wallMaxHp = 38f,
        knockbackForce = 7.5f,
        dashDuration = 0.28f,
        boltCooldown = 0.30f,
        arcCooldown = 0.90f,
        wallCooldown = 2.6f,
        slamCooldown = 2.8f,
        primaryColor = FirePrimary,
        glowColor = FireGlow,
        containerColor = FireContainer,
        glR = 1.0f, glG = 0.35f, glB = 0.12f,
        glGlowR = 1.0f, glGlowG = 0.72f, glGlowB = 0.22f,
        shaderKind = 0f,
        isFreeByDefault = true,
        shortTag = "PYRO",
        kanji = "炎",
    ),
    EARTH(
        displayName = "Earth",
        boltName = "Boulder Shot",
        arcName = "Rock Wave",
        wallName = "Earth Wall",
        slamName = "Seismic Shatter",
        boltSpeed = 21f,
        boltDamage = 19,
        arcDamage = 21,
        wallMaxHp = 70f,
        knockbackForce = 9.5f,
        dashDuration = 0.24f,
        boltCooldown = 0.48f,
        arcCooldown = 1.15f,
        wallCooldown = 2.4f,
        slamCooldown = 2.5f,
        primaryColor = EarthPrimary,
        glowColor = EarthGlow,
        containerColor = EarthContainer,
        glR = 0.32f, glG = 0.78f, glB = 0.42f,
        glGlowR = 0.72f, glGlowG = 0.90f, glGlowB = 0.28f,
        shaderKind = 2f,
        isFreeByDefault = true,
        shortTag = "TERRA",
        kanji = "岩",
    ),
    WATER(
        displayName = "Water",
        boltName = "Frost Spear",
        arcName = "Water Wave",
        wallName = "Ice Shield",
        slamName = "Tidal Crash",
        boltSpeed = 25f,
        boltDamage = 15,
        arcDamage = 19,
        wallMaxHp = 54f,
        knockbackForce = 8.2f,
        dashDuration = 0.30f,
        boltCooldown = 0.36f,
        arcCooldown = 0.95f,
        wallCooldown = 2.5f,
        slamCooldown = 2.7f,
        primaryColor = WaterPrimary,
        glowColor = WaterGlow,
        containerColor = WaterContainer,
        glR = 0.08f, glG = 0.74f, glB = 0.88f,
        glGlowR = 0.55f, glGlowG = 0.95f, glGlowB = 1.0f,
        shaderKind = 1f,
        isFreeByDefault = true,
        shortTag = "HYDRO",
        kanji = "水",
    ),
    AIR(
        displayName = "Air",
        boltName = "Gale Dart",
        arcName = "Air Blade",
        wallName = "Wind Vortex",
        slamName = "Cyclone Push",
        boltSpeed = 35f,
        boltDamage = 11,
        arcDamage = 16,
        wallMaxHp = 42f,
        knockbackForce = 11.5f,
        dashDuration = 0.36f,
        boltCooldown = 0.24f,
        arcCooldown = 0.80f,
        wallCooldown = 2.7f,
        slamCooldown = 2.4f,
        primaryColor = AirPrimary,
        glowColor = AirGlow,
        containerColor = AirContainer,
        glR = 0.65f, glG = 0.84f, glB = 1.0f,
        glGlowR = 0.92f, glGlowG = 0.97f, glGlowB = 1.0f,
        shaderKind = 3f,
        isFreeByDefault = false,
        unlockWinsRequired = 3L,
        unlockXpRequired = 300L,
        shortTag = "AERO",
        kanji = "風",
    );

    fun isUnlocked(wins: Long, totalXp: Long): Boolean =
        isFreeByDefault || wins >= unlockWinsRequired || totalXp >= unlockXpRequired

    fun unlockProgressFraction(wins: Long, totalXp: Long): Float {
        if (isUnlocked(wins, totalXp)) return 1f
        val winFrac = if (unlockWinsRequired > 0L) wins.toFloat() / unlockWinsRequired.toFloat() else 0f
        val xpFrac = if (unlockXpRequired > 0L) totalXp.toFloat() / unlockXpRequired.toFloat() else 0f
        return maxOf(winFrac, xpFrac).coerceIn(0f, 1f)
    }

    val unlockRequirementLabel: String
        get() = if (isFreeByDefault) "FREE" else "$unlockWinsRequired WINS / $unlockXpRequired XP"

    companion object {
        fun fromRaw(raw: String?): ElementType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FIRE
    }
}

enum class BenderStance {
    IDLE, CAST, SWEEP, WALL, SHOCKWAVE, DEFLECT, DASH, FLY;

    companion object {
        fun fromRaw(raw: String?): BenderStance =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: IDLE
    }
}

enum class SpellAction {
    NONE, BOLT, SWEEP, WALL, SHOCKWAVE, REFLECT;

    companion object {
        fun fromRaw(raw: String?): SpellAction =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class ElementStatus(val label: String, val r: Float, val g: Float, val b: Float) {
    NONE("", 0f, 0f, 0f),
    BURN("BURN", 1.0f, 0.36f, 0.08f),
    CHILL("CHILL", 0.32f, 0.90f, 1.0f),
    CRACK("CRACK", 0.42f, 0.92f, 0.38f),
    LIFT("LIFT", 0.85f, 0.95f, 1.0f);
}

enum class AiDifficulty(val label: String, val reactionDelay: Float, val accuracy: Float) {
    ACOLYTE("Acolyte", 0.95f, 0.62f),
    MASTER("Master", 0.56f, 0.82f),
    AVATAR("Avatar", 0.34f, 0.94f),
}
