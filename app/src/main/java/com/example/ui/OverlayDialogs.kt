package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BenderProfile
import com.example.data.DuelRoom
import com.example.data.UiState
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
fun WaitingRoomScreen(
    room: DuelRoom?,
    onCancel: () -> Unit,
) {
    BackHandler { onCancel() }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    val bgPlaceholder = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_lobby_hero_bg_1798548978480)
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = R.drawable.img_lobby_hero_bg_1798548978480,
            contentDescription = stringResource(R.string.cd_temple_backdrop),
            placeholder = bgPlaceholder,
            error = bgPlaceholder,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianVoid.copy(alpha = 0.55f),
                            ObsidianVoid.copy(alpha = 0.72f),
                        )
                    )
                )
        )
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BasaltSurface.copy(alpha = 0.90f),
            border = BorderStroke(1.5.dp, AetherGold.copy(alpha = 0.65f)),
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .width(460.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "WAITING FOR CHALLENGER",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AetherGold,
                )
                Text(
                    text = "Share this 6-character code so your opponent can join live.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = BasaltSurfaceElevated,
                    border = BorderStroke(1.dp, StoneBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = room?.roomCode ?: "------",
                            style = MaterialTheme.typography.displayMedium,
                            color = TextPrimary,
                            letterSpacing = 6.sp,
                        )
                        IconButton(
                            onClick = {
                                room?.roomCode?.let {
                                    clipboard.setText(AnnotatedString(it))
                                    copied = true
                                }
                            },
                            modifier = Modifier.testTag("copy_room_code_button"),
                        ) {
                            Icon(
                                Icons.Filled.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_code),
                                tint = AetherGold,
                            )
                        }
                        IconButton(
                            onClick = {
                                room?.roomCode?.let { code ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join my live Aetherbend 1v1 duel! Room code: $code",
                                        )
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Share Room Code"),
                                    )
                                }
                            },
                            modifier = Modifier.testTag("share_room_code_button"),
                        ) {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = stringResource(R.string.cd_share_invite),
                                tint = AetherGold,
                            )
                        }
                    }
                }

                if (copied) {
                    Text("Code copied!", style = MaterialTheme.typography.labelSmall, color = AetherGold)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        color = AetherGold,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "${room?.hostName ?: "Host"} (${room?.hostElement ?: "FIRE"}) ready",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                    )
                }

                OutlinedButton(
                    onClick = onCancel,
                    border = BorderStroke(1.dp, StoneBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("cancel_room_button"),
                ) {
                    Text("Cancel Room", color = TextSecondary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun EditNameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BasaltSurface,
        title = { Text("Bender Name", color = AetherGold, style = MaterialTheme.typography.headlineMedium) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                singleLine = true,
                label = { Text("Display Name") },
                modifier = Modifier.fillMaxWidth().testTag("edit_name_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                colors = ButtonDefaults.buttonColors(containerColor = AetherGold, contentColor = ObsidianVoid),
                modifier = Modifier.testTag("save_name_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
    )
}

@Composable
fun LeaderboardDialog(
    leaderboardState: UiState<List<BenderProfile>>,
    currentUserId: String,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BasaltSurface,
            border = BorderStroke(1.dp, AetherGold.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .heightIn(max = 360.dp),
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
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = AetherGold)
                        Text(
                            "GLOBAL LEADERBOARD",
                            style = MaterialTheme.typography.headlineMedium,
                            color = AetherGold,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_leaderboard_button")) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close), tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                when (leaderboardState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AetherGold)
                        }
                    }

                    is UiState.Error -> {
                        Text(
                            leaderboardState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    is UiState.Success -> {
                        val list = leaderboardState.data
                        if (list.isEmpty()) {
                            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                                Text("No ranked benders yet. Win a duel to claim #1!", color = TextMuted)
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                itemsIndexed(list, key = { _, item -> item.userId }) { idx, bender ->
                                    val el = ElementType.fromRaw(bender.favoriteElement)
                                    val isMe = bender.userId == currentUserId
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isMe) AetherGold.copy(alpha = 0.14f) else BasaltSurfaceElevated,
                                        border = BorderStroke(1.dp, if (isMe) AetherGold else StoneBorder),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Text(
                                                    "#${idx + 1}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (idx < 3) AetherGold else TextSecondary,
                                                    modifier = Modifier.width(34.dp),
                                                )
                                                Text(
                                                    bender.displayName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = TextPrimary,
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(99.dp),
                                                    color = el.primaryColor.copy(alpha = 0.18f),
                                                ) {
                                                    Text(
                                                        el.displayName,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = el.glowColor,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                                Text("${bender.wins}W-${bender.losses}L", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                                Text("${bender.totalXp} XP", style = MaterialTheme.typography.titleMedium, color = AetherGold, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
