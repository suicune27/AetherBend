package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AetherRepository
import com.example.data.BenderProfile
import com.example.data.DuelRoom
import com.example.data.LiveDuelState
import com.example.data.UiState
import com.example.game.AiDifficulty
import com.example.game.ElementType
import com.example.game.LocalSyncPacket
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class GameScreen {
    LOBBY,
    WAITING_ROOM,
    DUEL,
}

data class ActiveDuelConfig(
    val duelId: Long,
    val isPvp: Boolean,
    val isHost: Boolean,
    val roomCode: String? = null,
    val playerElement: ElementType,
    val opponentElement: ElementType,
    val opponentName: String,
    val aiDifficulty: AiDifficulty = AiDifficulty.MASTER,
    val isPractice: Boolean = false,
    val playerRobe: com.example.game.RobeStyle = com.example.game.RobeStyle.INDIGO,
    val playerHandGlow: com.example.game.HandGlowStyle = com.example.game.HandGlowStyle.ELEMENTAL,
)

class AetherViewModel(
    private val repository: AetherRepository,
    val currentUserId: String,
    private val defaultDisplayName: String,
) : ViewModel() {

    private var duelIdCounter = 0L
    private var roomObserverJob: Job? = null
    private var duelStatesJob: Job? = null

    val profileState: StateFlow<UiState<BenderProfile>> = repository.observeProfile(currentUserId)
        .map<BenderProfile?, UiState<BenderProfile>> { profile ->
            if (profile != null) UiState.Success(profile) else UiState.Loading
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w("AetherVM", "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val leaderboardState: StateFlow<UiState<List<BenderProfile>>> = repository.observeLeaderboard()
        .map<List<BenderProfile>, UiState<List<BenderProfile>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w("AetherVM", "Error observing leaderboard", root)
            emit(UiState.Error(root.message ?: "Failed to load leaderboard"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    private val _screen = MutableStateFlow(GameScreen.LOBBY)
    val screen: StateFlow<GameScreen> = _screen.asStateFlow()

    private val _selectedElement = MutableStateFlow(ElementType.FIRE)
    val selectedElement: StateFlow<ElementType> = _selectedElement.asStateFlow()

    private val _aiDifficulty = MutableStateFlow(AiDifficulty.MASTER)
    val aiDifficulty: StateFlow<AiDifficulty> = _aiDifficulty.asStateFlow()

    private val _waitingRoom = MutableStateFlow<DuelRoom?>(null)
    val waitingRoom: StateFlow<DuelRoom?> = _waitingRoom.asStateFlow()

    private val _activeDuel = MutableStateFlow<ActiveDuelConfig?>(null)
    val activeDuel: StateFlow<ActiveDuelConfig?> = _activeDuel.asStateFlow()

    private val _remoteDuelState = MutableStateFlow<LiveDuelState?>(null)
    val remoteDuelState: StateFlow<LiveDuelState?> = _remoteDuelState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private var profileInitialized = false

    private fun canUse(element: ElementType, profile: BenderProfile? = (profileState.value as? UiState.Success)?.data): Boolean =
        element.isUnlocked(profile?.wins ?: 0L, profile?.totalXp ?: 0L)

    private fun unlockHint(element: ElementType, profile: BenderProfile? = (profileState.value as? UiState.Success)?.data): String {
        val wins = profile?.wins ?: 0L
        val xp = profile?.totalXp ?: 0L
        return "Unlock ${element.displayName}: Win ${element.unlockWinsRequired} duels or earn ${element.unlockXpRequired} XP ($wins/${element.unlockWinsRequired} W • $xp/${element.unlockXpRequired} XP)"
    }

    init {
        viewModelScope.launch {
            val result = repository.ensureProfile(defaultDisplayName, _selectedElement.value)
            result.onSuccess { profile ->
                if (!profileInitialized) {
                    profileInitialized = true
                    val fav = ElementType.fromRaw(profile.favoriteElement)
                    _selectedElement.value = if (canUse(fav, profile)) fav else ElementType.FIRE
                }
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Unable to sync profile."
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun selectElement(element: ElementType) {
        if (!canUse(element)) {
            _statusMessage.value = unlockHint(element)
            return
        }
        _selectedElement.value = element
        viewModelScope.launch {
            repository.updateFavoriteElement(element)
        }
    }

    fun selectAiDifficulty(difficulty: AiDifficulty) {
        _aiDifficulty.value = difficulty
    }

    fun updateDisplayName(newName: String) {
        viewModelScope.launch {
            val res = repository.updateDisplayName(newName)
            res.onSuccess {
                _statusMessage.value = "Bender name updated."
            }.onFailure {
                _statusMessage.value = it.message ?: "Failed to update name."
            }
        }
    }

    fun updateLoadout(
        robeStyle: com.example.game.RobeStyle,
        handGlowStyle: com.example.game.HandGlowStyle,
        activeTitle: com.example.game.BenderTitle,
    ) {
        viewModelScope.launch {
            val res = repository.updateLoadout(robeStyle, handGlowStyle, activeTitle)
            res.onSuccess {
                _statusMessage.value = "Loadout equipped."
            }.onFailure {
                _statusMessage.value = it.message ?: "Failed to save loadout."
            }
        }
    }

    private fun currentRobe(): com.example.game.RobeStyle =
        com.example.game.RobeStyle.fromRaw((profileState.value as? UiState.Success)?.data?.robeStyle)

    private fun currentGlow(): com.example.game.HandGlowStyle =
        com.example.game.HandGlowStyle.fromRaw((profileState.value as? UiState.Success)?.data?.handGlowStyle)

    private fun playableElement(): ElementType {
        val current = _selectedElement.value
        return if (canUse(current)) current else ElementType.FIRE.also { _selectedElement.value = it }
    }

    fun startSoloDuel() {
        val playerEl = playableElement()
        val candidates = ElementType.entries.filter { it != playerEl }
        val oppEl = candidates.random()
        duelIdCounter++
        _remoteDuelState.value = null
        _activeDuel.value = ActiveDuelConfig(
            duelId = duelIdCounter,
            isPvp = false,
            isHost = true,
            playerElement = playerEl,
            opponentElement = oppEl,
            opponentName = "AI ${_aiDifficulty.value.label}",
            aiDifficulty = _aiDifficulty.value,
            playerRobe = currentRobe(),
            playerHandGlow = currentGlow(),
        )
        _screen.value = GameScreen.DUEL
    }

    fun startPracticeDojo() {
        val playerEl = playableElement()
        val oppEl = ElementType.entries.firstOrNull { it != playerEl } ?: ElementType.EARTH
        duelIdCounter++
        _remoteDuelState.value = null
        _activeDuel.value = ActiveDuelConfig(
            duelId = duelIdCounter,
            isPvp = false,
            isHost = true,
            playerElement = playerEl,
            opponentElement = oppEl,
            opponentName = "Dummy",
            aiDifficulty = AiDifficulty.MASTER,
            isPractice = true,
            playerRobe = currentRobe(),
            playerHandGlow = currentGlow(),
        )
        _screen.value = GameScreen.DUEL
    }

    fun rematch() {
        val current = _activeDuel.value ?: return
        when {
            current.isPractice -> startPracticeDojo()
            !current.isPvp -> startSoloDuel()
            else -> returnToLobby()
        }
    }

    fun createPvpRoom() {
        if (_busy.value) return
        _busy.value = true
        val name = (profileState.value as? UiState.Success)?.data?.displayName ?: defaultDisplayName
        val element = playableElement()
        viewModelScope.launch {
            val res = repository.createRoom(name, element)
            _busy.value = false
            res.onSuccess { room ->
                _waitingRoom.value = room
                _screen.value = GameScreen.WAITING_ROOM
                watchRoom(room.roomCode, isHost = true)
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Could not create room."
            }
        }
    }

    fun joinPvpRoom(rawCode: String) {
        if (_busy.value) return
        val code = rawCode.trim().uppercase()
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            _statusMessage.value = "Enter a 6-character room code."
            return
        }
        _busy.value = true
        val name = (profileState.value as? UiState.Success)?.data?.displayName ?: defaultDisplayName
        val element = playableElement()
        viewModelScope.launch {
            val res = repository.joinRoom(code, name, element)
            _busy.value = false
            res.onSuccess { room ->
                launchPvpDuel(room, isHost = false)
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Could not join room."
            }
        }
    }

    private fun watchRoom(roomCode: String, isHost: Boolean) {
        roomObserverJob?.cancel()
        roomObserverJob = viewModelScope.launch {
            repository.observeRoom(roomCode)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    _statusMessage.value = (fsError ?: error).message ?: "Room sync error."
                }
                .collect { room ->
                    if (room == null) return@collect
                    _waitingRoom.value = room
                    if (room.status == "ACTIVE" && _screen.value == GameScreen.WAITING_ROOM) {
                        launchPvpDuel(room, isHost = isHost)
                    } else if (room.status == "FINISHED" && _screen.value == GameScreen.WAITING_ROOM) {
                        returnToLobby()
                    }
                }
        }
    }

    private fun launchPvpDuel(room: DuelRoom, isHost: Boolean) {
        val playerEl = if (isHost) ElementType.fromRaw(room.hostElement) else ElementType.fromRaw(room.guestElement)
        val oppEl = if (isHost) ElementType.fromRaw(room.guestElement) else ElementType.fromRaw(room.hostElement)
        val oppName = if (isHost) (room.guestName ?: "Challenger") else room.hostName
        val startZ = if (isHost) 10.5f else -10.5f
        val startYaw = if (isHost) 0f else Math.PI.toFloat()

        duelIdCounter++
        _remoteDuelState.value = null
        _activeDuel.value = ActiveDuelConfig(
            duelId = duelIdCounter,
            isPvp = true,
            isHost = isHost,
            roomCode = room.roomCode,
            playerElement = playerEl,
            opponentElement = oppEl,
            opponentName = oppName,
            playerRobe = currentRobe(),
            playerHandGlow = currentGlow(),
        )
        _screen.value = GameScreen.DUEL

        viewModelScope.launch {
            repository.initLiveState(
                roomCode = room.roomCode,
                memberUids = room.memberUids,
                element = playerEl,
                startX = 0f,
                startY = 0f,
                startZ = startZ,
                startYaw = startYaw,
            )
        }

        duelStatesJob?.cancel()
        duelStatesJob = viewModelScope.launch {
            repository.observeRoomStates(room.roomCode)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w("AetherVM", "Live state sync stopped", fsError ?: error)
                }
                .collect { states ->
                    val remote = states.firstOrNull { it.uid != currentUserId }
                    if (remote != null) {
                        _remoteDuelState.value = remote
                    }
                }
        }
    }

    fun pushLocalSyncPacket(packet: LocalSyncPacket) {
        val config = _activeDuel.value ?: return
        val code = config.roomCode ?: return
        if (!config.isPvp) return
        viewModelScope.launch {
            repository.pushLiveState(
                roomCode = code,
                x = packet.x,
                y = packet.y,
                z = packet.z,
                yaw = packet.yaw,
                hp = packet.hp,
                element = packet.element,
                stance = packet.stance.name,
                actionSeq = packet.actionSeq,
                actionType = packet.actionType.name,
                aimX = packet.aimX,
                aimY = packet.aimY,
                aimZ = packet.aimZ,
            )
        }
    }

    fun onMatchFinished(won: Boolean, playerHp: Int, opponentHp: Int, xpEarned: Long) {
        val config = _activeDuel.value ?: return
        if (config.isPractice) return
        val before = (profileState.value as? UiState.Success)?.data
        val airWasLocked = before != null && !ElementType.AIR.isUnlocked(before.wins, before.totalXp)
        if (airWasLocked && before != null) {
            val newWins = before.wins + if (won) 1L else 0L
            val newXp = before.totalXp + xpEarned
            if (ElementType.AIR.isUnlocked(newWins, newXp)) {
                _statusMessage.value = "NEW ELEMENT UNLOCKED: AIR!"
            }
        }
        viewModelScope.launch {
            repository.recordMatchResult(config.playerElement, won, xpEarned)
            if (config.isPvp && config.roomCode != null) {
                val room = _waitingRoom.value
                val winnerUid = if (won) currentUserId else {
                    if (config.isHost) (room?.guestUid ?: currentUserId) else (room?.hostUid ?: currentUserId)
                }
                val hostHp = if (config.isHost) playerHp else opponentHp
                val guestHp = if (config.isHost) opponentHp else playerHp
                repository.finishRoom(config.roomCode, winnerUid, hostHp, guestHp)
            }
        }
    }

    fun cancelWaitingRoom() {
        val room = _waitingRoom.value
        roomObserverJob?.cancel()
        if (room != null && room.status == "WAITING" && room.hostUid == currentUserId) {
            viewModelScope.launch {
                repository.cancelRoom(room.roomCode)
            }
        }
        returnToLobby()
    }

    fun returnToLobby() {
        roomObserverJob?.cancel()
        duelStatesJob?.cancel()
        _waitingRoom.value = null
        _activeDuel.value = null
        _remoteDuelState.value = null
        _screen.value = GameScreen.LOBBY
    }

    override fun onCleared() {
        super.onCleared()
        roomObserverJob?.cancel()
        duelStatesJob?.cancel()
    }
}
