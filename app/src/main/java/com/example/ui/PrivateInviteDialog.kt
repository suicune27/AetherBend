package com.example.ui

import android.content.Intent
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.game.AiDifficulty
import com.example.game.ElementType
import com.example.ui.theme.AetherGold
import com.example.ui.theme.BasaltSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.random.Random

private const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
private val RIVAL_NAMES = listOf(
    "Kuro", "Sora", "Ren", "Akari", "Tetsu", "Mina", "Haku", "Yuki", "Jin", "Kaede"
)

data class TestInviteSetup(
    val code: String,
    val rivalName: String,
    val rivalElement: ElementType,
    val difficulty: AiDifficulty,
)

fun generateInviteCode(): String = buildString(6) {
    repeat(6) {
        append(INVITE_ALPHABET[Random.nextInt(INVITE_ALPHABET.length)])
    }
}

fun decodeTestInvite(rawCode: String): TestInviteSetup {
    val clean = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }.take(6).padEnd(6, 'A')
    val hash = clean.fold(17) { acc, c -> acc * 31 + c.code }
    val positiveHash = hash and 0x7FFFFFFF
    val rivalElement = ElementType.entries[positiveHash % ElementType.entries.size]
    val difficulty = AiDifficulty.entries[(positiveHash / 4) % AiDifficulty.entries.size]
    val rivalName = RIVAL_NAMES[(positiveHash / 12) % RIVAL_NAMES.size]
    return TestInviteSetup(
        code = clean,
        rivalName = rivalName,
        rivalElement = rivalElement,
        difficulty = difficulty,
    )
}

@Composable
fun PrivateInviteDialog(
    isTestMode: Boolean,
    playerElement: ElementType,
    defaultDifficulty: AiDifficulty,
    busy: Boolean,
    onDismiss: () -> Unit,
    onLaunchTestHostInvite: (code: String, rivalName: String, rivalElement: ElementType, difficulty: AiDifficulty) -> Unit,
    onJoinTestInvite: (code: String) -> Unit,
    onCreateLiveRoom: () -> Unit,
    onJoinLiveRoom: (code: String) -> Unit,
    onSwitchToGoogle: (() -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Host, 1 = Join
    var hostCode by remember { mutableStateOf(generateInviteCode()) }
    var joinCode by remember { mutableStateOf("") }
    var copiedFeedback by remember { mutableStateOf(false) }
    var rivalElementChoice by remember { mutableStateOf<ElementType?>(null) } // null = Random
    var rivalDifficulty by remember { mutableStateOf(defaultDifficulty) }

    val decodedPreview = remember(joinCode) {
        if (joinCode.length == 6) decodeTestInvite(joinCode) else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ObsidianVoid.copy(alpha = 0.94f),
            border = BorderStroke(1.5.dp, AetherGold.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .widthIn(max = 560.dp)
                .heightIn(max = 390.dp),
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                playerElement.containerColor.copy(alpha = 0.25f),
                                ObsidianVoid.copy(alpha = 0.92f),
                            )
                        )
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(AetherGold.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Groups,
                                contentDescription = null,
                                tint = AetherGold,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "PRIVATE 1v1 INVITE",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = AetherGold,
                                    fontWeight = FontWeight.Bold,
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isTestMode) AetherGold.copy(alpha = 0.16f) else Color(0xFF10B981).copy(alpha = 0.18f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isTestMode) AetherGold.copy(alpha = 0.55f) else Color(0xFF34D399).copy(alpha = 0.6f),
                                    ),
                                ) {
                                    Text(
                                        text = if (isTestMode) "TEST LOGIN INVITE" else "LIVE 1v1 ROOM",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isTestMode) AetherGold else Color(0xFF34D399),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = if (isTestMode) {
                                    "Local invite duel using Test Login • Share code or pick a rival"
                                } else {
                                    "Real-time cross-device 1v1 room via Firestore room code"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_private_invite_button"),
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = TextSecondary,
                        )
                    }
                }

                // Segmented Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BasaltSurfaceElevated.copy(alpha = 0.72f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    InviteTabPill(
                        label = "HOST INVITE",
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("invite_host_tab"),
                    )
                    InviteTabPill(
                        label = "JOIN INVITE",
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("invite_join_tab"),
                    )
                }

                if (selectedTab == 0) {
                    if (isTestMode) {
                        // Code display + Copy + Share + Regenerate
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BasaltSurfaceElevated.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, AetherGold.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = if (copiedFeedback) "INVITE CODE COPIED" else "YOUR INVITE CODE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (copiedFeedback) Color(0xFF34D399) else TextMuted,
                                    )
                                    Text(
                                        text = hostCode,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = TextPrimary,
                                        letterSpacing = 5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(
                                        onClick = {
                                            hostCode = generateInviteCode()
                                            copiedFeedback = false
                                        },
                                        modifier = Modifier.testTag("invite_regenerate_button"),
                                    ) {
                                        Icon(
                                            Icons.Filled.Refresh,
                                            contentDescription = stringResource(R.string.cd_regenerate_code),
                                            tint = TextSecondary,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(hostCode))
                                            copiedFeedback = true
                                        },
                                        modifier = Modifier.testTag("invite_copy_button"),
                                    ) {
                                        Icon(
                                            Icons.Filled.ContentCopy,
                                            contentDescription = stringResource(R.string.cd_copy_code),
                                            tint = AetherGold,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "Join my Aetherbend 1v1 private duel! Use invite code: $hostCode (${rivalDifficulty.label})",
                                                )
                                            }
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "Share 1v1 Invite"),
                                            )
                                        },
                                        modifier = Modifier.testTag("invite_share_button"),
                                    ) {
                                        Icon(
                                            Icons.Filled.Share,
                                            contentDescription = stringResource(R.string.cd_share_invite),
                                            tint = playerElement.glowColor,
                                        )
                                    }
                                }
                            }
                        }

                        // Rival element + Difficulty row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1.3f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "RIVAL ELEMENT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    RivalChip(
                                        icon = Icons.Filled.Shuffle,
                                        selected = rivalElementChoice == null,
                                        tint = AetherGold,
                                        contentDescription = "Random rival element",
                                        onClick = { rivalElementChoice = null },
                                        modifier = Modifier.weight(1f),
                                    )
                                    ElementType.entries.forEach { el ->
                                        val icon = when (el) {
                                            ElementType.FIRE -> Icons.Filled.LocalFireDepartment
                                            ElementType.WATER -> Icons.Filled.WaterDrop
                                            ElementType.EARTH -> Icons.Filled.Landscape
                                            ElementType.AIR -> Icons.Filled.Air
                                        }
                                        RivalChip(
                                            icon = icon,
                                            selected = rivalElementChoice == el,
                                            tint = el.primaryColor,
                                            contentDescription = "Rival ${el.displayName}",
                                            onClick = { rivalElementChoice = el },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "DIFFICULTY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    AiDifficulty.entries.forEach { diff ->
                                        val active = rivalDifficulty == diff
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (active) AetherGold.copy(alpha = 0.22f) else BasaltSurfaceElevated,
                                            border = BorderStroke(1.dp, if (active) AetherGold else StoneBorder),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clickable { rivalDifficulty = diff },
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = diff.label.take(3).uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (active) AetherGold else TextSecondary,
                                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Primary Launch + Switch to Google hint
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = {
                                    val chosenRival = rivalElementChoice
                                        ?: ElementType.entries.filter { it != playerElement }.random()
                                    val decoded = decodeTestInvite(hostCode)
                                    onLaunchTestHostInvite(
                                        hostCode,
                                        decoded.rivalName,
                                        chosenRival,
                                        rivalDifficulty,
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = playerElement.primaryColor,
                                    contentColor = if (playerElement == ElementType.AIR || playerElement == ElementType.EARTH) ObsidianVoid else TextPrimary,
                                ),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(50.dp)
                                    .testTag("invite_launch_button"),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "START PRIVATE 1v1",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            if (onSwitchToGoogle != null) {
                                OutlinedButton(
                                    onClick = onSwitchToGoogle,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, StoneBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("invite_switch_google_button"),
                                ) {
                                    Text(
                                        text = "Google Live PvP",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    } else {
                        // Google Sign-In mode: Live Firestore Room
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BasaltSurfaceElevated.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, StoneBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Create a private cross-device room code",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "You will enter the waiting temple with a 6-character code you can copy or share with a friend. The match begins automatically when they join.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }

                        Button(
                            onClick = onCreateLiveRoom,
                            enabled = !busy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AetherGold,
                                contentColor = ObsidianVoid,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("invite_launch_button"),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = ObsidianVoid,
                                )
                            } else {
                                Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "CREATE LIVE 1v1 ROOM",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                } else {
                    // JOIN INVITE TAB
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { raw ->
                            joinCode = raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
                        },
                        singleLine = true,
                        label = { Text("Enter 6-character invite code") },
                        placeholder = {
                            Text(
                                "e.g. A7K9P2",
                                letterSpacing = 3.sp,
                                color = TextMuted,
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AetherGold,
                            unfocusedBorderColor = StoneBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedLabelColor = AetherGold,
                            unfocusedLabelColor = TextMuted,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invite_code_input"),
                    )

                    if (isTestMode) {
                        val previewText = if (decodedPreview != null) {
                            "Matched Local Rival: ${decodedPreview.rivalName} • ${decodedPreview.rivalElement.displayName} (${decodedPreview.difficulty.label})"
                        } else {
                            "Test Login uses deterministic local codes so you can preview any 1v1 invite duel. Sign in with Google for live cross-device PvP."
                        }
                        Text(
                            text = previewText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (decodedPreview != null) AetherGold else TextSecondary,
                            textAlign = TextAlign.Start,
                        )
                    } else {
                        Text(
                            text = "Enter the 6-character room code shared by your opponent to join their live duel immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                if (isTestMode) {
                                    onJoinTestInvite(joinCode)
                                } else {
                                    onJoinLiveRoom(joinCode)
                                }
                            },
                            enabled = joinCode.length == 6 && !busy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AetherGold,
                                contentColor = ObsidianVoid,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("invite_join_button"),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = ObsidianVoid,
                                )
                            } else {
                                Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(19.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "JOIN 1v1 DUEL",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        if (isTestMode && onSwitchToGoogle != null) {
                            OutlinedButton(
                                onClick = onSwitchToGoogle,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, StoneBorder),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("invite_switch_google_join_button"),
                            ) {
                                Text(
                                    text = "Google Live",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InviteTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) AetherGold.copy(alpha = 0.22f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, AetherGold.copy(alpha = 0.7f)) else null,
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) AetherGold else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun RivalChip(
    icon: ImageVector,
    selected: Boolean,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) tint.copy(alpha = 0.24f) else BasaltSurfaceElevated,
        border = BorderStroke(1.dp, if (selected) tint else StoneBorder),
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDescription,
                tint = if (selected) tint else TextMuted,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}
