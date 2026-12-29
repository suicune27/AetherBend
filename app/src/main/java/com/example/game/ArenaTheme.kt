package com.example.game

import androidx.compose.ui.graphics.Color

enum class ArenaTheme(
    val displayName: String,
    val subtitle: String,
    val tacticalTag: String,
    val shaderId: Float,
    val accentColor: Color,
    val secondaryColor: Color,
    val fogR: Float,
    val fogG: Float,
    val fogB: Float,
    val clearR: Float,
    val clearG: Float,
    val clearB: Float,
) {
    SKY_TEMPLE(
        displayName = "Sky Temple",
        subtitle = "Twilight Sanctum",
        tacticalTag = "Central Dais • 4 Ramps",
        shaderId = 0f,
        accentColor = Color(0xFFE8B94A),
        secondaryColor = Color(0xFFD9643A),
        fogR = 0.085f, fogG = 0.080f, fogB = 0.145f,
        clearR = 0.04f, clearG = 0.06f, clearB = 0.12f,
    ),
    FROST_PEAK(
        displayName = "Frost Peak",
        subtitle = "Glacier Citadel",
        tacticalTag = "Twin Ridges • Ice Cover",
        shaderId = 1f,
        accentColor = Color(0xFF67E8F9),
        secondaryColor = Color(0xFF60A5FA),
        fogR = 0.055f, fogG = 0.125f, fogB = 0.210f,
        clearR = 0.03f, clearG = 0.08f, clearB = 0.16f,
    ),
    MAGMA_FORGE(
        displayName = "Magma Forge",
        subtitle = "Obsidian Caldera",
        tacticalTag = "Forge Anvil • 6 Spires",
        shaderId = 2f,
        accentColor = Color(0xFFFF6B35),
        secondaryColor = Color(0xFFFBBF24),
        fogR = 0.165f, fogG = 0.058f, fogB = 0.038f,
        clearR = 0.10f, clearG = 0.03f, clearB = 0.02f,
    );

    fun next(): ArenaTheme = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromRaw(raw: String?): ArenaTheme =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SKY_TEMPLE
    }
}
