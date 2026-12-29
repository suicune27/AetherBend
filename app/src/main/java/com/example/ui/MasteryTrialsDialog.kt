package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.BenderProfile
import com.example.game.DailyTrials
import com.example.game.ElementMastery
import com.example.game.ElementType
import com.example.ui.theme.AetherGold
import com.example.ui.theme.BasaltSurface
import com.example.ui.theme.BasaltSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MasteryTrialsDialog(
    profile: BenderProfile,
    initialElement: ElementType,
    onClaimDailyTrial: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val today = remember { DailyTrials.todayKey() }
    val claimableCount = DailyTrials.claimableCount(profile, today)
    var activeTab by remember { mutableIntStateOf(if (claimableCount > 0) 1 else 0) }
    var inspectedElement by remember(initialElement) { mutableStateOf(initialElement) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BasaltSurface.copy(alpha = 0.96f),
            border = BorderStroke(1.5.dp, AetherGold.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 680.dp)
                .padding(vertical = 12.dp),
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = AetherGold,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "MASTERY & DAILY TRIALS",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp,
                        )
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = Color(0xFFFF6B35).copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color(0xFFFF6B35).copy(alpha = 0.65f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Whatshot,
                                    contentDescription = null,
                                    tint = Color(0xFFFF8C42),
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "${profile.winStreak} STREAK • BEST ${profile.bestStreak}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFFB26B),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_mastery_dialog_button"),
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = TextSecondary,
                        )
                    }
                }

                // Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MasteryTabChip(
                        label = "ELEMENT PERKS",
                        selected = activeTab == 0,
                        badgeCount = 0,
                        onClick = { activeTab = 0 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tab_mastery_perks"),
                    )
                    MasteryTabChip(
                        label = "DAILY TRIALS",
                        selected = activeTab == 1,
                        badgeCount = claimableCount,
                        onClick = { activeTab = 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tab_daily_trials"),
                    )
                }

                if (activeTab == 0) {
                    ElementPerksContent(
                        profile = profile,
                        selectedElement = inspectedElement,
                        onSelectElement = { inspectedElement = it },
                    )
                } else {
                    DailyTrialsContent(
                        profile = profile,
                        today = today,
                        rewardElement = initialElement,
                        onClaimDailyTrial = onClaimDailyTrial,
                    )
                }
            }
        }
    }
}

@Composable
private fun MasteryTabChip(
    label: String,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) AetherGold.copy(alpha = 0.22f) else ObsidianVoid.copy(alpha = 0.55f),
        border = BorderStroke(1.2.dp, if (selected) AetherGold else StoneBorder),
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) AetherGold else TextSecondary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            if (badgeCount > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(AetherGold),
                ) {
                    Text(
                        text = "$badgeCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianVoid,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
        }
    }
}

@Composable
private fun ElementPerksContent(
    profile: BenderProfile,
    selectedElement: ElementType,
    onSelectElement: (ElementType) -> Unit,
) {
    val xp = when (selectedElement) {
        ElementType.FIRE -> profile.fireXp
        ElementType.WATER -> profile.waterXp
        ElementType.EARTH -> profile.earthXp
        ElementType.AIR -> profile.airXp
    }
    val level = ElementMastery.levelForXp(xp)
    val intoLevel = ElementMastery.xpIntoLevel(xp)
    val progress = ElementMastery.levelProgressFraction(xp)
    val perks = ElementMastery.perksFor(selectedElement)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Element selector strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ElementType.entries.forEach { el ->
                val elXp = when (el) {
                    ElementType.FIRE -> profile.fireXp
                    ElementType.WATER -> profile.waterXp
                    ElementType.EARTH -> profile.earthXp
                    ElementType.AIR -> profile.airXp
                }
                val elLv = ElementMastery.levelForXp(elXp)
                val active = el == selectedElement
                val icon = when (el) {
                    ElementType.FIRE -> Icons.Filled.LocalFireDepartment
                    ElementType.WATER -> Icons.Filled.WaterDrop
                    ElementType.EARTH -> Icons.Filled.Landscape
                    ElementType.AIR -> Icons.Filled.Air
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) el.containerColor.copy(alpha = 0.85f) else ObsidianVoid.copy(alpha = 0.55f),
                    border = BorderStroke(if (active) 1.6.dp else 1.dp, if (active) el.glowColor else StoneBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { onSelectElement(el) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(icon, contentDescription = null, tint = el.primaryColor, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${el.displayName} Lv.$elLv",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) el.glowColor else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // XP Progress Header
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ObsidianVoid.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, selectedElement.primaryColor.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${selectedElement.displayName.uppercase()} MASTERY • LV.$level",
                        style = MaterialTheme.typography.titleSmall,
                        color = selectedElement.glowColor,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "$intoLevel / ${ElementMastery.XP_PER_LEVEL} XP to Lv.${level + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    color = selectedElement.primaryColor,
                    trackColor = BasaltSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(99.dp)),
                )
            }
        }

        // 3 Side-by-Side Perk Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            perks.forEach { perk ->
                val unlocked = level >= perk.levelRequired
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (unlocked) selectedElement.containerColor.copy(alpha = 0.42f) else ObsidianVoid.copy(alpha = 0.50f),
                    border = BorderStroke(
                        if (unlocked) 1.5.dp else 1.dp,
                        if (unlocked) AetherGold.copy(alpha = 0.85f) else StoneBorder.copy(alpha = 0.65f),
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (unlocked) AetherGold.copy(alpha = 0.22f) else BasaltSurfaceElevated,
                            ) {
                                Text(
                                    text = "LV.${perk.levelRequired}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (unlocked) AetherGold else TextMuted,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            Icon(
                                imageVector = if (unlocked) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                                contentDescription = if (unlocked) "Perk unlocked" else "Perk locked",
                                tint = if (unlocked) AetherGold else TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = perk.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (unlocked) TextPrimary else TextSecondary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = perk.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (unlocked) TextPrimary.copy(alpha = 0.86f) else TextMuted,
                            lineHeight = 16.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyTrialsContent(
    profile: BenderProfile,
    today: String,
    rewardElement: ElementType,
    onClaimDailyTrial: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Streak & Dojo info strip
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ObsidianVoid.copy(alpha = 0.50f),
            border = BorderStroke(1.dp, StoneBorder.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Win Streak Bonus: +25 XP per consecutive win (max +125 XP)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
                Text(
                    text = if (profile.dojoTrialDone) "Dojo Trial: Claimed ✓" else "Dojo Trial: +150 XP",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (profile.dojoTrialDone) Color(0xFF34D399) else AetherGold,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        DailyTrials.trials.forEach { trial ->
            val progress = DailyTrials.progressFor(profile, trial.index, today)
            val claimed = DailyTrials.isClaimed(profile, trial.index, today)
            val canClaim = DailyTrials.canClaim(profile, trial.index, today)
            val frac = (progress.toFloat() / trial.target.toFloat()).coerceIn(0f, 1f)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianVoid.copy(alpha = 0.56f),
                border = BorderStroke(
                    1.2.dp,
                    when {
                        canClaim -> AetherGold
                        claimed -> Color(0xFF10B981).copy(alpha = 0.55f)
                        else -> StoneBorder.copy(alpha = 0.7f)
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Filled.TaskAlt,
                                contentDescription = null,
                                tint = if (claimed || canClaim) AetherGold else TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = trial.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${progress.coerceAtMost(trial.target)}/${trial.target}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (canClaim || claimed) AetherGold else TextSecondary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = trial.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                        LinearProgressIndicator(
                            progress = { frac },
                            color = if (claimed) Color(0xFF34D399) else AetherGold,
                            trackColor = BasaltSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(99.dp)),
                        )
                    }

                    Button(
                        onClick = { onClaimDailyTrial(trial.index) },
                        enabled = canClaim,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AetherGold,
                            contentColor = ObsidianVoid,
                            disabledContainerColor = BasaltSurfaceElevated,
                            disabledContentColor = if (claimed) Color(0xFF34D399) else TextMuted,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("claim_daily_trial_${trial.index}"),
                    ) {
                        Text(
                            text = when {
                                claimed -> "Claimed ✓"
                                canClaim -> "+${trial.rewardXp} ${rewardElement.displayName} XP"
                                else -> "+${trial.rewardXp} XP"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }
    }
}
