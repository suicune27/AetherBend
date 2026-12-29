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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.BenderProfile
import com.example.game.BenderTitle
import com.example.game.HandGlowStyle
import com.example.game.RobeStyle
import com.example.ui.theme.AetherGold
import com.example.ui.theme.BasaltSurface
import com.example.ui.theme.BasaltSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun WardrobeDialog(
    profile: BenderProfile,
    onDismiss: () -> Unit,
    onSaveLoadout: (RobeStyle, HandGlowStyle, BenderTitle) -> Unit,
) {
    var pickedRobe by remember(profile.robeStyle) { mutableStateOf(RobeStyle.fromRaw(profile.robeStyle)) }
    var pickedGlow by remember(profile.handGlowStyle) { mutableStateOf(HandGlowStyle.fromRaw(profile.handGlowStyle)) }
    var pickedTitle by remember(profile.activeTitle) { mutableStateOf(BenderTitle.fromRaw(profile.activeTitle)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BasaltSurface,
            border = BorderStroke(1.dp, AetherGold.copy(alpha = 0.62f)),
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .heightIn(max = 380.dp),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Checkroom, contentDescription = null, tint = AetherGold)
                        Text(
                            text = "WARDROBE & LOADOUT",
                            style = MaterialTheme.typography.headlineMedium,
                            color = AetherGold,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_wardrobe_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close), tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Robe Styles
                    Text("ROBE STYLE", style = MaterialTheme.typography.labelSmall, color = AetherGold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RobeStyle.entries.forEach { robe ->
                            val unlocked = robe.isUnlocked(profile.wins, profile.totalXp)
                            val selected = pickedRobe == robe
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) robe.swatch.copy(alpha = 0.96f) else BasaltSurfaceElevated,
                                border = BorderStroke(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) AetherGold else StoneBorder,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .clickable(enabled = unlocked) { pickedRobe = robe }
                                    .testTag("robe_${robe.name.lowercase()}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(robe.swatch)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(robe.trimSwatch)
                                        )
                                        if (!unlocked) {
                                            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = TextMuted, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    Text(
                                        text = robe.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (unlocked) TextPrimary else TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (unlocked) (if (selected) "Equipped" else "Tap to equip") else robe.requirementLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) AetherGold else TextMuted,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // Hand Glow Auras
                    Text("HAND GLOW AURA", style = MaterialTheme.typography.labelSmall, color = AetherGold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HandGlowStyle.entries.forEach { glow ->
                            val unlocked = glow.isUnlocked(profile.wins, profile.totalXp)
                            val selected = pickedGlow == glow
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) glow.swatch.copy(alpha = 0.20f) else BasaltSurfaceElevated,
                                border = BorderStroke(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) glow.swatch else StoneBorder,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .clickable(enabled = unlocked) { pickedGlow = glow }
                                    .testTag("glow_${glow.name.lowercase()}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(glow.swatch)
                                        )
                                        if (!unlocked) {
                                            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = TextMuted, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    Text(
                                        text = glow.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (unlocked) TextPrimary else TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (unlocked) (if (selected) "Equipped" else "Tap to equip") else glow.requirementLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) glow.swatch else TextMuted,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // Titles
                    Text("BENDER TITLE", style = MaterialTheme.typography.labelSmall, color = AetherGold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BenderTitle.entries.forEach { title ->
                            val unlocked = title.isUnlocked(profile.wins, profile.totalXp)
                            val selected = pickedTitle == title
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) AetherGold.copy(alpha = 0.22f) else BasaltSurfaceElevated,
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) AetherGold else StoneBorder,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clickable(enabled = unlocked) { pickedTitle = title }
                                    .testTag("title_${title.name.lowercase()}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = title.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) AetherGold else if (unlocked) TextPrimary else TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!unlocked) {
                                        Text(
                                            text = "${title.reqWins}W/${title.reqXp}XP",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${profile.wins}W • ${profile.totalXp} XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Button(
                        onClick = { onSaveLoadout(pickedRobe, pickedGlow, pickedTitle) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AetherGold,
                            contentColor = ObsidianVoid,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("save_wardrobe_button"),
                    ) {
                        Text("Save Loadout", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
