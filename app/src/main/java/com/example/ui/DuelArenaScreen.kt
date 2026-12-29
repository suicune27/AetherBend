package com.example.ui

import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.LiveDuelState
import com.example.game.CombatGrading
import com.example.game.DuelSimulation
import com.example.game.DuelSurfaceView
import com.example.game.ElementStatus
import com.example.game.ElementType
import com.example.game.ElementUltimateMeta
import com.example.game.HudSnapshot
import com.example.game.JoystickUiState
import com.example.game.LocalSyncPacket
import com.example.game.MatchResultSummary
import com.example.game.ScreenDamagePop
import com.example.game.SoundAndHaptics
import com.example.ui.theme.AetherGold
import com.example.ui.theme.BasaltSurface
import com.example.ui.theme.BasaltSurfaceElevated
import com.example.ui.theme.HealthDanger
import com.example.ui.theme.HealthGood
import com.example.ui.theme.HealthWarn
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DuelArenaScreen(
    config: ActiveDuelConfig,
    remoteState: LiveDuelState?,
    onPushSyncPacket: (LocalSyncPacket) -> Unit,
    onMatchFinished: (MatchResultSummary) -> Unit,
    onRematch: () -> Unit,
    onExitToLobby: () -> Unit,
    onDojoTrialCompleted: () -> Unit = {},
    dojoTrialAlreadyClaimed: Boolean = false,
) {
    BackHandler { onExitToLobby() }
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var hud by remember(config.duelId) {
        mutableStateOf(
            HudSnapshot(
                activeElement = config.playerElement,
                secondaryElement = config.secondaryElement,
            )
        )
    }
    var joystick by remember(config.duelId) { mutableStateOf(JoystickUiState()) }
    var damagePops by remember(config.duelId) { mutableStateOf<List<ScreenDamagePop>>(emptyList()) }
    var muted by remember { mutableStateOf(false) }
    var showMoveList by remember { mutableStateOf(false) }
    var dojoCollapsed by remember { mutableStateOf(false) }
    var dojoCallbackFired by remember(config.duelId) { mutableStateOf(false) }

    val sound = remember(config.duelId) { SoundAndHaptics(context) }
    val sim = remember(config.duelId) {
        DuelSimulation(
            playerElement = config.playerElement,
            opponentElement = config.opponentElement,
            isPvp = config.isPvp,
            isHost = config.isHost,
            isPractice = config.isPractice,
            aiDifficulty = config.aiDifficulty,
            playerRobe = config.playerRobe,
            playerHandGlow = config.playerHandGlow,
            secondaryElement = config.secondaryElement,
            arenaTheme = config.arenaTheme,
            perkStats = config.perkStats,
            soundAndHaptics = sound,
            onHudSnapshot = { snapshot -> hud = snapshot },
            onSyncPacket = onPushSyncPacket,
            onMatchFinished = onMatchFinished,
        )
    }

    LaunchedEffect(remoteState) {
        if (remoteState != null) sim.applyRemoteState(remoteState)
    }

    LaunchedEffect(showMoveList) {
        sim.paused = showMoveList
    }

    LaunchedEffect(hud.dojoAllDone) {
        if (config.isPractice && hud.dojoAllDone && !dojoCallbackFired) {
            dojoCallbackFired = true
            onDojoTrialCompleted()
        }
    }

    DisposableEffect(config.duelId) {
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            sound.release()
        }
    }

    val activeEl = hud.activeElement
    val secondaryEl = hud.secondaryElement

    Box(modifier = Modifier.fillMaxSize().background(ObsidianVoid)) {
        // Full-bleed 60 FPS OpenGL ES 3.0 Arena
        AndroidView(
            factory = { ctx ->
                DuelSurfaceView(
                    context = ctx,
                    sim = sim,
                    onJoystickUpdate = { state -> joystick = state },
                    onDamagePops = { pops ->
                        mainHandler.post { damagePops = pops }
                    },
                )
            },
            modifier = Modifier.fillMaxSize().testTag("gl_arena_surface"),
        )

        // Subtle screen-edge impact / status / Avatar State vignette
        val edgeColor = when {
            hud.playerHitFlash > 0.12f -> HealthDanger.copy(alpha = (hud.playerHitFlash * 0.36f).coerceAtMost(0.36f))
            hud.avatarActive -> AetherGold.copy(alpha = 0.24f)
            hud.playerStatus == ElementStatus.CHILL -> Color(0xFF42E5FF).copy(alpha = 0.20f)
            hud.playerStatus == ElementStatus.BURN -> Color(0xFFFF5E1A).copy(alpha = 0.20f)
            else -> Color.Transparent
        }
        if (edgeColor.alpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colorStops = arrayOf(
                                0.56f to Color.Transparent,
                                1.0f to edgeColor,
                            )
                        )
                    )
            )
        }

        // Dynamic translucent virtual joystick ring (left movement zone)
        if (joystick.active && !hud.matchEnded) {
            val ringColor = activeEl.glowColor
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = Offset(joystick.originX, joystick.originY)
                val thumb = Offset(joystick.thumbX, joystick.thumbY)
                val r = joystick.radiusPx
                drawCircle(
                    color = Color.Black.copy(alpha = 0.26f),
                    radius = r,
                    center = origin,
                )
                drawCircle(
                    color = ringColor.copy(alpha = 0.58f),
                    radius = r,
                    center = origin,
                    style = Stroke(width = 3.5f),
                )
                drawCircle(
                    color = AetherGold.copy(alpha = 0.22f),
                    radius = r * 0.52f,
                    center = origin,
                    style = Stroke(width = 2f),
                )
                drawLine(
                    color = ringColor.copy(alpha = 0.42f),
                    start = origin,
                    end = thumb,
                    strokeWidth = 3f,
                )
                drawCircle(
                    color = ringColor.copy(alpha = 0.85f),
                    radius = r * 0.30f,
                    center = thumb,
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.88f),
                    radius = r * 0.14f,
                    center = thumb,
                )
            }
        }

        // Minimal Center Aim Reticle
        if (!hud.matchEnded) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(if (hud.isDeflecting) 28.dp else if (hud.avatarActive) 16.dp else 10.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        when {
                            hud.avatarActive -> AetherGold.copy(alpha = 0.72f)
                            hud.isDeflecting -> activeEl.glowColor.copy(alpha = 0.35f)
                            else -> Color.White.copy(alpha = 0.42f)
                        }
                    )
            )
        }

        // Projected Floating 3D Damage & Reward Numbers
        if (damagePops.isNotEmpty() && !hud.matchEnded) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val widthPx = with(density) { maxWidth.toPx() }
                val heightPx = with(density) { maxHeight.toPx() }
                damagePops.forEach { pop ->
                    val xPx = (pop.xFrac * widthPx).toInt()
                    val yPx = (pop.yFrac * heightPx).toInt()
                    val alpha = pop.alpha.coerceIn(0f, 1f)
                    Text(
                        text = pop.text,
                        style = (if (pop.isBig) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium).copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.92f * alpha),
                                offset = Offset(2f, 3f),
                                blurRadius = 6f,
                            ),
                        ),
                        color = pop.color.copy(alpha = alpha),
                        maxLines = 1,
                        modifier = Modifier
                            .offset { IntOffset(xPx, yPx) }
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                layout(0, 0) {
                                    placeable.place(-placeable.width / 2, -placeable.height / 2)
                                }
                            }
                            .scale(pop.scale),
                    )
                }
            }
        }

        // Top HUD Overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Player HP Bar
            HealthBarCard(
                label = "YOU • ${activeEl.displayName.uppercase()}",
                hp = hud.playerHp,
                accent = if (hud.avatarActive) AetherGold else activeEl.primaryColor,
                badge = when {
                    hud.avatarActive -> "AVATAR"
                    hud.isFlying -> "FLIGHT"
                    hud.isDeflecting -> "DEFLECT"
                    hud.playerOnHighGround -> "HIGH GROUND"
                    else -> null
                },
                status = hud.playerStatus,
                alignEnd = false,
                modifier = Modifier.width(224.dp),
            )

            // Center Timer & Utility Controls
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BasaltSurface.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, StoneBorder.copy(alpha = 0.8f)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 6.dp),
                ) {
                    Text(
                        text = if (config.isPractice) "DOJO • ${hud.practiceHits}" else formatTimer(hud.matchTimeSec),
                        style = MaterialTheme.typography.titleMedium,
                        color = AetherGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    IconButton(
                        onClick = { showMoveList = true },
                        modifier = Modifier.testTag("open_movelist_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = stringResource(R.string.cd_move_list),
                            tint = AetherGold,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = { sim.toggleCameraMode() },
                        modifier = Modifier.testTag("camera_toggle_button"),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Videocam,
                                contentDescription = stringResource(R.string.cd_toggle_camera),
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (hud.isThirdPerson) "3P" else "1P",
                                style = MaterialTheme.typography.labelSmall,
                                color = AetherGold,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            muted = !muted
                            sound.muted = muted
                        },
                        modifier = Modifier.testTag("audio_toggle_button"),
                    ) {
                        Icon(
                            if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = stringResource(R.string.cd_toggle_audio),
                            tint = if (muted) TextMuted else TextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onExitToLobby,
                        modifier = Modifier.testTag("exit_duel_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = stringResource(R.string.cd_exit_duel),
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Opponent HP Bar
            HealthBarCard(
                label = if (config.isPractice) {
                    "DUMMY • ${config.opponentElement.displayName.uppercase()}"
                } else {
                    "${config.opponentName.uppercase()} • ${config.opponentElement.displayName.uppercase()}"
                },
                hp = hud.opponentHp,
                accent = if (hud.oppAvatarActive) AetherGold else config.opponentElement.primaryColor,
                badge = when {
                    config.isPractice -> "DOJO"
                    hud.oppAvatarActive -> "SURGE"
                    config.isPvp -> "PVP ${config.roomCode ?: ""}"
                    else -> "AI"
                },
                status = hud.opponentStatus,
                alignEnd = true,
                modifier = Modifier.width(224.dp),
            )
        }

        // Center Dynamic Action Banner (CLASH! / REFLECT! / DODGE! / DUEL!)
        AnimatedVisibility(
            visible = hud.bannerText != null && !hud.matchEnded,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 74.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = ObsidianVoid.copy(alpha = 0.72f),
                border = BorderStroke(1.5.dp, hud.bannerAccent?.glowColor ?: AetherGold),
            ) {
                Text(
                    text = hud.bannerText ?: "",
                    style = MaterialTheme.typography.headlineMedium,
                    color = hud.bannerAccent?.glowColor ?: AetherGold,
                    letterSpacing = 3.sp,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp),
                )
            }
        }

        // Interactive 6-Step Practice Dojo Mastery Trial Checklist
        if (config.isPractice && !hud.matchEnded) {
            DojoTrialChecklistCard(
                hud = hud,
                collapsed = dojoCollapsed,
                alreadyClaimed = dojoTrialAlreadyClaimed,
                onToggleCollapse = { dojoCollapsed = !dojoCollapsed },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 74.dp, start = 16.dp)
                    .testTag("dojo_trial_card"),
            )
        }

        // Live Anime Combo Grade Badge (C / B / A / S / SS)
        val gradeColor = CombatGrading.rankColor(hud.comboGrade)
        AnimatedVisibility(
            visible = hud.comboCount >= 2 && !hud.matchEnded,
            enter = fadeIn() + scaleIn(initialScale = 0.78f),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 78.dp, end = 16.dp)
                .testTag("combo_grade_badge"),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianVoid.copy(alpha = 0.80f),
                border = BorderStroke(1.5.dp, gradeColor.copy(alpha = 0.90f)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${hud.comboCount} HIT",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                        )
                        Text(
                            text = "COMBO",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            fontSize = 9.sp,
                            letterSpacing = 1.2.sp,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = gradeColor.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, gradeColor),
                    ) {
                        Text(
                            text = hud.comboGrade,
                            style = MaterialTheme.typography.titleLarge,
                            color = gradeColor,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }

        // Clean Minimal Icon-Only Edge Controls (No Bottom Hint Text)
        if (!hud.matchEnded) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconCooldownPip(
                        icon = Icons.Filled.Bolt,
                        contentDescription = "Dash cooldown",
                        readyFrac = hud.dashReadyFrac,
                        color = activeEl.glowColor,
                    )
                    // Iron Man Dual-Hand Temporary Flight Button
                    Surface(
                        onClick = { sim.queueFlightToggle() },
                        shape = RoundedCornerShape(12.dp),
                        color = if (hud.isFlying) activeEl.primaryColor.copy(alpha = 0.90f) else ObsidianVoid.copy(alpha = 0.66f),
                        border = BorderStroke(
                            1.5.dp,
                            if (hud.isFlying) activeEl.glowColor else AetherGold.copy(alpha = 0.72f),
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("flight_toggle_button"),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Icon(
                                if (hud.isFlying) Icons.Filled.FlightLand else Icons.Filled.FlightTakeoff,
                                contentDescription = if (hud.isFlying) "Land" else "Fly",
                                tint = if (hud.isFlying) ObsidianVoid else AetherGold,
                                modifier = Modifier.size(22.dp),
                            )
                            LinearProgressIndicator(
                                progress = { hud.flightEnergy.coerceIn(0f, 1f) },
                                color = if (hud.isFlying) ObsidianVoid else activeEl.glowColor,
                                trackColor = if (hud.isFlying) ObsidianVoid.copy(alpha = 0.25f) else BasaltSurfaceElevated,
                                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(99.dp)),
                            )
                        }
                    }
                    // Chargeable Avatar State Button
                    val avatarReady = hud.avatarCharge >= 0.999f || hud.avatarActive
                    Surface(
                        onClick = { if (hud.avatarCharge >= 0.999f) sim.queueAvatarState() },
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            hud.avatarActive -> AetherGold
                            avatarReady -> AetherGold.copy(alpha = 0.90f)
                            else -> ObsidianVoid.copy(alpha = 0.66f)
                        },
                        border = BorderStroke(1.5.dp, if (avatarReady) Color.White.copy(alpha = 0.92f) else StoneBorder),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("avatar_state_button"),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = if (hud.avatarActive) {
                                    "Avatar state active"
                                } else if (avatarReady) {
                                    "Activate Avatar state"
                                } else {
                                    "Avatar state charging ${(hud.avatarCharge * 100).toInt()} percent"
                                },
                                tint = if (avatarReady) ObsidianVoid else AetherGold,
                                modifier = Modifier.size(22.dp),
                            )
                            LinearProgressIndicator(
                                progress = { if (hud.avatarActive) 1f else hud.avatarCharge.coerceIn(0f, 1f) },
                                color = if (avatarReady) ObsidianVoid else AetherGold,
                                trackColor = if (avatarReady) ObsidianVoid.copy(alpha = 0.25f) else BasaltSurfaceElevated,
                                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(99.dp)),
                            )
                        }
                    }
                    // Dedicated Elemental Ultimate Attack Button
                    val ultMeta = ElementUltimateMeta.forElement(activeEl)
                    val ultReady = hud.ultimateCharge >= 0.999f
                    val ultIcon = elementVectorIcon(activeEl)
                    Surface(
                        onClick = { if (ultReady) sim.queueUltimate() },
                        shape = RoundedCornerShape(12.dp),
                        color = if (ultReady) activeEl.primaryColor.copy(alpha = 0.92f) else ObsidianVoid.copy(alpha = 0.66f),
                        border = BorderStroke(
                            1.5.dp,
                            if (ultReady) Color.White.copy(alpha = 0.94f) else activeEl.glowColor.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ultimate_attack_button"),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Icon(
                                imageVector = ultIcon,
                                contentDescription = if (ultReady) {
                                    "Unleash ${ultMeta.title}"
                                } else {
                                    "${ultMeta.title} charging ${(hud.ultimateCharge * 100).toInt()} percent"
                                },
                                tint = if (ultReady) ObsidianVoid else activeEl.glowColor,
                                modifier = Modifier.size(22.dp),
                            )
                            LinearProgressIndicator(
                                progress = { hud.ultimateCharge.coerceIn(0f, 1f) },
                                color = if (ultReady) ObsidianVoid else activeEl.glowColor,
                                trackColor = if (ultReady) ObsidianVoid.copy(alpha = 0.25f) else BasaltSurfaceElevated,
                                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(99.dp)),
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // Mid-Duel Dual-Element Swap Button
                    val swapReady = hud.swapReadyFrac >= 0.99f
                    Surface(
                        onClick = { if (swapReady) sim.queueElementSwap() },
                        shape = RoundedCornerShape(12.dp),
                        color = if (swapReady) secondaryEl.containerColor.copy(alpha = 0.88f) else ObsidianVoid.copy(alpha = 0.66f),
                        border = BorderStroke(
                            1.5.dp,
                            if (swapReady) secondaryEl.glowColor else StoneBorder,
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("swap_element_button"),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 5.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SwapHoriz,
                                    contentDescription = stringResource(R.string.cd_swap_element),
                                    tint = if (swapReady) AetherGold else TextMuted,
                                    modifier = Modifier.size(13.dp),
                                )
                                Icon(
                                    imageVector = elementVectorIcon(secondaryEl),
                                    contentDescription = "Swap to ${secondaryEl.displayName}",
                                    tint = if (swapReady) secondaryEl.glowColor else TextMuted,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            LinearProgressIndicator(
                                progress = { hud.swapReadyFrac.coerceIn(0f, 1f) },
                                color = if (swapReady) secondaryEl.glowColor else TextMuted,
                                trackColor = BasaltSurfaceElevated,
                                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(99.dp)),
                            )
                        }
                    }

                    IconCooldownPip(
                        icon = Icons.Filled.Shield,
                        contentDescription = "Wall cooldown",
                        readyFrac = hud.wallReadyFrac,
                        color = activeEl.primaryColor,
                    )
                    IconCooldownPip(
                        icon = Icons.Filled.FlashOn,
                        contentDescription = "Slam cooldown",
                        readyFrac = hud.slamReadyFrac,
                        color = AetherGold,
                    )
                }
            }
        }

        // Full-screen Demon Slayer Kanji Slash Cut-In Banner (Avatar State, Clashes, Elemental Reactions!)
        if (!hud.matchEnded) {
            KanjiSlashOverlay(cutIn = hud.cutIn)
        }

        // Victory / Defeat Match Summary Overlay with Rank Stamp & Expanded Stats
        AnimatedVisibility(
            visible = hud.matchEnded,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            val rankColor = CombatGrading.rankColor(hud.matchRank)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = BasaltSurface.copy(alpha = 0.94f),
                border = BorderStroke(2.dp, if (hud.playerWon) AetherGold else HealthDanger),
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 440.dp)
                    .padding(horizontal = 16.dp),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (hud.playerWon) "VICTORY" else "DEFEAT",
                                style = MaterialTheme.typography.displaySmall,
                                color = if (hud.playerWon) AetherGold else HealthDanger,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 3.sp,
                            )
                            Text(
                                text = if (hud.swappedDuringMatch) {
                                    "+${hud.xpEarned} XP (${config.playerElement.displayName}/${config.secondaryElement.displayName})"
                                } else {
                                    "+${hud.xpEarned} ${config.playerElement.displayName} XP earned"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = config.playerElement.glowColor,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = rankColor.copy(alpha = 0.16f),
                            border = BorderStroke(2.dp, rankColor),
                            modifier = Modifier.testTag("match_rank_stamp"),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "RANK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = rankColor.copy(alpha = 0.85f),
                                    fontSize = 9.sp,
                                    letterSpacing = 1.5.sp,
                                )
                                Text(
                                    text = hud.matchRank,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = rankColor,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianVoid.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, StoneBorder.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                StatBadge("DAMAGE", "${hud.damageDealt}")
                                StatBadge("REACTIONS", "${hud.reactionCount}")
                                StatBadge("CLASHES", "${hud.clashCount}")
                                StatBadge("REFLECTS", "${hud.reflectCount}")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                StatBadge("MAX COMBO", "${hud.maxCombo}")
                                StatBadge("PROPS", "${hud.propsBroken}")
                                StatBadge("ULTS", "${hud.ultimatesUsed}")
                                StatBadge("TIME", formatTimer(hud.matchTimeSec))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onExitToLobby,
                            border = BorderStroke(1.dp, StoneBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("result_lobby_button"),
                        ) {
                            Text("Lobby", color = TextPrimary)
                        }
                        Button(
                            onClick = onRematch,
                            colors = ButtonDefaults.buttonColors(containerColor = AetherGold, contentColor = ObsidianVoid),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("result_rematch_button"),
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (config.isPvp) "Done" else "Rematch", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (showMoveList) {
            MoveListOverlay(
                isPvp = config.isPvp,
                onDismiss = { showMoveList = false },
            )
        }
    }
}

private fun elementVectorIcon(element: ElementType): ImageVector = when (element) {
    ElementType.FIRE -> Icons.Filled.Whatshot
    ElementType.WATER -> Icons.Filled.WaterDrop
    ElementType.EARTH -> Icons.Filled.Terrain
    ElementType.AIR -> Icons.Filled.Air
}

@Composable
private fun DojoTrialChecklistCard(
    hud: HudSnapshot,
    collapsed: Boolean,
    alreadyClaimed: Boolean,
    onToggleCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val steps = listOf(
        "Tap Right: Bolt" to hud.dojoBoltDone,
        "Swipe L/R: Wide Arc" to hud.dojoSweepDone,
        "Swipe Up: Barrier Wall" to hud.dojoWallDone,
        "Swipe Down: Ground Slam" to hud.dojoSlamDone,
        "Swap Button: 2nd Element" to hud.dojoSwapDone,
        "Flight or Hold Deflect" to hud.dojoFlightOrDeflectDone,
    )
    val doneCount = steps.count { it.second }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BasaltSurface.copy(alpha = 0.78f),
        border = BorderStroke(1.2.dp, if (hud.dojoAllDone) AetherGold else StoneBorder.copy(alpha = 0.85f)),
        modifier = modifier.width(210.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = if (hud.dojoAllDone) "TRIAL MASTERED!" else "DOJO TRIAL ($doneCount/6)",
                        style = MaterialTheme.typography.labelMedium,
                        color = AetherGold,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    if (!alreadyClaimed) {
                        Text(
                            text = if (hud.dojoAllDone) "+150 XP Awarded ✓" else "Complete for +150 XP",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hud.dojoAllDone) Color(0xFF34D399) else TextSecondary,
                            fontSize = 10.sp,
                        )
                    }
                }
                IconButton(
                    onClick = onToggleCollapse,
                    modifier = Modifier.testTag("toggle_dojo_checklist_button"),
                ) {
                    Icon(
                        imageVector = if (collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                        contentDescription = if (collapsed) "Expand Dojo trial checklist" else "Collapse Dojo trial checklist",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (!collapsed) {
                steps.forEach { (label, done) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (done) AetherGold else TextMuted,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (done) TextPrimary else TextSecondary,
                            fontWeight = if (done) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthBarCard(
    label: String,
    hp: Int,
    accent: Color,
    badge: String?,
    status: ElementStatus,
    alignEnd: Boolean,
    modifier: Modifier = Modifier,
) {
    val frac = (hp / 100f).coerceIn(0f, 1f)
    val barColor = when {
        hp > 55 -> HealthGood
        hp > 25 -> HealthWarn
        else -> HealthDanger
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = BasaltSurface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
                Text("$hp", style = MaterialTheme.typography.labelLarge, color = barColor, fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(
                progress = { frac },
                color = barColor,
                trackColor = BasaltSurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp)),
            )
            if (badge != null || status != ElementStatus.NONE) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (badge != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (badge == "DEFLECT") {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = AetherGold, modifier = Modifier.size(12.dp))
                            }
                            Text(badge, style = MaterialTheme.typography.labelSmall, color = AetherGold)
                        }
                    }
                    if (status != ElementStatus.NONE) {
                        val sCol = Color(status.r, status.g, status.b)
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = sCol.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, sCol.copy(alpha = 0.85f)),
                        ) {
                            Text(
                                text = status.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = sCol,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconCooldownPip(
    icon: ImageVector,
    contentDescription: String,
    readyFrac: Float,
    color: Color,
) {
    val clamped = readyFrac.coerceIn(0f, 1f)
    val ready = clamped >= 0.99f
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianVoid.copy(alpha = 0.66f),
        border = BorderStroke(1.2.dp, if (ready) color else StoneBorder),
        modifier = Modifier.size(48.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (ready) color else TextMuted,
                modifier = Modifier.size(22.dp),
            )
            LinearProgressIndicator(
                progress = { clamped },
                color = if (ready) color else TextMuted,
                trackColor = BasaltSurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(99.dp)),
            )
        }
    }
}

@Composable
private fun StatBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = TextPrimary, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}

private fun formatTimer(sec: Float): String {
    val total = sec.toInt().coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}
