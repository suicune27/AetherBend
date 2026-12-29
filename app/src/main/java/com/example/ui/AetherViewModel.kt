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
import com.example.game.ArenaTheme
import com.example.game.BenderTitle
import com.example.game.ElementMastery
import com.example.game.ElementPerkStats
import com.example.game.ElementType
import com.example.game.HandGlowStyle
import com.example.game.LocalSyncPacket
import com.example.game.MatchResultSummary
import com.example.game.RobeStyle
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
    val secondaryElement: ElementType = ElementType.entries.first { it != playerElement },
    val opponentElement: ElementType,
    val opponentName: String,
    val aiDifficulty: AiDifficulty = AiDifficulty.MASTER,
    val isPractice: Boolean = false,
    val arenaTheme: ArenaTheme = ArenaTheme.SKY_TEMPLE,
    val perkStats: ElementPerkStats = ElementPerkStats(),
    val playerRobe: RobeStyle = RobeStyle.INDIGO,
    val playerHandGlow: HandGlowStyle = HandGlowStyle.ELEMENTAL,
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

    private val _secondaryElement = MutableStateFlow(ElementType.WATER)
    val secondaryElement: StateFlow<ElementType> = _secondaryElement.asStateFlow()

    private val _arenaTheme = MutableStateFlow(ArenaTheme.SKY_TEMPLE)
    val arenaTheme: StateFlow<ArenaTheme> = _arenaTheme.asStateFlow()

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

    private fun currentProfile(): BenderProfile? = (profileState.value as? UiState.Success)?.data

    private fun canUse(element: ElementType, profile: BenderProfile? = currentProfile()): Boolean =
        element.isUnlocked(profile?.wins ?: 0L, profile?.totalXp ?: 0L)

    private fun unlockedElements(profile: BenderProfile? = currentProfile()): List<ElementType> =
        ElementType.entries.filter { canUse(it, profile) }

    private fun resolveSecondary(
        primary: ElementType,
        preferred: ElementType,
        profile: BenderProfile? = currentProfile(),
    ): ElementType {
        val unlocked = unlockedElements(profile)
        return if (preferred != primary && preferred in unlocked) {
            preferred
        } else {
            unlocked.firstOrNull { it != primary } ?: ElementType.entries.first { it != primary }
        }
    }

    private fun unlockHint(element: ElementType, profile: BenderProfile? = currentProfile()): String {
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
                    val primary = if (canUse(fav, profile)) fav else ElementType.FIRE
                    val secPref = ElementType.fromRaw(profile.secondaryElement)
                    _selectedElement.value = primary
                    _secondaryElement.value = resolveSecondary(primary, secPref, profile)
                    _arenaTheme.value = ArenaTheme.fromRaw(profile.preferredArena)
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
        val prevPrimary = _selectedElement.value
        _selectedElement.value = element
        val newSecondary = if (_secondaryElement.value == element) {
            resolveSecondary(element, prevPrimary)
        } else {
            resolveSecondary(element, _secondaryElement.value)
        }
        _secondaryElement.value = newSecondary
        viewModelScope.launch {
            repository.updateElementLoadout(element, newSecondary)
        }
    }

    fun cycleSecondaryElement() {
        val primary = playableElement()
        val choices = unlockedElements().filter { it != primary }
        if (choices.isEmpty()) return
        val idx = choices.indexOf(_secondaryElement.value)
        val next = choices[(idx + 1) % choices.size]
        _secondaryElement.value = next
        viewModelScope.launch {
            repository.updateElementLoadout(primary, next)
        }
    }

    fun cycleArenaTheme() {
        val next = _arenaTheme.value.next()
        _arenaTheme.value = next
        viewModelScope.launch {
            repository.updatePreferredArena(next)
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
        robeStyle: RobeStyle,
        handGlowStyle: HandGlowStyle,
        activeTitle: BenderTitle,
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

    fun claimDailyTrial(trialIndex: Int) {
        val profile = currentProfile() ?: return
        val rewardEl = playableElement()
        viewModelScope.launch {
            val res = repository.claimDailyTrial(trialIndex, rewardEl, profile)
            res.onSuccess { rewardXp ->
                if (rewardXp > 0L) {
                    _statusMessage.value = "TRIAL CLAIMED! +$rewardXp ${rewardEl.displayName.uppercase()} XP"
                }
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Could not claim daily trial."
            }
        }
    }

    fun onDojoTrialCompleted() {
        val profile = currentProfile() ?: return
        if (profile.dojoTrialDone) return
        val rewardEl = playableElement()
        viewModelScope.launch {
            val res = repository.recordDojoTrialCompleted(rewardEl, profile)
            res.onSuccess { rewardXp ->
                if (rewardXp > 0L) {
                    _statusMessage.value = "DOJO MASTERY COMPLETE! +$rewardXp ${rewardEl.displayName.uppercase()} XP"
                }
            }
        }
    }

    private fun currentRobe(): RobeStyle = RobeStyle.fromRaw(currentProfile()?.robeStyle)

    private fun currentGlow(): HandGlowStyle = HandGlowStyle.fromRaw(currentProfile()?.handGlowStyle)

    private fun currentPerkStats(): ElementPerkStats = ElementPerkStats.fromProfile(currentProfile())

    private fun playableElement(): ElementType {
        val current = _selectedElement.value
        return if (canUse(current)) current else ElementType.FIRE.also { _selectedElement.value = it }
    }

    private fun playableSecondary(primary: ElementType): ElementType {
        val resolved = resolveSecondary(primary, _secondaryElement.value)
        if (_secondaryElement.value != resolved) _secondaryElement.value = resolved
        return resolved
    }

    fun startSoloDuel() {
        val playerEl = playableElement()
        val secEl = playableSecondary(playerEl)
        val candidates = ElementType.entries.filter { it != playerEl }
        val oppEl = candidates.random()
        duelIdCounter++
        _remoteDuelState.value = null
        _activeDuel.value = ActiveDuelConfig(
            duelId = duelIdCounter,
            isPvp = false,
            isHost = true,
            playerElement = playerEl,
            secondaryElement = secEl,
            opponentElement = oppEl,
            opponentName = "AI ${_aiDifficulty.value.label}",
            aiDifficulty = _aiDifficulty.value,
            arenaTheme = _arenaTheme.value,
            perkStats = currentPerkStats(),
            playerRobe = currentRobe(),
            playerHandGlow = currentGlow(),
        )
        _screen.value = GameScreen.DUEL
    }

    fun startPracticeDojo() {
        val playerEl = playableElement()
        val secEl = playableSecondary(playerEl)
        val oppEl = ElementType.entries.firstOrNull { it != playerEl } ?: ElementType.EARTH
        duelIdCounter++
        _remoteDuelState.value = null
        _activeDuel.value = ActiveDuelConfig(
            duelId = duelIdCounter,
            isPvp = false,
            isHost = true,
            playerElement = playerEl,
            secondaryElement = secEl,
            opponentElement = oppEl,
            opponentName = "Dummy",
            aiDifficulty = AiDifficulty.MASTER,
            isPractice = true,
            arenaTheme = _arenaTheme.value,
            perkStats = currentPerkStats(),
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
        val name = currentProfile()?.displayName ?: defaultDisplayName
        val element = playableElement()
        val arena = _arenaTheme.value
        viewModelScope.launch {
            val res = repository.createRoom(name, element, arena)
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
        val name = currentProfile()?.displayName ?: defaultDisplayName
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
        val secEl = playableSecondary(playerEl)
        val oppEl = if (isHost) ElementType.fromRaw(room.guestElement) else ElementType.fromRaw(room.hostElement)
        val oppName = if (isHost) (room.guestName ?: "Challenger") else room.hostName
        val startZ = if (isHost) 10.5f else -10.5f
        val startYaw = if (isHost) 0f else Math.PI.toFloat()
        val roomArena = ArenaTheme.fromRaw(room.arenaId)

        duelIdCounter++
        _remoteDuelState.value = null
        _activeDuel.value = ActiveDuelConfig(
            duelId = duelIdCounter,
            isPvp = true,
            isHost = isHost,
            roomCode = room.roomCode,
            playerElement = playerEl,
            secondaryElement = secEl,
            opponentElement = oppEl,
            opponentName = oppName,
            arenaTheme = roomArena,
            perkStats = currentPerkStats(),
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

    fun onMatchFinished(summary: MatchResultSummary) {
        val config = _activeDuel.value ?: return
        if (config.isPractice) return
        val before = currentProfile()
        val airWasLocked = before != null && !ElementType.AIR.isUnlocked(before.wins, before.totalXp)
        val prevPrimaryLv = before?.let { ElementMastery.levelForXp(xpForElement(it, config.playerElement)) } ?: 1

        viewModelScope.launch {
            val res = repository.recordMatchResult(
                primaryElement = config.playerElement,
                secondaryElement = config.secondaryElement,
                swappedDuringMatch = summary.swappedDuringMatch,
                won = summary.won,
                xpEarned = summary.xpEarned,
                reactionsCount = summary.reactionsCount,
                reflectsCount = summary.reflectsCount,
                currentProfile = before,
            )
            val streakBonus = res.getOrDefault(0L)
            if (before != null) {
                val totalGain = summary.xpEarned + streakBonus
                val primaryGain = if (summary.swappedDuringMatch && config.secondaryElement != config.playerElement) {
                    (totalGain * 70L) / 100L
                } else totalGain
                val newWins = before.wins + if (summary.won) 1L else 0L
                val newTotalXp = before.totalXp + totalGain
                val newPrimaryLv = ElementMastery.levelForXp(xpForElement(before, config.playerElement) + primaryGain)

                when {
                    airWasLocked && ElementType.AIR.isUnlocked(newWins, newTotalXp) -> {
                        _statusMessage.value = "NEW ELEMENT UNLOCKED: AIR!"
                    }
                    newPrimaryLv > prevPrimaryLv -> {
                        val unlockedPerk = ElementMastery.perksFor(config.playerElement)
                            .firstOrNull { it.levelRequired in (prevPrimaryLv + 1)..newPrimaryLv }
                        _statusMessage.value = if (unlockedPerk != null) {
                            "${config.playerElement.displayName.uppercase()} LV.$newPrimaryLv • PERK UNLOCKED: ${unlockedPerk.title.uppercase()}!"
                        } else {
                            "${config.playerElement.displayName.uppercase()} REACHED LV.$newPrimaryLv!"
                        }
                    }
                    streakBonus > 0L -> {
                        _statusMessage.value = "WIN STREAK BONUS: +$streakBonus XP!"
                    }
                }
            }

            if (config.isPvp && config.roomCode != null) {
                val room = _waitingRoom.value
                val winnerUid = if (summary.won) currentUserId else {
                    if (config.isHost) (room?.guestUid ?: currentUserId) else (room?.hostUid ?: currentUserId)
                }
                val hostHp = if (config.isHost) summary.playerHp else summary.opponentHp
                val guestHp = if (config.isHost) summary.opponentHp else summary.playerHp
                repository.finishRoom(config.roomCode, winnerUid, hostHp, guestHp)
            }
        }
    }

    private fun xpForElement(profile: BenderProfile, element: ElementType): Long = when (element) {
        ElementType.FIRE -> profile.fireXp
        ElementType.WATER -> profile.waterXp
        ElementType.EARTH -> profile.earthXp
        ElementType.AIR -> profile.airXp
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
