package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.AetherRepository
import com.example.data.BenderProfile
import com.example.data.UiState
import com.example.game.AiDifficulty
import com.example.game.ArenaTheme
import com.example.game.DailyTrials
import com.example.game.ElementMastery
import com.example.game.ElementPerkStats
import com.example.game.ElementType
import com.example.game.HandGlowStyle
import com.example.game.RobeStyle
import com.example.ui.ActiveDuelConfig
import com.example.ui.AetherViewModel
import com.example.ui.AuthScreen
import com.example.ui.DuelArenaScreen
import com.example.ui.EditNameDialog
import com.example.ui.GameScreen
import com.example.ui.LeaderboardDialog
import com.example.ui.LobbyScreen
import com.example.ui.MasteryTrialsDialog
import com.example.ui.PrivateInviteDialog
import com.example.ui.WaitingRoomScreen
import com.example.ui.WardrobeDialog
import com.example.ui.decodeTestInvite
import com.example.ui.theme.AetherbendTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Keep landscape 3D arena immersive with sticky transient system bars
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        setContent {
            AetherbendTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    val context = LocalContext.current
    val hasFirebase = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }
    var currentUser by remember {
        mutableStateOf(if (hasFirebase) Firebase.auth.currentUser else null)
    }
    var isTestSession by remember { mutableStateOf(false) }

    DisposableEffect(hasFirebase) {
        if (!hasFirebase) {
            onDispose {}
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
                if (auth.currentUser != null) isTestSession = false
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                AetherGameRoot(
                    currentUserId = user.uid,
                    defaultDisplayName = user.displayName ?: "Bender",
                )
            }
        }
        isTestSession -> {
            TestGameRoot(
                onExitTestMode = { isTestSession = false },
            )
        }
        else -> {
            AuthScreen(
                onAuthSuccess = {
                    isTestSession = false
                    currentUser = if (hasFirebase) Firebase.auth.currentUser else null
                },
                onTestLogin = { isTestSession = true },
            )
        }
    }
}

@Composable
private fun TestGameRoot(
    onExitTestMode: () -> Unit,
) {
    var screen by remember { mutableStateOf(GameScreen.LOBBY) }
    var selectedElement by remember { mutableStateOf(ElementType.FIRE) }
    var secondaryElement by remember { mutableStateOf(ElementType.WATER) }
    var arenaTheme by remember { mutableStateOf(ArenaTheme.SKY_TEMPLE) }
    var aiDifficulty by remember { mutableStateOf(AiDifficulty.MASTER) }
    var duelIdCounter by remember { mutableStateOf(0L) }
    var activeDuel by remember { mutableStateOf<ActiveDuelConfig?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showEditName by remember { mutableStateOf(false) }
    var showMastery by remember { mutableStateOf(false) }
    var showWardrobe by remember { mutableStateOf(false) }
    var showPrivateInvite by remember { mutableStateOf(false) }
    var testProfile by remember {
        mutableStateOf(
            BenderProfile(
                id = "local_test",
                userId = "local_test",
                displayName = "Test Bender",
                favoriteElement = ElementType.FIRE.name,
                secondaryElement = ElementType.WATER.name,
                preferredArena = ArenaTheme.SKY_TEMPLE.name,
            )
        )
    }

    fun unlockedChoices(primary: ElementType): List<ElementType> =
        ElementType.entries.filter { it != primary && it.isUnlocked(testProfile.wins, testProfile.totalXp) }

    fun launchSolo() {
        val oppEl = ElementType.entries.filter { it != selectedElement }.random()
        duelIdCounter++
        activeDuel = ActiveDuelConfig(
            duelId = duelIdCounter,
            isPvp = false,
            isHost = true,
            playerElement = selectedElement,
            secondaryElement = secondaryElement,
            opponentElement = oppEl,
            opponentName = "AI ${aiDifficulty.label}",
            aiDifficulty = aiDifficulty,
            arenaTheme = arenaTheme,
            perkStats = ElementPerkStats.fromProfile(testProfile),
            playerRobe = RobeStyle.fromRaw(testProfile.robeStyle),
            playerHandGlow = HandGlowStyle.fromRaw(testProfile.handGlowStyle),
        )
        screen = GameScreen.DUEL
    }

    fun launchPractice() {
        val oppEl = ElementType.entries.firstOrNull { it != selectedElement } ?: ElementType.EARTH
        duelIdCounter++
        activeDuel = ActiveDuelConfig(
            duelId = duelIdCounter,
            isPvp = false,
            isHost = true,
            playerElement = selectedElement,
            secondaryElement = secondaryElement,
            opponentElement = oppEl,
            opponentName = "Dummy",
            aiDifficulty = AiDifficulty.MASTER,
            isPractice = true,
            arenaTheme = arenaTheme,
            perkStats = ElementPerkStats.fromProfile(testProfile),
            playerRobe = RobeStyle.fromRaw(testProfile.robeStyle),
            playerHandGlow = HandGlowStyle.fromRaw(testProfile.handGlowStyle),
        )
        screen = GameScreen.DUEL
    }

    fun launchPrivateTestDuel(
        code: String,
        rivalName: String,
        rivalElement: ElementType,
        difficulty: AiDifficulty,
    ) {
        duelIdCounter++
        activeDuel = ActiveDuelConfig(
            duelId = duelIdCounter,
            isPvp = false,
            isHost = true,
            roomCode = code,
            playerElement = selectedElement,
            secondaryElement = secondaryElement,
            opponentElement = rivalElement,
            opponentName = "$rivalName [$code]",
            aiDifficulty = difficulty,
            arenaTheme = arenaTheme,
            perkStats = ElementPerkStats.fromProfile(testProfile),
            playerRobe = RobeStyle.fromRaw(testProfile.robeStyle),
            playerHandGlow = HandGlowStyle.fromRaw(testProfile.handGlowStyle),
        )
        screen = GameScreen.DUEL
    }

    when (screen) {
        GameScreen.LOBBY, GameScreen.WAITING_ROOM -> {
            LobbyScreen(
                profileState = UiState.Success(testProfile),
                selectedElement = selectedElement,
                secondaryElement = secondaryElement,
                arenaTheme = arenaTheme,
                aiDifficulty = aiDifficulty,
                busy = false,
                statusMessage = statusMessage,
                isTestMode = true,
                onSelectElement = { el ->
                    if (!el.isUnlocked(testProfile.wins, testProfile.totalXp)) {
                        statusMessage = "Unlock ${el.displayName}: Win ${el.unlockWinsRequired} duels or earn ${el.unlockXpRequired} XP (${testProfile.wins}/${el.unlockWinsRequired} W • ${testProfile.totalXp}/${el.unlockXpRequired} XP)"
                    } else {
                        val prev = selectedElement
                        selectedElement = el
                        if (secondaryElement == el) {
                            secondaryElement = if (prev != el) prev else unlockedChoices(el).firstOrNull() ?: ElementType.WATER
                        }
                        testProfile = testProfile.copy(
                            favoriteElement = el.name,
                            secondaryElement = secondaryElement.name,
                        )
                    }
                },
                onCycleSecondaryElement = {
                    val choices = unlockedChoices(selectedElement)
                    if (choices.isNotEmpty()) {
                        val next = choices[(choices.indexOf(secondaryElement) + 1) % choices.size]
                        secondaryElement = next
                        testProfile = testProfile.copy(secondaryElement = next.name)
                    }
                },
                onCycleArenaTheme = {
                    val next = arenaTheme.next()
                    arenaTheme = next
                    testProfile = testProfile.copy(preferredArena = next.name)
                },
                onSelectDifficulty = { aiDifficulty = it },
                onPlaySolo = { launchSolo() },
                onStartPractice = { launchPractice() },
                onOpenPrivateInvite = { showPrivateInvite = true },
                onOpenMastery = { showMastery = true },
                onOpenLeaderboard = {
                    statusMessage = "Sign in with Google to view the global leaderboard."
                },
                onOpenEditName = { showEditName = true },
                onOpenWardrobe = { showWardrobe = true },
                onSignOut = onExitTestMode,
                onDismissMessage = { statusMessage = null },
            )
        }

        GameScreen.DUEL -> {
            val config = activeDuel
            if (config != null) {
                DuelArenaScreen(
                    config = config,
                    remoteState = null,
                    onPushSyncPacket = {},
                    dojoTrialAlreadyClaimed = testProfile.dojoTrialDone,
                    onDojoTrialCompleted = {
                        if (!testProfile.dojoTrialDone) {
                            val bonus = DailyTrials.DOJO_COMPLETION_BONUS_XP
                            val p = testProfile
                            testProfile = p.copy(
                                fireXp = p.fireXp + if (config.playerElement == ElementType.FIRE) bonus else 0L,
                                earthXp = p.earthXp + if (config.playerElement == ElementType.EARTH) bonus else 0L,
                                waterXp = p.waterXp + if (config.playerElement == ElementType.WATER) bonus else 0L,
                                airXp = p.airXp + if (config.playerElement == ElementType.AIR) bonus else 0L,
                                totalXp = p.totalXp + bonus,
                                dojoTrialDone = true,
                            )
                            statusMessage = "DOJO MASTERY COMPLETE! +$bonus ${config.playerElement.displayName.uppercase()} XP"
                        }
                    },
                    onMatchFinished = { summary ->
                        if (config.isPractice) return@DuelArenaScreen
                        val p = testProfile
                        val airWasLocked = !ElementType.AIR.isUnlocked(p.wins, p.totalXp)
                        val newStreak = if (summary.won) p.winStreak + 1L else 0L
                        val bestStreak = maxOf(p.bestStreak, newStreak)
                        val streakBonus = if (summary.won) ElementMastery.streakBonusXp(newStreak) else 0L
                        val totalGain = summary.xpEarned + streakBonus
                        val primaryGain = if (summary.swappedDuringMatch && config.secondaryElement != config.playerElement) {
                            (totalGain * 70L) / 100L
                        } else totalGain
                        val secondaryGain = if (summary.swappedDuringMatch && config.secondaryElement != config.playerElement) {
                            totalGain - primaryGain
                        } else 0L
                        val today = DailyTrials.todayKey()
                        val sameDay = p.dailyDate == today
                        val updated = p.copy(
                            fireXp = p.fireXp + (if (config.playerElement == ElementType.FIRE) primaryGain else 0L) + (if (config.secondaryElement == ElementType.FIRE) secondaryGain else 0L),
                            earthXp = p.earthXp + (if (config.playerElement == ElementType.EARTH) primaryGain else 0L) + (if (config.secondaryElement == ElementType.EARTH) secondaryGain else 0L),
                            waterXp = p.waterXp + (if (config.playerElement == ElementType.WATER) primaryGain else 0L) + (if (config.secondaryElement == ElementType.WATER) secondaryGain else 0L),
                            airXp = p.airXp + (if (config.playerElement == ElementType.AIR) primaryGain else 0L) + (if (config.secondaryElement == ElementType.AIR) secondaryGain else 0L),
                            totalXp = p.totalXp + totalGain,
                            wins = p.wins + if (summary.won) 1L else 0L,
                            losses = p.losses + if (!summary.won) 1L else 0L,
                            winStreak = newStreak,
                            bestStreak = bestStreak,
                            dailyDate = today,
                            dailyWins = (if (sameDay) p.dailyWins else 0L) + if (summary.won) 1L else 0L,
                            dailyReactions = (if (sameDay) p.dailyReactions else 0L) + summary.reactionsCount.toLong(),
                            dailyReflects = (if (sameDay) p.dailyReflects else 0L) + summary.reflectsCount.toLong(),
                            dailyClaimedMask = if (sameDay) p.dailyClaimedMask else 0L,
                        )
                        testProfile = updated
                        if (airWasLocked && ElementType.AIR.isUnlocked(updated.wins, updated.totalXp)) {
                            statusMessage = "NEW ELEMENT UNLOCKED: AIR!"
                        } else if (streakBonus > 0L) {
                            statusMessage = "WIN STREAK BONUS: +$streakBonus XP!"
                        }
                    },
                    onRematch = {
                        when {
                            config.isPractice -> launchPractice()
                            config.roomCode != null -> launchPrivateTestDuel(
                                code = config.roomCode,
                                rivalName = config.opponentName.substringBefore(" ["),
                                rivalElement = config.opponentElement,
                                difficulty = config.aiDifficulty,
                            )
                            else -> launchSolo()
                        }
                    },
                    onExitToLobby = {
                        activeDuel = null
                        screen = GameScreen.LOBBY
                    },
                )
            } else {
                screen = GameScreen.LOBBY
            }
        }
    }

    if (showMastery) {
        MasteryTrialsDialog(
            profile = testProfile,
            initialElement = selectedElement,
            onClaimDailyTrial = { idx ->
                val today = DailyTrials.todayKey()
                val trial = DailyTrials.trials.getOrNull(idx) ?: return@MasteryTrialsDialog
                if (DailyTrials.canClaim(testProfile, idx, today)) {
                    val p = testProfile
                    val reward = trial.rewardXp
                    testProfile = p.copy(
                        fireXp = p.fireXp + if (selectedElement == ElementType.FIRE) reward else 0L,
                        earthXp = p.earthXp + if (selectedElement == ElementType.EARTH) reward else 0L,
                        waterXp = p.waterXp + if (selectedElement == ElementType.WATER) reward else 0L,
                        airXp = p.airXp + if (selectedElement == ElementType.AIR) reward else 0L,
                        totalXp = p.totalXp + reward,
                        dailyDate = today,
                        dailyClaimedMask = (if (p.dailyDate == today) p.dailyClaimedMask else 0L) or trial.bitMask,
                    )
                    statusMessage = "TRIAL CLAIMED! +$reward ${selectedElement.displayName.uppercase()} XP"
                }
            },
            onDismiss = { showMastery = false },
        )
    }

    if (showPrivateInvite) {
        PrivateInviteDialog(
            isTestMode = true,
            playerElement = selectedElement,
            defaultDifficulty = aiDifficulty,
            busy = false,
            onDismiss = { showPrivateInvite = false },
            onLaunchTestHostInvite = { code, rivalName, rivalEl, diff ->
                showPrivateInvite = false
                launchPrivateTestDuel(code, rivalName, rivalEl, diff)
            },
            onJoinTestInvite = { code ->
                showPrivateInvite = false
                val decoded = decodeTestInvite(code)
                val rivalEl = if (decoded.rivalElement == selectedElement) {
                    ElementType.entries.first { it != selectedElement }
                } else {
                    decoded.rivalElement
                }
                launchPrivateTestDuel(decoded.code, decoded.rivalName, rivalEl, decoded.difficulty)
            },
            onCreateLiveRoom = {},
            onJoinLiveRoom = {},
            onSwitchToGoogle = {
                showPrivateInvite = false
                onExitTestMode()
            },
        )
    }

    if (showEditName) {
        EditNameDialog(
            currentName = testProfile.displayName,
            onDismiss = { showEditName = false },
            onConfirm = { updated ->
                showEditName = false
                val cleaned = updated.trim().ifBlank { "Test Bender" }.take(40)
                testProfile = testProfile.copy(displayName = cleaned)
            },
        )
    }

    if (showWardrobe) {
        WardrobeDialog(
            profile = testProfile,
            onDismiss = { showWardrobe = false },
            onSaveLoadout = { robe, glow, title ->
                showWardrobe = false
                testProfile = testProfile.copy(
                    robeStyle = robe.name,
                    handGlowStyle = glow.name,
                    activeTitle = title.name,
                )
            },
        )
    }
}

@Composable
private fun AetherGameRoot(
    currentUserId: String,
    defaultDisplayName: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: AetherViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AetherViewModel(
                    repository = AetherRepository(db),
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName,
                )
            }
        }
    )

    val screen by vm.screen.collectAsStateWithLifecycle()
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val leaderboardState by vm.leaderboardState.collectAsStateWithLifecycle()
    val selectedElement by vm.selectedElement.collectAsStateWithLifecycle()
    val secondaryElement by vm.secondaryElement.collectAsStateWithLifecycle()
    val arenaTheme by vm.arenaTheme.collectAsStateWithLifecycle()
    val aiDifficulty by vm.aiDifficulty.collectAsStateWithLifecycle()
    val waitingRoom by vm.waitingRoom.collectAsStateWithLifecycle()
    val activeDuel by vm.activeDuel.collectAsStateWithLifecycle()
    val remoteDuelState by vm.remoteDuelState.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()

    var showLeaderboard by remember { mutableStateOf(false) }
    var showMastery by remember { mutableStateOf(false) }
    var showEditName by remember { mutableStateOf(false) }
    var showWardrobe by remember { mutableStateOf(false) }
    var showPrivateInvite by remember { mutableStateOf(false) }

    val currentProfile = (profileState as? UiState.Success)?.data

    when (screen) {
        GameScreen.LOBBY -> {
            LobbyScreen(
                profileState = profileState,
                selectedElement = selectedElement,
                secondaryElement = secondaryElement,
                arenaTheme = arenaTheme,
                aiDifficulty = aiDifficulty,
                busy = busy,
                statusMessage = statusMessage,
                onSelectElement = vm::selectElement,
                onCycleSecondaryElement = vm::cycleSecondaryElement,
                onCycleArenaTheme = vm::cycleArenaTheme,
                onSelectDifficulty = vm::selectAiDifficulty,
                onPlaySolo = vm::startSoloDuel,
                onStartPractice = vm::startPracticeDojo,
                onOpenPrivateInvite = { showPrivateInvite = true },
                onOpenMastery = { showMastery = true },
                onOpenLeaderboard = { showLeaderboard = true },
                onOpenEditName = { showEditName = true },
                onOpenWardrobe = { showWardrobe = true },
                onSignOut = {
                    signOut(credentialManager = credentialManager, scope = scope)
                },
                onDismissMessage = vm::clearStatusMessage,
            )
        }

        GameScreen.WAITING_ROOM -> {
            WaitingRoomScreen(
                room = waitingRoom,
                onCancel = vm::cancelWaitingRoom,
            )
        }

        GameScreen.DUEL -> {
            val config = activeDuel
            if (config != null) {
                DuelArenaScreen(
                    config = config,
                    remoteState = remoteDuelState,
                    onPushSyncPacket = vm::pushLocalSyncPacket,
                    onMatchFinished = vm::onMatchFinished,
                    onRematch = vm::rematch,
                    onExitToLobby = vm::returnToLobby,
                    onDojoTrialCompleted = vm::onDojoTrialCompleted,
                    dojoTrialAlreadyClaimed = currentProfile?.dojoTrialDone ?: false,
                )
            } else {
                vm.returnToLobby()
            }
        }
    }

    if (showMastery && currentProfile != null) {
        MasteryTrialsDialog(
            profile = currentProfile,
            initialElement = selectedElement,
            onClaimDailyTrial = vm::claimDailyTrial,
            onDismiss = { showMastery = false },
        )
    }

    if (showPrivateInvite && screen == GameScreen.LOBBY) {
        PrivateInviteDialog(
            isTestMode = false,
            playerElement = selectedElement,
            defaultDifficulty = aiDifficulty,
            busy = busy,
            onDismiss = { showPrivateInvite = false },
            onLaunchTestHostInvite = { _, _, _, _ -> },
            onJoinTestInvite = {},
            onCreateLiveRoom = {
                showPrivateInvite = false
                vm.createPvpRoom()
            },
            onJoinLiveRoom = { code ->
                showPrivateInvite = false
                vm.joinPvpRoom(code)
            },
        )
    }

    if (showLeaderboard) {
        LeaderboardDialog(
            leaderboardState = leaderboardState,
            currentUserId = currentUserId,
            onDismiss = { showLeaderboard = false },
        )
    }

    if (showEditName) {
        val existingName = currentProfile?.displayName ?: defaultDisplayName
        EditNameDialog(
            currentName = existingName,
            onDismiss = { showEditName = false },
            onConfirm = { updated ->
                showEditName = false
                vm.updateDisplayName(updated)
            },
        )
    }

    if (showWardrobe && currentProfile != null) {
        WardrobeDialog(
            profile = currentProfile,
            onDismiss = { showWardrobe = false },
            onSaveLoadout = { robe, glow, title ->
                showWardrobe = false
                vm.updateLoadout(robe, glow, title)
            },
        )
    }
}
