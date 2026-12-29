package com.example.ui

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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BenderProfile
import com.example.data.UiState
import com.example.game.AiDifficulty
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
fun LobbyScreen(
    profileState: UiState<BenderProfile>,
    selectedElement: ElementType,
    aiDifficulty: AiDifficulty,
    busy: Boolean,
    statusMessage: String?,
    onSelectElement: (ElementType) -> Unit,
    onSelectDifficulty: (AiDifficulty) -> Unit,
    onPlaySolo: () -> Unit,
    onStartPractice: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenEditName: () -> Unit,
    onOpenWardrobe: () -> Unit,
    onSignOut: () -> Unit,
    onDismissMessage: () -> Unit,
    isTestMode: Boolean = false,
) {
    var roomCodeInput by remember { mutableStateOf("") }
    val bannerPlaceholder = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_temple_banner_1798537245701)
    } else null

    Box(modifier = Modifier.fillMaxSize().background(ObsidianVoid)) {
        AsyncImage(
            model = R.drawable.img_temple_banner_1798537245701,
            contentDescription = stringResource(R.string.cd_temple_backdrop),
            placeholder = bannerPlaceholder,
            error = bannerPlaceholder,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianVoid.copy(alpha = 0.86f),
                            ObsidianVoid.copy(alpha = 0.78f),
                            ObsidianVoid.copy(alpha = 0.94f),
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top Header Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AsyncImage(
                        model = R.drawable.img_launcher_icon_1798537247717,
                        contentDescription = stringResource(R.string.cd_app_emblem),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape),
                    )
                    Column {
                        Text(
                            text = "AETHERBEND 1v1",
                            style = MaterialTheme.typography.headlineMedium,
                            color = AetherGold,
                        )
                        Text(
                            text = "Choose your element and enter the sky temple",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenLeaderboard,
                        border = BorderStroke(1.dp, AetherGold.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_leaderboard_button"),
                    ) {
                        Icon(
                            Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = AetherGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.lobby_leaderboard),
                            color = AetherGold,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = stringResource(R.string.cd_sign_out),
                            tint = TextSecondary,
                        )
                    }
                }
            }

            if (statusMessage != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BasaltSurfaceElevated,
                    border = BorderStroke(1.dp, AetherGold.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDismissMessage() },
                ) {
                    Text(
                        text = statusMessage,
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            // Main 3-Column Landscape Deck
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // LEFT: Player Progression Card
                ProfileRail(
                    profileState = profileState,
                    isTestMode = isTestMode,
                    onEditName = onOpenEditName,
                    onOpenWardrobe = onOpenWardrobe,
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(),
                )

                // CENTER: 4 Element Selection Grid (2x2)
                Column(
                    modifier = Modifier
                        .weight(1.75f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ElementCard(
                            element = ElementType.FIRE,
                            selected = selectedElement == ElementType.FIRE,
                            onClick = { onSelectElement(ElementType.FIRE) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("select_fire"),
                        )
                        ElementCard(
                            element = ElementType.WATER,
                            selected = selectedElement == ElementType.WATER,
                            onClick = { onSelectElement(ElementType.WATER) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("select_water"),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ElementCard(
                            element = ElementType.EARTH,
                            selected = selectedElement == ElementType.EARTH,
                            onClick = { onSelectElement(ElementType.EARTH) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("select_earth"),
                        )
                        ElementCard(
                            element = ElementType.AIR,
                            selected = selectedElement == ElementType.AIR,
                            onClick = { onSelectElement(ElementType.AIR) },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag("select_air"),
                        )
                    }
                }

                // RIGHT: Match Launch Controls (Solo vs AI + Live 1v1 Room Code)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = BasaltSurface.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, StoneBorder),
                    modifier = Modifier
                        .weight(1.22f)
                        .fillMaxHeight(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "SOLO DUEL",
                                style = MaterialTheme.typography.labelSmall,
                                color = AetherGold,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AiDifficulty.entries.forEach { diff ->
                                    val active = aiDifficulty == diff
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (active) AetherGold.copy(alpha = 0.22f) else BasaltSurfaceElevated,
                                        border = BorderStroke(
                                            1.dp,
                                            if (active) AetherGold else StoneBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clickable { onSelectDifficulty(diff) },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = diff.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (active) AetherGold else TextSecondary,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = onPlaySolo,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = selectedElement.primaryColor,
                                    contentColor = if (selectedElement == ElementType.AIR || selectedElement == ElementType.EARTH) ObsidianVoid else TextPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("play_solo_button"),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.lobby_solo_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            OutlinedButton(
                                onClick = onStartPractice,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, selectedElement.glowColor.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("practice_dojo_button"),
                            ) {
                                Icon(
                                    Icons.Filled.GpsFixed,
                                    contentDescription = null,
                                    tint = selectedElement.glowColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Practice Dojo",
                                    color = selectedElement.glowColor,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "1v1 ROOM CODE PVP",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )

                            OutlinedButton(
                                onClick = onCreateRoom,
                                enabled = !busy && !isTestMode,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (isTestMode) StoneBorder else AetherGold.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("create_room_button"),
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AetherGold)
                                } else {
                                    Icon(Icons.Filled.Groups, contentDescription = null, tint = if (isTestMode) TextMuted else AetherGold, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (isTestMode) "PvP Requires Google" else stringResource(R.string.lobby_create_room),
                                        color = if (isTestMode) TextMuted else AetherGold,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = roomCodeInput,
                                    onValueChange = { raw ->
                                        roomCodeInput = raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
                                    },
                                    placeholder = {
                                        Text(
                                            stringResource(R.string.lobby_room_code_hint),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted,
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = AetherGold,
                                        unfocusedBorderColor = StoneBorder,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("room_code_input"),
                                )

                                Button(
                                    onClick = { onJoinRoom(roomCodeInput) },
                                    enabled = !busy && !isTestMode && roomCodeInput.length == 6,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AetherGold,
                                        contentColor = ObsidianVoid,
                                    ),
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("join_room_button"),
                                ) {
                                    Text(stringResource(R.string.lobby_join_room), style = MaterialTheme.typography.labelLarge)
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
private fun ProfileRail(
    profileState: UiState<BenderProfile>,
    isTestMode: Boolean,
    onEditName: () -> Unit,
    onOpenWardrobe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = BasaltSurface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, StoneBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            when (profileState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AetherGold, strokeWidth = 2.dp)
                    }
                }

                is UiState.Error -> {
                    Text(profileState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }

                is UiState.Success -> {
                    val p = profileState.data
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (isTestMode) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AetherGold.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, AetherGold.copy(alpha = 0.55f)),
                            ) {
                                Text(
                                    text = "TEST MODE • LOCAL ONLY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AetherGold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = p.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = onEditName,
                                modifier = Modifier.testTag("edit_name_button"),
                            ) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.cd_edit_name),
                                    tint = AetherGold,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AetherGold.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, AetherGold.copy(alpha = 0.50f)),
                            ) {
                                Text(
                                    text = com.example.game.BenderTitle.fromRaw(p.activeTitle).displayName.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AetherGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            Text("${p.wins}W", color = Color(0xFF34D399), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text("${p.losses}L", color = Color(0xFFFB7185), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        XpBarRow("Fire", p.fireXp, ElementType.FIRE.primaryColor)
                        XpBarRow("Water", p.waterXp, ElementType.WATER.primaryColor)
                        XpBarRow("Earth", p.earthXp, ElementType.EARTH.primaryColor)
                        XpBarRow("Air", p.airXp, ElementType.AIR.primaryColor)
                    }

                    OutlinedButton(
                        onClick = onOpenWardrobe,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AetherGold.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_wardrobe_button"),
                    ) {
                        Icon(
                            Icons.Filled.Checkroom,
                            contentDescription = null,
                            tint = AetherGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Wardrobe",
                            color = AetherGold,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun XpBarRow(label: String, xp: Long, color: Color) {
    val level = (xp / 250L) + 1L
    val frac = ((xp % 250L).toFloat() / 250f).coerceIn(0.04f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$label Lv.$level", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text("$xp", style = MaterialTheme.typography.labelSmall, color = color)
        }
        LinearProgressIndicator(
            progress = { frac },
            color = color,
            trackColor = BasaltSurfaceElevated,
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(99.dp)),
        )
    }
}

@Composable
private fun ElementCard(
    element: ElementType,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val icon: ImageVector = when (element) {
        ElementType.FIRE -> Icons.Filled.LocalFireDepartment
        ElementType.WATER -> Icons.Filled.WaterDrop
        ElementType.EARTH -> Icons.Filled.Landscape
        ElementType.AIR -> Icons.Filled.Air
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) element.containerColor.copy(alpha = 0.94f) else BasaltSurface.copy(alpha = 0.86f),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) element.primaryColor else StoneBorder),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(icon, contentDescription = null, tint = element.primaryColor, modifier = Modifier.size(22.dp))
                    Text(
                        text = element.displayName.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) element.glowColor else TextPrimary,
                    )
                }
                if (selected) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = element.glowColor, modifier = Modifier.size(18.dp))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StatLine("DMG", element.boltDamage / 20f, element.primaryColor)
                StatLine("SPD", element.boltSpeed / 36f, element.glowColor)
                StatLine("WALL", element.wallMaxHp / 72f, element.primaryColor)
            }
        }
    }
}

@Composable
private fun StatLine(label: String, fraction: Float, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(34.dp))
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0.1f, 1f) },
            color = color,
            trackColor = BasaltSurfaceElevated,
            modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(99.dp)),
        )
    }
}
