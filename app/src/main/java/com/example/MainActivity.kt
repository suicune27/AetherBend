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
import com.example.game.ElementType
import com.example.ui.ActiveDuelConfig
import com.example.ui.AetherViewModel
import com.example.ui.AuthScreen
import com.example.ui.DuelArenaScreen
import com.example.ui.EditNameDialog
import com.example.ui.GameScreen
import com.example.ui.LeaderboardDialog
import com.example.ui.LobbyScreen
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
    var aiDifficulty by remember { mutableStateOf(AiDifficulty.MASTER) }
    var duelIdCounter by remember { mutableStateOf(0L) }
    var activeDuel by remember { mutableStateOf<ActiveDuelConfig?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showEditName by remember { mutableStateOf(false) }
    var testProfile by remember {
        mutableStateOf(
            BenderProfile(
                id = "local_test",
                userId = "local_test",
                displayName = "Test Bender",
                favoriteElement = ElementType.FIRE.name,
            )
        )
    }

    fun launchSolo() {
        val oppEl = ElementType.entries.filter { it != selectedElement }.random()
        duelIdCounter++
        activeDuel = ActiveDuelConfig(
            duelId = duelIdCounter,
            isPvp = false,
            isHost = true,
            playerElement = selectedElement,
            opponentElement = oppEl,
            opponentName = "AI ${aiDifficulty.label}",
            aiDifficulty = aiDifficulty,
            playerRobe = com.example.game.RobeStyle.fromRaw(testProfile.robeStyle),
            playerHandGlow = com.example.game.HandGlowStyle.fromRaw(testProfile.handGlowStyle),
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
            opponentElement = oppEl,
            opponentName = "Dummy",
            aiDifficulty = AiDifficulty.MASTER,
            isPractice = true,
            playerRobe = com.example.game.RobeStyle.fromRaw(testProfile.robeStyle),
            playerHandGlow = com.example.game.HandGlowStyle.fromRaw(testProfile.handGlowStyle),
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
            opponentElement = rivalElement,
            opponentName = "$rivalName [$code]",
            aiDifficulty = difficulty,
            playerRobe = com.example.game.RobeStyle.fromRaw(testProfile.robeStyle),
            playerHandGlow = com.example.game.HandGlowStyle.fromRaw(testProfile.handGlowStyle),
        )
        screen = GameScreen.DUEL
    }

    var showWardrobe by remember { mutableStateOf(false) }
    var showPrivateInvite by remember { mutableStateOf(false) }

    when (screen) {
        GameScreen.LOBBY, GameScreen.WAITING_ROOM -> {
            LobbyScreen(
                profileState = UiState.Success(testProfile),
                selectedElement = selectedElement,
                aiDifficulty = aiDifficulty,
                busy = false,
                statusMessage = statusMessage,
                isTestMode = true,
                onSelectElement = { el ->
                    if (!el.isUnlocked(testProfile.wins, testProfile.totalXp)) {
                        statusMessage = "Unlock ${el.displayName}: Win ${el.unlockWinsRequired} duels or earn ${el.unlockXpRequired} XP (${testProfile.wins}/${el.unlockWinsRequired} W • ${testProfile.totalXp}/${el.unlockXpRequired} XP)"
                    } else {
                        selectedElement = el
                        testProfile = testProfile.copy(favoriteElement = el.name)
                    }
                },
                onSelectDifficulty = { aiDifficulty = it },
                onPlaySolo = { launchSolo() },
                onStartPractice = { launchPractice() },
                onOpenPrivateInvite = { showPrivateInvite = true },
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
                    onMatchFinished = { won, _, _, xpEarned ->
                        if (config.isPractice) return@DuelArenaScreen
                        val p = testProfile
                        val airWasLocked = !ElementType.AIR.isUnlocked(p.wins, p.totalXp)
                        val updated = p.copy(
                            fireXp = p.fireXp + if (config.playerElement == ElementType.FIRE) xpEarned else 0L,
                            earthXp = p.earthXp + if (config.playerElement == ElementType.EARTH) xpEarned else 0L,
                            waterXp = p.waterXp + if (config.playerElement == ElementType.WATER) xpEarned else 0L,
                            airXp = p.airXp + if (config.playerElement == ElementType.AIR) xpEarned else 0L,
                            totalXp = p.totalXp + xpEarned,
                            wins = p.wins + if (won) 1L else 0L,
                            losses = p.losses + if (!won) 1L else 0L,
                        )
                        testProfile = updated
                        if (airWasLocked && ElementType.AIR.isUnlocked(updated.wins, updated.totalXp)) {
                            statusMessage = "NEW ELEMENT UNLOCKED: AIR!"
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
    val aiDifficulty by vm.aiDifficulty.collectAsStateWithLifecycle()
    val waitingRoom by vm.waitingRoom.collectAsStateWithLifecycle()
    val activeDuel by vm.activeDuel.collectAsStateWithLifecycle()
    val remoteDuelState by vm.remoteDuelState.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()

    var showLeaderboard by remember { mutableStateOf(false) }
    var showEditName by remember { mutableStateOf(false) }
    var showWardrobe by remember { mutableStateOf(false) }
    var showPrivateInvite by remember { mutableStateOf(false) }

    when (screen) {
        GameScreen.LOBBY -> {
            LobbyScreen(
                profileState = profileState,
                selectedElement = selectedElement,
                aiDifficulty = aiDifficulty,
                busy = busy,
                statusMessage = statusMessage,
                onSelectElement = vm::selectElement,
                onSelectDifficulty = vm::selectAiDifficulty,
                onPlaySolo = vm::startSoloDuel,
                onStartPractice = vm::startPracticeDojo,
                onOpenPrivateInvite = { showPrivateInvite = true },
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
                )
            } else {
                vm.returnToLobby()
            }
        }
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
        val existingName = (profileState as? UiState.Success)?.data?.displayName ?: defaultDisplayName
        EditNameDialog(
            currentName = existingName,
            onDismiss = { showEditName = false },
            onConfirm = { updated ->
                showEditName = false
                vm.updateDisplayName(updated)
            },
        )
    }

    if (showWardrobe) {
        val profile = (profileState as? UiState.Success)?.data
        if (profile != null) {
            WardrobeDialog(
                profile = profile,
                onDismiss = { showWardrobe = false },
                onSaveLoadout = { robe, glow, title ->
                    showWardrobe = false
                    vm.updateLoadout(robe, glow, title)
                },
            )
        }
    }
}
