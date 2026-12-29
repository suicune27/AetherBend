package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.game.ElementReaction
import com.example.ui.theme.AetherGold
import com.example.ui.theme.BasaltSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MoveListOverlay(
    isPvp: Boolean,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BasaltSurface.copy(alpha = 0.95f),
            border = BorderStroke(1.5.dp, AetherGold.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 700.dp)
                .padding(vertical = 10.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Filled.MenuBook,
                            contentDescription = null,
                            tint = AetherGold,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "CONTROLS & ELEMENTAL REACTIONS",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                        )
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (isPvp) Color(0xFFFF6B35).copy(alpha = 0.22f) else AetherGold.copy(alpha = 0.20f),
                        ) {
                            Text(
                                text = if (isPvp) "LIVE PVP" else "PAUSED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPvp) Color(0xFFFF8C42) else AetherGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AetherGold,
                            contentColor = ObsidianVoid,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("close_movelist_button"),
                    ) {
                        Text(
                            text = if (isPvp) "Close" else "Resume",
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }

                // Landscape 2-column content: Controls left, Reactions right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    // Left: Touch Controls
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianVoid.copy(alpha = 0.52f),
                        border = BorderStroke(1.dp, StoneBorder.copy(alpha = 0.7f)),
                        modifier = Modifier.weight(1.08f),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Text(
                                text = "DUAL-ZONE GESTURES",
                                style = MaterialTheme.typography.labelMedium,
                                color = AetherGold,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                            )
                            ControlRow("Left Drag", "Orbit footwork around opponent")
                            ControlRow("Left Flick", "Elemental Dash (dodge i-frames)")
                            ControlRow("Right Tap", "Elemental Bolt strike")
                            ControlRow("Swipe L / R", "3-wave Wide Sweeping Arc")
                            ControlRow("Swipe Up", "Raise Elemental Barrier Wall")
                            ControlRow("Swipe Down", "Ground Shockwave (shatters walls)")
                            ControlRow("Hold Right", "Deflect Stance (release on hit = Reflect!)")
                            ControlRow("Swap Button", "Switch Primary ↔ Secondary element")
                        }
                    }

                    // Right: Elemental Reactions
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianVoid.copy(alpha = 0.52f),
                        border = BorderStroke(1.dp, StoneBorder.copy(alpha = 0.7f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Text(
                                text = "6 ELEMENTAL REACTIONS",
                                style = MaterialTheme.typography.labelMedium,
                                color = AetherGold,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                            )
                            ReactionRow("Fire + Water", ElementReaction.STEAM)
                            ReactionRow("Fire + Earth", ElementReaction.MAGMA)
                            ReactionRow("Water + Earth", ElementReaction.SHATTER)
                            ReactionRow("Fire + Air", ElementReaction.INFERNO)
                            ReactionRow("Water + Air", ElementReaction.TEMPEST)
                            ReactionRow("Earth + Air", ElementReaction.DUSTDEVIL)
                            Text(
                                text = "Tip: Inflict a status, tap Swap, then strike to trigger your own reaction burst!",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                lineHeight = 15.sp,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlRow(gesture: String, effect: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = AetherGold.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, AetherGold.copy(alpha = 0.45f)),
            modifier = Modifier.widthIn(min = 84.dp),
        ) {
            Text(
                text = gesture,
                style = MaterialTheme.typography.labelSmall,
                color = AetherGold,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Text(
            text = effect,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary.copy(alpha = 0.9f),
        )
    }
}

@Composable
private fun ReactionRow(pair: String, reaction: ElementReaction) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = reaction.kanji,
                style = MaterialTheme.typography.titleSmall,
                color = reaction.accentColor,
                fontWeight = FontWeight.Black,
            )
            Column {
                Text(
                    text = reaction.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = reaction.accentColor,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = pair,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    fontSize = 10.sp,
                )
            }
        }
        Text(
            text = "+${reaction.bonusDamage} DMG",
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
        )
    }
}
