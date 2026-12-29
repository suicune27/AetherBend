package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BenderProfile
import com.example.data.UiState
import com.example.game.AiDifficulty
import com.example.game.ArenaTheme
import com.example.game.BenderTitle
import com.example.game.DailyTrials
import com.example.game.ElementMastery
import com.example.game.ElementReaction
import com.example.game.ElementType
import com.example.ui.theme.AetherGold
import com.example.ui.theme.BasaltSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LobbyScreen(
    profileState: UiState<BenderProfile>,
    selectedElement: ElementType,
    secondaryElement: ElementType,
    arenaTheme: ArenaTheme,
    aiDifficulty: AiDifficulty,
    busy: Boolean,
    statusMessage: String?,
    onSelectElement: (ElementType) -> Unit,
    onCycleSecondaryElement: () -> Unit,
    onCycleArenaTheme: () -> Unit,
    onSelectDifficulty: (AiDifficulty) -> Unit,
    onPlaySolo: () -> Unit,
    onStartPractice: () -> Unit,
    onOpenPrivateInvite: () -> Unit,
    onOpenMastery: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenEditName: () -> Unit,
    onOpenWardrobe: () -> Unit,
    onSignOut: () -> Unit,
    onDismissMessage: () -> Unit,
    isTestMode: Boolean = false,
) {
    val profile = (profileState as? UiState.Success)?.data
    val wins = profile?.wins ?: 0L
    val totalXp = profile?.totalXp ?: 0L
    val airUnlocked = ElementType.AIR.isUnlocked(wins, totalXp)
    val claimableDailyCount = DailyTrials.claimableCount(profile)

    val bgPlaceholder = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_lobby_hero_bg_1798548978480)
    } else null

    Box(modifier = Modifier.fillMaxSize().background(ObsidianVoid)) {
        // Full-bleed twilight sky temple hero artwork
        AsyncImage(
            model = R.drawable.img_lobby_hero_bg_1798548978480,
            contentDescription = stringResource(R.string.cd_temple_backdrop),
            placeholder = bgPlaceholder,
            error = bgPlaceholder,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle atmospheric edge vignette keeping the Torii gate, moon, fire & water open
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianVoid.copy(alpha = 0.72f),
                        0.28f to ObsidianVoid.copy(alpha = 0.14f),
                        0.58f to ObsidianVoid.copy(alpha = 0.18f),
                        1.0f to ObsidianVoid.copy(alpha = 0.88f),
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to ObsidianVoid.copy(alpha = 0.36f),
                        0.20f to Color.Transparent,
                        0.80f to Color.Transparent,
                        1.0f to ObsidianVoid.copy(alpha = 0.36f),
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 1) SLEEK TOP BAR
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Left: Glassmorphic Profile Pill
                    ProfileGlassPill(
                        profileState = profileState,
                        isTestMode = isTestMode,
                        onEditName = onOpenEditName,
                        onOpenWardrobe = onOpenWardrobe,
                        modifier = Modifier.widthIn(max = 310.dp),
                    )

                    // Center: Floating Brand Crest
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "AETHERBEND",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = selectedElement.primaryColor.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, selectedElement.glowColor.copy(alpha = 0.8f)),
                        ) {
                            Text(
                                text = "1v1",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selectedElement == ElementType.AIR || selectedElement == ElementType.EARTH) ObsidianVoid else TextPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }

                    // Right: Mastery + Leaderboard + Sign Out
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianVoid.copy(alpha = 0.62f),
                            border = BorderStroke(
                                1.dp,
                                if (claimableDailyCount > 0) AetherGold else selectedElement.primaryColor.copy(alpha = 0.65f),
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable(onClick = onOpenMastery)
                                .testTag("open_mastery_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = stringResource(R.string.cd_mastery_trials),
                                    tint = AetherGold,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Mastery",
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (claimableDailyCount > 0) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(AetherGold),
                                    ) {
                                        Text(
                                            text = "$claimableDailyCount",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = ObsidianVoid,
                                            fontWeight = FontWeight.Black,
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianVoid.copy(alpha = 0.62f),
                            border = BorderStroke(1.dp, AetherGold.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable(onClick = onOpenLeaderboard)
                                .testTag("open_leaderboard_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Filled.EmojiEvents,
                                    contentDescription = stringResource(R.string.cd_leaderboard),
                                    tint = AetherGold,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Ranks",
                                    color = AetherGold,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianVoid.copy(alpha = 0.62f),
                            border = BorderStroke(1.dp, StoneBorder.copy(alpha = 0.7f)),
                        ) {
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("sign_out_button"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = stringResource(R.string.cd_sign_out),
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                // Dismissible status toast banner
                AnimatedVisibility(
                    visible = statusMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    if (statusMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianVoid.copy(alpha = 0.86f),
                            border = BorderStroke(1.dp, AetherGold.copy(alpha = 0.75f)),
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .clickable(onClick = onDismissMessage),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = statusMessage,
                                    color = AetherGold,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.cd_close),
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 2) OPEN CENTER SHOWCASE (lets Torii gate & elemental streams shine!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        ActiveElementShowcasePill(
                            element = selectedElement,
                            xpForElement = when (selectedElement) {
                                ElementType.FIRE -> profile?.fireXp ?: 0L
                                ElementType.WATER -> profile?.waterXp ?: 0L
                                ElementType.EARTH -> profile?.earthXp ?: 0L
                                ElementType.AIR -> profile?.airXp ?: 0L
                            },
                        )
                        SecondaryElementPill(
                            primary = selectedElement,
                            secondary = secondaryElement,
                            onClick = onCycleSecondaryElement,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        ArenaThemePill(
                            arenaTheme = arenaTheme,
                            onClick = onCycleArenaTheme,
                        )
                    }
                }
            }

            // 3) FLOATING GLASSMORPHIC BOTTOM COMMAND DECK
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                // LEFT: 4 Glassmorphic Element Tiles
                Row(
                    modifier = Modifier
                        .weight(1.42f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ElementTile(
                        element = ElementType.FIRE,
                        selected = selectedElement == ElementType.FIRE,
                        isSecondary = secondaryElement == ElementType.FIRE,
                        unlocked = ElementType.FIRE.isUnlocked(wins, totalXp),
                        wins = wins,
                        totalXp = totalXp,
                        onClick = { onSelectElement(ElementType.FIRE) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("select_fire"),
                    )
                    ElementTile(
                        element = ElementType.WATER,
                        selected = selectedElement == ElementType.WATER,
                        isSecondary = secondaryElement == ElementType.WATER,
                        unlocked = ElementType.WATER.isUnlocked(wins, totalXp),
                        wins = wins,
                        totalXp = totalXp,
                        onClick = { onSelectElement(ElementType.WATER) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("select_water"),
                    )
                    ElementTile(
                        element = ElementType.EARTH,
                        selected = selectedElement == ElementType.EARTH,
                        isSecondary = secondaryElement == ElementType.EARTH,
                        unlocked = ElementType.EARTH.isUnlocked(wins, totalXp),
                        wins = wins,
                        totalXp = totalXp,
                        onClick = { onSelectElement(ElementType.EARTH) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("select_earth"),
                    )
                    ElementTile(
                        element = ElementType.AIR,
                        selected = selectedElement == ElementType.AIR,
                        isSecondary = secondaryElement == ElementType.AIR,
                        unlocked = airUnlocked,
                        wins = wins,
                        totalXp = totalXp,
                        onClick = { onSelectElement(ElementType.AIR) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("select_air"),
                    )
                }

                // RIGHT: Difficulty + Play Duel + Dojo & 1v1 Invite
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianVoid.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, AetherGold.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1.0f)
                        .fillMaxHeight(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Top Row: Difficulty Selector Pills + Primary Play CTA
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1.0f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BasaltSurfaceElevated.copy(alpha = 0.65f))
                                    .padding(2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                AiDifficulty.entries.forEach { diff ->
                                    val active = aiDifficulty == diff
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (active) AetherGold.copy(alpha = 0.24f) else Color.Transparent)
                                            .clickable { onSelectDifficulty(diff) },
                                    ) {
                                        Text(
                                            text = diff.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (active) AetherGold else TextSecondary,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = onPlaySolo,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = selectedElement.primaryColor,
                                    contentColor = if (selectedElement == ElementType.AIR || selectedElement == ElementType.EARTH) ObsidianVoid else TextPrimary,
                                ),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .height(48.dp)
                                    .testTag("play_solo_button"),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "PLAY DUEL",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                )
                            }
                        }

                        // Bottom Row: Dojo + 1v1 Invite
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onStartPractice,
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(1.dp, selectedElement.glowColor.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("practice_dojo_button"),
                            ) {
                                Icon(
                                    Icons.Filled.GpsFixed,
                                    contentDescription = null,
                                    tint = selectedElement.glowColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Dojo",
                                    color = selectedElement.glowColor,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            Button(
                                onClick = onOpenPrivateInvite,
                                enabled = !busy,
                                shape = RoundedCornerShape(11.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AetherGold.copy(alpha = 0.22f),
                                    contentColor = AetherGold,
                                ),
                                border = BorderStroke(1.dp, AetherGold.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .weight(1.15f)
                                    .height(48.dp)
                                    .testTag("open_private_invite_button"),
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = AetherGold,
                                    )
                                } else {
                                    Icon(
                                        Icons.Filled.Groups,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.lobby_private_invite),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileGlassPill(
    profileState: UiState<BenderProfile>,
    isTestMode: Boolean,
    onEditName: () -> Unit,
    onOpenWardrobe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianVoid.copy(alpha = 0.66f),
        border = BorderStroke(1.dp, StoneBorder.copy(alpha = 0.8f)),
        modifier = modifier,
    ) {
        when (profileState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = AetherGold, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                }
            }

            is UiState.Error -> {
                Text(
                    text = "Profile error",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                )
            }

            is UiState.Success -> {
                val p = profileState.data
                Row(
                    modifier = Modifier.padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AsyncImage(
                        model = R.drawable.img_launcher_icon_1798537247717,
                        contentDescription = stringResource(R.string.cd_app_emblem),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape),
                    )
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = p.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (isTestMode) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = AetherGold.copy(alpha = 0.22f),
                                ) {
                                    Text(
                                        text = "TEST",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = AetherGold,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = BenderTitle.fromRaw(p.activeTitle).displayName.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = AetherGold,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                            Text(
                                text = "${p.wins}W/${p.losses}L",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color(0xFF34D399),
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (p.winStreak >= 2L) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Whatshot,
                                        contentDescription = "Win streak",
                                        tint = Color(0xFFFF8C42),
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Text(
                                        text = "${p.winStreak}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color(0xFFFFB26B),
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = onEditName,
                        modifier = Modifier.testTag("edit_name_button"),
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.cd_edit_name),
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenWardrobe,
                        modifier = Modifier.testTag("open_wardrobe_button"),
                    ) {
                        Icon(
                            Icons.Filled.Checkroom,
                            contentDescription = "Open wardrobe",
                            tint = AetherGold,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveElementShowcasePill(
    element: ElementType,
    xpForElement: Long,
) {
    val level = ElementMastery.levelForXp(xpForElement)
    val perksUnlocked = ElementMastery.perksFor(element).count { level >= it.levelRequired }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianVoid.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, element.primaryColor.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(element.containerColor.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = element.kanji.ifEmpty { element.displayName.take(1) },
                    fontSize = 20.sp,
                    color = element.glowColor,
                    fontWeight = FontWeight.Bold,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = element.displayName.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = element.glowColor,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = if (perksUnlocked > 0) "Lv.$level • $perksUnlocked Perk${if (perksUnlocked > 1) "s" else ""}" else "${element.shortTag} • Lv.$level",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (perksUnlocked > 0) AetherGold else TextSecondary,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiniStatBar("DMG", element.boltDamage / 20f, element.primaryColor)
                    MiniStatBar("SPD", element.boltSpeed / 36f, element.glowColor)
                    MiniStatBar("WALL", element.wallMaxHp / 72f, element.primaryColor)
                }
            }
        }
    }
}

@Composable
private fun SecondaryElementPill(
    primary: ElementType,
    secondary: ElementType,
    onClick: () -> Unit,
) {
    val reaction = ElementReaction.fromElements(primary, secondary)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianVoid.copy(alpha = 0.64f),
        border = BorderStroke(1.dp, secondary.glowColor.copy(alpha = 0.60f)),
        modifier = Modifier
            .height(54.dp)
            .clickable(onClick = onClick)
            .testTag("cycle_secondary_button"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Filled.SwapHoriz,
                contentDescription = stringResource(R.string.cd_cycle_secondary),
                tint = AetherGold,
                modifier = Modifier.size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "2ND • ${secondary.displayName.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = secondary.glowColor,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = reaction?.title ?: "DUAL SWAP",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = reaction?.accentColor ?: TextSecondary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ArenaThemePill(
    arenaTheme: ArenaTheme,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianVoid.copy(alpha = 0.66f),
        border = BorderStroke(1.2.dp, arenaTheme.accentColor.copy(alpha = 0.72f)),
        modifier = Modifier
            .height(54.dp)
            .clickable(onClick = onClick)
            .testTag("cycle_arena_button"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Filled.Public,
                contentDescription = stringResource(R.string.cd_cycle_arena),
                tint = arenaTheme.accentColor,
                modifier = Modifier.size(19.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "ARENA • ${arenaTheme.displayName.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = arenaTheme.accentColor,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = arenaTheme.tacticalTag,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun MiniStatBar(label: String, fraction: Float, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = TextMuted,
        )
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0.12f, 1f) },
            color = color,
            trackColor = BasaltSurfaceElevated.copy(alpha = 0.7f),
            modifier = Modifier
                .width(34.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(99.dp)),
        )
    }
}

@Composable
private fun ElementTile(
    element: ElementType,
    selected: Boolean,
    isSecondary: Boolean,
    unlocked: Boolean,
    wins: Long,
    totalXp: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val icon: ImageVector = when (element) {
        ElementType.FIRE -> Icons.Filled.LocalFireDepartment
        ElementType.WATER -> Icons.Filled.WaterDrop
        ElementType.EARTH -> Icons.Filled.Landscape
        ElementType.AIR -> Icons.Filled.Air
    }
    val borderColor = when {
        !unlocked -> StoneBorder.copy(alpha = 0.65f)
        selected -> element.glowColor
        isSecondary -> AetherGold.copy(alpha = 0.72f)
        else -> element.primaryColor.copy(alpha = 0.42f)
    }
    val bgBrush = when {
        !unlocked -> Brush.verticalGradient(
            listOf(
                ObsidianVoid.copy(alpha = 0.68f),
                ObsidianVoid.copy(alpha = 0.84f),
            )
        )
        selected -> Brush.verticalGradient(
            listOf(
                element.containerColor.copy(alpha = 0.90f),
                ObsidianVoid.copy(alpha = 0.86f),
            )
        )
        else -> Brush.verticalGradient(
            listOf(
                ObsidianVoid.copy(alpha = 0.60f),
                ObsidianVoid.copy(alpha = 0.78f),
            )
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgBrush)
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 9.dp, vertical = 8.dp)) {
            // Subtle oversized kanji watermark in background
            Text(
                text = element.kanji,
                fontSize = 46.sp,
                fontWeight = FontWeight.Black,
                color = if (unlocked) {
                    element.primaryColor.copy(alpha = if (selected) 0.22f else 0.12f)
                } else {
                    TextMuted.copy(alpha = 0.10f)
                },
                modifier = Modifier.align(Alignment.BottomEnd),
            )

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = when (element) {
                            ElementType.FIRE -> stringResource(R.string.cd_element_fire)
                            ElementType.WATER -> stringResource(R.string.cd_element_water)
                            ElementType.EARTH -> stringResource(R.string.cd_element_earth)
                            ElementType.AIR -> stringResource(R.string.cd_element_air)
                        },
                        tint = if (unlocked) element.primaryColor else TextMuted,
                        modifier = Modifier.size(22.dp),
                    )
                    if (!unlocked) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = "Locked",
                            tint = AetherGold.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp),
                        )
                    } else if (selected) {
                        Icon(
                            Icons.Filled.Bolt,
                            contentDescription = "Selected",
                            tint = element.glowColor,
                            modifier = Modifier.size(16.dp),
                        )
                    } else if (isSecondary) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = AetherGold.copy(alpha = 0.24f),
                        ) {
                            Text(
                                text = "2ND",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = AetherGold,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (element.isFreeByDefault) {
                                Color(0xFF10B981).copy(alpha = 0.18f)
                            } else {
                                AetherGold.copy(alpha = 0.18f)
                            },
                        ) {
                            Text(
                                text = if (element.isFreeByDefault) "FREE" else "OPEN",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = if (element.isFreeByDefault) Color(0xFF34D399) else AetherGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = element.displayName.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = when {
                            !unlocked -> TextSecondary
                            selected -> element.glowColor
                            else -> TextPrimary
                        },
                        maxLines = 1,
                    )
                    if (!unlocked) {
                        Text(
                            text = "3W / 300 XP",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = AetherGold.copy(alpha = 0.85f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        LinearProgressIndicator(
                            progress = { element.unlockProgressFraction(wins, totalXp) },
                            color = element.primaryColor,
                            trackColor = BasaltSurfaceElevated.copy(alpha = 0.8f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(99.dp)),
                        )
                    } else {
                        Text(
                            text = element.shortTag,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = if (selected) TextPrimary.copy(alpha = 0.85f) else TextMuted,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
