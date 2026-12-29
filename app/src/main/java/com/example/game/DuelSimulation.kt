package com.example.game

import com.example.data.LiveDuelState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class ProjectileSlot {
    var active = false
    var fromPlayer = true
    var element = ElementType.FIRE
    var isArc = false
    var reflected = false
    var x = 0f; var y = 0f; var z = 0f
    var vx = 0f; var vy = 0f; var vz = 0f
    var radius = 0.38f
    var damage = 12
    var knockback = 7f
    var life = 0f
    var trailTimer = 0f
    // Ring buffer for smooth camera-facing anime elemental ribbon trails (zero-GC)
    val trailX = FloatArray(DuelSimulation.TRAIL_LEN)
    val trailY = FloatArray(DuelSimulation.TRAIL_LEN)
    val trailZ = FloatArray(DuelSimulation.TRAIL_LEN)
    var trailHead = 0
    var trailCount = 0
    var trailSampleTimer = 0f
}

class BarrierSlot {
    var active = false
    var fromPlayer = true
    var element = ElementType.EARTH
    var x = 0f; var y = 0f; var z = 0f
    var dirX = 0f; var dirZ = -1f
    var yaw = 0f
    var halfWidth = 2.0f
    var halfDepth = 0.42f
    var targetHeight = 2.65f
    var currentHeight = 0.1f
    var hp = 50f
    var maxHp = 50f
    var life = 0f
    var hitFlash = 0f
}

class ShockwaveSlot {
    var active = false
    var element = ElementType.FIRE
    var x = 0f; var y = 0f; var z = 0f
    var radius = 0.5f
    var maxRadius = 7.0f
    var life = 0f
    var duration = 0.45f
    var isClash = false
}

class ParticleSlot {
    var active = false
    var x = 0f; var y = 0f; var z = 0f
    var vx = 0f; var vy = 0f; var vz = 0f
    var size = 0.35f
    var r = 1f; var g = 0.6f; var b = 0.2f
    var alpha = 1f
    var life = 0f
    var maxLife = 0.5f
    var gravity = 0f
    var kind = 0f // 0=FIRE, 1=WATER, 2=EARTH, 3=AIR, 4=IMPACT_STAR
}

data class HudSnapshot(
    val playerHp: Int = 100,
    val opponentHp: Int = 100,
    val matchTimeSec: Float = 0f,
    val isDeflecting: Boolean = false,
    val isThirdPerson: Boolean = false,
    val dashReadyFrac: Float = 1f,
    val wallReadyFrac: Float = 1f,
    val slamReadyFrac: Float = 1f,
    val clashCount: Int = 0,
    val reflectCount: Int = 0,
    val bannerText: String? = null,
    val bannerAccent: ElementType? = null,
    val matchEnded: Boolean = false,
    val playerWon: Boolean = false,
    val xpEarned: Long = 0L,
    val playerOnHighGround: Boolean = false,
    val gesturesUsed: Int = 0,
    val isFlying: Boolean = false,
    val flightEnergy: Float = 1f,
    val playerStatus: ElementStatus = ElementStatus.NONE,
    val opponentStatus: ElementStatus = ElementStatus.NONE,
    val avatarCharge: Float = 0f,
    val avatarActive: Boolean = false,
    val oppAvatarActive: Boolean = false,
    val comboCount: Int = 0,
    val playerHitFlash: Float = 0f,
    val practiceHits: Int = 0,
    val cutIn: CutInBanner? = null,
    val reactionCount: Int = 0,
    val ultimateCharge: Float = 0f,
    val maxCombo: Int = 0,
    val comboGrade: String = "C",
    val propsBroken: Int = 0,
    val damageDealt: Int = 0,
    val ultimatesUsed: Int = 0,
    val matchRank: String = "C",
    val activeElement: ElementType = ElementType.FIRE,
    val secondaryElement: ElementType = ElementType.WATER,
    val swapReadyFrac: Float = 1f,
    val swappedDuringMatch: Boolean = false,
    val dojoBoltDone: Boolean = false,
    val dojoSweepDone: Boolean = false,
    val dojoWallDone: Boolean = false,
    val dojoSlamDone: Boolean = false,
    val dojoSwapDone: Boolean = false,
    val dojoFlightOrDeflectDone: Boolean = false,
    val dojoAllDone: Boolean = false,
)

data class MatchResultSummary(
    val won: Boolean,
    val playerHp: Int,
    val opponentHp: Int,
    val xpEarned: Long,
    val reactionsCount: Int,
    val reflectsCount: Int,
    val swappedDuringMatch: Boolean,
)

class PracticeDummy(
    val x: Float,
    val z: Float,
    val element: ElementType,
) {
    var y = ArenaGeometry.getArenaHeight(x, z)
    var hitFlash = 0f
    var wobble = 0f
    var wobbleVel = 0f
    var wobbleDirX = 0f
    var wobbleDirZ = 1f
}

data class LocalSyncPacket(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val hp: Int,
    val element: ElementType,
    val stance: BenderStance,
    val actionSeq: Long,
    val actionType: SpellAction,
    val aimX: Float,
    val aimY: Float,
    val aimZ: Float,
)

class DuelSimulation(
    var playerElement: ElementType,
    var opponentElement: ElementType,
    val isPvp: Boolean,
    val isHost: Boolean = true,
    val aiDifficulty: AiDifficulty = AiDifficulty.MASTER,
    val isPractice: Boolean = false,
    val playerRobe: RobeStyle = RobeStyle.INDIGO,
    val playerHandGlow: HandGlowStyle = HandGlowStyle.ELEMENTAL,
    var secondaryElement: ElementType = ElementType.entries.first { it != playerElement },
    val arenaTheme: ArenaTheme = ArenaTheme.SKY_TEMPLE,
    val perkStats: ElementPerkStats = ElementPerkStats(),
    private val soundAndHaptics: SoundAndHaptics? = null,
    private val onHudSnapshot: (HudSnapshot) -> Unit = {},
    private val onSyncPacket: (LocalSyncPacket) -> Unit = {},
    private val onMatchFinished: (MatchResultSummary) -> Unit = {},
) {
    companion object {
        const val MAX_PROJECTILES = 48
        const val TRAIL_LEN = 12
        const val MAX_BARRIERS = 8
        const val MAX_SHOCKWAVES = 12
        const val MAX_PARTICLES = 320
        const val MAX_DECALS = 28
        const val MAX_ULTIMATES = 4
        const val MAX_DAMAGE_POPS = 16
        const val MAX_HP = 100
        const val MOVE_SPEED = 7.4f
        const val DASH_SPEED = 20.5f
    }

    init {
        ArenaGeometry.activeTheme = arenaTheme
    }

    val primaryElement: ElementType = playerElement
    val navGrid = ArenaNavGrid(arenaTheme)
    val projectiles = Array(MAX_PROJECTILES) { ProjectileSlot() }
    val barriers = Array(MAX_BARRIERS) { BarrierSlot() }
    val shockwaves = Array(MAX_SHOCKWAVES) { ShockwaveSlot() }
    val particles = Array(MAX_PARTICLES) { ParticleSlot() }
    val decals = Array(MAX_DECALS) { GroundDecalSlot() }
    val ultimates = Array(MAX_ULTIMATES) { UltimateSlot() }
    val damagePops = Array(MAX_DAMAGE_POPS) { DamagePopSlot() }
    val props: Array<DestructiblePropSlot> = buildDestructibleProps()

    // Actor positions (zero-GC FloatArray(3))
    val playerPos = floatArrayOf(0f, 0f, if (isPvp && !isHost) -10.5f else 10.5f)
    val playerVel = floatArrayOf(0f, 0f, 0f)
    var playerYaw = if (isPvp && !isHost) PI.toFloat() else 0f
    var playerHp = MAX_HP
    var playerStance = BenderStance.IDLE
    var playerAnimTimer = 0f
    var playerHitFlash = 0f
    var playerDashTimer = 0f
    var playerDashCd = 0f
    var playerBoltCd = 0f
    var playerArcCd = 0f
    var playerWallCd = 0f
    var playerSlamCd = 0f
    var playerSwapCd = 0f
    private var currentSwapMaxCd = 1.6f
    private var currentDashMaxCd = 1.15f
    private var currentWallMaxCd = playerElement.wallCooldown
    var swappedDuringMatch = false
    @Volatile var paused: Boolean = false
    var dojoBoltDone = false
    var dojoSweepDone = false
    var dojoWallDone = false
    var dojoSlamDone = false
    var dojoSwapDone = false
    var dojoFlightOrDeflectDone = false
    val dojoAllDone: Boolean
        get() = dojoBoltDone && dojoSweepDone && dojoWallDone && dojoSlamDone && dojoSwapDone && dojoFlightOrDeflectDone
    var playerDeflecting = false
    var playerLastHitWhileDeflectingTime = -10f
    var playerStanceHandSign = 1f
    var thirdPerson = false
    var playerFlying = false
    var playerFlightEnergy = 1.0f
    var playerFlightAltitude = 0f
    private var playerFlightSparkTimer = 0f
    private var oppFlightSparkTimer = 0f
    private var barrierFxTimer = 0f

    // Elemental status effects (compact, crisp, 2.8s duration)
    var playerStatus = ElementStatus.NONE
    var playerStatusTimer = 0f
    private var playerBurnTick = 0f
    var oppStatus = ElementStatus.NONE
    var oppStatusTimer = 0f
    private var oppBurnTick = 0f

    // Chargeable Avatar State / Elemental Surge (0f..1f)
    var playerAvatarCharge = 0f
    var playerAvatarTimer = 0f
    val playerAvatarActive: Boolean get() = playerAvatarTimer > 0f
    var playerUltimateCharge = if (isPractice) 0.72f else 0.25f
    var oppAvatarCharge = 0f
    var oppAvatarTimer = 0f
    val oppAvatarActive: Boolean get() = oppAvatarTimer > 0f

    // Impact juice: hitstop freeze-frame, dramatic slow-mo cut-in, FOV kick, dynamic scene point light
    var hitstopTimer = 0f
    var slowMoTimer = 0f
    var cutInBanner: CutInBanner? = null
    private var cutInTimer = 0f
    private var cutInSeq = 0L
    var reactionCount = 0
    var maxCombo = 0
    var propsBroken = 0
    var ultimatesUsed = 0
    var fovKick = 0f
    val dynamicLightPos = floatArrayOf(0f, 3.5f, 0f)
    val dynamicLightColor = floatArrayOf(1f, 0.72f, 0.32f)
    var dynamicLightIntensity = 1.6f

    val oppPos = floatArrayOf(0f, 0f, if (isPvp && !isHost) 10.5f else -10.5f)
    val oppVel = floatArrayOf(0f, 0f, 0f)
    val oppTargetPos = floatArrayOf(oppPos[0], oppPos[1], oppPos[2])
    var oppYaw = if (isPvp && !isHost) 0f else PI.toFloat()
    var oppHp = MAX_HP
    var oppStance = BenderStance.IDLE
    var oppAnimTimer = 0f
    var oppHitFlash = 0f
    var oppDashTimer = 0f
    var oppDeflecting = false
    var oppFlying = false
    var oppFlightEnergy = 1.0f
    var oppFlightAltitude = 0f
    var oppDummyWobble = 0f
    private var oppDummyWobbleVel = 0f
    var practiceHits = 0
    val sideDummies = arrayOf(
        PracticeDummy(-6.2f, -2.0f, ElementType.WATER),
        PracticeDummy(6.2f, -2.0f, ElementType.EARTH),
    )

    // Camera effects
    var screenShake = 0f
    var simTime = 0f
    var matchEnded = false
    var playerWon = false
    var clashCount = 0
    var reflectCount = 0
    var comboCount = 0
    var damageDealt = 0
    var gesturesUsed = 0
    private var hudTimer = 0f
    private var syncTimer = 0f
    private var ambientTimer = 0f
    private var bannerText: String? = null
    private var bannerAccent: ElementType? = null
    private var bannerTimer = 0f

    // Input state (updated from UI/touch thread, volatile for safe cross-thread read)
    @Volatile var moveInputRight = 0f
    @Volatile var moveInputForward = 0f
    @Volatile var desktopYawDelta = 0f

    // Network action sequencing
    private var localActionSeq = 0L
    private var lastLocalAction = SpellAction.NONE
    private var lastAimX = 0f; private var lastAimY = 0f; private var lastAimZ = -1f
    private var lastRemoteActionSeq = 0L

    // AI Master Bot state
    private var aiDecisionTimer = 0.6f
    private var aiWallCd = 2.0f
    private var aiSlamCd = 3.2f
    private var aiArcCd = 1.6f
    private var aiDashCd = 2.5f
    private var aiFlightCd = 4.0f
    private var aiComboFollowupTimer = 0f
    private var aiStrafeDir = 1f
    private var aiStrafeSwapTimer = 1.8f
    private val aiWaypoint = FloatArray(2)
    private var navDirty = true

    // Lock for gesture commands queued from UI/GL touch thread
    private val pendingLock = Any()
    private val pendingActions = ArrayList<() -> Unit>(8)

    init {
        if (isPractice) {
            oppPos[0] = 0f; oppPos[2] = -2.0f
            playerPos[0] = 0f; playerPos[2] = 9.5f
            playerYaw = 0f
            oppYaw = 0f
        }
        playerPos[1] = ArenaGeometry.getArenaHeight(playerPos[0], playerPos[2], arenaTheme)
        oppPos[1] = ArenaGeometry.getArenaHeight(oppPos[0], oppPos[2], arenaTheme)
        showBanner(if (isPractice) "DOJO PRACTICE" else "${arenaTheme.displayName.uppercase()}!", playerElement, 1.35f)
    }

    fun queueDash(rightNorm: Float, forwardNorm: Float) {
        synchronized(pendingLock) {
            pendingActions.add { triggerPlayerDash(rightNorm, forwardNorm) }
        }
    }

    fun queueBolt() {
        synchronized(pendingLock) {
            pendingActions.add { triggerPlayerBolt() }
        }
    }

    fun queueSweep(sweepRight: Boolean) {
        synchronized(pendingLock) {
            pendingActions.add { triggerPlayerSweep(sweepRight) }
        }
    }

    fun queueWall() {
        synchronized(pendingLock) {
            pendingActions.add { triggerPlayerWall() }
        }
    }

    fun queueShockwave() {
        synchronized(pendingLock) {
            pendingActions.add { triggerPlayerShockwave() }
        }
    }

    fun queueDeflect(active: Boolean) {
        synchronized(pendingLock) {
            pendingActions.add { setPlayerDeflect(active) }
        }
    }

    fun queueFlightToggle() {
        synchronized(pendingLock) {
            pendingActions.add { applyPlayerFlight(!playerFlying) }
        }
    }

    fun queueFlight(active: Boolean) {
        synchronized(pendingLock) {
            pendingActions.add { applyPlayerFlight(active) }
        }
    }

    fun queueAvatarState() {
        synchronized(pendingLock) {
            pendingActions.add { triggerPlayerAvatarState() }
        }
    }

    fun queueUltimate() {
        synchronized(pendingLock) {
            pendingActions.add { triggerPlayerUltimate() }
        }
    }

    fun queueElementSwap() {
        synchronized(pendingLock) {
            pendingActions.add { triggerPlayerElementSwap() }
        }
    }

    private fun triggerPlayerElementSwap() {
        if (matchEnded || playerSwapCd > 0f || secondaryElement == playerElement) return
        val prev = playerElement
        playerElement = secondaryElement
        secondaryElement = prev
        val swapCd = 1.6f * perkStats.airSwapCdMult
        currentSwapMaxCd = swapCd
        playerSwapCd = swapCd
        swappedDuringMatch = true
        dojoSwapDone = true
        gesturesUsed++
        playerStance = BenderStance.SWEEP
        playerAnimTimer = 0.24f
        soundAndHaptics?.playCast(playerElement)
        spawnBurst(playerPos[0], playerPos[1] + 1.25f, playerPos[2], playerElement, 22, 8.8f)
        spawnShockwaveRing(playerPos[0], playerPos[1] + 0.35f, playerPos[2], playerElement, 3.4f, false)
        setDynamicGlow(playerPos[0], playerPos[1] + 1.45f, playerPos[2], playerElement.glGlowR, playerElement.glGlowG, playerElement.glGlowB, 4.6f)
        showBanner("${playerElement.displayName.uppercase()} STANCE!", playerElement, 0.85f)
        sendSyncPacket(SpellAction.NONE)
        emitHud(force = true)
    }

    private fun triggerPlayerUltimate() {
        if (matchEnded || playerUltimateCharge < 1f) return
        playerUltimateCharge = 0f
        ultimatesUsed++
        gesturesUsed++
        playerStance = BenderStance.SWEEP
        playerAnimTimer = 0.55f
        val aim = computePlayerAim()
        spawnUltimate(fromPlayer = true, element = playerElement, origin = playerPos, dirX = aim[0], dirZ = aim[2])
        emitHud(force = true)
    }

    private fun triggerPlayerAvatarState() {
        if (matchEnded || playerAvatarActive || playerAvatarCharge < 1f) return
        playerAvatarCharge = 0f
        playerAvatarTimer = 6.0f
        playerFlightEnergy = 1f
        playerStatus = ElementStatus.NONE
        playerStatusTimer = 0f
        gesturesUsed++
        // Unleash immediate golden elemental nova knocking back & clearing projectiles!
        clearEnemyProjectilesNear(playerPos[0], playerPos[2], 7.5f, fromPlayer = true)
        triggerShockwave(true, playerElement, playerPos, isUltimate = true)
        fovKick = 12f
        hitstopTimer = 0.065f
        screenShake = 0.78f
        soundAndHaptics?.playAvatarState()
        // Auto-unleash signature Elemental Ultimate (Flame Dragon / Water Dragon / Meteor / Typhoon)!
        val aim = computePlayerAim()
        ultimatesUsed++
        spawnUltimate(fromPlayer = true, element = playerElement, origin = playerPos, dirX = aim[0], dirZ = aim[2], triggerBanner = false)
        val elKanji = ElementUltimateMeta.forElement(playerElement).kanji
        triggerCutIn(
            kanji = elKanji,
            title = "AVATAR STATE",
            subtitle = ElementUltimateMeta.forElement(playerElement).title,
            color = androidx.compose.ui.graphics.Color(1.0f, 0.86f, 0.30f),
            isUltimate = true,
            durationSec = 1.18f,
            slowMoSec = 0.65f,
        )
        setDynamicGlow(playerPos[0], playerPos[1] + 1.8f, playerPos[2], 1.0f, 0.88f, 0.36f, 7.2f)
        sendSyncPacket(SpellAction.SHOCKWAVE)
        emitHud(force = true)
    }

    private fun applyPlayerFlight(active: Boolean) {
        if (matchEnded) {
            playerFlying = false
            return
        }
        if (active && (playerFlightEnergy > 0.14f || playerAvatarActive)) {
            if (!playerFlying) {
                playerFlying = true
                playerStance = BenderStance.FLY
                dojoFlightOrDeflectDone = true
                gesturesUsed++
                soundAndHaptics?.playFlightIgnite()
                showBanner("FLIGHT!", playerElement, 0.7f)
                fovKick = (fovKick + 4.5f).coerceAtMost(12f)
                spawnBurst(playerPos[0], playerPos[1] + 0.4f, playerPos[2], playerElement, 18, 9f, gravity = -3f)
            }
        } else if (!active && playerFlying) {
            playerFlying = false
            if (playerStance == BenderStance.FLY) playerStance = BenderStance.IDLE
        }
        emitHud(force = true)
    }

    fun toggleCameraMode(): Boolean {
        thirdPerson = !thirdPerson
        emitHud(force = true)
        return thirdPerson
    }

    fun applyRemoteState(state: LiveDuelState) {
        if (!isPvp) return
        synchronized(pendingLock) {
            pendingActions.add {
                oppTargetPos[0] = state.x.toFloat()
                oppTargetPos[1] = state.y.toFloat()
                oppTargetPos[2] = state.z.toFloat()
                oppYaw = state.yaw.toFloat()
                oppHp = state.hp.toInt().coerceIn(0, MAX_HP)
                opponentElement = ElementType.fromRaw(state.element)
                oppStance = BenderStance.fromRaw(state.stance)
                oppDeflecting = oppStance == BenderStance.DEFLECT
                if (state.actionSeq > lastRemoteActionSeq) {
                    lastRemoteActionSeq = state.actionSeq
                    val action = SpellAction.fromRaw(state.actionType)
                    val ax = state.actionAimX.toFloat()
                    val ay = state.actionAimY.toFloat()
                    val az = state.actionAimZ.toFloat()
                    when (action) {
                        SpellAction.BOLT -> spawnBolt(false, opponentElement, oppPos, ax, ay, az, false)
                        SpellAction.SWEEP -> spawnSweep(false, opponentElement, oppPos, ax, az)
                        SpellAction.WALL -> spawnBarrier(false, opponentElement, oppPos, ax, az)
                        SpellAction.SHOCKWAVE -> triggerShockwave(false, opponentElement, oppPos)
                        SpellAction.REFLECT -> {
                            soundAndHaptics?.playReflect()
                            spawnBurst(oppPos[0], oppPos[1] + 1.4f, oppPos[2], opponentElement, 16, 7f)
                        }
                        SpellAction.NONE -> {}
                    }
                }
                if (oppHp <= 0 && !matchEnded) {
                    finishMatch(true)
                }
            }
        }
    }

    fun step(rawDt: Float) {
        if (paused && !isPvp) return
        val clampedDt = rawDt.coerceIn(0.001f, 0.045f)
        // Drain queued input actions on GL simulation thread even during brief hitstop
        synchronized(pendingLock) {
            if (pendingActions.isNotEmpty()) {
                for (i in 0 until pendingActions.size) {
                    pendingActions[i].invoke()
                }
                pendingActions.clear()
            }
        }

        // Crisp impact hitstop freeze-frame + anime slow-mo cut-in curve!
        val dt = when {
            hitstopTimer > 0f -> {
                hitstopTimer = (hitstopTimer - clampedDt).coerceAtLeast(0f)
                clampedDt * 0.14f
            }
            slowMoTimer > 0f -> {
                slowMoTimer = (slowMoTimer - clampedDt).coerceAtLeast(0f)
                val easeOut = (1f - (slowMoTimer / 0.65f)).coerceIn(0f, 1f)
                clampedDt * (0.24f + easeOut * 0.56f)
            }
            else -> clampedDt
        }
        simTime += dt

        if (cutInTimer > 0f) {
            cutInTimer -= clampedDt
            if (cutInTimer <= 0f) {
                cutInBanner = null
            }
        }

        if (bannerTimer > 0f) {
            bannerTimer -= clampedDt
            if (bannerTimer <= 0f) {
                bannerText = null
                bannerAccent = null
            }
        }

        screenShake = (screenShake - clampedDt * 2.6f).coerceAtLeast(0f)
        fovKick = (fovKick - clampedDt * 18f).coerceAtLeast(0f)
        dynamicLightIntensity = (dynamicLightIntensity - clampedDt * 4.5f).coerceAtLeast(1.3f)
        if (playerAvatarActive) {
            playerAvatarTimer = (playerAvatarTimer - dt).coerceAtLeast(0f)
            playerFlightEnergy = 1f
            setDynamicGlow(playerPos[0], playerPos[1] + 1.8f, playerPos[2], 1.0f, 0.86f, 0.34f, 4.8f)
        } else if (!matchEnded) {
            playerAvatarCharge = (playerAvatarCharge + dt * if (isPractice) 0.095f else 0.032f).coerceAtMost(1f)
            playerUltimateCharge = (playerUltimateCharge + dt * if (isPractice) 0.14f else 0.048f).coerceAtMost(1f)
            if (isPractice) playerFlightEnergy = (playerFlightEnergy + dt * 0.35f).coerceAtMost(1f)
            if (dynamicLightIntensity <= 1.5f) {
                dynamicLightPos[0] = playerPos[0] * 0.5f + oppPos[0] * 0.5f
                dynamicLightPos[1] = 3.6f + sin(simTime * 1.8f) * 0.4f
                dynamicLightPos[2] = playerPos[2] * 0.5f + oppPos[2] * 0.5f
                dynamicLightColor[0] = playerElement.glGlowR
                dynamicLightColor[1] = playerElement.glGlowG
                dynamicLightColor[2] = playerElement.glGlowB
            }
        }
        if (oppAvatarActive) {
            oppAvatarTimer = (oppAvatarTimer - dt).coerceAtLeast(0f)
            oppFlightEnergy = 1f
        } else if (!matchEnded && !isPvp && !isPractice) {
            oppAvatarCharge = (oppAvatarCharge + dt * (0.018f + 0.010f * aiDifficulty.ordinal)).coerceAtMost(1f)
        }

        updateStatusEffects(dt)

        playerHitFlash = (playerHitFlash - clampedDt * 3.5f).coerceAtLeast(0f)
        oppHitFlash = (oppHitFlash - clampedDt * 3.5f).coerceAtLeast(0f)
        if (playerAnimTimer > 0f) {
            playerAnimTimer -= dt
            if (playerAnimTimer <= 0f && !playerDeflecting) {
                playerStance = if (playerFlying) BenderStance.FLY else BenderStance.IDLE
            }
        }
        if (oppAnimTimer > 0f) {
            oppAnimTimer -= dt
            if (oppAnimTimer <= 0f && !oppDeflecting) {
                oppStance = if (oppFlying) BenderStance.FLY else BenderStance.IDLE
            }
        }

        playerBoltCd = (playerBoltCd - dt).coerceAtLeast(0f)
        playerArcCd = (playerArcCd - dt).coerceAtLeast(0f)
        playerWallCd = (playerWallCd - dt).coerceAtLeast(0f)
        playerSlamCd = (playerSlamCd - dt).coerceAtLeast(0f)
        playerDashCd = (playerDashCd - dt).coerceAtLeast(0f)
        playerSwapCd = (playerSwapCd - dt).coerceAtLeast(0f)

        if (!matchEnded) {
            updatePlayerMovement(dt)
            when {
                isPractice -> updatePracticeDummies(dt)
                isPvp -> {
                    // Smooth interpolation towards remote peer (preserve airborne Y!)
                    val lerp = (dt * 12f).coerceAtMost(1f)
                    oppPos[0] += (oppTargetPos[0] - oppPos[0]) * lerp
                    oppPos[2] += (oppTargetPos[2] - oppPos[2]) * lerp
                    val targetY = maxOf(ArenaGeometry.getArenaHeight(oppPos[0], oppPos[2]), oppTargetPos[1])
                    oppPos[1] += (targetY - oppPos[1]) * lerp
                    if (oppStance == BenderStance.FLY) {
                        oppFlightSparkTimer -= dt
                        if (oppFlightSparkTimer <= 0f) {
                            oppFlightSparkTimer = 0.03f
                            spawnThrusterSparks(oppPos[0], oppPos[1] + 1.05f, oppPos[2], oppYaw, opponentElement)
                        }
                    }
                }
                else -> updateAiBot(dt)
            }
        }

        if (navDirty) {
            rebuildNavObstacles()
            navDirty = false
        }

        updateBarriers(dt)
        updateProjectiles(dt)
        updateUltimates(dt)
        updateProps(dt)
        updateDecals(dt)
        updateDamagePops(dt)
        updateShockwaves(dt)
        updateParticles(dt)
        spawnAmbientArenaParticles(dt)
        spawnBarrierAmbientParticles(dt)

        hudTimer += dt
        if (hudTimer >= 0.06f) {
            hudTimer = 0f
            emitHud(force = false)
        }

        if (isPvp && !matchEnded) {
            syncTimer += dt
            if (syncTimer >= 0.085f) {
                syncTimer = 0f
                sendSyncPacket(SpellAction.NONE)
            }
        }
    }

    private fun updatePlayerMovement(dt: Float) {
        // Auto-locked orbital facing toward opponent with subtle desktop yaw option
        val toOppX = oppPos[0] - playerPos[0]
        val toOppZ = oppPos[2] - playerPos[2]
        val targetYaw = atan2(-toOppX, -toOppZ)
        val deltaYaw = wrapAngle(targetYaw - playerYaw)
        playerYaw += deltaYaw * (dt * 9.5f).coerceAtMost(1f) + desktopYawDelta
        desktopYawDelta = 0f

        val fwdX = -sin(playerYaw)
        val fwdZ = -cos(playerYaw)
        val rightX = cos(playerYaw)
        val rightZ = -sin(playerYaw)

        if (playerDashTimer > 0f) {
            playerDashTimer -= dt
            playerPos[0] += playerVel[0] * dt
            playerPos[2] += playerVel[2] * dt
            if (Random.nextFloat() < 0.7f) {
                spawnParticle(
                    playerPos[0], playerPos[1] + 0.9f, playerPos[2],
                    (Random.nextFloat() - 0.5f) * 2f, 0.8f, (Random.nextFloat() - 0.5f) * 2f,
                    0.24f, playerElement.glR, playerElement.glG, playerElement.glB, 0.35f
                )
            }
        } else {
            val moveR = moveInputRight.coerceIn(-1f, 1f)
            val moveF = moveInputForward.coerceIn(-1f, 1f)
            val mag = hypot(moveR, moveF)
            val chillFactor = if (playerStatus == ElementStatus.CHILL) 0.68f else 1f
            val avatarBoost = if (playerAvatarActive) 1.24f else 1f
            val airAgilityBoost = if (playerElement == ElementType.AIR) perkStats.airMoveSpeedMult else 1f
            val speedScale = when {
                playerDeflecting -> 0.42f
                playerFlying -> 1.42f
                else -> 1f
            } * chillFactor * avatarBoost * airAgilityBoost
            val vx = (rightX * moveR + fwdX * moveF) * (if (mag > 1f) 1f / mag else 1f) * MOVE_SPEED * speedScale
            val vz = (rightZ * moveR + fwdZ * moveF) * (if (mag > 1f) 1f / mag else 1f) * MOVE_SPEED * speedScale
            playerVel[0] = playerVel[0] * 0.72f + vx * 0.28f
            playerVel[2] = playerVel[2] * 0.72f + vz * 0.28f
            playerPos[0] += playerVel[0] * dt
            playerPos[2] += playerVel[2] * dt
        }

        // Iron Man temporary dual-hand flight energy & altitude physics!
        if (playerFlying) {
            if (!playerAvatarActive) {
                val airEff = if (playerElement == ElementType.AIR || secondaryElement == ElementType.AIR) {
                    perkStats.airFlightEfficiencyMult
                } else 1f
                playerFlightEnergy = (playerFlightEnergy - dt * 0.25f * airEff).coerceAtLeast(0f)
            }
            if (playerFlightEnergy <= 0f) {
                playerFlying = false
                if (playerStance == BenderStance.FLY) playerStance = BenderStance.IDLE
            } else {
                val targetAlt = 5.4f + sin(simTime * 3.8f) * 0.28f
                playerFlightAltitude += (targetAlt - playerFlightAltitude) * (dt * 4.2f).coerceAtMost(1f)
                playerFlightSparkTimer -= dt
                if (playerFlightSparkTimer <= 0f) {
                    playerFlightSparkTimer = 0.024f
                    spawnThrusterSparks(
                        playerPos[0],
                        playerPos[1] + 1.02f,
                        playerPos[2],
                        playerYaw,
                        playerElement
                    )
                }
            }
        } else {
            playerFlightAltitude = (playerFlightAltitude - dt * 8.2f).coerceAtLeast(0f)
            if (playerFlightAltitude <= 0.05f) {
                playerFlightEnergy = (playerFlightEnergy + dt * 0.22f).coerceAtMost(1f)
            }
        }

        ArenaGeometry.resolveStaticCollision(playerPos)
        // Add airborne altitude cleanly above ground/ramps so player soars over barrier walls!
        playerPos[1] = ArenaGeometry.getArenaHeight(playerPos[0], playerPos[2]) + playerFlightAltitude
        if (playerFlightAltitude < 2.2f) {
            resolveActorWallCollision(playerPos)
        }
        keepActorsSeparated()
    }

    private fun spawnThrusterSparks(x: Float, y: Float, z: Float, yaw: Float, el: ElementType) {
        val rightX = cos(yaw)
        val rightZ = -sin(yaw)
        val backX = sin(yaw)
        val backZ = cos(yaw)
        for (side in floatArrayOf(-1f, 1f)) {
            val px = x + rightX * (side * 0.56f) + backX * 0.16f
            val pz = z + rightZ * (side * 0.56f) + backZ * 0.16f
            val bright = Random.nextFloat() < 0.55f
            spawnParticle(
                px + (Random.nextFloat() - 0.5f) * 0.14f,
                y,
                pz + (Random.nextFloat() - 0.5f) * 0.14f,
                (Random.nextFloat() - 0.5f) * 1.4f + backX * 1.8f,
                -8.5f - Random.nextFloat() * 4.5f,
                (Random.nextFloat() - 0.5f) * 1.4f + backZ * 1.8f,
                0.24f + Random.nextFloat() * 0.14f,
                if (bright) el.glGlowR else el.glR,
                if (bright) el.glGlowG else el.glG,
                if (bright) el.glGlowB else el.glB,
                0.34f + Random.nextFloat() * 0.16f,
                gravity = 1.5f,
            )
        }
    }

    private fun updateAiBot(dt: Float) {
        aiDecisionTimer -= dt
        aiWallCd = (aiWallCd - dt).coerceAtLeast(0f)
        aiSlamCd = (aiSlamCd - dt).coerceAtLeast(0f)
        aiArcCd = (aiArcCd - dt).coerceAtLeast(0f)
        aiDashCd = (aiDashCd - dt).coerceAtLeast(0f)
        aiFlightCd = (aiFlightCd - dt).coerceAtLeast(0f)
        aiComboFollowupTimer = (aiComboFollowupTimer - dt).coerceAtLeast(0f)
        aiStrafeSwapTimer -= dt
        if (aiStrafeSwapTimer <= 0f) {
            aiStrafeDir = if (Random.nextBoolean()) 1f else -1f
            aiStrafeSwapTimer = 1.25f + Random.nextFloat() * 1.25f
        }

        val toPx = playerPos[0] - oppPos[0]
        val toPz = playerPos[2] - oppPos[2]
        val distToPlayer = hypot(toPx, toPz).coerceAtLeast(0.01f)
        val dirToPx = toPx / distToPlayer
        val dirToPz = toPz / distToPlayer

        val desiredYaw = atan2(-toPx, -toPz)
        oppYaw += wrapAngle(desiredYaw - oppYaw) * (dt * 9.0f).coerceAtMost(1f)

        // Check for incoming player projectiles to dodge, deflect, or raise a wall!
        var threatDist = 999f
        var threatProj: ProjectileSlot? = null
        for (i in 0 until MAX_PROJECTILES) {
            val p = projectiles[i]
            if (!p.active || !p.fromPlayer) continue
            val d = hypot(p.x - oppPos[0], p.z - oppPos[2])
            if (d < threatDist && d < 10.5f) {
                val dot = (oppPos[0] - p.x) * p.vx + (oppPos[2] - p.z) * p.vz
                if (dot > 0f) {
                    threatDist = d
                    threatProj = p
                }
            }
        }

        // AI Master & Avatar can ignite Iron Man dual-hand flight to soar over walls or counter aerial players!
        val canFlyAi = aiDifficulty != AiDifficulty.ACOLYTE
        val playerWallBetween = hasActiveWallOwnedBy(fromPlayer = true)
        if (canFlyAi && !oppFlying && aiFlightCd <= 0f && oppFlightEnergy > 0.55f) {
            val shouldChaseAir = playerFlying && Random.nextFloat() < dt * (1.2f + 0.6f * aiDifficulty.ordinal)
            val shouldVaultWall = playerWallBetween && distToPlayer > 5.0f && Random.nextFloat() < dt * 0.65f
            val shouldSurpriseAscend = oppAvatarActive && Random.nextFloat() < dt * 1.4f
            if (shouldChaseAir || shouldVaultWall || shouldSurpriseAscend) {
                oppFlying = true
                oppStance = BenderStance.FLY
                aiFlightCd = if (aiDifficulty == AiDifficulty.AVATAR) 5.5f else 8.5f
                soundAndHaptics?.playFlightIgnite()
                spawnBurst(oppPos[0], oppPos[1] + 0.5f, oppPos[2], opponentElement, 16, 8f, gravity = -3f)
            }
        }

        // AI Avatar Surge activation when charged and ready!
        if (!oppAvatarActive && oppAvatarCharge >= 1f && (oppHp < 62 || aiDifficulty == AiDifficulty.AVATAR)) {
            oppAvatarCharge = 0f
            oppAvatarTimer = 5.2f
            oppFlightEnergy = 1f
            clearEnemyProjectilesNear(oppPos[0], oppPos[2], 6.5f, fromPlayer = false)
            triggerShockwave(false, opponentElement, oppPos, isUltimate = true)
            soundAndHaptics?.playAvatarState()
            spawnUltimate(fromPlayer = false, element = opponentElement, origin = oppPos, dirX = dirToPx, dirZ = dirToPz, triggerBanner = false)
            val meta = ElementUltimateMeta.forElement(opponentElement)
            triggerCutIn(
                kanji = meta.kanji,
                title = "RIVAL SURGE",
                subtitle = meta.title,
                color = opponentElement.glowColor,
                isUltimate = true,
                durationSec = 1.0f,
                slowMoSec = 0.45f,
            )
        }

        // Update AI flight energy & altitude
        if (oppFlying) {
            if (!oppAvatarActive) {
                oppFlightEnergy = (oppFlightEnergy - dt * 0.28f).coerceAtLeast(0f)
            }
            if (oppFlightEnergy <= 0f || (!playerFlying && oppHp > 40 && Random.nextFloat() < dt * 0.08f)) {
                oppFlying = false
                if (oppStance == BenderStance.FLY) oppStance = BenderStance.IDLE
            } else {
                val targetAlt = 4.9f + sin(simTime * 3.4f + 1.2f) * 0.35f
                oppFlightAltitude += (targetAlt - oppFlightAltitude) * (dt * 3.8f).coerceAtMost(1f)
                oppFlightSparkTimer -= dt
                if (oppFlightSparkTimer <= 0f) {
                    oppFlightSparkTimer = 0.032f
                    spawnThrusterSparks(oppPos[0], oppPos[1] + 1.02f, oppPos[2], oppYaw, opponentElement)
                }
            }
        } else {
            oppFlightAltitude = (oppFlightAltitude - dt * 7.8f).coerceAtLeast(0f)
            if (oppFlightAltitude <= 0.05f) {
                oppFlightEnergy = (oppFlightEnergy + dt * 0.20f).coerceAtMost(1f)
            }
        }

        if (threatProj != null && threatDist < 6.8f && aiDashCd <= 0f && Random.nextFloat() < aiDifficulty.accuracy * 0.72f) {
            val perpX = -threatProj.vz
            val perpZ = threatProj.vx
            val pmag = hypot(perpX, perpZ).coerceAtLeast(0.01f)
            oppVel[0] = (perpX / pmag) * aiStrafeDir * DASH_SPEED * 0.88f
            oppVel[2] = (perpZ / pmag) * aiStrafeDir * DASH_SPEED * 0.88f
            oppDashTimer = 0.25f
            aiDashCd = if (aiDifficulty == AiDifficulty.AVATAR) 1.9f else 2.5f
            oppStance = BenderStance.DASH
            oppAnimTimer = 0.26f
        } else if (!oppFlying && threatProj != null && threatDist < 7.8f && aiWallCd <= 0f && Random.nextFloat() < 0.12f) {
            spawnBarrier(false, opponentElement, oppPos, dirToPx, dirToPz)
            aiWallCd = 5.0f
        }

        // Dynamic A* NavMesh goal: flank around walls, climb center high ground, strafe while flying
        val radialPush = when {
            distToPlayer < 5.4f -> -1f
            distToPlayer > 12.0f -> 1f
            else -> 0f
        }
        val flankX = -dirToPz * aiStrafeDir * (if (oppFlying) 6.0f else 4.5f)
        val flankZ = dirToPx * aiStrafeDir * (if (oppFlying) 6.0f else 4.5f)
        val goalX = (oppPos[0] + dirToPx * radialPush * 4.5f + flankX).coerceIn(-14.5f, 14.5f)
        val goalZ = (oppPos[2] + dirToPz * radialPush * 4.5f + flankZ).coerceIn(-14.5f, 14.5f)

        navGrid.findNextWaypoint(oppPos[0], oppPos[2], goalX, goalZ, aiWaypoint)

        if (oppDashTimer > 0f) {
            oppDashTimer -= dt
            oppPos[0] += oppVel[0] * dt
            oppPos[2] += oppVel[2] * dt
        } else {
            val wx = aiWaypoint[0] - oppPos[0]
            val wz = aiWaypoint[1] - oppPos[2]
            val wDist = hypot(wx, wz)
            val chillSlow = if (oppStatus == ElementStatus.CHILL) 0.68f else 1f
            val flyBoost = if (oppFlying) 1.28f else 1f
            val surgeBoost = if (oppAvatarActive) 1.20f else 1f
            val botSpeed = MOVE_SPEED * (0.76f + 0.15f * aiDifficulty.ordinal) * chillSlow * flyBoost * surgeBoost
            if (wDist > 0.2f) {
                val vx = (wx / wDist) * botSpeed
                val vz = (wz / wDist) * botSpeed
                oppVel[0] = oppVel[0] * 0.78f + vx * 0.22f
                oppVel[2] = oppVel[2] * 0.78f + vz * 0.22f
            }
            oppPos[0] += oppVel[0] * dt
            oppPos[2] += oppVel[2] * dt
        }

        ArenaGeometry.resolveStaticCollision(oppPos)
        oppPos[1] = ArenaGeometry.getArenaHeight(oppPos[0], oppPos[2]) + oppFlightAltitude
        if (oppFlightAltitude < 2.2f) {
            resolveActorWallCollision(oppPos)
        }
        keepActorsSeparated()

        // AI smart combo combat decisions
        if (aiDecisionTimer <= 0f) {
            val speedUp = if (oppAvatarActive) 0.62f else 1f
            aiDecisionTimer = (aiDifficulty.reactionDelay + Random.nextFloat() * 0.38f) * speedUp
            val playerHeightDiff = (playerPos[1] + 1.15f) - (oppPos[1] + 1.35f)
            val aimY = (playerHeightDiff / distToPlayer).coerceIn(-0.6f, 0.6f)
            val jitter = (1f - aiDifficulty.accuracy) * 0.20f
            val jx = (Random.nextFloat() - 0.5f) * jitter
            val jz = (Random.nextFloat() - 0.5f) * jitter

            val roll = Random.nextFloat()
            when {
                aiComboFollowupTimer > 0f -> {
                    // Rapid combo finisher after sweeping arc!
                    spawnBolt(false, opponentElement, oppPos, dirToPx + jx, aimY, dirToPz + jz, false)
                    if (oppAvatarActive) {
                        spawnSweep(false, opponentElement, oppPos, dirToPx, dirToPz)
                    }
                    aiComboFollowupTimer = 0f
                    aiDecisionTimer *= 0.6f
                }
                !oppFlying && distToPlayer < 5.6f && aiSlamCd <= 0f -> {
                    triggerShockwave(false, opponentElement, oppPos)
                    aiSlamCd = 4.2f
                }
                (oppFlying || roll < 0.28f) && aiArcCd <= 0f -> {
                    // Aerial sweep barrage or ground combo starter!
                    spawnSweep(false, opponentElement, oppPos, dirToPx + jx, dirToPz + jz)
                    aiArcCd = if (oppAvatarActive) 1.5f else 2.4f
                    aiComboFollowupTimer = 0.55f
                    aiDecisionTimer = 0.28f
                }
                !oppFlying && roll < 0.40f && aiWallCd <= 0f && oppHp < 76 -> {
                    spawnBarrier(false, opponentElement, oppPos, dirToPx, dirToPz)
                    aiWallCd = 5.6f
                }
                else -> {
                    spawnBolt(false, opponentElement, oppPos, dirToPx + jx, aimY, dirToPz + jz, false)
                    if (oppAvatarActive) {
                        spawnBolt(false, opponentElement, oppPos, dirToPx + 0.14f, aimY, dirToPz - 0.12f, false)
                    }
                }
            }
        }
    }

    private fun triggerPlayerDash(rightNorm: Float, forwardNorm: Float) {
        if (matchEnded || playerDashCd > 0f) return
        val fwdX = -sin(playerYaw)
        val fwdZ = -cos(playerYaw)
        val rightX = cos(playerYaw)
        val rightZ = -sin(playerYaw)
        var dx = rightX * rightNorm + fwdX * forwardNorm
        var dz = rightZ * rightNorm + fwdZ * forwardNorm
        val mag = hypot(dx, dz)
        if (mag < 0.05f) {
            dx = rightX
            dz = rightZ
        } else {
            dx /= mag
            dz /= mag
        }
        playerVel[0] = dx * DASH_SPEED
        playerVel[2] = dz * DASH_SPEED
        playerDashTimer = playerElement.dashDuration
        val dashCd = 1.15f * (if (playerElement == ElementType.AIR) perkStats.airDashCdMult else 1f)
        currentDashMaxCd = dashCd
        playerDashCd = dashCd
        playerStance = BenderStance.DASH
        playerAnimTimer = playerElement.dashDuration
        gesturesUsed++
        soundAndHaptics?.playDash()
        spawnBurst(playerPos[0], playerPos[1] + 0.8f, playerPos[2], playerElement, 12, 6f)
    }

    private fun triggerPlayerBolt() {
        if (matchEnded || playerBoltCd > 0f) return
        val aim = computePlayerAim()
        val cdMul = if (playerAvatarActive) 0.55f else 1f
        spawnBolt(true, playerElement, playerPos, aim[0], aim[1], aim[2], false)
        if (playerAvatarActive) {
            // Triple empowered Avatar volley!
            val sideX = -aim[2] * 0.16f
            val sideZ = aim[0] * 0.16f
            spawnBolt(true, playerElement, playerPos, aim[0] + sideX, aim[1], aim[2] + sideZ, true)
            spawnBolt(true, playerElement, playerPos, aim[0] - sideX, aim[1], aim[2] - sideZ, true)
        }
        playerBoltCd = playerElement.boltCooldown * cdMul
        playerStanceHandSign *= -1f
        playerStance = BenderStance.CAST
        playerAnimTimer = 0.24f
        dojoBoltDone = true
        gesturesUsed++
        setDynamicGlow(playerPos[0] + aim[0] * 1.4f, playerPos[1] + 1.35f, playerPos[2] + aim[2] * 1.4f, playerElement.glGlowR, playerElement.glGlowG, playerElement.glGlowB, 3.2f)
        lastAimX = aim[0]; lastAimY = aim[1]; lastAimZ = aim[2]
        sendSyncPacket(SpellAction.BOLT)
    }

    private fun triggerPlayerSweep(sweepRight: Boolean) {
        if (matchEnded || playerArcCd > 0f) return
        val aim = computePlayerAim()
        val cdMul = if (playerAvatarActive) 0.55f else 1f
        spawnSweep(true, playerElement, playerPos, aim[0], aim[2])
        playerArcCd = playerElement.arcCooldown * cdMul
        playerStanceHandSign = if (sweepRight) 1f else -1f
        playerStance = BenderStance.SWEEP
        playerAnimTimer = 0.36f
        dojoSweepDone = true
        gesturesUsed++
        setDynamicGlow(playerPos[0] + aim[0] * 1.6f, playerPos[1] + 1.3f, playerPos[2] + aim[2] * 1.6f, playerElement.glGlowR, playerElement.glGlowG, playerElement.glGlowB, 3.8f)
        lastAimX = aim[0]; lastAimY = 0f; lastAimZ = aim[2]
        sendSyncPacket(SpellAction.SWEEP)
    }

    private fun triggerPlayerWall() {
        if (matchEnded || playerWallCd > 0f) return
        val fwdX = -sin(playerYaw)
        val fwdZ = -cos(playerYaw)
        val cdMul = if (playerAvatarActive) 0.6f else 1f
        val earthCdMul = if (playerElement == ElementType.EARTH) perkStats.earthWallCdMult else 1f
        spawnBarrier(true, playerElement, playerPos, fwdX, fwdZ)
        val wallCd = playerElement.wallCooldown * cdMul * earthCdMul
        currentWallMaxCd = wallCd
        playerWallCd = wallCd
        playerStance = BenderStance.WALL
        playerAnimTimer = 0.42f
        dojoWallDone = true
        gesturesUsed++
        lastAimX = fwdX; lastAimY = 0f; lastAimZ = fwdZ
        sendSyncPacket(SpellAction.WALL)
    }

    private fun triggerPlayerShockwave() {
        if (matchEnded || playerSlamCd > 0f) return
        val cdMul = if (playerAvatarActive) 0.58f else 1f
        triggerShockwave(true, playerElement, playerPos)
        playerSlamCd = playerElement.slamCooldown * cdMul
        playerStance = BenderStance.SHOCKWAVE
        playerAnimTimer = 0.44f
        dojoSlamDone = true
        gesturesUsed++
        sendSyncPacket(SpellAction.SHOCKWAVE)
    }

    private fun setPlayerDeflect(active: Boolean) {
        if (matchEnded) {
            playerDeflecting = false
            return
        }
        val wasDeflecting = playerDeflecting
        playerDeflecting = active
        if (active) {
            playerStance = BenderStance.DEFLECT
            dojoFlightOrDeflectDone = true
            gesturesUsed++
        } else {
            if (wasDeflecting && playerStance == BenderStance.DEFLECT) {
                playerStance = BenderStance.IDLE
            }
            // Perfect 250ms Release-Reflect window!
            if (wasDeflecting && (simTime - playerLastHitWhileDeflectingTime) <= 0.25f) {
                val aim = computePlayerAim()
                spawnBolt(true, playerElement, playerPos, aim[0], aim[1], aim[2], reflected = true)
                reflectCount++
                if (perkStats.waterReflectHeal > 0 && (playerElement == ElementType.WATER || secondaryElement == ElementType.WATER)) {
                    val heal = perkStats.waterReflectHeal
                    playerHp = (playerHp + heal).coerceAtMost(MAX_HP)
                    spawnDamagePop(playerPos[0], playerPos[1] + 2.1f, playerPos[2], "+$heal HP", 0.35f, 1.0f, 0.72f, isBig = false)
                }
                showBanner("REFLECT!", ElementType.AIR, 0.9f)
                soundAndHaptics?.playReflect()
                screenShake = 0.35f
                spawnBurst(playerPos[0], playerPos[1] + 1.35f, playerPos[2], ElementType.AIR, 22, 10f)
                sendSyncPacket(SpellAction.REFLECT)
            }
        }
    }

    private fun computePlayerAim(): FloatArray {
        val dx = oppPos[0] - playerPos[0]
        val dz = oppPos[2] - playerPos[2]
        val dy = (oppPos[1] + 1.25f) - (playerPos[1] + 1.35f)
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
        return floatArrayOf(dx / len, (dy / len).coerceIn(-0.45f, 0.45f), dz / len)
    }

    private fun spawnBolt(
        fromPlayer: Boolean,
        element: ElementType,
        origin: FloatArray,
        dirX: Float,
        dirY: Float,
        dirZ: Float,
        reflected: Boolean,
    ) {
        val slot = allocProjectile() ?: return
        val norm = sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ).coerceAtLeast(0.01f)
        val nx = dirX / norm
        val ny = dirY / norm
        val nz = dirZ / norm
        val fireSpeedMul = if (fromPlayer && element == ElementType.FIRE) perkStats.fireBoltSpeedMult else 1f
        val speed = element.boltSpeed * fireSpeedMul * (if (reflected) 1.38f else 1f)
        slot.active = true
        slot.fromPlayer = fromPlayer
        slot.element = element
        slot.isArc = false
        slot.reflected = reflected
        slot.x = origin[0] + nx * 1.15f
        slot.y = origin[1] + 1.32f
        slot.z = origin[2] + nz * 1.15f
        slot.vx = nx * speed
        slot.vy = ny * speed
        slot.vz = nz * speed
        slot.radius = if (reflected) 0.56f else 0.40f
        slot.damage = if (reflected) (element.boltDamage * 1.45f).toInt() else element.boltDamage
        slot.knockback = element.knockbackForce
        slot.life = 2.6f
        slot.trailTimer = 0f

        soundAndHaptics?.playCast(element)
        spawnBurst(slot.x, slot.y, slot.z, element, 8, 5.2f)
    }

    private fun spawnSweep(
        fromPlayer: Boolean,
        element: ElementType,
        origin: FloatArray,
        dirX: Float,
        dirZ: Float,
    ) {
        val baseAngle = atan2(dirZ, dirX)
        val offsets = floatArrayOf(-0.24f, 0f, 0.24f)
        for (i in offsets.indices) {
            val slot = allocProjectile() ?: break
            val a = baseAngle + offsets[i]
            val nx = cos(a)
            val nz = sin(a)
            val fireSpeedMul = if (fromPlayer && element == ElementType.FIRE) perkStats.fireBoltSpeedMult else 1f
            val speed = element.boltSpeed * 0.84f * fireSpeedMul
            slot.active = true
            slot.fromPlayer = fromPlayer
            slot.element = element
            slot.isArc = true
            slot.reflected = false
            slot.x = origin[0] + nx * 1.25f
            slot.y = origin[1] + 1.22f
            slot.z = origin[2] + nz * 1.25f
            slot.vx = nx * speed
            slot.vy = 0f
            slot.vz = nz * speed
            slot.radius = 0.52f
            slot.damage = element.arcDamage / 2 + 2
            slot.knockback = element.knockbackForce * 1.1f
            slot.life = 1.65f
            slot.trailTimer = 0f
        }
        soundAndHaptics?.playSweep(element)
        spawnBurst(origin[0] + dirX * 1.3f, origin[1] + 1.2f, origin[2] + dirZ * 1.3f, element, 14, 7f)
    }

    private fun spawnBarrier(
        fromPlayer: Boolean,
        element: ElementType,
        origin: FloatArray,
        dirX: Float,
        dirZ: Float,
    ) {
        val mag = hypot(dirX, dirZ).coerceAtLeast(0.01f)
        val nx = dirX / mag
        val nz = dirZ / mag
        val slot = allocBarrier(fromPlayer) ?: return
        slot.active = true
        slot.fromPlayer = fromPlayer
        slot.element = element
        slot.x = origin[0] + nx * 3.65f
        slot.z = origin[2] + nz * 3.65f
        slot.y = ArenaGeometry.getArenaHeight(slot.x, slot.z)
        slot.dirX = nx
        slot.dirZ = nz
        slot.yaw = atan2(-nx, -nz)
        slot.halfWidth = 2.05f
        slot.halfDepth = 0.42f
        slot.targetHeight = 2.35f
        slot.currentHeight = 0.15f
        val wallHpMul = when {
            fromPlayer && element == ElementType.WATER -> perkStats.waterWallHpMult
            fromPlayer && element == ElementType.EARTH -> perkStats.earthWallHpMult
            else -> 1f
        }
        slot.maxHp = element.wallMaxHp * wallHpMul
        slot.hp = slot.maxHp
        slot.life = 9.0f
        slot.hitFlash = 0f
        navDirty = true

        soundAndHaptics?.playWallRaise()
        spawnGroundDecal(slot.x, slot.z, element, radius = 2.4f, isBig = true)
        spawnBurst(slot.x, slot.y + 0.5f, slot.z, element, 16, 6.5f)
    }

    private fun triggerShockwave(fromPlayer: Boolean, element: ElementType, origin: FloatArray, isUltimate: Boolean = false) {
        val earthReach = if (fromPlayer && element == ElementType.EARTH) perkStats.earthSlamRadiusMult else 1f
        val radiusMax = (if (isUltimate) 9.8f else 6.8f) * earthReach
        val wave = allocShockwave()
        if (wave != null) {
            wave.active = true
            wave.element = element
            wave.x = origin[0]
            wave.y = origin[1] + 0.18f
            wave.z = origin[2]
            wave.radius = 0.6f
            wave.maxRadius = radiusMax
            wave.life = 0f
            wave.duration = if (isUltimate) 0.60f else 0.42f
            wave.isClash = isUltimate
        }

        // Shatter nearby Barrier Walls!
        for (i in 0 until MAX_BARRIERS) {
            val b = barriers[i]
            if (!b.active) continue
            val d = hypot(b.x - origin[0], b.z - origin[2])
            if (d <= radiusMax) {
                shatterBarrier(b)
            }
        }

        // Shatter nearby destructible temple props!
        for (i in props.indices) {
            val pr = props[i]
            if (pr.destroyed) continue
            if (hypot(pr.x - origin[0], pr.z - origin[2]) <= radiusMax * 0.92f) {
                damageProp(pr, if (isUltimate) 99f else 36f, element, fromPlayer)
            }
        }
        spawnGroundDecal(origin[0], origin[2], element, if (isUltimate) 4.4f else 2.8f, isBig = isUltimate)

        // Knockback & damage opposing actor if within shockwave radius
        val targetPos = if (fromPlayer) oppPos else playerPos
        val targetVel = if (fromPlayer) oppVel else playerVel
        val dx = targetPos[0] - origin[0]
        val dz = targetPos[2] - origin[2]
        val dist = hypot(dx, dz)
        if (dist <= radiusMax - 0.5f && dist > 0.01f) {
            val liftMult = if ((if (fromPlayer) oppStatus else playerStatus) == ElementStatus.LIFT) 1.35f else 1f
            val push = element.knockbackForce * (if (isUltimate) 1.8f else 1.45f) * liftMult * (1f - dist / (radiusMax + 1.0f))
            targetVel[0] += (dx / dist) * push
            targetVel[2] += (dz / dist) * push
            applyDamage(toPlayer = !fromPlayer, amount = if (isUltimate) 18 else 12, element = element, heavy = true)
        }

        setDynamicGlow(origin[0], origin[1] + 1.2f, origin[2], element.glGlowR, element.glGlowG, element.glGlowB, if (isUltimate) 7.0f else 4.2f)
        screenShake = (screenShake + if (isUltimate) 0.65f else 0.4f).coerceAtMost(0.9f)
        fovKick = (fovKick + if (isUltimate) 8f else 3f).coerceAtMost(12f)
        soundAndHaptics?.playShockwave()
        spawnBurst(origin[0], origin[1] + 0.4f, origin[2], element, if (isUltimate) 38 else 26, if (isUltimate) 14f else 11f)
    }

    private fun shatterBarrier(b: BarrierSlot) {
        b.active = false
        navDirty = true
        spawnGroundDecal(b.x, b.z, b.element, 2.2f, isBig = false)
        spawnBurst(b.x, b.y + 1.3f, b.z, b.element, 24, 9.5f, gravity = -12f)
        screenShake = (screenShake + 0.25f).coerceAtMost(0.75f)
        // Fire Lv.3 Solar Curtain perk: erupting fire wall scorches nearby enemies!
        if (b.fromPlayer && b.element == ElementType.FIRE && perkStats.fireWallScorch && !matchEnded) {
            spawnShockwaveRing(b.x, b.y + 0.5f, b.z, ElementType.FIRE, 5.4f, true)
            val dx = oppPos[0] - b.x
            val dz = oppPos[2] - b.z
            val d = hypot(dx, dz)
            if (d < 5.6f && d > 0.01f) {
                oppVel[0] += (dx / d) * 11f
                oppVel[2] += (dz / d) * 11f
                applyDamage(toPlayer = false, amount = 6, element = ElementType.FIRE, heavy = false, fromCombo = true)
            }
        }
    }

    private fun updateBarriers(dt: Float) {
        for (i in 0 until MAX_BARRIERS) {
            val b = barriers[i]
            if (!b.active) continue
            b.life -= dt
            b.hitFlash = (b.hitFlash - dt * 4f).coerceAtLeast(0f)
            val hpRatio = (b.hp / b.maxHp).coerceIn(0.28f, 1f)
            val desiredH = b.targetHeight * hpRatio
            b.currentHeight += (desiredH - b.currentHeight) * (dt * 10f).coerceAtMost(1f)
            if (b.life <= 0f || b.hp <= 0f) {
                shatterBarrier(b)
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        for (i in 0 until MAX_PROJECTILES) {
            val p = projectiles[i]
            if (!p.active) continue

            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }

            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt

            // Record ring-buffer trail history for smooth anime ribbon shader
            p.trailSampleTimer -= dt
            if (p.trailCount == 0 || p.trailSampleTimer <= 0f) {
                p.trailSampleTimer = 0.015f
                p.trailX[p.trailHead] = p.x
                p.trailY[p.trailHead] = p.y
                p.trailZ[p.trailHead] = p.z
                p.trailHead = (p.trailHead + 1) % TRAIL_LEN
                if (p.trailCount < TRAIL_LEN) p.trailCount++
            }

            // Emit glowing anime trail spark matching projectile element
            p.trailTimer -= dt
            if (p.trailTimer <= 0f) {
                p.trailTimer = 0.018f
                val tr = if (p.reflected) 1f else p.element.glGlowR
                val tg = if (p.reflected) 0.94f else p.element.glGlowG
                val tb = if (p.reflected) 0.45f else p.element.glGlowB
                val sparkKind = if (p.reflected) 4f else p.element.shaderKind
                val driftY = when (p.element) {
                    ElementType.FIRE -> 1.15f
                    ElementType.WATER -> -0.65f
                    ElementType.EARTH -> -1.25f
                    ElementType.AIR -> (Random.nextFloat() - 0.5f) * 1.4f
                }
                spawnParticle(
                    p.x + (Random.nextFloat() - 0.5f) * (if (p.isArc) 0.48f else 0.24f),
                    p.y + (Random.nextFloat() - 0.5f) * 0.24f,
                    p.z + (Random.nextFloat() - 0.5f) * (if (p.isArc) 0.48f else 0.24f),
                    (Random.nextFloat() - 0.5f) * 1.1f,
                    driftY,
                    (Random.nextFloat() - 0.5f) * 1.1f,
                    if (p.isArc) 0.34f else 0.24f,
                    tr, tg, tb, 0.34f,
                    kind = sparkKind,
                )
            }

            // Bounds & pillar hits
            if (hypot(p.x, p.z) > ArenaGeometry.ARENA_RADIUS + 0.5f ||
                p.y < ArenaGeometry.getArenaHeight(p.x, p.z) - 0.3f ||
                ArenaGeometry.hitsPillar(p.x, p.y, p.z, p.radius)
            ) {
                spawnBurst(p.x, p.y, p.z, p.element, 12, 7f)
                if (p.isArc || p.reflected) {
                    spawnShockwaveRing(p.x, p.y, p.z, p.element, 3.6f, false)
                    spawnGroundDecal(p.x, p.z, p.element, 1.9f, isBig = false)
                } else {
                    spawnGroundDecal(p.x, p.z, p.element, 1.25f, isBig = false)
                }
                p.active = false
                continue
            }

            // Hit destructible temple props (lanterns, braziers, ceramic spirit urns)!
            var hitProp = false
            for (pi in props.indices) {
                val pr = props[pi]
                if (pr.destroyed) continue
                if (hypot(p.x - pr.x, p.z - pr.z) <= pr.radius + p.radius &&
                    p.y <= pr.y + pr.height + 0.35f &&
                    p.y >= pr.y - 0.3f
                ) {
                    damageProp(pr, p.damage.toFloat(), p.element, p.fromPlayer)
                    spawnBurst(p.x, p.y, p.z, p.element, 10, 6.5f)
                    p.active = false
                    hitProp = true
                    break
                }
            }
            if (hitProp) continue

            // Barrier wall physical blocking
            var blocked = false
            for (bi in 0 until MAX_BARRIERS) {
                val b = barriers[bi]
                if (!b.active) continue
                // Allow casters to shoot through their own wall smoothly so combat stays crisp
                if (b.fromPlayer == p.fromPlayer) continue
                val dx = p.x - b.x
                val dz = p.z - b.z
                val localNormal = abs(dx * b.dirX + dz * b.dirZ)
                val localTangent = abs(dx * (-b.dirZ) + dz * b.dirX)
                if (localNormal <= b.halfDepth + p.radius &&
                    localTangent <= b.halfWidth + p.radius &&
                    p.y <= b.y + b.currentHeight + 0.35f
                ) {
                    // Check Elemental Barrier Reaction!
                    val reaction = ElementReaction.fromElements(p.element, b.element)
                    if (reaction != null) {
                        comboCount++
                        reactionCount++
                        b.hp = 0f
                        shatterBarrier(b)
                        triggerReactionBurst(b.x, b.y + 1.15f, b.z, reaction, p.element, b.element, fromPlayer = p.fromPlayer)
                        val ownerPos = if (b.fromPlayer) playerPos else oppPos
                        if (hypot(ownerPos[0] - b.x, ownerPos[2] - b.z) < 6.0f) {
                            val waterBonus = if (p.fromPlayer && (p.element == ElementType.WATER || b.element == ElementType.WATER)) {
                                perkStats.waterReactionBonus
                            } else 0
                            applyDamage(toPlayer = b.fromPlayer, amount = reaction.bonusDamage + waterBonus, element = p.element, heavy = true, fromCombo = true)
                        }
                        if (p.fromPlayer) playerAvatarCharge = (playerAvatarCharge + 0.16f).coerceAtMost(1f)
                        else oppAvatarCharge = (oppAvatarCharge + 0.12f).coerceAtMost(1f)
                    } else {
                        b.hp -= p.damage
                        b.hitFlash = 1f
                        spawnBurst(p.x, p.y, p.z, b.element, 14, 7.5f)
                        soundAndHaptics?.playHit(heavy = false)
                        if (b.hp <= 0f) shatterBarrier(b)
                    }
                    p.active = false
                    blocked = true
                    break
                }
            }
            if (blocked) continue

            // Hit opposing actor check
            val targetPos = if (p.fromPlayer) oppPos else playerPos
            val targetVel = if (p.fromPlayer) oppVel else playerVel
            val targetDash = if (p.fromPlayer) oppDashTimer else playerDashTimer
            val dXZ = hypot(p.x - targetPos[0], p.z - targetPos[2])
            val dY = abs(p.y - (targetPos[1] + 1.25f))
            if (dXZ <= ArenaGeometry.PLAYER_RADIUS + p.radius + 0.16f && dY <= 1.28f) {
                if (targetDash > 0f) {
                    // Dodge i-frames!
                    if (!p.fromPlayer) showBanner("DODGE!", ElementType.AIR, 0.55f)
                    continue
                }
                val pmag = hypot(p.vx, p.vz).coerceAtLeast(0.01f)
                val targetStatus = if (p.fromPlayer) oppStatus else playerStatus
                val liftBoost = if (targetStatus == ElementStatus.LIFT) 1.38f else 1f
                targetVel[0] += (p.vx / pmag) * p.knockback * liftBoost
                targetVel[2] += (p.vz / pmag) * p.knockback * liftBoost
                applyDamage(toPlayer = !p.fromPlayer, amount = p.damage, element = p.element, heavy = p.reflected || p.isArc)
                spawnShockwaveRing(p.x, p.y, p.z, p.element, if (p.isArc || p.reflected) 4.8f else 2.8f, p.reflected)
                spawnGroundDecal(p.x, p.z, p.element, if (p.isArc || p.reflected) 2.2f else 1.45f, isBig = p.reflected)
                spawnBurst(p.x, p.y, p.z, p.element, 22, 10.5f)
                setDynamicGlow(p.x, p.y, p.z, p.element.glGlowR, p.element.glGlowG, p.element.glGlowB, 4.8f)
                p.active = false
                continue
            }

            // Hit Practice Dojo side Wing Chun target dummies!
            if (isPractice && p.fromPlayer) {
                for (di in sideDummies.indices) {
                    val d = sideDummies[di]
                    val dx = p.x - d.x
                    val dz = p.z - d.z
                    if (hypot(dx, dz) <= 0.85f + p.radius && abs(p.y - (d.y + 1.2f)) <= 1.35f) {
                        val pmag = hypot(p.vx, p.vz).coerceAtLeast(0.01f)
                        d.wobbleDirX = p.vx / pmag
                        d.wobbleDirZ = p.vz / pmag
                        d.wobbleVel = 22f
                        d.hitFlash = 1f
                        practiceHits++
                        playerAvatarCharge = (playerAvatarCharge + 0.14f).coerceAtMost(1f)
                        playerUltimateCharge = (playerUltimateCharge + 0.16f).coerceAtMost(1f)
                        soundAndHaptics?.playHit(heavy = p.isArc)
                        spawnDamagePop(d.x, d.y + 1.85f, d.z, "${p.damage}", p.element.glGlowR, p.element.glGlowG, p.element.glGlowB, isBig = p.isArc)
                        spawnShockwaveRing(p.x, p.y, p.z, p.element, 3.0f, false)
                        spawnGroundDecal(d.x, d.z, p.element, 1.55f, isBig = false)
                        spawnBurst(p.x, p.y, p.z, p.element, 20, 9.5f)
                        setDynamicGlow(d.x, d.y + 1.3f, d.z, p.element.glGlowR, p.element.glGlowG, p.element.glGlowB, 4.2f)
                        p.active = false
                        break
                    }
                }
            }
        }

        // Mid-Air Projectile Clashes!
        for (i in 0 until MAX_PROJECTILES) {
            val a = projectiles[i]
            if (!a.active) continue
            for (j in i + 1 until MAX_PROJECTILES) {
                val b = projectiles[j]
                if (!b.active || a.fromPlayer == b.fromPlayer) continue
                val dx = a.x - b.x
                val dy = a.y - b.y
                val dz = a.z - b.z
                val distSq = dx * dx + dy * dy + dz * dz
                val hitR = a.radius + b.radius + 0.35f
                if (distSq <= hitR * hitR) {
                    val mx = (a.x + b.x) * 0.5f
                    val my = (a.y + b.y) * 0.5f
                    val mz = (a.z + b.z) * 0.5f
                    a.active = false
                    b.active = false
                    clashCount++
                    playerAvatarCharge = (playerAvatarCharge + 0.14f).coerceAtMost(1f)
                    val reaction = ElementReaction.fromElements(a.element, b.element)
                    if (reaction != null && (a.isArc || b.isArc || a.reflected || b.reflected || clashCount == 1)) {
                        reactionCount++
                        triggerReactionBurst(mx, my, mz, reaction, a.element, b.element, fromPlayer = true)
                    } else {
                        spawnShockwaveRing(mx, my, mz, a.element, 4.8f, true)
                        spawnBurst(mx, my, mz, a.element, 24, 13f)
                        spawnBurst(mx, my, mz, b.element, 24, 13f)
                        setDynamicGlow(mx, my, mz, 1.0f, 0.90f, 0.45f, 6.2f)
                        hitstopTimer = 0.046f
                        fovKick = (fovKick + 4.5f).coerceAtMost(12f)
                        screenShake = (screenShake + 0.52f).coerceAtMost(0.90f)
                        soundAndHaptics?.playClash()
                        if (clashCount == 1 || a.isArc || b.isArc) {
                            triggerCutIn(
                                kanji = "閃",
                                title = "CLASH!",
                                subtitle = "${a.element.displayName} × ${b.element.displayName}".uppercase(),
                                color = androidx.compose.ui.graphics.Color(1.0f, 0.92f, 0.48f),
                                isUltimate = false,
                                durationSec = 0.72f,
                                slowMoSec = 0.28f,
                            )
                        } else {
                            showBanner("CLASH!", a.element, 0.85f)
                        }
                    }
                    break
                }
            }
        }
    }

    private fun applyDamage(
        toPlayer: Boolean,
        amount: Int,
        element: ElementType,
        heavy: Boolean,
        fromCombo: Boolean = false,
        fromStatusTick: Boolean = false,
    ) {
        if (matchEnded) return
        val existingStatus = if (toPlayer) playerStatus else oppStatus
        var dmg = amount

        // Check crisp Elemental Reaction combo (Steam, Magma, Shatter, Inferno, Tempest, Dust Devil)!
        var triggeredReaction: ElementReaction? = null
        if (!fromCombo && !fromStatusTick) {
            val reaction = ElementReaction.fromHitAndStatus(element, existingStatus)
            if (reaction != null) {
                triggeredReaction = reaction
                val waterBonus = if (!toPlayer && (element == ElementType.WATER || existingStatus == ElementStatus.CHILL)) {
                    perkStats.waterReactionBonus
                } else 0
                dmg += reaction.bonusDamage + waterBonus
                comboCount++
                if (comboCount > maxCombo) maxCombo = comboCount
                reactionCount++
                val pos = if (toPlayer) playerPos else oppPos
                val vel = if (toPlayer) playerVel else oppVel
                vel[0] *= reaction.knockbackBoost
                vel[2] *= reaction.knockbackBoost
                triggerReactionBurst(pos[0], pos[1] + 1.15f, pos[2], reaction, element, if (toPlayer) opponentElement else playerElement, fromPlayer = !toPlayer)
                if (toPlayer) {
                    playerStatus = reaction.secondaryStatus
                    playerStatusTimer = if (reaction.secondaryStatus == ElementStatus.NONE) 0f else 2.2f
                    playerBurnTick = 0.6f
                } else {
                    oppStatus = reaction.secondaryStatus
                    oppStatusTimer = if (reaction.secondaryStatus == ElementStatus.NONE) 0f else 2.2f
                    oppBurnTick = 0.6f
                }
            } else {
                // Earth CRACK boosts incoming damage 25%
                if (existingStatus == ElementStatus.CRACK) dmg = (dmg * 1.25f).toInt()
                // Inflict elemental status (short 2.8s duration, extended by Water Lv.2 Glacial Edge)
                val inflicted = when (element) {
                    ElementType.FIRE -> ElementStatus.BURN
                    ElementType.WATER -> ElementStatus.CHILL
                    ElementType.EARTH -> ElementStatus.CRACK
                    ElementType.AIR -> ElementStatus.LIFT
                }
                if (toPlayer && !playerDeflecting) {
                    playerStatus = inflicted; playerStatusTimer = 2.8f; playerBurnTick = 0.7f
                } else if (!toPlayer && !oppDeflecting) {
                    val chillMul = if (inflicted == ElementStatus.CHILL) perkStats.waterChillDurationMult else 1f
                    oppStatus = inflicted; oppStatusTimer = 2.8f * chillMul; oppBurnTick = 0.7f
                }
            }
        }

        if (toPlayer) {
            // Earth Lv.5 Seismic Core: 10% damage reduction while grounded in Earth stance
            if (!playerFlying && playerElement == ElementType.EARTH) {
                dmg = (dmg * perkStats.earthGroundedDamageMult).toInt().coerceAtLeast(1)
            }
            if (playerDeflecting && !fromStatusTick) {
                dmg = (dmg * 0.35f).toInt().coerceAtLeast(1)
                playerLastHitWhileDeflectingTime = simTime
                playerAvatarCharge = (playerAvatarCharge + 0.06f).coerceAtMost(1f)
                soundAndHaptics?.playReflect()
                showBanner("BLOCKED!", playerElement, 0.5f)
            } else if (!fromStatusTick) {
                soundAndHaptics?.playHit(heavy)
                if (heavy) hitstopTimer = 0.032f
            }
            playerHp = (playerHp - dmg).coerceAtLeast(0)
            playerHitFlash = if (fromStatusTick) 0.45f else 1f
            oppAvatarCharge = (oppAvatarCharge + if (heavy) 0.14f else 0.07f).coerceAtMost(1f)
            if (dmg > 0) {
                val popR = if (triggeredReaction != null) triggeredReaction.accentR else 1.0f
                val popG = if (triggeredReaction != null) triggeredReaction.accentG else 0.36f
                val popB = if (triggeredReaction != null) triggeredReaction.accentB else 0.32f
                spawnDamagePop(playerPos[0], playerPos[1] + 2.05f, playerPos[2], "-$dmg", popR, popG, popB, isBig = heavy || triggeredReaction != null)
            }
            if (!fromStatusTick) {
                screenShake = (screenShake + if (heavy) 0.46f else 0.24f).coerceAtMost(0.90f)
            }
            if (playerHp <= 0) finishMatch(won = false)
        } else {
            if (oppDeflecting && !fromStatusTick) dmg = (dmg * 0.35f).toInt().coerceAtLeast(1)
            oppHp = (oppHp - dmg).coerceAtLeast(0)
            damageDealt += dmg
            oppHitFlash = if (fromStatusTick) 0.45f else 1f
            val fireChargeMul = if (element == ElementType.FIRE) perkStats.fireChargeMult else 1f
            playerAvatarCharge = (playerAvatarCharge + (if (heavy) 0.15f else 0.08f) * fireChargeMul).coerceAtMost(1f)
            playerUltimateCharge = (playerUltimateCharge + (if (heavy) 0.20f else 0.11f) * fireChargeMul).coerceAtMost(1f)
            if (dmg > 0 && !fromStatusTick) {
                if (triggeredReaction == null) {
                    comboCount++
                    if (comboCount > maxCombo) maxCombo = comboCount
                }
                val label = if (triggeredReaction != null) "$dmg!" else "$dmg"
                val popR = if (triggeredReaction != null) triggeredReaction.accentR else if (heavy) 1.0f else element.glGlowR
                val popG = if (triggeredReaction != null) triggeredReaction.accentG else if (heavy) 0.88f else element.glGlowG
                val popB = if (triggeredReaction != null) triggeredReaction.accentB else if (heavy) 0.30f else element.glGlowB
                spawnDamagePop(
                    oppPos[0] + (Random.nextFloat() - 0.5f) * 0.45f,
                    oppPos[1] + 2.08f,
                    oppPos[2] + (Random.nextFloat() - 0.5f) * 0.45f,
                    label, popR, popG, popB, isBig = heavy || triggeredReaction != null,
                )
            } else if (dmg > 0) {
                spawnDamagePop(oppPos[0], oppPos[1] + 1.9f, oppPos[2], "$dmg", element.glGlowR, element.glGlowG, element.glGlowB, isBig = false)
            }
            if (isPractice) {
                practiceHits++
                oppDummyWobbleVel = 24f
            }
            if (!fromStatusTick) {
                soundAndHaptics?.playHit(heavy)
                if (heavy) hitstopTimer = 0.030f
            }
            if (oppHp <= 0) {
                if (isPractice) {
                    oppHp = MAX_HP
                    showBanner("DUMMY RESET!", opponentElement, 0.85f)
                    spawnShockwaveRing(oppPos[0], oppPos[1] + 0.8f, oppPos[2], opponentElement, 4.6f, true)
                    spawnBurst(oppPos[0], oppPos[1] + 1.2f, oppPos[2], opponentElement, 24, 11f)
                } else {
                    finishMatch(won = true)
                }
            }
        }
        emitHud(force = true)
    }

    private fun updatePracticeDummies(dt: Float) {
        // Center dummy stays anchored on the raised temple platform and springs back smoothly
        val spring = 42f
        val damp = 6.2f
        val targetYaw = atan2(-(playerPos[0] - oppPos[0]), -(playerPos[2] - oppPos[2]))
        oppYaw += wrapAngle(targetYaw - oppYaw) * (dt * 4.5f).coerceAtMost(1f)
        oppVel[0] *= 0.82f; oppVel[2] *= 0.82f
        oppPos[0] += (0f - oppPos[0]) * (dt * 3.2f).coerceAtMost(1f)
        oppPos[2] += (-2.0f - oppPos[2]) * (dt * 3.2f).coerceAtMost(1f)
        oppPos[1] = ArenaGeometry.getArenaHeight(oppPos[0], oppPos[2])
        oppDummyWobbleVel += (-oppDummyWobble * spring - oppDummyWobbleVel * damp) * dt
        oppDummyWobble = (oppDummyWobble + oppDummyWobbleVel * dt).coerceIn(-0.6f, 0.6f)

        for (i in sideDummies.indices) {
            val d = sideDummies[i]
            d.hitFlash = (d.hitFlash - dt * 3.6f).coerceAtLeast(0f)
            d.wobbleVel += (-d.wobble * spring - d.wobbleVel * damp) * dt
            d.wobble = (d.wobble + d.wobbleVel * dt).coerceIn(-0.65f, 0.65f)
        }
    }

    private fun finishMatch(won: Boolean) {
        if (matchEnded) return
        matchEnded = true
        playerWon = won
        playerDeflecting = false
        val xp = (if (won) 120L else 45L) + clashCount * 15L + reflectCount * 20L + reactionCount * 18L + propsBroken * 8L + (damageDealt / 5L)
        showBanner(if (won) "VICTORY" else "DEFEAT", if (won) playerElement else opponentElement, 5f)
        soundAndHaptics?.playMatchEnd(won)
        emitHud(force = true)
        onMatchFinished(
            MatchResultSummary(
                won = won,
                playerHp = playerHp,
                opponentHp = oppHp,
                xpEarned = xp,
                reactionsCount = reactionCount,
                reflectsCount = reflectCount,
                swappedDuringMatch = swappedDuringMatch,
            )
        )
    }

    private fun rebuildNavObstacles() {
        navGrid.clearDynamicObstacles()
        for (i in 0 until MAX_BARRIERS) {
            val b = barriers[i]
            if (!b.active) continue
            navGrid.addWallObstacle(b.x, b.z, b.dirX, b.dirZ, b.halfWidth, b.halfDepth)
        }
    }

    private fun resolveActorWallCollision(pos: FloatArray) {
        for (i in 0 until MAX_BARRIERS) {
            val b = barriers[i]
            if (!b.active) continue
            val dx = pos[0] - b.x
            val dz = pos[2] - b.z
            val localNormal = dx * b.dirX + dz * b.dirZ
            val localTangent = dx * (-b.dirZ) + dz * b.dirX
            val maxN = b.halfDepth + ArenaGeometry.PLAYER_RADIUS
            val maxT = b.halfWidth + ArenaGeometry.PLAYER_RADIUS
            if (abs(localNormal) < maxN && abs(localTangent) < maxT) {
                val pushSign = if (localNormal >= 0f) 1f else -1f
                val pushDist = maxN - abs(localNormal)
                pos[0] += b.dirX * pushSign * pushDist
                pos[2] += b.dirZ * pushSign * pushDist
            }
        }
    }

    private fun keepActorsSeparated() {
        val dx = playerPos[0] - oppPos[0]
        val dz = playerPos[2] - oppPos[2]
        val d = hypot(dx, dz)
        val minD = ArenaGeometry.PLAYER_RADIUS * 2.1f
        if (d < minD && d > 0.001f) {
            val push = (minD - d) * 0.5f
            val nx = dx / d
            val nz = dz / d
            playerPos[0] += nx * push
            playerPos[2] += nz * push
            oppPos[0] -= nx * push
            oppPos[2] -= nz * push
        }
    }

    private fun updateShockwaves(dt: Float) {
        for (i in 0 until MAX_SHOCKWAVES) {
            val w = shockwaves[i]
            if (!w.active) continue
            w.life += dt
            val t = (w.life / w.duration).coerceIn(0f, 1f)
            w.radius = 0.5f + (w.maxRadius - 0.5f) * (1f - (1f - t) * (1f - t))
            if (w.life >= w.duration) w.active = false
        }
    }

    private fun updateParticles(dt: Float) {
        for (i in 0 until MAX_PARTICLES) {
            val p = particles[i]
            if (!p.active) continue
            p.life += dt
            if (p.life >= p.maxLife) {
                p.active = false
                continue
            }
            p.vy += p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.alpha = 1f - (p.life / p.maxLife)
        }
    }

    private fun spawnAmbientArenaParticles(dt: Float) {
        ambientTimer -= dt
        if (ambientTimer > 0f) return
        ambientTimer = if (arenaTheme == ArenaTheme.SKY_TEMPLE) 0.09f else 0.065f
        val activePillars = ArenaGeometry.pillarsFor(arenaTheme)
        val p = activePillars[Random.nextInt(activePillars.size)]
        val angle = Random.nextFloat() * 6.283f
        val r = p.radius * 0.85f
        spawnParticle(
            p.x + cos(angle) * r,
            p.height * 0.45f + Random.nextFloat() * 2.5f,
            p.z + sin(angle) * r,
            (Random.nextFloat() - 0.5f) * 0.6f,
            1.4f + Random.nextFloat() * 1.2f,
            (Random.nextFloat() - 0.5f) * 0.6f,
            0.28f,
            p.element.glGlowR, p.element.glGlowG, p.element.glGlowB,
            1.4f,
            kind = p.element.shaderKind,
        )
        // Arena-specific atmosphere motes (arctic snowfall or volcanic rising embers)
        when (arenaTheme) {
            ArenaTheme.FROST_PEAK -> {
                val sx = (Random.nextFloat() - 0.5f) * 28f
                val sz = (Random.nextFloat() - 0.5f) * 28f
                spawnParticle(
                    sx, 7.5f + Random.nextFloat() * 3.5f, sz,
                    0.85f + (Random.nextFloat() - 0.5f) * 0.6f,
                    -1.45f - Random.nextFloat() * 0.7f,
                    (Random.nextFloat() - 0.5f) * 0.6f,
                    0.18f + Random.nextFloat() * 0.14f,
                    0.78f, 0.96f, 1.0f,
                    3.4f,
                    gravity = 0f,
                    kind = 1f,
                )
            }
            ArenaTheme.MAGMA_FORGE -> {
                val ex = (Random.nextFloat() - 0.5f) * 28f
                val ez = (Random.nextFloat() - 0.5f) * 28f
                val hot = Random.nextFloat() < 0.5f
                spawnParticle(
                    ex, 0.25f + Random.nextFloat() * 0.6f, ez,
                    (Random.nextFloat() - 0.5f) * 1.1f,
                    2.4f + Random.nextFloat() * 2.2f,
                    (Random.nextFloat() - 0.5f) * 1.1f,
                    0.16f + Random.nextFloat() * 0.14f,
                    1.0f, if (hot) 0.72f else 0.30f, if (hot) 0.18f else 0.05f,
                    2.2f,
                    gravity = 0.25f,
                    kind = 0f,
                )
            }
            ArenaTheme.SKY_TEMPLE -> {}
        }
    }

    private fun spawnBurst(
        x: Float,
        y: Float,
        z: Float,
        element: ElementType,
        count: Int,
        speed: Float,
        gravity: Float = -2.2f,
    ) {
        // Add a crisp 4-point sakuga anime impact star flare at burst core!
        spawnParticle(
            x, y, z, 0f, 0.2f, 0f,
            0.95f,
            1f, 0.96f, 0.85f,
            0.22f,
            gravity = 0f,
            kind = 4f,
        )
        val kind = element.shaderKind
        for (i in 0 until count) {
            val th = Random.nextFloat() * 6.283f
            val ph = (Random.nextFloat() - 0.35f) * 2.4f
            val sp = speed * (0.35f + Random.nextFloat() * 0.75f)
            val useGlow = Random.nextBoolean()
            spawnParticle(
                x, y, z,
                cos(th) * cos(ph) * sp,
                sin(ph) * sp + 1.8f,
                sin(th) * cos(ph) * sp,
                0.22f + Random.nextFloat() * 0.20f,
                if (useGlow) element.glGlowR else element.glR,
                if (useGlow) element.glGlowG else element.glG,
                if (useGlow) element.glGlowB else element.glB,
                0.45f + Random.nextFloat() * 0.40f,
                gravity = gravity,
                kind = if (i % 6 == 0) 4f else kind,
            )
        }
    }

    private fun spawnParticle(
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        size: Float, r: Float, g: Float, b: Float,
        maxLife: Float,
        gravity: Float = 0f,
        kind: Float = 0f,
    ) {
        for (i in 0 until MAX_PARTICLES) {
            val p = particles[i]
            if (!p.active) {
                p.active = true
                p.x = x; p.y = y; p.z = z
                p.vx = vx; p.vy = vy; p.vz = vz
                p.size = size
                p.r = r; p.g = g; p.b = b
                p.alpha = 1f
                p.life = 0f
                p.maxLife = maxLife
                p.gravity = gravity
                p.kind = kind
                return
            }
        }
    }

    private fun allocProjectile(): ProjectileSlot? {
        for (i in 0 until MAX_PROJECTILES) {
            val slot = projectiles[i]
            if (!slot.active) {
                slot.trailHead = 0
                slot.trailCount = 0
                slot.trailSampleTimer = 0f
                return slot
            }
        }
        return null
    }

    private fun allocBarrier(fromPlayer: Boolean): BarrierSlot? {
        // Limit to 2 active walls per player so arena stays readable
        var countForOwner = 0
        var oldestIdx = -1
        var oldestLife = Float.MAX_VALUE
        for (i in 0 until MAX_BARRIERS) {
            val b = barriers[i]
            if (!b.active) continue
            if (b.fromPlayer == fromPlayer) {
                countForOwner++
                if (b.life < oldestLife) {
                    oldestLife = b.life
                    oldestIdx = i
                }
            }
        }
        if (countForOwner >= 2 && oldestIdx >= 0) return barriers[oldestIdx]
        for (i in 0 until MAX_BARRIERS) {
            if (!barriers[i].active) return barriers[i]
        }
        return null
    }

    private fun allocShockwave(): ShockwaveSlot? {
        for (i in 0 until MAX_SHOCKWAVES) {
            if (!shockwaves[i].active) return shockwaves[i]
        }
        return null
    }

    private fun showBanner(text: String, accent: ElementType, duration: Float) {
        bannerText = text
        bannerAccent = accent
        bannerTimer = duration
        emitHud(force = true)
    }

    private fun triggerCutIn(
        kanji: String,
        title: String,
        subtitle: String,
        color: androidx.compose.ui.graphics.Color,
        isUltimate: Boolean,
        durationSec: Float,
        slowMoSec: Float,
    ) {
        cutInSeq++
        cutInBanner = CutInBanner(
            id = cutInSeq,
            kanji = kanji,
            title = title,
            subtitle = subtitle,
            color = color,
            isUltimate = isUltimate,
        )
        cutInTimer = durationSec
        slowMoTimer = slowMoSec.coerceAtLeast(slowMoTimer)
        emitHud(force = true)
    }

    private fun triggerReactionBurst(
        x: Float,
        y: Float,
        z: Float,
        reaction: ElementReaction,
        elA: ElementType,
        elB: ElementType,
        fromPlayer: Boolean,
    ) {
        spawnShockwaveRing(x, y, z, elA, 6.4f, true)
        spawnGroundDecal(x, z, elA, 3.1f, isBig = true)
        spawnBurst(x, y, z, elA, 22, 13f)
        spawnBurst(x, y, z, elB, 18, 11f)
        setDynamicGlow(x, y + 0.5f, z, reaction.accentR, reaction.accentG, reaction.accentB, 6.8f)
        hitstopTimer = 0.052f
        fovKick = (fovKick + 6.0f).coerceAtMost(13f)
        screenShake = (screenShake + 0.58f).coerceAtMost(0.95f)
        soundAndHaptics?.playReaction(reaction)
        triggerCutIn(
            kanji = reaction.kanji,
            title = reaction.title,
            subtitle = reaction.subtitle,
            color = reaction.accentColor,
            isUltimate = false,
            durationSec = 0.86f,
            slowMoSec = if (fromPlayer) 0.34f else 0.22f,
        )
    }

    private fun sendSyncPacket(action: SpellAction) {
        if (!isPvp) return
        if (action != SpellAction.NONE) {
            localActionSeq++
            lastLocalAction = action
        }
        onSyncPacket(
            LocalSyncPacket(
                x = playerPos[0],
                y = playerPos[1],
                z = playerPos[2],
                yaw = playerYaw,
                hp = playerHp,
                element = playerElement,
                stance = playerStance,
                actionSeq = localActionSeq,
                actionType = lastLocalAction,
                aimX = lastAimX,
                aimY = lastAimY,
                aimZ = lastAimZ,
            )
        )
    }

    private fun emitHud(force: Boolean) {
        val xp = if (matchEnded) {
            (if (playerWon) 120L else 45L) + clashCount * 15L + reflectCount * 20L + reactionCount * 18L + propsBroken * 8L + (damageDealt / 5L)
        } else 0L
        val rank = CombatGrading.matchRank(
            won = playerWon,
            playerHp = playerHp,
            damageDealt = damageDealt,
            reactions = reactionCount,
            clashes = clashCount,
            reflects = reflectCount,
            propsBroken = propsBroken,
            maxCombo = maxCombo,
        )
        onHudSnapshot(
            HudSnapshot(
                playerHp = playerHp,
                opponentHp = oppHp,
                matchTimeSec = simTime,
                isDeflecting = playerDeflecting,
                isThirdPerson = thirdPerson,
                dashReadyFrac = (1f - (playerDashCd / currentDashMaxCd.coerceAtLeast(0.1f))).coerceIn(0f, 1f),
                wallReadyFrac = (1f - (playerWallCd / currentWallMaxCd.coerceAtLeast(0.1f))).coerceIn(0f, 1f),
                slamReadyFrac = (1f - (playerSlamCd / playerElement.slamCooldown)).coerceIn(0f, 1f),
                clashCount = clashCount,
                reflectCount = reflectCount,
                bannerText = bannerText,
                bannerAccent = bannerAccent,
                matchEnded = matchEnded,
                playerWon = playerWon,
                xpEarned = xp,
                playerOnHighGround = playerPos[1] > 0.7f,
                gesturesUsed = gesturesUsed,
                isFlying = playerFlying,
                flightEnergy = playerFlightEnergy,
                playerStatus = playerStatus,
                opponentStatus = oppStatus,
                avatarCharge = playerAvatarCharge,
                avatarActive = playerAvatarActive,
                oppAvatarActive = oppAvatarActive,
                comboCount = comboCount,
                playerHitFlash = playerHitFlash,
                practiceHits = practiceHits,
                cutIn = cutInBanner,
                reactionCount = reactionCount,
                ultimateCharge = playerUltimateCharge,
                maxCombo = maxCombo,
                comboGrade = CombatGrading.comboGrade(comboCount),
                propsBroken = propsBroken,
                damageDealt = damageDealt,
                ultimatesUsed = ultimatesUsed,
                matchRank = rank,
                activeElement = playerElement,
                secondaryElement = secondaryElement,
                swapReadyFrac = (1f - (playerSwapCd / currentSwapMaxCd.coerceAtLeast(0.1f))).coerceIn(0f, 1f),
                swappedDuringMatch = swappedDuringMatch,
                dojoBoltDone = dojoBoltDone,
                dojoSweepDone = dojoSweepDone,
                dojoWallDone = dojoWallDone,
                dojoSlamDone = dojoSlamDone,
                dojoSwapDone = dojoSwapDone,
                dojoFlightOrDeflectDone = dojoFlightOrDeflectDone,
                dojoAllDone = dojoAllDone,
            )
        )
    }

    private fun spawnBarrierAmbientParticles(dt: Float) {
        barrierFxTimer -= dt
        if (barrierFxTimer > 0f) return
        barrierFxTimer = 0.07f
        for (i in 0 until MAX_BARRIERS) {
            val b = barriers[i]
            if (!b.active) continue
            val t = (Random.nextFloat() * 2f - 1f) * b.halfWidth
            val tanX = -b.dirZ
            val tanZ = b.dirX
            val px = b.x + tanX * t
            val pz = b.z + tanZ * t
            val el = b.element
            when (el) {
                ElementType.FIRE -> {
                    // Roaring rising flames & glowing embers
                    val py = b.y + Random.nextFloat() * b.currentHeight * 0.75f
                    spawnParticle(
                        px, py, pz,
                        (Random.nextFloat() - 0.5f) * 1.1f,
                        3.8f + Random.nextFloat() * 3.4f,
                        (Random.nextFloat() - 0.5f) * 1.1f,
                        0.20f + Random.nextFloat() * 0.16f,
                        0.95f, 0.32f + Random.nextFloat() * 0.42f, 0.06f,
                        0.45f + Random.nextFloat() * 0.25f,
                        gravity = 1.2f,
                    )
                }
                ElementType.WATER -> {
                    // Frosty shimmering ice mist & droplets
                    val py = b.y + 0.3f + Random.nextFloat() * b.currentHeight
                    spawnParticle(
                        px, py, pz,
                        (Random.nextFloat() - 0.5f) * 0.9f,
                        0.9f + Random.nextFloat() * 1.5f,
                        (Random.nextFloat() - 0.5f) * 0.9f,
                        0.20f + Random.nextFloat() * 0.14f,
                        0.55f, 0.92f, 1.0f,
                        0.55f + Random.nextFloat() * 0.25f,
                        gravity = -0.8f,
                    )
                }
                ElementType.EARTH -> {
                    // Swirling jade dust motes & pebble crumbs
                    val py = b.y + Random.nextFloat() * 0.65f
                    spawnParticle(
                        px, py, pz,
                        (Random.nextFloat() - 0.5f) * 1.3f,
                        0.8f + Random.nextFloat() * 1.4f,
                        (Random.nextFloat() - 0.5f) * 1.3f,
                        0.18f + Random.nextFloat() * 0.12f,
                        0.58f, 0.85f, 0.34f,
                        0.50f + Random.nextFloat() * 0.22f,
                        gravity = -2.8f,
                    )
                }
                ElementType.AIR -> {
                    // Rapidly spiraling cyclone wisps
                    val angle = simTime * 7.5f + Random.nextFloat() * 6.28f
                    val py = b.y + Random.nextFloat() * b.currentHeight
                    spawnParticle(
                        b.x + cos(angle) * (b.halfWidth * 0.72f),
                        py,
                        b.z + sin(angle) * (b.halfWidth * 0.72f),
                        -sin(angle) * 4.5f,
                        2.8f + Random.nextFloat() * 2.2f,
                        cos(angle) * 4.5f,
                        0.22f + Random.nextFloat() * 0.14f,
                        0.88f, 0.96f, 1.0f,
                        0.38f + Random.nextFloat() * 0.18f,
                        gravity = 0f,
                    )
                }
            }
        }
    }

    private fun updateStatusEffects(dt: Float) {
        if (playerStatusTimer > 0f) {
            playerStatusTimer -= dt
            if (playerStatus == ElementStatus.BURN) {
                playerBurnTick -= dt
                if (playerBurnTick <= 0f) {
                    playerBurnTick = 0.7f
                    applyDamage(toPlayer = true, amount = 3, element = ElementType.FIRE, heavy = false, fromStatusTick = true)
                    spawnParticle(playerPos[0], playerPos[1] + 1.2f, playerPos[2], 0f, 3.2f, 0f, 0.24f, 1f, 0.42f, 0.08f, 0.4f, 1f)
                }
            }
            if (playerStatusTimer <= 0f) playerStatus = ElementStatus.NONE
        }
        if (oppStatusTimer > 0f) {
            oppStatusTimer -= dt
            if (oppStatus == ElementStatus.BURN) {
                oppBurnTick -= dt
                if (oppBurnTick <= 0f) {
                    oppBurnTick = 0.7f
                    applyDamage(toPlayer = false, amount = 3, element = ElementType.FIRE, heavy = false, fromStatusTick = true)
                    spawnParticle(oppPos[0], oppPos[1] + 1.2f, oppPos[2], 0f, 3.2f, 0f, 0.24f, 1f, 0.42f, 0.08f, 0.4f, 1f)
                }
            }
            if (oppStatusTimer <= 0f) oppStatus = ElementStatus.NONE
        }
    }

    private fun checkStatusCombo(hit: ElementType, status: ElementStatus): Pair<String, Int>? = when {
        hit == ElementType.FIRE && status == ElementStatus.CHILL -> "STEAM BURST!" to 10
        hit == ElementType.WATER && status == ElementStatus.BURN -> "VAPORIZE!" to 10
        hit == ElementType.AIR && status == ElementStatus.BURN -> "WILDFIRE!" to 12
        hit == ElementType.EARTH && status == ElementStatus.CHILL -> "SHATTER!" to 14
        hit == ElementType.FIRE && status == ElementStatus.CRACK -> "MAGMA!" to 11
        else -> null
    }

    private fun checkBarrierCombo(hit: ElementType, wall: ElementType): Pair<String, Int>? = when {
        hit == ElementType.FIRE && wall == ElementType.WATER -> "MELT WALL!" to 10
        hit == ElementType.AIR && wall == ElementType.FIRE -> "WILDFIRE!" to 12
        hit == ElementType.EARTH && wall == ElementType.WATER -> "ICE SHATTER!" to 14
        hit == ElementType.FIRE && wall == ElementType.EARTH -> "MAGMA BURST!" to 11
        else -> null
    }

    private fun hasActiveWallOwnedBy(fromPlayer: Boolean): Boolean {
        for (i in 0 until MAX_BARRIERS) {
            if (barriers[i].active && barriers[i].fromPlayer == fromPlayer) return true
        }
        return false
    }

    private fun clearEnemyProjectilesNear(cx: Float, cz: Float, radius: Float, fromPlayer: Boolean) {
        for (i in 0 until MAX_PROJECTILES) {
            val p = projectiles[i]
            if (!p.active || p.fromPlayer == fromPlayer) continue
            if (hypot(p.x - cx, p.z - cz) <= radius) {
                spawnBurst(p.x, p.y, p.z, p.element, 8, 6f)
                p.active = false
            }
        }
    }

    private fun spawnShockwaveRing(x: Float, y: Float, z: Float, el: ElementType, maxR: Float, isClash: Boolean) {
        val wave = allocShockwave() ?: return
        wave.active = true
        wave.element = el
        wave.x = x; wave.y = y; wave.z = z
        wave.radius = 0.45f; wave.maxRadius = maxR
        wave.life = 0f; wave.duration = 0.40f
        wave.isClash = isClash
    }

    private fun setDynamicGlow(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, intensity: Float) {
        dynamicLightPos[0] = x; dynamicLightPos[1] = y; dynamicLightPos[2] = z
        dynamicLightColor[0] = r; dynamicLightColor[1] = g; dynamicLightColor[2] = b
        dynamicLightIntensity = intensity
    }

    private fun wrapAngle(a: Float): Float {
        var r = a
        val twoPi = (PI * 2.0).toFloat()
        while (r > PI.toFloat()) r -= twoPi
        while (r < -PI.toFloat()) r += twoPi
        return r
    }

    private fun buildDestructibleProps(): Array<DestructiblePropSlot> {
        val list = ArrayList<DestructiblePropSlot>(16)
        var idx = 0
        // 8 outer carved Stone Toro Lanterns (exact previous coordinates!)
        for (li in 0 until 8) {
            val deg = li * 45f + 22.5f
            val rad = Math.toRadians(deg.toDouble())
            val lx = -sin(rad).toFloat() * 16.05f
            val lz = -cos(rad).toFloat() * 16.05f
            list.add(DestructiblePropSlot(PropKind.LANTERN, lx, lz, deg, radius = 0.62f, height = 2.85f, maxHp = 28f, index = idx++))
        }
        // 4 outer corner flaming temple Braziers
        val brazierAngles = floatArrayOf(45f, 135f, 225f, 315f)
        for (deg in brazierAngles) {
            val rad = Math.toRadians(deg.toDouble())
            val bx = -sin(rad).toFloat() * 16.5f
            val bz = -cos(rad).toFloat() * 16.5f
            list.add(DestructiblePropSlot(PropKind.BRAZIER, bx, bz, deg, radius = 0.65f, height = 2.7f, maxHp = 32f, index = idx++))
        }
        // 4 inner Ceramic Spirit Urns flanking the central dais ramps (easy mid-duel destruction!)
        val urnAngles = floatArrayOf(38f, 142f, 218f, 322f)
        for (deg in urnAngles) {
            val rad = Math.toRadians(deg.toDouble())
            val ux = -sin(rad).toFloat() * 6.4f
            val uz = -cos(rad).toFloat() * 6.4f
            list.add(DestructiblePropSlot(PropKind.URN, ux, uz, deg, radius = 0.56f, height = 1.45f, maxHp = 18f, index = idx++))
        }
        return list.toTypedArray()
    }

    private fun damageProp(pr: DestructiblePropSlot, dmg: Float, el: ElementType, fromPlayer: Boolean) {
        if (pr.destroyed) return
        pr.hp -= dmg
        pr.hitFlash = 1f
        pr.shake = 1f
        if (pr.hp <= 0f) {
            pr.destroyed = true
            propsBroken++
            soundAndHaptics?.playPropBreak(pr.kind)
            spawnGroundDecal(pr.x, pr.z, el, if (pr.kind == PropKind.URN) 1.65f else 2.25f, isBig = false)
            spawnBurst(pr.x, pr.y + pr.height * 0.5f, pr.z, el, 24, 10.5f, gravity = -10f)
            screenShake = (screenShake + 0.16f).coerceAtMost(0.85f)
            if (fromPlayer) {
                playerUltimateCharge = (playerUltimateCharge + 0.14f).coerceAtMost(1f)
                playerAvatarCharge = (playerAvatarCharge + 0.08f).coerceAtMost(1f)
                if (playerHp < MAX_HP) {
                    playerHp = (playerHp + 5).coerceAtMost(MAX_HP)
                    spawnDamagePop(pr.x, pr.y + 1.5f, pr.z, "+5 HP", 0.35f, 1.0f, 0.58f, isBig = false)
                } else {
                    spawnDamagePop(pr.x, pr.y + 1.5f, pr.z, "SMASH!", 1.0f, 0.88f, 0.36f, isBig = false)
                }
            }
            emitHud(force = true)
        }
    }

    private fun updateProps(dt: Float) {
        for (i in props.indices) {
            val pr = props[i]
            if (pr.hitFlash > 0f) pr.hitFlash = (pr.hitFlash - dt * 4.2f).coerceAtLeast(0f)
            if (pr.shake > 0f) pr.shake = (pr.shake - dt * 5.0f).coerceAtLeast(0f)
        }
    }

    private fun spawnGroundDecal(x: Float, z: Float, el: ElementType, radius: Float, isBig: Boolean) {
        var slot: GroundDecalSlot? = null
        var oldestLife = -1f
        for (i in 0 until MAX_DECALS) {
            val d = decals[i]
            if (!d.active) {
                slot = d
                break
            }
            if (d.life > oldestLife) {
                oldestLife = d.life
                slot = d
            }
        }
        val target = slot ?: return
        target.active = true
        target.element = el
        target.x = x
        target.z = z
        target.y = ArenaGeometry.getArenaHeight(x, z)
        target.radius = radius.coerceIn(0.9f, 5.2f)
        target.yawDeg = Random.nextFloat() * 360f
        target.life = 0f
        target.maxLife = if (isBig) 18f else 12.5f
        target.isBig = isBig
    }

    private fun updateDecals(dt: Float) {
        for (i in 0 until MAX_DECALS) {
            val d = decals[i]
            if (!d.active) continue
            d.life += dt
            if (d.life >= d.maxLife) d.active = false
        }
    }

    private fun spawnDamagePop(x: Float, y: Float, z: Float, text: String, r: Float, g: Float, b: Float, isBig: Boolean) {
        var slot: DamagePopSlot? = null
        var oldestLife = -1f
        for (i in 0 until MAX_DAMAGE_POPS) {
            val p = damagePops[i]
            if (!p.active) {
                slot = p
                break
            }
            if (p.life > oldestLife) {
                oldestLife = p.life
                slot = p
            }
        }
        val target = slot ?: return
        target.active = true
        target.x = x
        target.y = y
        target.z = z
        target.vy = if (isBig) 2.5f else 1.8f
        target.text = text
        target.r = r; target.g = g; target.b = b
        target.isBig = isBig
        target.life = 0f
        target.maxLife = if (isBig) 1.05f else 0.78f
    }

    private fun updateDamagePops(dt: Float) {
        for (i in 0 until MAX_DAMAGE_POPS) {
            val p = damagePops[i]
            if (!p.active) continue
            p.life += dt
            p.y += p.vy * dt
            p.vy *= (1f - dt * 2.2f).coerceAtLeast(0.4f)
            if (p.life >= p.maxLife) p.active = false
        }
    }

    private fun spawnUltimate(
        fromPlayer: Boolean,
        element: ElementType,
        origin: FloatArray,
        dirX: Float,
        dirZ: Float,
        triggerBanner: Boolean = true,
    ) {
        val slot = ultimates.firstOrNull { !it.active } ?: ultimates[0]
        val len = hypot(dirX, dirZ).coerceAtLeast(0.01f)
        val nx = dirX / len
        val nz = dirZ / len
        val target = if (fromPlayer) oppPos else playerPos

        slot.active = true
        slot.fromPlayer = fromPlayer
        slot.element = element
        slot.dirX = nx; slot.dirY = 0f; slot.dirZ = nz
        slot.targetX = target[0]
        slot.targetZ = target[2]
        slot.life = 0f
        slot.tickTimer = 0f
        slot.hitCount = 0
        slot.impacted = false
        slot.decalTimer = 0f
        slot.spineHead = 0
        slot.spineCount = 0
        slot.spineTimer = 0f

        when (element) {
            ElementType.FIRE, ElementType.WATER -> {
                // Soaring multi-segment Flame Dragon / Water Dragon launching forward!
                slot.x = origin[0] + nx * 1.4f
                slot.y = origin[1] + 1.55f
                slot.z = origin[2] + nz * 1.4f
                slot.speed = if (element == ElementType.FIRE) 21f else 18f
                slot.maxLife = 1.65f
            }
            ElementType.EARTH -> {
                // Colossal jade-cracked Meteor Boulder descending directly onto the opponent!
                slot.x = target[0]
                slot.z = target[2]
                slot.startY = ArenaGeometry.getArenaHeight(target[0], target[2]) + 13.5f
                slot.y = slot.startY
                slot.speed = 24f
                slot.maxLife = 1.25f
            }
            ElementType.AIR -> {
                // Towering spiraling Typhoon Cyclone surging toward the opponent!
                slot.x = origin[0] + nx * 1.6f
                slot.y = ArenaGeometry.getArenaHeight(origin[0], origin[2])
                slot.z = origin[2] + nz * 1.6f
                slot.speed = 13.5f
                slot.maxLife = 2.0f
            }
        }

        soundAndHaptics?.playUltimate(element)
        fovKick = (fovKick + 9f).coerceAtMost(14f)
        screenShake = (screenShake + 0.55f).coerceAtMost(0.95f)
        setDynamicGlow(slot.x, slot.y + 1.2f, slot.z, element.glGlowR, element.glGlowG, element.glGlowB, 7.0f)
        if (triggerBanner) {
            val meta = ElementUltimateMeta.forElement(element)
            triggerCutIn(
                kanji = meta.kanji,
                title = meta.title,
                subtitle = meta.subtitle,
                color = element.glowColor,
                isUltimate = true,
                durationSec = 1.05f,
                slowMoSec = 0.52f,
            )
        }
    }

    private fun updateUltimates(dt: Float) {
        for (i in 0 until MAX_ULTIMATES) {
            val u = ultimates[i]
            if (!u.active) continue
            u.life += dt
            if (u.life >= u.maxLife) {
                u.active = false
                continue
            }
            val targetPos = if (u.fromPlayer) oppPos else playerPos
            val targetVel = if (u.fromPlayer) oppVel else playerVel

            when (u.element) {
                ElementType.FIRE, ElementType.WATER -> {
                    // Serpentine dragon S-curve tracking slightly toward opponent!
                    val dx = targetPos[0] - u.x
                    val dz = targetPos[2] - u.z
                    val d = hypot(dx, dz).coerceAtLeast(0.01f)
                    u.dirX = u.dirX * 0.90f + (dx / d) * 0.10f
                    u.dirZ = u.dirZ * 0.90f + (dz / d) * 0.10f
                    val dl = hypot(u.dirX, u.dirZ).coerceAtLeast(0.01f)
                    u.dirX /= dl; u.dirZ /= dl

                    val tanX = -u.dirZ
                    val tanZ = u.dirX
                    val wave = sin(u.life * 10.5f) * (if (u.element == ElementType.FIRE) 2.2f else 1.8f)
                    u.x += (u.dirX * u.speed + tanX * wave * 1.4f) * dt
                    u.z += (u.dirZ * u.speed + tanZ * wave * 1.4f) * dt
                    val groundY = ArenaGeometry.getArenaHeight(u.x, u.z)
                    u.y = groundY + 1.45f + sin(u.life * 8.2f) * 0.65f + (if (u.element == ElementType.WATER) 0.25f else 0f)

                    // Record spine segment trail for undulating dragon body
                    u.spineTimer -= dt
                    if (u.spineCount == 0 || u.spineTimer <= 0f) {
                        u.spineTimer = 0.028f
                        u.spineX[u.spineHead] = u.x
                        u.spineY[u.spineHead] = u.y
                        u.spineZ[u.spineHead] = u.z
                        u.spineHead = (u.spineHead + 1) % UltimateSlot.SPINE_LEN
                        if (u.spineCount < UltimateSlot.SPINE_LEN) u.spineCount++
                    }

                    u.decalTimer -= dt
                    if (u.decalTimer <= 0f) {
                        u.decalTimer = 0.18f
                        spawnGroundDecal(u.x, u.z, u.element, 2.35f, isBig = false)
                        spawnBurst(u.x, u.y, u.z, u.element, 5, 5.5f)
                    }
                    setDynamicGlow(u.x, u.y + 0.6f, u.z, u.element.glGlowR, u.element.glGlowG, u.element.glGlowB, 6.2f)

                    // Pierce & shatter barriers + smash props!
                    for (bi in 0 until MAX_BARRIERS) {
                        val b = barriers[bi]
                        if (!b.active || b.fromPlayer == u.fromPlayer) continue
                        if (hypot(u.x - b.x, u.z - b.z) < 2.6f) shatterBarrier(b)
                    }
                    for (pi in props.indices) {
                        val pr = props[pi]
                        if (pr.destroyed) continue
                        if (hypot(u.x - pr.x, u.z - pr.z) < 2.2f) damageProp(pr, 99f, u.element, u.fromPlayer)
                    }

                    // Hit opposing fighter once with massive dragon strike!
                    if (u.hitCount == 0 && hypot(u.x - targetPos[0], u.z - targetPos[2]) < 2.2f) {
                        u.hitCount = 1
                        targetVel[0] += u.dirX * 16f
                        targetVel[2] += u.dirZ * 16f
                        applyDamage(toPlayer = !u.fromPlayer, amount = 26, element = u.element, heavy = true)
                        spawnShockwaveRing(u.x, u.y, u.z, u.element, 6.8f, true)
                        spawnGroundDecal(u.x, u.z, u.element, 3.8f, isBig = true)
                        spawnBurst(u.x, u.y, u.z, u.element, 32, 14f)
                        hitstopTimer = 0.068f
                        screenShake = 0.85f
                    }
                }
                ElementType.EARTH -> {
                    if (!u.impacted) {
                        val groundY = ArenaGeometry.getArenaHeight(u.targetX, u.targetZ)
                        u.y -= u.speed * dt
                        spawnParticle(
                            u.x + (Random.nextFloat() - 0.5f) * 1.4f,
                            u.y + 0.6f,
                            u.z + (Random.nextFloat() - 0.5f) * 1.4f,
                            0f, 3.2f, 0f, 0.36f, 0.32f, 0.96f, 0.45f, 0.42f, kind = 2f,
                        )
                        if (u.y <= groundY + 0.4f) {
                            u.y = groundY + 0.4f
                            u.impacted = true
                            u.life = u.maxLife - 0.45f
                            spawnShockwaveRing(u.x, groundY + 0.2f, u.z, ElementType.EARTH, 8.8f, true)
                            spawnGroundDecal(u.x, u.z, ElementType.EARTH, 4.9f, isBig = true)
                            spawnBurst(u.x, groundY + 1.0f, u.z, ElementType.EARTH, 42, 16f, gravity = -12f)
                            setDynamicGlow(u.x, groundY + 2.0f, u.z, 0.40f, 1.0f, 0.52f, 8.0f)
                            hitstopTimer = 0.072f
                            screenShake = 0.95f
                            soundAndHaptics?.playShockwave()

                            for (bi in 0 until MAX_BARRIERS) {
                                val b = barriers[bi]
                                if (!b.active) continue
                                if (hypot(b.x - u.x, b.z - u.z) < 7.2f) shatterBarrier(b)
                            }
                            for (pi in props.indices) {
                                val pr = props[pi]
                                if (pr.destroyed) continue
                                if (hypot(pr.x - u.x, pr.z - u.z) < 7.0f) damageProp(pr, 99f, ElementType.EARTH, u.fromPlayer)
                            }
                            val d = hypot(targetPos[0] - u.x, targetPos[2] - u.z)
                            if (d < 5.6f) {
                                val inv = 1f / d.coerceAtLeast(0.1f)
                                targetVel[0] += (targetPos[0] - u.x) * inv * 16f
                                targetVel[2] += (targetPos[2] - u.z) * inv * 16f
                                applyDamage(toPlayer = !u.fromPlayer, amount = 28, element = ElementType.EARTH, heavy = true)
                            }
                        }
                    }
                }
                ElementType.AIR -> {
                    // Sweeping cyclone pulling enemy projectiles and slicing repeatedly!
                    val dx = targetPos[0] - u.x
                    val dz = targetPos[2] - u.z
                    val d = hypot(dx, dz).coerceAtLeast(0.01f)
                    u.dirX = u.dirX * 0.88f + (dx / d) * 0.12f
                    u.dirZ = u.dirZ * 0.88f + (dz / d) * 0.12f
                    val dl = hypot(u.dirX, u.dirZ).coerceAtLeast(0.01f)
                    u.dirX /= dl; u.dirZ /= dl
                    u.x += u.dirX * u.speed * dt
                    u.z += u.dirZ * u.speed * dt
                    u.y = ArenaGeometry.getArenaHeight(u.x, u.z)

                    // Pull enemy projectiles into vortex & destroy them!
                    clearEnemyProjectilesNear(u.x, u.z, 4.2f, fromPlayer = u.fromPlayer)
                    for (pi in props.indices) {
                        val pr = props[pi]
                        if (pr.destroyed) continue
                        if (hypot(pr.x - u.x, pr.z - u.z) < 3.0f) damageProp(pr, 99f, ElementType.AIR, u.fromPlayer)
                    }
                    u.decalTimer -= dt
                    if (u.decalTimer <= 0f) {
                        u.decalTimer = 0.25f
                        spawnGroundDecal(u.x, u.z, ElementType.AIR, 2.7f, isBig = false)
                        spawnBurst(u.x, u.y + 1.8f, u.z, ElementType.AIR, 6, 6.5f, gravity = 1.8f)
                    }
                    u.tickTimer -= dt
                    if (u.tickTimer <= 0f && u.hitCount < 2 && hypot(u.x - targetPos[0], u.z - targetPos[2]) < 3.4f) {
                        u.tickTimer = 0.42f
                        u.hitCount++
                        targetVel[0] += u.dirX * 12f
                        targetVel[2] += u.dirZ * 12f
                        applyDamage(toPlayer = !u.fromPlayer, amount = if (u.hitCount == 1) 12 else 14, element = ElementType.AIR, heavy = true)
                        spawnShockwaveRing(u.x, u.y + 0.8f, u.z, ElementType.AIR, 5.2f, true)
                    }
                }
            }
        }
    }
}
