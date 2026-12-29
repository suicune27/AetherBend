package com.example.game

import com.example.data.BenderProfile
import java.util.Calendar
import java.util.Locale

data class ElementPerkTier(
    val levelRequired: Int,
    val title: String,
    val description: String,
)

data class ElementPerkStats(
    val fireLevel: Int = 1,
    val waterLevel: Int = 1,
    val earthLevel: Int = 1,
    val airLevel: Int = 1,
) {
    // Fire Perks
    val fireBoltSpeedMult: Float get() = if (fireLevel >= 2) 1.12f else 1.0f
    val fireWallScorch: Boolean get() = fireLevel >= 3
    val fireChargeMult: Float get() = if (fireLevel >= 5) 1.20f else 1.0f

    // Water / Ice Perks
    val waterChillDurationMult: Float get() = if (waterLevel >= 2) 1.20f else 1.0f
    val waterWallHpMult: Float get() = if (waterLevel >= 3) 1.22f else 1.0f
    val waterReflectHeal: Int get() = if (waterLevel >= 3) 4 else 0
    val waterReactionBonus: Int get() = if (waterLevel >= 5) 6 else 0

    // Earth Perks
    val earthSlamRadiusMult: Float get() = if (earthLevel >= 2) 1.18f else 1.0f
    val earthWallHpMult: Float get() = if (earthLevel >= 3) 1.25f else 1.0f
    val earthWallCdMult: Float get() = if (earthLevel >= 3) 0.85f else 1.0f
    val earthGroundedDamageMult: Float get() = if (earthLevel >= 5) 0.90f else 1.0f

    // Air Perks
    val airDashCdMult: Float get() = if (airLevel >= 2) 0.80f else 1.0f
    val airMoveSpeedMult: Float get() = if (airLevel >= 2) 1.10f else 1.0f
    val airFlightEfficiencyMult: Float get() = if (airLevel >= 3) 0.78f else 1.0f
    val airSwapCdMult: Float get() = if (airLevel >= 5) 0.75f else 1.0f

    fun levelFor(element: ElementType): Int = when (element) {
        ElementType.FIRE -> fireLevel
        ElementType.WATER -> waterLevel
        ElementType.EARTH -> earthLevel
        ElementType.AIR -> airLevel
    }

    fun activePerkCount(element: ElementType): Int {
        val lv = levelFor(element)
        var count = 0
        if (lv >= 2) count++
        if (lv >= 3) count++
        if (lv >= 5) count++
        return count
    }

    companion object {
        fun fromProfile(profile: BenderProfile?): ElementPerkStats {
            if (profile == null) return ElementPerkStats()
            return ElementPerkStats(
                fireLevel = ElementMastery.levelForXp(profile.fireXp),
                waterLevel = ElementMastery.levelForXp(profile.waterXp),
                earthLevel = ElementMastery.levelForXp(profile.earthXp),
                airLevel = ElementMastery.levelForXp(profile.airXp),
            )
        }
    }
}

object ElementMastery {
    const val XP_PER_LEVEL = 250L

    fun levelForXp(xp: Long): Int = ((xp.coerceAtLeast(0L) / XP_PER_LEVEL) + 1L).toInt()

    fun xpIntoLevel(xp: Long): Long = xp.coerceAtLeast(0L) % XP_PER_LEVEL

    fun levelProgressFraction(xp: Long): Float =
        (xpIntoLevel(xp).toFloat() / XP_PER_LEVEL.toFloat()).coerceIn(0f, 1f)

    fun perksFor(element: ElementType): List<ElementPerkTier> = when (element) {
        ElementType.FIRE -> listOf(
            ElementPerkTier(2, "Ember Haste", "+12% Fire bolt & arc projectile speed"),
            ElementPerkTier(3, "Solar Curtain", "Fire walls erupt with scorch knockback when shattered"),
            ElementPerkTier(5, "Supernova Surge", "+20% faster Ultimate & Avatar charge on Fire hits"),
        )
        ElementType.WATER -> listOf(
            ElementPerkTier(2, "Glacial Edge", "+20% longer Chill slow duration on enemies"),
            ElementPerkTier(3, "Tidal Ward", "+22% Ice Wall durability & heal +4 HP on spell reflects"),
            ElementPerkTier(5, "Absolute Zero", "+6 bonus burst damage on Water/Ice elemental reactions"),
        )
        ElementType.EARTH -> listOf(
            ElementPerkTier(2, "Tectonic Mass", "+18% wider Ground Slam shockwave reach"),
            ElementPerkTier(3, "Obsidian Bulwark", "+25% Earth Wall HP and 15% faster Wall cooldown"),
            ElementPerkTier(5, "Seismic Core", "Take 10% reduced damage while grounded on stone"),
        )
        ElementType.AIR -> listOf(
            ElementPerkTier(2, "Tailwind Step", "20% faster Dash cooldown and +10% movement agility"),
            ElementPerkTier(3, "Skybound Jets", "+22% longer elemental flight endurance"),
            ElementPerkTier(5, "Gale Mastery", "25% faster mid-duel Element Swap cooldown"),
        )
    }

    fun streakBonusXp(newWinStreak: Long): Long {
        if (newWinStreak < 2L) return 0L
        return ((newWinStreak - 1L) * 25L).coerceAtMost(125L)
    }
}

data class DailyTrialDef(
    val index: Int,
    val title: String,
    val description: String,
    val target: Int,
    val rewardXp: Long,
) {
    val bitMask: Long get() = 1L shl index
}

object DailyTrials {
    const val DOJO_COMPLETION_BONUS_XP = 150L

    val trials: List<DailyTrialDef> = listOf(
        DailyTrialDef(
            index = 0,
            title = "Temple Victor",
            description = "Win 2 duels in any arena today",
            target = 2,
            rewardXp = 150L,
        ),
        DailyTrialDef(
            index = 1,
            title = "Elemental Alchemist",
            description = "Trigger 3 Elemental Reactions using combos or swaps",
            target = 3,
            rewardXp = 150L,
        ),
        DailyTrialDef(
            index = 2,
            title = "Mirror Deflector",
            description = "Reflect 2 incoming spells with timed Deflect",
            target = 2,
            rewardXp = 150L,
        ),
    )

    fun todayKey(): String {
        val cal = Calendar.getInstance()
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    fun progressFor(profile: BenderProfile?, trialIndex: Int, today: String = todayKey()): Int {
        if (profile == null || profile.dailyDate != today) return 0
        return when (trialIndex) {
            0 -> profile.dailyWins.toInt()
            1 -> profile.dailyReactions.toInt()
            2 -> profile.dailyReflects.toInt()
            else -> 0
        }
    }

    fun isClaimed(profile: BenderProfile?, trialIndex: Int, today: String = todayKey()): Boolean {
        if (profile == null || profile.dailyDate != today) return false
        return (profile.dailyClaimedMask and (1L shl trialIndex)) != 0L
    }

    fun canClaim(profile: BenderProfile?, trialIndex: Int, today: String = todayKey()): Boolean {
        val def = trials.getOrNull(trialIndex) ?: return false
        return !isClaimed(profile, trialIndex, today) && progressFor(profile, trialIndex, today) >= def.target
    }

    fun claimableCount(profile: BenderProfile?, today: String = todayKey()): Int =
        trials.count { canClaim(profile, it.index, today) }
}
