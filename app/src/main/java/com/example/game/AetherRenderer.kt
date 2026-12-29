package com.example.game

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * 60 FPS OpenGL ES 3.0 Renderer with zero per-frame object allocations.
 * Features sculpted articulated POV martial-arts hands, Iron Man dual-hand thruster flight pose,
 * and distinct animated 3D elemental barrier walls & projectiles for Fire, Water, Earth, and Air.
 */
class AetherRenderer(
    private val sim: DuelSimulation,
    private val onDamagePops: (List<ScreenDamagePop>) -> Unit = {},
) : GLSurfaceView.Renderer {

    private var litProgram = 0
    private var skyProgram = 0
    private var particleProgram = 0
    private var trailProgram = 0
    private var shadowProgram = 0
    private var outlineProgram = 0
    private var bloomExtractProgram = 0
    private var blurProgram = 0
    private var compositeProgram = 0

    // Uniform locations
    private var uLitMvp = 0
    private var uLitModel = 0
    private var uLitLightSpace = 0
    private var uLitColor = 0
    private var uLitEmissive = 0
    private var uLitMaterial = 0
    private var uLitLightDir = 0
    private var uLitCameraPos = 0
    private var uLitFogDensity = 0
    private var uLitFogColor = 0
    private var uLitGlowPos = 0
    private var uLitGlowColor = 0
    private var uLitGlowIntensity = 0
    private var uLitTime = 0
    private var uLitShadowMap = 0
    private var uLitHasShadows = 0
    private var uLitProjLightCount = 0
    private var uLitProjLightPos = 0
    private var uLitProjLightColor = 0
    private var uLitProjLightIntensity = 0
    private var uLitToonStyle = 0
    private var uLitSurfaceMode = 0
    private var uLitArenaTheme = 0

    private var uSkyMvp = 0
    private var uSkyTime = 0
    private var uSkyArenaTheme = 0
    private var uPartVp = 0
    private var uPartScale = 0
    private var uPartTime = 0
    private var uTrailVp = 0
    private var uTrailTime = 0
    private var uShadowLightMvp = 0
    private var uOutlineVp = 0
    private var uOutlineModel = 0
    private var uOutlineWidth = 0
    private var uOutlineColor = 0
    private var uBloomScene = 0
    private var uBlurTex = 0
    private var uBlurDir = 0
    private var uCompScene = 0
    private var uCompBloom = 0
    private var uCompBloomStrength = 0
    private var uCompChroma = 0
    private var uCompTime = 0
    private var uCompActionLines = 0
    private var uCompShockCount = 0
    private var uCompShockAspect = 0
    private var uCompShockWaves = 0
    private var uCompShockColors = 0

    private var viewWidth = 1280
    private var viewHeightInt = 720
    private var viewHeight = 720f
    private var viewAspect = 1.77f
    private var lastFrameNs = 0L
    private var lastFrameDt = 0.016f
    private var frameCounter = 0

    // High-Resolution Soft Shadow Map FBO (2048x2048 with 16-tap Vogel-disk PCF)
    private val shadowSize = 2048
    private var shadowFbo = 0
    private var shadowDepthTex = 0
    private var shadowsReady = false

    // Offscreen Scene & Half-Res Ping-Pong Bloom FBOs
    private var postReady = false
    private var useHdrColor = false
    private var sceneFbo = 0
    private var sceneColorTex = 0
    private var sceneDepthRb = 0
    private var bloomW = 640
    private var bloomH = 360
    private val bloomFbo = IntArray(2)
    private val bloomTex = IntArray(2)
    private var quadVao = 0
    private var quadVbo = 0

    // Material state (set cleanly before draw calls to avoid changing every signature)
    private var curMetallic = 0.08f
    private var curRoughness = 0.62f
    private var curToonStyle = -1f // -1 = PBR Three-Point + IBL temple/fighters, 0..3 = Sculpted Elements
    private var curSurfaceMode = 0f // 0 = character/skin/cloth, 1 = ashlar stone blocks, 2 = brushed gold, 3 = wood
    private var renderingShadowPass = false
    private var renderingOutlinePass = false

    // Procedural high-poly sculpted meshes
    private lateinit var cubeMesh: MeshHandle
    private lateinit var cylMesh: MeshHandle
    private lateinit var coneMesh: MeshHandle
    private lateinit var crystalMesh: MeshHandle
    private lateinit var waveArcMesh: MeshHandle
    private lateinit var flameCurtainMesh: MeshHandle
    private lateinit var rockSlabMesh: MeshHandle
    private lateinit var iceShardMesh: MeshHandle
    private lateinit var windRibbonMesh: MeshHandle
    private lateinit var limbMesh: MeshHandle
    private lateinit var capsuleMesh: MeshHandle
    private lateinit var forearmMesh: MeshHandle
    private lateinit var palmMesh: MeshHandle
    private lateinit var ringMesh: MeshHandle
    private lateinit var rampMesh: MeshHandle
    private lateinit var sphereMesh: MeshHandle
    private lateinit var skyDomeMesh: MeshHandle
    private lateinit var flameSculptMesh: MeshHandle
    private lateinit var boulderSculptMesh: MeshHandle
    private lateinit var iceClusterMesh: MeshHandle
    private lateinit var windVortexMesh: MeshHandle
    private lateinit var torsoMesh: MeshHandle
    private lateinit var capeMesh: MeshHandle
    private lateinit var pauldronMesh: MeshHandle

    // Dynamic particle VBO (interleaved x,y,z,size,r,g,b,a,kind = 9 floats/particle)
    private val particleStrideFloats = 9
    private val particleData = FloatArray(DuelSimulation.MAX_PARTICLES * particleStrideFloats)
    private lateinit var particleBuffer: FloatBuffer
    private var particleVao = 0
    private var particleVbo = 0

    // Dynamic camera-facing elemental ribbon trail VBO (x,y,z,u,v,r,g,b,a,kind = 10 floats/vert)
    private val trailStrideFloats = 10
    private val maxTrailVerts = DuelSimulation.MAX_PROJECTILES * DuelSimulation.TRAIL_LEN * 6
    private val trailData = FloatArray(maxTrailVerts * trailStrideFloats)
    private lateinit var trailBuffer: FloatBuffer
    private var trailVao = 0
    private var trailVbo = 0

    // Zero-GC uniform arrays for 6 dynamic projectile lights & 6 screen-space refractive shockwaves
    private val projLightPosBuf = FloatArray(6 * 3)
    private val projLightColBuf = FloatArray(6 * 3)
    private val projLightIntBuf = FloatArray(6)
    private val shockWaveBuf = FloatArray(6 * 4)
    private val shockColBuf = FloatArray(6 * 4)
    private val tmpWorldVec = FloatArray(4)
    private val tmpClipVec = FloatArray(4)
    private val projectedPops = ArrayList<ScreenDamagePop>(DuelSimulation.MAX_DAMAGE_POPS)
    private var lastEmittedPopCount = 0

    // Pre-allocated matrices (zero-GC)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val lightProjMatrix = FloatArray(16)
    private val lightViewMatrix = FloatArray(16)
    private val lightSpaceMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val handRootMatrix = FloatArray(16)
    private val palmMatrix = FloatArray(16)
    private val bone1Matrix = FloatArray(16)
    private val bone2Matrix = FloatArray(16)
    private val bone3Matrix = FloatArray(16)
    private val childMatrix = FloatArray(16)
    private val camPos = FloatArray(3)

    // Smoothed continuous POV hand pose state (0 = left, 1 = right; zero-GC)
    private var handStateReady = false
    private val curFwd = FloatArray(2)
    private val curVert = FloatArray(2)
    private val curSpread = FloatArray(2)
    private val curPitch = FloatArray(2)
    private val curYaw = FloatArray(2)
    private val curRoll = FloatArray(2)
    private val curCurl = FloatArray(2)
    private val curSplay = FloatArray(2)
    private val curThumbCurl = FloatArray(2)
    private val fingerXBase = floatArrayOf(0.044f, 0.015f, -0.015f, -0.043f)
    private val fingerYBase = floatArrayOf(0.004f, 0.009f, 0.005f, -0.003f)
    private val fingerZBase = floatArrayOf(-0.095f, -0.104f, -0.099f, -0.087f)
    private val fingerLen1 = floatArrayOf(0.042f, 0.048f, 0.044f, 0.034f)
    private val fingerLen2 = floatArrayOf(0.030f, 0.035f, 0.032f, 0.025f)
    private val fingerLen3 = floatArrayOf(0.023f, 0.026f, 0.024f, 0.020f)
    private val fingerRad = floatArrayOf(0.021f, 0.022f, 0.021f, 0.018f)
    private val handSides = floatArrayOf(-1f, 1f)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.04f, 0.06f, 0.12f, 1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        litProgram = GlShaders.compileProgram(GlShaders.LIT_VERT, GlShaders.LIT_FRAG)
        uLitMvp = GLES30.glGetUniformLocation(litProgram, "uMVP")
        uLitModel = GLES30.glGetUniformLocation(litProgram, "uModel")
        uLitLightSpace = GLES30.glGetUniformLocation(litProgram, "uLightSpaceMatrix")
        uLitColor = GLES30.glGetUniformLocation(litProgram, "uColor")
        uLitEmissive = GLES30.glGetUniformLocation(litProgram, "uEmissive")
        uLitMaterial = GLES30.glGetUniformLocation(litProgram, "uMaterial")
        uLitLightDir = GLES30.glGetUniformLocation(litProgram, "uLightDir")
        uLitCameraPos = GLES30.glGetUniformLocation(litProgram, "uCameraPos")
        uLitFogDensity = GLES30.glGetUniformLocation(litProgram, "uFogDensity")
        uLitFogColor = GLES30.glGetUniformLocation(litProgram, "uFogColor")
        uLitGlowPos = GLES30.glGetUniformLocation(litProgram, "uGlowPos")
        uLitGlowColor = GLES30.glGetUniformLocation(litProgram, "uGlowColor")
        uLitGlowIntensity = GLES30.glGetUniformLocation(litProgram, "uGlowIntensity")
        uLitTime = GLES30.glGetUniformLocation(litProgram, "uTime")
        uLitShadowMap = GLES30.glGetUniformLocation(litProgram, "uShadowMap")
        uLitHasShadows = GLES30.glGetUniformLocation(litProgram, "uHasShadows")
        uLitProjLightCount = GLES30.glGetUniformLocation(litProgram, "uProjLightCount")
        uLitProjLightPos = GLES30.glGetUniformLocation(litProgram, "uProjLightPos")
        uLitProjLightColor = GLES30.glGetUniformLocation(litProgram, "uProjLightColor")
        uLitProjLightIntensity = GLES30.glGetUniformLocation(litProgram, "uProjLightIntensity")
        uLitToonStyle = GLES30.glGetUniformLocation(litProgram, "uToonStyle")
        uLitSurfaceMode = GLES30.glGetUniformLocation(litProgram, "uSurfaceMode")
        uLitArenaTheme = GLES30.glGetUniformLocation(litProgram, "uArenaTheme")

        skyProgram = GlShaders.compileProgram(GlShaders.SKY_VERT, GlShaders.SKY_FRAG)
        uSkyMvp = GLES30.glGetUniformLocation(skyProgram, "uMVP")
        uSkyTime = GLES30.glGetUniformLocation(skyProgram, "uTime")
        uSkyArenaTheme = GLES30.glGetUniformLocation(skyProgram, "uArenaTheme")

        particleProgram = GlShaders.compileProgram(GlShaders.PARTICLE_VERT, GlShaders.PARTICLE_FRAG)
        uPartVp = GLES30.glGetUniformLocation(particleProgram, "uVP")
        uPartScale = GLES30.glGetUniformLocation(particleProgram, "uPointScale")
        uPartTime = GLES30.glGetUniformLocation(particleProgram, "uTime")

        trailProgram = GlShaders.compileProgram(GlShaders.TRAIL_VERT, GlShaders.TRAIL_FRAG)
        uTrailVp = GLES30.glGetUniformLocation(trailProgram, "uVP")
        uTrailTime = GLES30.glGetUniformLocation(trailProgram, "uTime")

        shadowProgram = GlShaders.compileProgram(GlShaders.SHADOW_VERT, GlShaders.SHADOW_FRAG)
        uShadowLightMvp = GLES30.glGetUniformLocation(shadowProgram, "uLightMVP")

        outlineProgram = GlShaders.compileProgram(GlShaders.OUTLINE_VERT, GlShaders.OUTLINE_FRAG)
        uOutlineVp = GLES30.glGetUniformLocation(outlineProgram, "uVP")
        uOutlineModel = GLES30.glGetUniformLocation(outlineProgram, "uModel")
        uOutlineWidth = GLES30.glGetUniformLocation(outlineProgram, "uOutlineWidth")
        uOutlineColor = GLES30.glGetUniformLocation(outlineProgram, "uOutlineColor")

        bloomExtractProgram = GlShaders.compileProgram(GlShaders.QUAD_VERT, GlShaders.BLOOM_EXTRACT_FRAG)
        uBloomScene = GLES30.glGetUniformLocation(bloomExtractProgram, "uScene")

        blurProgram = GlShaders.compileProgram(GlShaders.QUAD_VERT, GlShaders.BLUR_FRAG)
        uBlurTex = GLES30.glGetUniformLocation(blurProgram, "uTex")
        uBlurDir = GLES30.glGetUniformLocation(blurProgram, "uDirection")

        compositeProgram = GlShaders.compileProgram(GlShaders.QUAD_VERT, GlShaders.COMPOSITE_FRAG)
        uCompScene = GLES30.glGetUniformLocation(compositeProgram, "uScene")
        uCompBloom = GLES30.glGetUniformLocation(compositeProgram, "uBloom")
        uCompBloomStrength = GLES30.glGetUniformLocation(compositeProgram, "uBloomStrength")
        uCompChroma = GLES30.glGetUniformLocation(compositeProgram, "uChromaAmount")
        uCompTime = GLES30.glGetUniformLocation(compositeProgram, "uTime")
        uCompActionLines = GLES30.glGetUniformLocation(compositeProgram, "uActionLines")
        uCompShockCount = GLES30.glGetUniformLocation(compositeProgram, "uShockCount")
        uCompShockAspect = GLES30.glGetUniformLocation(compositeProgram, "uShockAspect")
        uCompShockWaves = GLES30.glGetUniformLocation(compositeProgram, "uShockWaves")
        uCompShockColors = GLES30.glGetUniformLocation(compositeProgram, "uShockColors")

        // Check float render target support cleanly for safe HDR bloom across devices/emulators
        val exts = GLES30.glGetString(GLES30.GL_EXTENSIONS) ?: ""
        useHdrColor = exts.contains("EXT_color_buffer_float") || exts.contains("EXT_color_buffer_half_float")

        // Directional light frustum covering the entire floating temple arena
        Matrix.orthoM(lightProjMatrix, 0, -21f, 21f, -21f, 21f, 2f, 64f)
        Matrix.setLookAtM(lightViewMatrix, 0, -16f, 20f, -15f, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(lightSpaceMatrix, 0, lightProjMatrix, 0, lightViewMatrix, 0)

        initShadowFbo()
        initFullscreenQuad()

        cubeMesh = MeshBuffers.buildCube()
        cylMesh = MeshBuffers.buildCylinder(48)
        coneMesh = MeshBuffers.buildCone(24)
        crystalMesh = MeshBuffers.buildCrystalSpire(8)
        waveArcMesh = MeshBuffers.buildWaveArc(22)
        flameCurtainMesh = MeshBuffers.buildFlameCurtain(32, 12)
        rockSlabMesh = MeshBuffers.buildRockSlab(11)
        iceShardMesh = MeshBuffers.buildIceGlacierShard(7)
        windRibbonMesh = MeshBuffers.buildWindRibbonWall(28, 8)
        limbMesh = MeshBuffers.buildTaperedLimb(0.58f, 0.42f, 20)
        capsuleMesh = MeshBuffers.buildCapsuleBone(0.56f, 0.44f, 16, 24)
        forearmMesh = MeshBuffers.buildCapsuleBone(0.66f, 0.40f, 18, 26)
        palmMesh = MeshBuffers.buildSculptedPalm(14, 28)
        ringMesh = MeshBuffers.buildRing(0.84f, 1.0f, 0.10f, 56)
        rampMesh = MeshBuffers.buildRamp()
        sphereMesh = MeshBuffers.buildSphere(20, 28)
        skyDomeMesh = MeshBuffers.buildSkyDome(18, 32)
        flameSculptMesh = MeshBuffers.buildFlameSculpt(18, 24)
        boulderSculptMesh = MeshBuffers.buildBoulderSculpt(14, 20)
        iceClusterMesh = MeshBuffers.buildIceCrystalSculpt()
        windVortexMesh = MeshBuffers.buildWindVortexSculpt(3, 26)
        torsoMesh = MeshBuffers.buildSculptedTorso(14, 24)
        capeMesh = MeshBuffers.buildSculptedCape(16, 10)
        pauldronMesh = MeshBuffers.buildSculptedPauldron(10, 20)

        val bb = ByteBuffer.allocateDirect(particleData.size * 4).order(ByteOrder.nativeOrder())
        particleBuffer = bb.asFloatBuffer()
        val vaos = IntArray(2)
        val vbos = IntArray(2)
        GLES30.glGenVertexArrays(2, vaos, 0)
        GLES30.glGenBuffers(2, vbos, 0)
        particleVao = vaos[0]
        particleVbo = vbos[0]
        GLES30.glBindVertexArray(particleVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, particleData.size * 4, null, GLES30.GL_DYNAMIC_DRAW)
        val strideBytes = particleStrideFloats * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, strideBytes, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, strideBytes, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 4, GLES30.GL_FLOAT, false, strideBytes, 4 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, strideBytes, 8 * 4)
        GLES30.glBindVertexArray(0)

        // Dynamic anime elemental ribbon trail VAO/VBO
        val tb = ByteBuffer.allocateDirect(trailData.size * 4).order(ByteOrder.nativeOrder())
        trailBuffer = tb.asFloatBuffer()
        trailVao = vaos[1]
        trailVbo = vbos[1]
        GLES30.glBindVertexArray(trailVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, trailVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, trailData.size * 4, null, GLES30.GL_DYNAMIC_DRAW)
        val trailStrideBytes = trailStrideFloats * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, trailStrideBytes, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, trailStrideBytes, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 4, GLES30.GL_FLOAT, false, trailStrideBytes, 5 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, trailStrideBytes, 9 * 4)
        GLES30.glBindVertexArray(0)

        lastFrameNs = SystemClock.elapsedRealtimeNanos()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = width.coerceAtLeast(1)
        viewHeightInt = height.coerceAtLeast(1)
        viewHeight = viewHeightInt.toFloat()
        viewAspect = viewWidth.toFloat() / viewHeight
        GLES30.glViewport(0, 0, viewWidth, viewHeightInt)
        Matrix.perspectiveM(projMatrix, 0, 60f, viewAspect, 0.22f, 135f)
        initPostFbos(viewWidth, viewHeightInt)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = SystemClock.elapsedRealtimeNanos()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
        lastFrameNs = nowNs
        lastFrameDt = dt

        sim.step(dt)

        // Subtle dynamic FOV kick on clashes, combos, flight ignition, and Avatar State
        Matrix.perspectiveM(projMatrix, 0, 60f + sim.fovKick, viewAspect, 0.22f, 135f)
        updateCamera()

        // PASS 1: 2048x2048 Soft Directional Shadow Map Pass (refreshed every other frame for 60 FPS)
        frameCounter++
        if (shadowsReady && (frameCounter and 1) == 0) {
            renderingShadowPass = true
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
            GLES30.glViewport(0, 0, shadowSize, shadowSize)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            GLES30.glCullFace(GLES30.GL_FRONT)
            GLES30.glUseProgram(shadowProgram)
            drawArena()
            drawDestructibleProps()
            drawOpponentAvatar()
            if (sim.thirdPerson) drawThirdPersonPlayerAvatar()
            drawBarriers()
            GLES30.glCullFace(GLES30.GL_BACK)
            renderingShadowPass = false
        }

        // PASS 2: Main Cook-Torrance PBR Scene Render (offscreen HDR-ready FBO for bloom!)
        if (postReady) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo)
        } else {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        }
        val theme = sim.arenaTheme
        GLES30.glViewport(0, 0, viewWidth, viewHeightInt)
        GLES30.glClearColor(theme.clearR, theme.clearG, theme.clearB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // Animated arena-themed sky dome (Twilight Dusk / Arctic Aurora / Volcanic Caldera)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glUseProgram(skyProgram)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camPos[0], camPos[1], camPos[2])
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uSkyMvp, 1, false, mvpMatrix, 0)
        GLES30.glUniform1f(uSkyTime, sim.simTime)
        GLES30.glUniform1f(uSkyArenaTheme, theme.shaderId)
        skyDomeMesh.bindAndDraw()
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)

        // Lit PBR 3D Arena, Characters, Elemental Walls & Projectiles
        GLES30.glUseProgram(litProgram)
        GLES30.glUniformMatrix4fv(uLitLightSpace, 1, false, lightSpaceMatrix, 0)
        GLES30.glUniform3f(uLitLightDir, -0.55f, 0.65f, -0.52f)
        GLES30.glUniform3f(uLitCameraPos, camPos[0], camPos[1], camPos[2])
        GLES30.glUniform1f(uLitFogDensity, 0.015f)
        GLES30.glUniform3f(uLitFogColor, theme.fogR, theme.fogG, theme.fogB)
        GLES30.glUniform3f(uLitGlowPos, sim.dynamicLightPos[0], sim.dynamicLightPos[1], sim.dynamicLightPos[2])
        GLES30.glUniform3f(uLitGlowColor, sim.dynamicLightColor[0], sim.dynamicLightColor[1], sim.dynamicLightColor[2])
        GLES30.glUniform1f(uLitGlowIntensity, sim.dynamicLightIntensity)
        GLES30.glUniform1f(uLitTime, sim.simTime)
        GLES30.glUniform1f(uLitArenaTheme, theme.shaderId)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glUniform1i(uLitShadowMap, 1)
        GLES30.glUniform1f(uLitHasShadows, if (shadowsReady) 1f else 0f)
        curToonStyle = -1f
        uploadDynamicProjectileLights()

        drawArena()
        drawGroundDecals()
        drawDestructibleProps()
        drawOpponentAvatar()
        if (sim.thirdPerson) {
            drawThirdPersonPlayerAvatar()
        }
        drawBarriers()
        drawShockwaves()
        drawProjectiles()
        drawUltimates()
        curToonStyle = -1f
        projectDamagePops()

        // Subtle refined silhouette outline accent complementing Three-Point + IBL shading
        renderingOutlinePass = true
        GLES30.glCullFace(GLES30.GL_FRONT)
        GLES30.glUseProgram(outlineProgram)
        GLES30.glUniformMatrix4fv(uOutlineVp, 1, false, vpMatrix, 0)
        GLES30.glUniform1f(uOutlineWidth, 0.014f)
        GLES30.glUniform3f(uOutlineColor, 0.03f, 0.025f, 0.055f)
        drawOpponentAvatar()
        if (sim.thirdPerson) {
            drawThirdPersonPlayerAvatar()
        }
        drawBarrierOutlines()
        GLES30.glCullFace(GLES30.GL_BACK)
        renderingOutlinePass = false

        // Switch back to litProgram for First-Person POV high-poly articulated martial-arts hands!
        GLES30.glUseProgram(litProgram)
        if (!sim.thirdPerson) {
            drawFirstPersonHands()
        }

        // Camera-facing anime elemental ribbon trails behind flying projectiles!
        drawProjectileTrails()

        // Additive pooled anime elemental particle VFX layer
        drawParticles()

        // PASS 3 & 4: Two-Pass Half-Res Separable Gaussian Bloom + Cinematic Color Grading Composite!
        if (postReady) {
            GLES30.glDisable(GLES30.GL_DEPTH_TEST)
            GLES30.glDisable(GLES30.GL_BLEND)
            GLES30.glBindVertexArray(quadVao)

            // 3a. Extract bright HDR highlights
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFbo[0])
            GLES30.glViewport(0, 0, bloomW, bloomH)
            GLES30.glUseProgram(bloomExtractProgram)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneColorTex)
            GLES30.glUniform1i(uBloomScene, 0)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

            // 3b. Dual-stride separable Gaussian blur for silky cinematic bloom halation
            GLES30.glUseProgram(blurProgram)
            GLES30.glUniform1i(uBlurTex, 0)
            val texW = 1f / bloomW.coerceAtLeast(1)
            val texH = 1f / bloomH.coerceAtLeast(1)
            // Tight inner halo pass
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFbo[1])
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTex[0])
            GLES30.glUniform2f(uBlurDir, texW, 0f)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFbo[0])
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTex[1])
            GLES30.glUniform2f(uBlurDir, 0f, texH)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
            // Wide cinematic halation pass
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFbo[1])
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTex[0])
            GLES30.glUniform2f(uBlurDir, texW * 1.85f, 0f)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFbo[0])
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTex[1])
            GLES30.glUniform2f(uBlurDir, 0f, texH * 1.85f)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

            // 4. Composite HDR Scene + Bloom + ACES Filmic + Chromatic Punch to Screen
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, viewWidth, viewHeightInt)
            GLES30.glUseProgram(compositeProgram)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneColorTex)
            GLES30.glUniform1i(uCompScene, 0)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTex[0])
            GLES30.glUniform1i(uCompBloom, 2)
            val bloomBoost = if (sim.playerAvatarActive) 0.40f else 0.26f
            GLES30.glUniform1f(uCompBloomStrength, bloomBoost)
            val chroma = (sim.fovKick * 0.00040f + sim.screenShake * 0.0024f).coerceIn(0f, 0.0045f)
            GLES30.glUniform1f(uCompChroma, chroma)
            GLES30.glUniform1f(uCompTime, sim.simTime)
            val actionLines = (
                (if (sim.playerDashTimer > 0f) 0.92f else 0f) +
                (if (sim.playerFlying) 0.42f else 0f) +
                (if (sim.playerAvatarActive) 0.52f else 0f) +
                (sim.fovKick * 0.075f) +
                (sim.screenShake * 0.85f)
            ).coerceIn(0f, 1.0f)
            GLES30.glUniform1f(uCompActionLines, actionLines)
            uploadShockwaveUniforms()
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

            GLES30.glBindVertexArray(0)
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        }
    }

    private fun updateCamera() {
        val fwdX = -sin(sim.playerYaw)
        val fwdZ = -cos(sim.playerYaw)
        val rightX = cos(sim.playerYaw)
        val rightZ = -sin(sim.playerYaw)
        val shake = sim.screenShake * 0.28f
        val sx = if (shake > 0.002f) (Random.nextFloat() - 0.5f) * shake else 0f
        val sy = if (shake > 0.002f) (Random.nextFloat() - 0.5f) * shake else 0f

        val speed = hypot(sim.playerVel[0], sim.playerVel[2])
        val bob = if (sim.playerFlying) sin(sim.simTime * 4.5f) * 0.05f else sin(sim.simTime * 11f) * (speed * 0.008f).coerceAtMost(0.06f)

        if (sim.thirdPerson) {
            val camBack = if (sim.playerFlying) 6.2f else 5.4f
            val cx = sim.playerPos[0] - fwdX * camBack + rightX * 0.65f + sx
            val cy = sim.playerPos[1] + (if (sim.playerFlying) 2.55f else 3.05f) + sy
            val cz = sim.playerPos[2] - fwdZ * camBack + rightZ * 0.65f
            camPos[0] = cx; camPos[1] = cy; camPos[2] = cz
            Matrix.setLookAtM(
                viewMatrix, 0,
                cx, cy, cz,
                sim.oppPos[0] * 0.35f + sim.playerPos[0] * 0.65f,
                sim.playerPos[1] + 1.35f,
                sim.oppPos[2] * 0.35f + sim.playerPos[2] * 0.65f,
                0f, 1f, 0f
            )
        } else {
            val cx = sim.playerPos[0] + sx
            val cy = sim.playerPos[1] + 1.68f + bob + sy
            val cz = sim.playerPos[2]
            camPos[0] = cx; camPos[1] = cy; camPos[2] = cz
            val lookX = cx + fwdX * 12f
            // When soaring high in flight, pitch camera gently down toward opponent & arena!
            val lookY = if (sim.playerFlying) {
                sim.oppPos[1] + 1.1f
            } else {
                sim.oppPos[1] + 1.35f + (cy - (sim.playerPos[1] + 1.68f)) * 0.3f
            }
            val lookZ = cz + fwdZ * 12f
            Matrix.setLookAtM(
                viewMatrix, 0,
                cx, cy, cz,
                lookX, lookY, lookZ,
                0f, 1f, 0f
            )
        }
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    private fun drawArena() {
        when (sim.arenaTheme) {
            ArenaTheme.SKY_TEMPLE -> drawSkyTempleArena()
            ArenaTheme.FROST_PEAK -> drawFrostPeakArena()
            ArenaTheme.MAGMA_FORGE -> drawMagmaForgeArena()
        }
    }

    private fun drawSkyTempleArena() {
        curSurfaceMode = 1f
        drawMesh(cylMesh, 0f, -0.55f, 0f, 0f, 17.6f, 1.1f, 17.6f, 0.14f, 0.18f, 0.26f, 1f, 0.01f, 0.02f, 0.04f)
        drawMesh(cylMesh, 0f, -2.5f, 0f, 0f, 13.5f, 3.0f, 13.5f, 0.09f, 0.11f, 0.17f, 1f, 0f, 0f, 0f)
        drawMesh(ringMesh, 0f, 0.08f, 0f, 0f, 17.5f, 2.2f, 17.5f, 0.28f, 0.33f, 0.44f, 1f, 0.02f, 0.02f, 0.04f)
        drawMesh(ringMesh, 0f, 0.04f, 0f, 0f, 15.8f, 0.55f, 15.8f, 0.96f, 0.72f, 0.18f, 1f, 0.55f, 0.36f, 0.06f)
        drawMesh(ringMesh, 0f, 0.04f, 0f, 0f, 10.6f, 0.50f, 10.6f, 0.78f, 0.58f, 0.16f, 1f, 0.32f, 0.20f, 0.04f)

        drawMesh(
            cylMesh, 0f, ArenaGeometry.PLATFORM_HEIGHT * 0.5f, 0f, 0f,
            ArenaGeometry.PLATFORM_RADIUS, ArenaGeometry.PLATFORM_HEIGHT, ArenaGeometry.PLATFORM_RADIUS,
            0.20f, 0.24f, 0.34f, 1f, 0.03f, 0.03f, 0.05f
        )
        drawMesh(
            ringMesh, 0f, ArenaGeometry.PLATFORM_HEIGHT + 0.03f, 0f, 0f,
            ArenaGeometry.PLATFORM_RADIUS * 0.96f, 0.65f, ArenaGeometry.PLATFORM_RADIUS * 0.96f,
            0.98f, 0.78f, 0.25f, 1f, 0.65f, 0.42f, 0.08f
        )
        val crystalY = ArenaGeometry.PLATFORM_HEIGHT + 0.42f + sin(sim.simTime * 2.1f) * 0.08f
        drawMesh(ringMesh, 0f, crystalY, 0f, sim.simTime * 25f, 1.55f, 0.55f, 1.55f, 0.95f, 0.76f, 0.25f, 1f, 0.55f, 0.38f, 0.10f)

        val rampLen = ArenaGeometry.RAMP_END_R - ArenaGeometry.RAMP_START_R
        val rampCenter = (ArenaGeometry.RAMP_END_R + ArenaGeometry.RAMP_START_R) * 0.5f
        val rampW = ArenaGeometry.RAMP_HALF_WIDTH * 2f
        val rampAngles = floatArrayOf(0f, 90f, 180f, 270f)
        val slopeDeg = Math.toDegrees(atan2(ArenaGeometry.PLATFORM_HEIGHT.toDouble(), rampLen.toDouble())).toFloat()
        val slopeLen = hypot(rampLen, ArenaGeometry.PLATFORM_HEIGHT)
        for (deg in rampAngles) {
            val rad = Math.toRadians(deg.toDouble())
            val rx = -sin(rad).toFloat() * rampCenter
            val rz = -cos(rad).toFloat() * rampCenter
            // Solid wedge ramp deck (fixed outward CCW normals)
            drawMesh(
                rampMesh, rx, 0f, rz, deg,
                rampW, ArenaGeometry.PLATFORM_HEIGHT, rampLen,
                0.22f, 0.27f, 0.38f, 1f, 0.02f, 0.03f, 0.05f
            )
            // Golden stone side curb rails framing each ramp cleanly
            val tanX = cos(rad).toFloat()
            val tanZ = -sin(rad).toFloat()
            for (railSide in floatArrayOf(-1f, 1f)) {
                val railOff = railSide * (ArenaGeometry.RAMP_HALF_WIDTH + 0.09f)
                drawMeshEuler(
                    cubeMesh,
                    rx + tanX * railOff,
                    ArenaGeometry.PLATFORM_HEIGHT * 0.5f + 0.09f,
                    rz + tanZ * railOff,
                    -slopeDeg, deg, 0f,
                    0.20f, 0.22f, slopeLen,
                    0.76f, 0.58f, 0.22f, 1f,
                    0.18f, 0.12f, 0.03f
                )
            }
        }

        for (i in ArenaGeometry.pillars.indices) {
            val p = ArenaGeometry.pillars[i]
            val el = p.element
            // Glowing elemental floor conduit linking pillar to center platform!
            val dist = hypot(p.x, p.z)
            val midX = p.x * 0.56f
            val midZ = p.z * 0.56f
            val conduitYaw = Math.toDegrees(atan2(-p.x.toDouble(), -p.z.toDouble())).toFloat()
            val pulse = 0.55f + 0.45f * sin(sim.simTime * 2.8f + i * 1.5f)
            drawMesh(cubeMesh, midX, 0.03f, midZ, conduitYaw, 0.34f, 0.06f, dist - ArenaGeometry.PLATFORM_RADIUS - 0.3f, el.glR, el.glG, el.glB, 1f, el.glR * pulse * 0.72f, el.glG * pulse * 0.72f, el.glB * pulse * 0.72f)

            drawMesh(cylMesh, p.x, 0.5f, p.z, 0f, p.radius * 1.25f, 1.0f, p.radius * 1.25f, 0.18f, 0.21f, 0.30f, 1f, 0f, 0f, 0f)
            drawMesh(cylMesh, p.x, p.height * 0.5f, p.z, 0f, p.radius * 0.95f, p.height, p.radius * 0.95f, 0.22f, 0.25f, 0.34f, 1f, el.glR * 0.12f, el.glG * 0.12f, el.glB * 0.12f)
            drawMesh(ringMesh, p.x, p.height * 0.35f, p.z, 0f, p.radius * 1.15f, 1.2f, p.radius * 1.15f, el.glR, el.glG, el.glB, 1f, el.glR * 0.65f, el.glG * 0.65f, el.glB * 0.65f)
            drawMesh(ringMesh, p.x, p.height * 0.72f, p.z, 0f, p.radius * 1.15f, 1.2f, p.radius * 1.15f, el.glR, el.glG, el.glB, 1f, el.glR * 0.75f, el.glG * 0.75f, el.glB * 0.75f)
            val bobY = p.height + 1.05f + sin(sim.simTime * 2.4f + i) * 0.22f
            drawMesh(crystalMesh, p.x, bobY, p.z, sim.simTime * 55f + i * 35f, 0.72f, 1.65f, 0.72f, el.glGlowR, el.glGlowG, el.glGlowB, 1f, el.glR * 0.9f, el.glG * 0.9f, el.glB * 0.9f)
            // Elemental silk lantern shrine & swaying pennant banner flanking each pillar
            val swayBanner = sin(sim.simTime * 3.1f + i * 1.4f) * 8f
            val bxDir = -p.x / dist
            val bzDir = -p.z / dist
            val lx = p.x + bxDir * (p.radius + 0.52f)
            val lz = p.z + bzDir * (p.radius + 0.52f)
            drawMesh(cubeMesh, lx, p.height * 0.66f, lz, conduitYaw, 0.22f, 0.14f, 1.05f, 0.20f, 0.23f, 0.30f, 1f, 0f, 0f, 0f)
            curSurfaceMode = 0f
            drawMeshEuler(capeMesh, lx + bxDir * 0.38f, p.height * 0.62f, lz + bzDir * 0.38f, swayBanner * 0.5f, conduitYaw, swayBanner, 0.62f, 2.35f, 0.55f, el.glR * 0.85f, el.glG * 0.85f, el.glB * 0.85f, 0.96f, el.glR * 0.28f, el.glG * 0.28f, el.glB * 0.28f)
            curSurfaceMode = 1f
            drawMesh(sphereMesh, lx + bxDir * 0.38f, p.height * 0.61f, lz + bzDir * 0.38f, 0f, 0.22f, 0.30f, 0.22f, el.glGlowR, el.glGlowG, el.glGlowB, 0.96f, el.glR * 0.9f, el.glG * 0.9f, el.glB * 0.9f)
        }

        // Grand monumental curved Torii Temple Archways on the 4 compass rims (deep sacred sky-temple silhouette!)
        val gateAngles = floatArrayOf(0f, 90f, 180f, 270f)
        for (gi in gateAngles.indices) {
            val deg = gateAngles[gi]
            val rad = Math.toRadians(deg.toDouble())
            val isMain = gi == 0 // Towering hero Torii directly ahead opposite player spawn!
            val gDist = 17.6f
            val gx = -sin(rad).toFloat() * gDist
            val gz = -cos(rad).toFloat() * gDist
            val tanX = cos(rad).toFloat()
            val tanZ = -sin(rad).toFloat()
            val colH = if (isMain) 9.8f else 6.6f
            val colSpan = if (isMain) 4.4f else 3.1f
            val beamW = colSpan * 2.75f

            for (side in handSides) {
                val px = gx + tanX * (side * colSpan)
                val pz = gz + tanZ * (side * colSpan)
                // Carved stone base plinth + tapered vermilion/basalt column
                drawMesh(cubeMesh, px, 0.8f, pz, deg, 1.35f, 1.6f, 1.35f, 0.16f, 0.18f, 0.26f, 1f, 0.02f, 0.02f, 0.04f)
                drawMesh(cylMesh, px, colH * 0.5f, pz, deg, 0.58f, colH, 0.58f, if (isMain) 0.38f else 0.22f, if (isMain) 0.14f else 0.23f, if (isMain) 0.14f else 0.31f, 1f, if (isMain) 0.08f else 0.02f, 0.02f, 0.03f)
                // Gold accent collar near top of each column
                drawMesh(ringMesh, px, colH * 0.78f, pz, deg, 0.72f, 0.55f, 0.72f, 0.88f, 0.68f, 0.22f, 1f, 0.32f, 0.20f, 0.04f)
                // Hanging warm amber temple lantern swaying gently from crossbeam
                val lSway = sin(sim.simTime * 2.0f + gi + side) * 0.06f
                drawMesh(sphereMesh, px - tanX * side * 0.85f + lSway, colH - 2.15f, pz - tanZ * side * 0.85f, 0f, 0.34f, 0.44f, 0.34f, 1f, 0.72f, 0.28f, 0.96f, 0.92f, 0.52f, 0.12f)
            }
            // Lower tie beam (Nuki) & upper sweeping roof lintel (Kasagi)
            drawMesh(cubeMesh, gx, colH * 0.79f, gz, deg, beamW * 0.86f, 0.48f, 0.56f, 0.20f, 0.22f, 0.30f, 1f, 0.02f, 0.02f, 0.04f)
            drawMesh(cubeMesh, gx, colH + 0.15f, gz, deg, beamW * 1.06f, 0.68f, 1.18f, 0.14f, 0.15f, 0.22f, 1f, 0.02f, 0.02f, 0.03f)
            // Gold-trimmed upturned roof eaves at both ends!
            for (side in handSides) {
                drawMeshEuler(cubeMesh, gx + tanX * (side * beamW * 0.56f), colH + 0.46f, gz + tanZ * (side * beamW * 0.56f), 0f, deg, side * 16f, 1.8f, 0.44f, 1.05f, 0.86f, 0.64f, 0.22f, 1f, 0.28f, 0.18f, 0.04f)
            }
            // Central temple crest tablet inside main Torii
            if (isMain) {
                drawMesh(cubeMesh, gx, colH * 0.89f, gz, deg, 1.05f, 1.45f, 0.38f, 0.14f, 0.16f, 0.22f, 1f, 0.04f, 0.03f, 0.05f)
                drawMesh(ringMesh, gx, colH * 0.89f, gz, deg, 0.48f, 0.45f, 0.48f, 0.96f, 0.78f, 0.26f, 1f, 0.68f, 0.48f, 0.10f)
            }
        }

        // Low carved stone outer balustrade wall segments framing the arena perimeter cleanly
        for (idx in 0 until 8) {
            val deg = idx * 45f + 22.5f
            val rad = Math.toRadians(deg.toDouble())
            val wx = -sin(rad).toFloat() * 17.35f
            val wz = -cos(rad).toFloat() * 17.35f
            drawMesh(cubeMesh, wx, 0.58f, wz, deg, 3.8f, 0.85f, 0.52f, 0.19f, 0.22f, 0.31f, 1f, 0.01f, 0.02f, 0.04f)
            drawMesh(cubeMesh, wx, 1.05f, wz, deg, 4.0f, 0.18f, 0.68f, 0.36f, 0.34f, 0.38f, 1f, 0.04f, 0.04f, 0.06f)
        }

        // High overhead floating Sanctuary Halo Ring drifting slowly above the center temple
        drawMeshEuler(ringMesh, 0f, 14.2f + sin(sim.simTime * 0.7f) * 0.35f, 0f, 0f, sim.simTime * 11f, 0f, 10.6f, 0.95f, 10.6f, 0.88f, 0.68f, 0.24f, 0.68f, 0.36f, 0.24f, 0.06f)
        drawMeshEuler(ringMesh, 0f, 14.2f + sin(sim.simTime * 0.7f) * 0.35f, 0f, 12f, -sim.simTime * 16f, 8f, 7.2f, 0.65f, 7.2f, 0.65f, 0.82f, 1f, 0.52f, 0.24f, 0.36f, 0.58f)

        // Distant floating sky-rock temple islets drifting outside the arena ring
        val islandAngles = floatArrayOf(22f, 112f, 204f, 296f)
        val islandDists = floatArrayOf(34f, 39f, 36f, 41f)
        val islandHeights = floatArrayOf(3.5f, 7.2f, -2.2f, 5.8f)
        for (idx in islandAngles.indices) {
            val rad = Math.toRadians((islandAngles[idx] + sim.simTime * 0.4f).toDouble())
            val ix = -sin(rad).toFloat() * islandDists[idx]
            val iz = -cos(rad).toFloat() * islandDists[idx]
            val iy = islandHeights[idx] + sin(sim.simTime * 0.9f + idx * 1.7f) * 0.65f
            drawMeshEuler(boulderSculptMesh, ix, iy - 0.8f, iz, 180f, idx * 45f, 0f, 3.8f, 4.4f, 3.4f, 0.16f, 0.18f, 0.28f, 1f, 0.02f, 0.02f, 0.04f)
            drawMesh(cylMesh, ix, iy + 0.9f, iz, 0f, 3.4f, 0.8f, 3.4f, 0.24f, 0.26f, 0.36f, 1f, 0.03f, 0.03f, 0.06f)
            drawMesh(coneMesh, ix, iy + 2.4f, iz, 0f, 0.55f, 1.8f, 0.55f, 0.96f, 0.74f, 0.28f, 0.9f, 0.78f, 0.52f, 0.12f)
        }

        // Pair of tall fluttering vermilion-gold Nobori prayer banners framing the hero North Torii!
        for (side in handSides) {
            val nx = side * 6.8f
            val nz = -16.8f
            val sway = sin(sim.simTime * 3.4f + side * 1.1f) * 9.5f
            curSurfaceMode = 3f
            drawMesh(cylMesh, nx, 3.2f, nz, 0f, 0.10f, 6.4f, 0.10f, 0.18f, 0.15f, 0.14f, 1f, 0f, 0f, 0f)
            drawMesh(cubeMesh, nx + side * 0.42f, 6.18f, nz, 0f, 0.95f, 0.08f, 0.08f, 0.88f, 0.68f, 0.22f, 1f, 0.25f, 0.16f, 0.03f)
            curSurfaceMode = 0f
            drawMeshEuler(capeMesh, nx + side * 0.48f, 6.08f, nz, sway * 0.45f, 0f, sway, 0.92f, 3.35f, 0.55f, 0.72f, 0.13f, 0.14f, 0.96f, 0.34f, 0.06f, 0.04f)
            drawMeshEuler(ringMesh, nx + side * 0.48f, 4.65f, nz - 0.035f, 90f, 0f, sway, 0.28f, 0.18f, 0.28f, 0.98f, 0.80f, 0.28f, 1f, 0.52f, 0.34f, 0.06f)
        }

        // Carved stepped stone dais molding & glowing spirit wisps orbiting below the Sanctuary Halo!
        curSurfaceMode = 1f
        drawMesh(ringMesh, 0f, ArenaGeometry.PLATFORM_HEIGHT * 0.42f, 0f, 0f, ArenaGeometry.PLATFORM_RADIUS * 1.03f, 0.38f, ArenaGeometry.PLATFORM_RADIUS * 1.03f, 0.82f, 0.64f, 0.22f, 1f, 0.22f, 0.14f, 0.03f)
        curSurfaceMode = 0f
        for (wi in 0 until 8) {
            val wang = sim.simTime * 0.48f + wi * 0.785f
            val wr = 9.2f + sin(sim.simTime * 1.2f + wi) * 1.4f
            val wx = cos(wang) * wr
            val wz = sin(wang) * wr
            val wy = 10.6f + sin(sim.simTime * 2.1f + wi * 1.7f) * 1.15f
            val wEl = ElementType.entries[wi % ElementType.entries.size]
            drawMesh(sphereMesh, wx, wy, wz, 0f, 0.18f, 0.26f, 0.18f, wEl.glGlowR, wEl.glGlowG, wEl.glGlowB, 0.88f, wEl.glR * 0.85f, wEl.glG * 0.85f, wEl.glB * 0.85f)
        }
    }

    /** ARENA 2: Frost Peak Sanctuary — Glacier citadel with twin high-ground ice ridges & crystal monoliths. */
    private fun drawFrostPeakArena() {
        curSurfaceMode = 1f
        // Frosted arctic slate base disc & glacial ice underside
        drawMesh(cylMesh, 0f, -0.55f, 0f, 0f, 17.6f, 1.1f, 17.6f, 0.20f, 0.30f, 0.44f, 1f, 0.02f, 0.08f, 0.14f)
        drawMesh(cylMesh, 0f, -2.6f, 0f, 0f, 13.8f, 3.2f, 13.8f, 0.10f, 0.22f, 0.36f, 1f, 0.01f, 0.05f, 0.10f)
        drawMesh(ringMesh, 0f, 0.08f, 0f, 0f, 17.5f, 2.2f, 17.5f, 0.36f, 0.54f, 0.70f, 1f, 0.05f, 0.14f, 0.22f)
        // Shimmering frozen central mirror emblem rings
        drawMesh(ringMesh, 0f, 0.04f, 0f, sim.simTime * 6f, 15.8f, 0.52f, 15.8f, 0.48f, 0.90f, 1.0f, 1f, 0.18f, 0.62f, 0.88f)
        drawMesh(ringMesh, 0f, 0.04f, 0f, -sim.simTime * 10f, 5.2f, 0.52f, 5.2f, 0.58f, 0.96f, 1.0f, 1f, 0.26f, 0.75f, 0.96f)
        drawMesh(ringMesh, 0f, 0.04f, 0f, 0f, 2.4f, 0.45f, 2.4f, 0.82f, 0.98f, 1.0f, 1f, 0.38f, 0.85f, 1.0f)

        // Twin Elevated Glacier Side-Ridges (East & West) + North/South Sloped Ice Bridges
        val ridgeCenterX = (ArenaGeometry.FROST_RIDGE_MIN_X + ArenaGeometry.FROST_RIDGE_MAX_X) * 0.5f
        val ridgeW = ArenaGeometry.FROST_RIDGE_MAX_X - ArenaGeometry.FROST_RIDGE_MIN_X
        val ridgeLen = ArenaGeometry.FROST_RIDGE_HALF_Z * 2f
        val ridgeH = ArenaGeometry.FROST_RIDGE_HEIGHT
        val rampLen = ArenaGeometry.FROST_RAMP_END_Z - ArenaGeometry.FROST_RIDGE_HALF_Z
        val rampCenterZ = (ArenaGeometry.FROST_RAMP_END_Z + ArenaGeometry.FROST_RIDGE_HALF_Z) * 0.5f

        for (side in handSides) {
            val rx = side * ridgeCenterX
            drawMesh(cubeMesh, rx, ridgeH * 0.5f, 0f, 0f, ridgeW, ridgeH, ridgeLen, 0.26f, 0.44f, 0.62f, 1f, 0.06f, 0.20f, 0.32f)
            // Frosted ice edge trim glowing cyan
            drawMesh(cubeMesh, rx - side * (ridgeW * 0.48f), ridgeH + 0.04f, 0f, 0f, 0.28f, 0.12f, ridgeLen, 0.68f, 0.96f, 1.0f, 1f, 0.32f, 0.82f, 0.98f)
            // Sloped North & South ice ramps
            drawMesh(rampMesh, rx, 0f, -rampCenterZ, 180f, ridgeW * 0.96f, ridgeH, rampLen, 0.30f, 0.50f, 0.68f, 1f, 0.08f, 0.22f, 0.36f)
            drawMesh(rampMesh, rx, 0f, rampCenterZ, 0f, ridgeW * 0.96f, ridgeH, rampLen, 0.30f, 0.50f, 0.68f, 1f, 0.08f, 0.22f, 0.36f)
        }

        // 4 Staggered Crystalline Ice Monolith Pillars
        val pillars = ArenaGeometry.pillarsFor(ArenaTheme.FROST_PEAK)
        for (i in pillars.indices) {
            val p = pillars[i]
            val pulse = 0.62f + 0.38f * sin(sim.simTime * 2.5f + i * 1.4f)
            drawMesh(cylMesh, p.x, 0.55f, p.z, 0f, p.radius * 1.24f, 1.1f, p.radius * 1.24f, 0.22f, 0.36f, 0.52f, 1f, 0.04f, 0.12f, 0.20f)
            curToonStyle = ElementType.WATER.shaderKind
            drawMesh(iceClusterMesh, p.x, p.height * 0.46f, p.z, i * 45f, p.radius * 1.38f, p.height * 0.92f, p.radius * 1.38f, 0.46f, 0.88f, 1.0f, 0.95f, 0.18f * pulse, 0.66f * pulse, 0.95f * pulse)
            curToonStyle = -1f
            drawMesh(ringMesh, p.x, p.height * 0.42f, p.z, sim.simTime * 35f + i * 30f, p.radius * 1.25f, 0.7f, p.radius * 1.25f, 0.74f, 0.96f, 1.0f, 1f, 0.38f, 0.86f, 1.0f)
            val bobY = p.height + 0.95f + sin(sim.simTime * 2.2f + i) * 0.25f
            drawMesh(crystalMesh, p.x, bobY, p.z, sim.simTime * 60f + i * 40f, 0.75f, 1.75f, 0.75f, 0.68f, 0.96f, 1.0f, 1f, 0.36f, 0.88f, 1.0f)
        }

        // Glacial Arctic Archways on the 4 compass rims
        val gateAngles = floatArrayOf(0f, 90f, 180f, 270f)
        for (gi in gateAngles.indices) {
            val deg = gateAngles[gi]
            val rad = Math.toRadians(deg.toDouble())
            val isMain = gi == 0
            val gx = -sin(rad).toFloat() * 17.5f
            val gz = -cos(rad).toFloat() * 17.5f
            val tanX = cos(rad).toFloat()
            val tanZ = -sin(rad).toFloat()
            val colH = if (isMain) 10.2f else 7.0f
            val span = if (isMain) 4.4f else 3.2f
            for (side in handSides) {
                val px = gx + tanX * (side * span)
                val pz = gz + tanZ * (side * span)
                drawMesh(cubeMesh, px, 0.8f, pz, deg, 1.4f, 1.6f, 1.4f, 0.20f, 0.32f, 0.46f, 1f, 0.04f, 0.14f, 0.24f)
                drawMeshEuler(crystalMesh, px, colH * 0.52f, pz, 0f, deg, side * -8f, 1.1f, colH, 1.1f, 0.44f, 0.80f, 0.98f, 0.95f, 0.18f, 0.58f, 0.88f)
            }
            drawMesh(cubeMesh, gx, colH * 0.86f, gz, deg, span * 2.5f, 0.58f, 0.95f, 0.26f, 0.44f, 0.62f, 1f, 0.10f, 0.32f, 0.52f)
            if (isMain) {
                drawMesh(crystalMesh, gx, colH + 0.9f, gz, sim.simTime * 30f, 1.1f, 2.4f, 1.1f, 0.66f, 0.98f, 1.0f, 1f, 0.38f, 0.90f, 1.0f)
            }
        }

        // Floating Aurora Halo Rings & Drifting Glacier Shards
        drawMeshEuler(ringMesh, 0f, 14.5f + sin(sim.simTime * 0.6f) * 0.35f, 0f, 0f, sim.simTime * 10f, 0f, 11.0f, 0.9f, 11.0f, 0.42f, 0.95f, 0.86f, 0.68f, 0.22f, 0.85f, 0.78f)
        drawMeshEuler(ringMesh, 0f, 14.5f + sin(sim.simTime * 0.6f) * 0.35f, 0f, 14f, -sim.simTime * 15f, -10f, 7.6f, 0.65f, 7.6f, 0.54f, 0.72f, 1.0f, 0.55f, 0.28f, 0.56f, 0.96f)

        val shardAngles = floatArrayOf(18f, 108f, 198f, 288f)
        val shardDists = floatArrayOf(33f, 38f, 35f, 40f)
        for (idx in shardAngles.indices) {
            val rad = Math.toRadians((shardAngles[idx] + sim.simTime * 0.35f).toDouble())
            val ix = -sin(rad).toFloat() * shardDists[idx]
            val iz = -cos(rad).toFloat() * shardDists[idx]
            val iy = 4.2f + (idx % 2) * 3.4f + sin(sim.simTime * 0.8f + idx * 1.6f) * 0.7f
            drawMeshEuler(iceClusterMesh, ix, iy, iz, 180f, idx * 42f, 0f, 3.6f, 5.2f, 3.2f, 0.34f, 0.68f, 0.92f, 0.94f, 0.14f, 0.44f, 0.72f)
        }
        curSurfaceMode = 0f
    }

    /** ARENA 3: Volcanic Magma Forge — Obsidian caldera with central molten forge anvil & 6 volcanic spires. */
    private fun drawMagmaForgeArena() {
        curSurfaceMode = 1f
        val lavaPulse = 0.78f + 0.22f * sin(sim.simTime * 3.2f)
        // Dark volcanic obsidian floor slab & glowing magma core beneath
        drawMesh(cylMesh, 0f, -0.55f, 0f, 0f, 17.6f, 1.1f, 17.6f, 0.10f, 0.08f, 0.09f, 1f, 0.06f, 0.015f, 0.005f)
        drawMesh(cylMesh, 0f, -2.5f, 0f, 0f, 14.2f, 3.0f, 14.2f, 0.18f, 0.05f, 0.02f, 1f, 0.35f * lavaPulse, 0.09f * lavaPulse, 0.01f)
        drawMesh(ringMesh, 0f, 0.08f, 0f, 0f, 17.5f, 2.2f, 17.5f, 0.20f, 0.14f, 0.14f, 1f, 0.12f, 0.03f, 0.01f)
        // Glowing molten lava trench channels across the floor
        drawMesh(ringMesh, 0f, 0.04f, 0f, 0f, 16.0f, 0.62f, 16.0f, 1.0f, 0.40f, 0.06f, 1f, 1.05f * lavaPulse, 0.34f * lavaPulse, 0.04f)
        drawMesh(ringMesh, 0f, 0.04f, 0f, 0f, 9.4f, 0.58f, 9.4f, 1.0f, 0.48f, 0.08f, 1f, 0.92f * lavaPulse, 0.32f * lavaPulse, 0.04f)

        // Wide Central Stepped Volcanic Forge Anvil (beveled walkable skirt + anvil deck)
        drawMesh(cylMesh, 0f, ArenaGeometry.FORGE_ANVIL_HEIGHT * 0.35f, 0f, 0f, ArenaGeometry.FORGE_SKIRT_END_R * 0.92f, ArenaGeometry.FORGE_ANVIL_HEIGHT * 0.7f, ArenaGeometry.FORGE_SKIRT_END_R * 0.92f, 0.13f, 0.10f, 0.11f, 1f, 0.08f, 0.02f, 0.01f)
        drawMesh(cylMesh, 0f, ArenaGeometry.FORGE_ANVIL_HEIGHT * 0.5f, 0f, 0f, ArenaGeometry.FORGE_ANVIL_RADIUS, ArenaGeometry.FORGE_ANVIL_HEIGHT, ArenaGeometry.FORGE_ANVIL_RADIUS, 0.16f, 0.13f, 0.14f, 1f, 0.10f, 0.03f, 0.01f)
        drawMesh(ringMesh, 0f, ArenaGeometry.FORGE_ANVIL_HEIGHT + 0.04f, 0f, sim.simTime * 12f, ArenaGeometry.FORGE_ANVIL_RADIUS * 0.94f, 0.68f, ArenaGeometry.FORGE_ANVIL_RADIUS * 0.94f, 1.0f, 0.52f, 0.10f, 1f, 1.15f * lavaPulse, 0.42f * lavaPulse, 0.05f)
        drawMesh(ringMesh, 0f, ArenaGeometry.FORGE_ANVIL_HEIGHT + 0.04f, 0f, -sim.simTime * 18f, 2.3f, 0.55f, 2.3f, 1.0f, 0.72f, 0.22f, 1f, 1.05f * lavaPulse, 0.48f * lavaPulse, 0.06f)

        // 6 Perimeter Volcanic Basalt Spires with molten veins & burning ember crowns
        val pillars = ArenaGeometry.pillarsFor(ArenaTheme.MAGMA_FORGE)
        for (i in pillars.indices) {
            val p = pillars[i]
            val pulse = 0.65f + 0.35f * sin(sim.simTime * 3.4f + i * 1.1f)
            drawMesh(cylMesh, p.x, 0.55f, p.z, 0f, p.radius * 1.28f, 1.1f, p.radius * 1.28f, 0.14f, 0.10f, 0.10f, 1f, 0.14f * pulse, 0.04f, 0.01f)
            drawMesh(rockSlabMesh, p.x, p.height * 0.48f, p.z, i * 60f, p.radius * 1.55f, p.height * 0.94f, p.radius * 1.55f, 0.14f, 0.11f, 0.12f, 1f, 0.32f * pulse, 0.08f * pulse, 0.01f)
            drawMesh(ringMesh, p.x, p.height * 0.36f, p.z, 0f, p.radius * 1.18f, 1.1f, p.radius * 1.18f, 1.0f, 0.42f, 0.08f, 1f, 0.96f * pulse, 0.32f * pulse, 0.03f)
            drawMesh(ringMesh, p.x, p.height * 0.70f, p.z, 0f, p.radius * 1.12f, 1.0f, p.radius * 1.12f, 1.0f, 0.58f, 0.12f, 1f, 1.02f * pulse, 0.40f * pulse, 0.04f)
            curToonStyle = ElementType.FIRE.shaderKind
            drawMesh(flameSculptMesh, p.x, p.height + 0.75f, p.z, sim.simTime * 85f + i * 50f, 0.72f, 1.65f, 0.72f, 1.0f, 0.45f, 0.06f, 0.92f, 1.25f * pulse, 0.46f * pulse, 0.05f)
            curToonStyle = -1f
        }

        // Forged Dark-Iron & Basalt Caldera Archways
        val gateAngles = floatArrayOf(0f, 90f, 180f, 270f)
        for (gi in gateAngles.indices) {
            val deg = gateAngles[gi]
            val rad = Math.toRadians(deg.toDouble())
            val isMain = gi == 0
            val gx = -sin(rad).toFloat() * 17.5f
            val gz = -cos(rad).toFloat() * 17.5f
            val tanX = cos(rad).toFloat()
            val tanZ = -sin(rad).toFloat()
            val colH = if (isMain) 10.0f else 6.8f
            val span = if (isMain) 4.6f else 3.2f
            for (side in handSides) {
                val px = gx + tanX * (side * span)
                val pz = gz + tanZ * (side * span)
                drawMesh(cubeMesh, px, colH * 0.5f, pz, deg, 1.25f, colH, 1.25f, 0.13f, 0.10f, 0.11f, 1f, 0.10f, 0.03f, 0.01f)
                drawMesh(ringMesh, px, colH * 0.74f, pz, deg, 0.92f, 0.65f, 0.92f, 1.0f, 0.44f, 0.08f, 1f, 0.92f * lavaPulse, 0.30f * lavaPulse, 0.04f)
            }
            drawMesh(cubeMesh, gx, colH + 0.1f, gz, deg, span * 2.65f, 0.85f, 1.25f, 0.12f, 0.09f, 0.10f, 1f, 0.18f, 0.05f, 0.01f)
            if (isMain) {
                drawMesh(ringMesh, gx, colH * 0.84f, gz, deg, 1.15f, 0.65f, 1.15f, 1.0f, 0.56f, 0.12f, 1f, 1.15f * lavaPulse, 0.45f * lavaPulse, 0.06f)
            }
        }

        // Overhead Molten Forge Solar Rings & Floating Basalt Boulders
        drawMeshEuler(ringMesh, 0f, 14.4f + sin(sim.simTime * 0.8f) * 0.3f, 0f, 0f, sim.simTime * 14f, 0f, 10.8f, 0.95f, 10.8f, 1.0f, 0.46f, 0.10f, 0.74f, 1.05f * lavaPulse, 0.36f * lavaPulse, 0.04f)
        drawMeshEuler(ringMesh, 0f, 14.4f + sin(sim.simTime * 0.8f) * 0.3f, 0f, 16f, -sim.simTime * 18f, 10f, 7.2f, 0.68f, 7.2f, 1.0f, 0.74f, 0.22f, 0.56f, 0.92f, 0.48f, 0.08f)

        val rockAngles = floatArrayOf(28f, 118f, 208f, 298f)
        val rockDists = floatArrayOf(34f, 39f, 35f, 41f)
        for (idx in rockAngles.indices) {
            val rad = Math.toRadians((rockAngles[idx] + sim.simTime * 0.45f).toDouble())
            val ix = -sin(rad).toFloat() * rockDists[idx]
            val iz = -cos(rad).toFloat() * rockDists[idx]
            val iy = 3.8f + (idx % 2) * 3.8f + sin(sim.simTime * 1.0f + idx * 1.5f) * 0.6f
            drawMeshEuler(boulderSculptMesh, ix, iy, iz, 180f, idx * 55f, 0f, 4.0f, 4.8f, 3.6f, 0.14f, 0.09f, 0.09f, 1f, 0.36f * lavaPulse, 0.09f * lavaPulse, 0.01f)
        }
        curSurfaceMode = 0f
    }

    private fun drawOpponentAvatar() {
        if (sim.isPractice) {
            drawTrainingDummy(
                x = sim.oppPos[0], y = sim.oppPos[1], z = sim.oppPos[2],
                yawDeg = Math.toDegrees(sim.oppYaw.toDouble()).toFloat(),
                element = sim.opponentElement,
                hitFlash = sim.oppHitFlash,
                wobble = sim.oppDummyWobble,
                status = sim.oppStatus,
                scale = 1.08f,
            )
            for (di in sim.sideDummies.indices) {
                val d = sim.sideDummies[di]
                val dyaw = Math.toDegrees(atan2(-(sim.playerPos[0] - d.x).toDouble(), -(sim.playerPos[2] - d.z).toDouble())).toFloat()
                drawTrainingDummy(
                    x = d.x, y = d.y, z = d.z,
                    yawDeg = dyaw,
                    element = d.element,
                    hitFlash = d.hitFlash,
                    wobble = d.wobble,
                    status = ElementStatus.NONE,
                    scale = 0.96f,
                )
            }
            return
        }
        drawBenderCharacter(
            x = sim.oppPos[0], y = sim.oppPos[1], z = sim.oppPos[2],
            yawDeg = Math.toDegrees(sim.oppYaw.toDouble()).toFloat(),
            element = sim.opponentElement,
            stance = sim.oppStance,
            hitFlash = sim.oppHitFlash,
            isDeflecting = sim.oppDeflecting,
            status = sim.oppStatus,
            avatarActive = sim.oppAvatarActive,
            robe = RobeStyle.INDIGO,
            handGlow = HandGlowStyle.ELEMENTAL,
        )
    }

    private fun drawThirdPersonPlayerAvatar() {
        drawBenderCharacter(
            x = sim.playerPos[0], y = sim.playerPos[1], z = sim.playerPos[2],
            yawDeg = Math.toDegrees(sim.playerYaw.toDouble()).toFloat(),
            element = sim.playerElement,
            stance = sim.playerStance,
            hitFlash = sim.playerHitFlash,
            isDeflecting = sim.playerDeflecting,
            status = sim.playerStatus,
            avatarActive = sim.playerAvatarActive,
            robe = sim.playerRobe,
            handGlow = sim.playerHandGlow,
        )
    }

    /** Carved wooden/stone Wing Chun sparring dummy with elemental target ring and spring wobble physics! */
    private fun drawTrainingDummy(
        x: Float, y: Float, z: Float, yawDeg: Float,
        element: ElementType, hitFlash: Float, wobble: Float,
        status: ElementStatus, scale: Float,
    ) {
        val flash = hitFlash * 0.75f
        // Grounded pedestal shadow + elemental aura ring
        drawMesh(cylMesh, x, y + 0.04f, z, 0f, 0.92f * scale, 0.03f, 0.92f * scale, 0.01f, 0.01f, 0.03f, 0.55f, 0f, 0f, 0f)
        drawMesh(ringMesh, x, y + 0.06f, z, sim.simTime * 22f, 0.95f * scale, 0.4f, 0.95f * scale, element.glR, element.glG, element.glB, 0.85f, element.glR * 0.35f, element.glG * 0.35f, element.glB * 0.35f)
        // Carved stone base anchor
        curSurfaceMode = 1f
        drawMesh(cylMesh, x, y + 0.18f, z, 0f, 0.58f * scale, 0.36f * scale, 0.58f * scale, 0.22f, 0.24f, 0.32f, 1f, 0.02f, 0.02f, 0.04f)
        curSurfaceMode = 3f

        // Tilting hierarchical dummy root anchored at base pivot!
        Matrix.setIdentityM(handRootMatrix, 0)
        Matrix.translateM(handRootMatrix, 0, x, y + 0.28f, z)
        Matrix.rotateM(handRootMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(handRootMatrix, 0, wobble * 42f, 1f, 0f, 0f)
        Matrix.rotateM(handRootMatrix, 0, sin(wobble * 12f) * wobble * 18f, 0f, 0f, 1f)

        val woodR = 0.50f + flash; val woodG = 0.33f + flash * 0.7f; val woodB = 0.20f + flash * 0.5f
        val strawR = 0.78f + flash; val strawG = 0.68f + flash * 0.6f; val strawB = 0.42f + flash * 0.4f
        // Central hardwood trunk post
        drawFromMatrix(handRootMatrix, cylMesh, 0f, 0.85f * scale, 0f, 0f, 0f, 0f, 0.24f * scale, 1.72f * scale, 0.24f * scale, woodR, woodG, woodB, 1f, flash * 0.4f, flash * 0.3f, 0f)
        // Bound straw chest target barrel + glowing bullseye rings
        drawFromMatrix(handRootMatrix, cylMesh, 0f, 0.96f * scale, 0f, 0f, 0f, 0f, 0.38f * scale, 0.62f * scale, 0.38f * scale, strawR, strawG, strawB, 1f, element.glR * 0.14f, element.glG * 0.14f, element.glB * 0.14f)
        drawFromMatrix(handRootMatrix, ringMesh, 0f, 0.96f * scale, 0f, 0f, 0f, 0f, 0.42f * scale, 0.45f, 0.42f * scale, element.glR, element.glG, element.glB, 1f, element.glR * 0.65f, element.glG * 0.65f, element.glB * 0.65f)
        // Bullseye emblem facing player (+Z local)
        drawFromMatrix(handRootMatrix, sphereMesh, 0f, 0.96f * scale, 0.36f * scale, 0f, 0f, 0f, 0.14f * scale, 0.14f * scale, 0.06f * scale, element.glGlowR, element.glGlowG, element.glGlowB, 1f, element.glR * 0.85f, element.glG * 0.85f, element.glB * 0.85f)
        // Wooden Wing Chun sparring arms sticking outward
        for (side in handSides) {
            drawFromMatrix(handRootMatrix, forearmMesh, side * 0.26f * scale, 1.12f * scale, 0.08f * scale, 12f, side * -38f, 0f, 0.12f * scale, 0.12f * scale, 0.56f * scale, woodR, woodG, woodB, 1f, 0f, 0f, 0f)
        }
        // Wooden head peg + elemental ribbon crown
        drawFromMatrix(handRootMatrix, sphereMesh, 0f, 1.62f * scale, 0f, 0f, 0f, 0f, 0.22f * scale, 0.25f * scale, 0.22f * scale, woodR, woodG, woodB, 1f, flash * 0.3f, flash * 0.2f, 0f)
        drawFromMatrix(handRootMatrix, ringMesh, 0f, 1.68f * scale, 0f, 0f, sim.simTime * 110f, 0f, 0.26f * scale, 0.42f, 0.26f * scale, element.glGlowR, element.glGlowG, element.glGlowB, 1f, element.glR * 0.7f, element.glG * 0.7f, element.glB * 0.7f)
        curSurfaceMode = 0f

        if (status == ElementStatus.BURN) {
            curToonStyle = ElementType.FIRE.shaderKind
            drawMeshEuler(flameSculptMesh, x, y + 1.3f, z, 0f, sim.simTime * 120f, 0f, 0.56f, 1.25f, 0.56f, 1f, 0.42f, 0.08f, 0.78f, 1f, 0.48f, 0.06f)
            curToonStyle = -1f
        } else if (status == ElementStatus.CHILL) {
            curToonStyle = ElementType.WATER.shaderKind
            drawMeshEuler(iceClusterMesh, x, y + 0.95f, z, 8f, 45f, 14f, 0.65f, 1.15f, 0.65f, 0.45f, 0.92f, 1f, 0.80f, 0.22f, 0.72f, 1f)
            curToonStyle = -1f
        } else if (status == ElementStatus.CRACK) {
            drawMeshEuler(ringMesh, x, y + 0.5f, z, 0f, sim.simTime * 80f, 0f, 0.85f, 0.9f, 0.85f, 0.38f, 0.92f, 0.38f, 0.75f, 0.25f, 0.85f, 0.28f)
        } else if (status == ElementStatus.LIFT) {
            curToonStyle = ElementType.AIR.shaderKind
            drawMeshEuler(windVortexMesh, x, y + 1.45f, z, 12f, sim.simTime * 280f, -10f, 0.95f, 1.45f, 0.95f, 0.88f, 0.96f, 1f, 0.72f, 0.55f, 0.78f, 1f)
            curToonStyle = -1f
        }
    }

    /**
     * Expressive hierarchical 3D martial-arts bender fighter with:
     * hero-stance articulated legs -> flowing elemental robe skirt & waist sash -> armored chest tunic
     * -> curved shoulder pauldrons -> neck/head/topknot & fluttering headband ribbons
     * -> shoulder->elbow->forearm->glowing hand arms animated distinctively per stance!
     */
    private fun drawBenderCharacter(
        x: Float, y: Float, z: Float, yawDeg: Float,
        element: ElementType, stance: BenderStance,
        hitFlash: Float, isDeflecting: Boolean,
        status: ElementStatus, avatarActive: Boolean,
        robe: RobeStyle,
        handGlow: HandGlowStyle,
    ) {
        val isFlying = stance == BenderStance.FLY
        val isDash = stance == BenderStance.DASH
        val flash = hitFlash * 0.82f
        val recoil = hitFlash * 22f
        val t = sim.simTime
        val breathe = sin(t * 3.1f) * 0.032f
        val sway = sin(t * 2.2f) * 0.034f
        val glowR = handGlow.resolveR(element)
        val glowG = handGlow.resolveG(element)
        val glowB = handGlow.resolveB(element)
        val er = element.glR * 0.26f + flash + if (avatarActive) 0.26f else 0f
        val eg = element.glG * 0.26f + flash + if (avatarActive) 0.20f else 0f
        val eb = element.glB * 0.26f + flash + if (avatarActive) 0.08f else 0f

        val skinR = 0.82f + flash * 0.15f; val skinG = 0.64f + flash * 0.10f; val skinB = 0.50f + flash * 0.08f
        val tunicR = (robe.tunicR + flash * 0.45f).coerceAtMost(1f)
        val tunicG = (robe.tunicG + flash * 0.35f).coerceAtMost(1f)
        val tunicB = (robe.tunicB + flash * 0.30f).coerceAtMost(1f)
        val trimR = robe.trimR; val trimG = robe.trimG; val trimB = robe.trimB
        val hairR = 0.09f; val hairG = 0.09f; val hairB = 0.14f

        // Grounded soft contact shadow + elemental aura ring beneath character
        val groundY = ArenaGeometry.getArenaHeight(x, z) + 0.04f
        val altGap = (y - groundY).coerceAtLeast(0f)
        val shadowScale = (1.18f - altGap * 0.06f).coerceIn(0.45f, 1.25f)
        drawMesh(cylMesh, x, groundY, z, 0f, shadowScale * 0.95f, 0.02f, shadowScale * 0.95f, 0.01f, 0.01f, 0.03f, (0.58f - altGap * 0.05f).coerceIn(0.18f, 0.58f), 0f, 0f, 0f)
        drawMesh(ringMesh, x, groundY + 0.03f, z, 0f, if (isFlying) 1.55f else 1.12f, 0.42f, if (isFlying) 1.55f else 1.12f, glowR, glowG, glowB, if (isFlying) 0.50f else 0.92f, glowR * 0.42f, glowG * 0.42f, glowB * 0.42f)

        val rad = Math.toRadians(yawDeg.toDouble())
        val fwdX = -sin(rad).toFloat()
        val fwdZ = -cos(rad).toFloat()

        // Body posture per combat stance + snappy physical hit-stagger lean!
        val bodyPitch = (when {
            isFlying -> -18f
            isDash -> -22f
            stance == BenderStance.CAST -> -14f
            stance == BenderStance.SHOCKWAVE -> -28f
            stance == BenderStance.WALL -> 9f
            stance == BenderStance.DEFLECT -> 6f
            else -> -4f
        }) + recoil
        val bodyTwist = when (stance) {
            BenderStance.CAST -> 20f
            BenderStance.SWEEP -> sin(t * 9f) * 30f
            BenderStance.IDLE -> 12f + sway * 105f
            else -> 0f
        } + recoil * 0.45f
        val hipY = y + (if (isFlying) 1.02f else 0.86f) + breathe * 0.65f

        // Character Root -> Pelvis/Hip transform (strict hierarchical rig!)
        Matrix.setIdentityM(handRootMatrix, 0)
        Matrix.translateM(handRootMatrix, 0, x, hipY, z)
        Matrix.rotateM(handRootMatrix, 0, yawDeg, 0f, 1f, 0f)

        // 1. Articulated Legs (hip -> thigh -> knee -> shin -> armored temple boot!)
        for (hi in 0 until 2) {
            val side = handSides[hi]
            // Facing -Z: +X pitch swings leg (-Y) forward (-Z), -X pitch swings leg backward (+Z)
            val thighPitch = when {
                isFlying -> -18f - side * 6f
                isDash -> if (side > 0f) 32f else -28f
                else -> if (side > 0f) 20f else -14f   // Dynamic grounded kung-fu lunge stance!
            }
            // Human knees bend backward (+Z), which is negative X rotation on -Y
            val kneeBend = when {
                isFlying -> -22f
                else -> if (side > 0f) -28f else -16f
            }
            Matrix.setIdentityM(childMatrix, 0)
            Matrix.translateM(childMatrix, 0, side * 0.17f, 0f, 0f)
            // +Z roll swings -Y toward +X (outward right for side=+1)
            Matrix.rotateM(childMatrix, 0, side * 8f, 0f, 0f, 1f)
            Matrix.rotateM(childMatrix, 0, thighPitch, 1f, 0f, 0f)
            Matrix.multiplyMM(bone1Matrix, 0, handRootMatrix, 0, childMatrix, 0)

            // Tapered thigh cloth pants (extends down -Y via -90° X rotation on -Z capsule)
            drawFromMatrix(bone1Matrix, capsuleMesh, 0f, 0f, 0f, -90f, 0f, 0f, 0.24f, 0.24f, 0.42f, tunicR, tunicG, tunicB, 1f, er * 0.1f, eg * 0.1f, eb * 0.1f)

            Matrix.setIdentityM(childMatrix, 0)
            Matrix.translateM(childMatrix, 0, 0f, -0.42f, 0f)
            Matrix.rotateM(childMatrix, 0, kneeBend, 1f, 0f, 0f)
            Matrix.multiplyMM(bone2Matrix, 0, bone1Matrix, 0, childMatrix, 0)

            // Knee joint + shin wrap + dark boot
            drawFromMatrix(bone2Matrix, sphereMesh, 0f, 0f, 0f, 0f, 0f, 0f, 0.11f, 0.11f, 0.11f, tunicR * 1.1f, tunicG * 1.1f, tunicB * 1.1f, 1f, 0f, 0f, 0f)
            drawFromMatrix(bone2Matrix, capsuleMesh, 0f, 0f, 0f, -90f, 0f, 0f, 0.19f, 0.19f, 0.38f, 0.16f, 0.17f, 0.22f, 1f, er * 0.1f, eg * 0.1f, eb * 0.1f)
            drawFromMatrix(bone2Matrix, cubeMesh, 0f, -0.39f, -0.05f, 0f, 0f, 0f, 0.15f, 0.12f, 0.26f, 0.10f, 0.11f, 0.16f, 1f, 0f, 0f, 0f)
            // Golden ankle band + subtle boot repulsor jet while flying!
            drawFromMatrix(bone2Matrix, ringMesh, 0f, -0.31f, 0f, 0f, 0f, 0f, 0.105f, 0.38f, 0.105f, trimR, trimG, trimB, 1f, 0.22f, 0.16f, 0.03f)
            if (isFlying) {
                val jp = 0.85f + sin(t * 36f + side) * 0.16f
                drawFromMatrix(bone2Matrix, coneMesh, 0f, -0.68f * jp, 0f, 180f, 0f, 0f, 0.14f, 0.72f * jp, 0.14f, element.glR, element.glG, element.glB, 0.65f, element.glGlowR, element.glGlowG, element.glGlowB)
            }
        }

        // 2. Sculpted draped martial-arts cloth tabard, billowing battle cloak & side skirt panels!
        curSurfaceMode = 0f
        val skirtFlutter = sin(t * (if (isFlying) 11f else 3.8f)) * (if (isFlying) 16f else 7f)
        // Draped front tabard sash panel with vertical cloth folds
        drawFromMatrix(handRootMatrix, capeMesh, 0f, 0.02f, -0.20f, 10f + skirtFlutter * 0.4f, 180f, 0f, 0.30f, 0.58f, 0.42f, element.glR, element.glG, element.glB, 0.97f, er * 0.40f, eg * 0.40f, eb * 0.40f)
        // Billowing sculpted back elemental cloak/cape curving organically behind
        drawFromMatrix(handRootMatrix, capeMesh, 0f, 0.05f, 0.21f, -(if (isFlying) 36f else 16f) - skirtFlutter, 0f, 0f, 0.66f, 0.84f, 0.75f, element.glR * 0.9f, element.glG * 0.9f, element.glB * 0.9f, 0.96f, er * 0.32f, eg * 0.32f, eb * 0.32f)
        for (side in handSides) {
            drawFromMatrix(handRootMatrix, capeMesh, side * 0.26f, 0.02f, 0f, 0f, side * 90f, side * (14f + skirtFlutter * 0.4f), 0.38f, 0.56f, 0.36f, tunicR * 1.15f, tunicG * 1.15f, tunicB * 1.15f, 1f, er * 0.18f, eg * 0.18f, eb * 0.18f)
        }

        // 3. Upper Torso (Pelvis -> Sculpted Athletic V-Taper Chest -> Curved Armored Pauldrons -> Head!)
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.rotateM(childMatrix, 0, bodyTwist, 0f, 1f, 0f)
        Matrix.rotateM(childMatrix, 0, bodyPitch, 1f, 0f, 0f)
        Matrix.multiplyMM(palmMatrix, 0, handRootMatrix, 0, childMatrix, 0)

        // Ornate elemental waist obi sash & forged gold buckle
        drawFromMatrix(palmMatrix, cylMesh, 0f, 0.04f, 0f, 0f, 0f, 0f, 0.31f, 0.16f, 0.21f, element.glR, element.glG, element.glB, 1f, er * 0.55f, eg * 0.55f, eb * 0.55f)
        drawFromMatrix(palmMatrix, sphereMesh, 0f, 0.04f, -0.20f, 0f, 0f, 0f, 0.085f, 0.085f, 0.045f, trimR, trimG, trimB, 1f, 0.42f, 0.28f, 0.05f)
        // High-poly anatomically sculpted martial-arts chest/pectorals torso + elemental lapel crest
        drawFromMatrix(palmMatrix, torsoMesh, 0f, 0.36f + breathe, 0f, 0f, 0f, 0f, 0.62f, 0.64f, 0.38f, tunicR, tunicG, tunicB, 1f, er * 0.24f, eg * 0.24f, eb * 0.24f)
        drawFromMatrix(palmMatrix, torsoMesh, 0f, 0.39f + breathe, -0.025f, 0f, 0f, 0f, 0.32f, 0.46f, 0.37f, element.glR, element.glG, element.glB, 1f, er * 0.55f, eg * 0.55f, eb * 0.55f)
        // Sculpted curved layered shoulder pauldrons with brushed gold trim!
        for (side in handSides) {
            drawFromMatrix(palmMatrix, pauldronMesh, side * 0.34f, 0.57f + breathe, 0f, 0f, side * -12f, side * -22f, 0.26f, 0.18f, 0.28f, element.glR, element.glG, element.glB, 1f, er * 0.40f, eg * 0.40f, eb * 0.40f)
            drawFromMatrix(palmMatrix, ringMesh, side * 0.36f, 0.55f + breathe, 0f, 0f, 0f, side * -22f, 0.19f, 0.34f, 0.19f, trimR, trimG, trimB, 1f, 0.32f, 0.22f, 0.04f)
        }

        // 4. Sculpted Head, Layered Hair Crown/Bangs, Topknot Bun & Fluttering Headband Ribbons!
        drawFromMatrix(palmMatrix, cylMesh, 0f, 0.72f + breathe, 0f, 0f, 0f, 0f, 0.11f, 0.16f, 0.11f, skinR, skinG, skinB, 1f, 0f, 0f, 0f)
        drawFromMatrix(palmMatrix, sphereMesh, 0f, 0.90f + breathe, 0f, 0f, 0f, 0f, 0.21f, 0.24f, 0.21f, skinR, skinG, skinB, 1f, flash * 0.4f, flash * 0.3f, flash * 0.2f)
        // Sculpted dark hair volume, dynamic crown spikes & topknot bun tied with gold band
        drawFromMatrix(palmMatrix, sphereMesh, 0f, 0.96f + breathe, 0.03f, 0f, 0f, 0f, 0.225f, 0.20f, 0.225f, hairR, hairG, hairB, 1f, 0f, 0f, 0f)
        for (side in handSides) {
            drawFromMatrix(palmMatrix, coneMesh, side * 0.16f, 0.98f + breathe, -0.10f, 45f, side * -25f, side * -32f, 0.09f, 0.22f, 0.09f, hairR, hairG, hairB, 1f, 0f, 0f, 0f)
            drawFromMatrix(palmMatrix, coneMesh, side * 0.18f, 1.03f + breathe, 0.10f, -38f, side * 18f, side * -42f, 0.10f, 0.26f, 0.10f, hairR, hairG, hairB, 1f, 0f, 0f, 0f)
        }
        drawFromMatrix(palmMatrix, sphereMesh, 0f, 1.15f + breathe, 0.09f, 0f, 0f, 0f, 0.095f, 0.105f, 0.095f, hairR, hairG, hairB, 1f, 0f, 0f, 0f)
        drawFromMatrix(palmMatrix, ringMesh, 0f, 1.10f + breathe, 0.08f, 0f, 0f, 0f, 0.095f, 0.35f, 0.095f, trimR, trimG, trimB, 1f, 0.32f, 0.20f, 0.04f)
        // Glowing elemental headband + draped fluttering back ribbons
        drawFromMatrix(palmMatrix, ringMesh, 0f, 0.96f + breathe, 0f, 0f, 0f, 0f, 0.23f, 0.55f, 0.23f, element.glGlowR, element.glGlowG, element.glGlowB, 1f, element.glR * 0.65f, element.glG * 0.65f, element.glB * 0.65f)
        for (side in handSides) {
            val rFlutter = sin(t * (if (isFlying) 14f else 5.2f) + side) * (if (isFlying) 24f else 12f)
            drawFromMatrix(palmMatrix, capeMesh, side * 0.08f, 0.95f + breathe, 0.21f, -52f - rFlutter, side * 14f, rFlutter * 0.4f, 0.08f, 0.48f, 0.25f, element.glGlowR, element.glGlowG, element.glGlowB, 0.95f, element.glR * 0.55f, element.glG * 0.55f, element.glB * 0.55f)
        }
        // Subtle glowing martial-arts eyes (blazing pure white-gold in Avatar State!)
        val eyeE = if (avatarActive) 1.25f else 0.45f
        for (side in handSides) {
            drawFromMatrix(palmMatrix, sphereMesh, side * 0.075f, 0.91f + breathe, -0.19f, 0f, 0f, 0f, 0.032f, 0.022f, 0.02f, 1f, 0.96f, 0.85f, 1f, (if (avatarActive) 1f else element.glGlowR) * eyeE, (if (avatarActive) 0.95f else element.glGlowG) * eyeE, (if (avatarActive) 0.65f else element.glGlowB) * eyeE)
        }

        // 5. High-Poly Articulated Muscular Arms (Shoulder -> Upper Arm -> Elbow -> Sculpted Forearm -> Bracer -> Glowing Hand!)
        for (hi in 0 until 2) {
            val side = handSides[hi]
            val shoulderPitch: Float
            val shoulderOut: Float
            val elbowBend: Float
            when (stance) {
                BenderStance.CAST -> {
                    shoulderPitch = if (side > 0f) -6f else 48f
                    shoulderOut = if (side > 0f) 6f else 28f
                    elbowBend = if (side > 0f) -10f else -55f
                }
                BenderStance.SWEEP -> {
                    shoulderPitch = 12f
                    shoulderOut = if (side > 0f) 68f else 38f
                    elbowBend = -22f
                }
                BenderStance.WALL -> {
                    shoulderPitch = -64f
                    shoulderOut = 18f
                    elbowBend = -26f
                }
                BenderStance.SHOCKWAVE -> {
                    shoulderPitch = 58f
                    shoulderOut = 20f
                    elbowBend = -18f
                }
                BenderStance.DEFLECT -> {
                    shoulderPitch = 22f
                    shoulderOut = -18f
                    elbowBend = -72f
                }
                BenderStance.FLY -> {
                    shoulderPitch = 72f
                    shoulderOut = 32f
                    elbowBend = -12f
                }
                else -> {
                    // Authentic asymmetric kung-fu guard pose!
                    shoulderPitch = if (side > 0f) 16f else 42f
                    shoulderOut = if (side > 0f) 24f else 30f
                    elbowBend = if (side > 0f) -46f else -74f
                }
            }

            // Shoulder pivot -> muscular upper arm bone extending along -Z
            Matrix.setIdentityM(childMatrix, 0)
            Matrix.translateM(childMatrix, 0, side * 0.36f, 0.54f + breathe, 0f)
            Matrix.rotateM(childMatrix, 0, side * shoulderOut, 0f, 1f, 0f)
            Matrix.rotateM(childMatrix, 0, -shoulderPitch, 1f, 0f, 0f)
            Matrix.multiplyMM(bone1Matrix, 0, palmMatrix, 0, childMatrix, 0)

            drawFromMatrix(bone1Matrix, forearmMesh, 0f, 0f, 0f, 0f, 0f, 0f, 0.165f, 0.155f, 0.36f, tunicR, tunicG, tunicB, 1f, er * 0.15f, eg * 0.15f, eb * 0.15f)

            // Elbow joint -> sculpted muscular forearm sleeve + gold cuff + glowing hand!
            Matrix.setIdentityM(childMatrix, 0)
            Matrix.translateM(childMatrix, 0, 0f, 0f, -0.36f)
            Matrix.rotateM(childMatrix, 0, elbowBend, 1f, 0f, 0f)
            Matrix.multiplyMM(bone2Matrix, 0, bone1Matrix, 0, childMatrix, 0)

            drawFromMatrix(bone2Matrix, sphereMesh, 0f, 0f, 0f, 0f, 0f, 0f, 0.084f, 0.084f, 0.084f, tunicR * 1.15f, tunicG * 1.15f, tunicB * 1.15f, 1f, 0f, 0f, 0f)
            drawFromMatrix(bone2Matrix, forearmMesh, 0f, 0f, 0f, 0f, 0f, 0f, 0.155f, 0.145f, 0.34f, element.glR, element.glG, element.glB, 1f, er * 0.42f, eg * 0.42f, eb * 0.42f)
            drawFromMatrix(bone2Matrix, ringMesh, 0f, 0f, -0.28f, 90f, 0f, 0f, 0.084f, 0.38f, 0.084f, trimR, trimG, trimB, 1f, 0.32f, 0.22f, 0.04f)
            // Sculpted glowing bender hand at wrist tip (tinted with custom HandGlowStyle!)
            drawFromMatrix(bone2Matrix, palmMesh, 0f, 0f, -0.32f, 0f, 0f, 0f, 0.15f, 0.14f, 0.18f, skinR, skinG, skinB, 1f, glowR * 0.35f, glowG * 0.35f, glowB * 0.35f)
            drawFromMatrix(bone2Matrix, sphereMesh, 0f, -0.02f, -0.44f, 0f, 0f, 0f, 0.088f, 0.088f, 0.088f, glowR, glowG, glowB, 1f, glowR * 0.92f, glowG * 0.92f, glowB * 0.92f)
            if (stance != BenderStance.IDLE || avatarActive) {
                drawFromMatrix(bone2Matrix, ringMesh, 0f, 0f, -0.36f, 90f, t * 210f * side, 0f, 0.14f, 0.32f, 0.14f, glowR, glowG, glowB, 0.85f, glowR * 0.72f, glowG * 0.72f, glowB * 0.72f)
            }

            if (isFlying) {
                val pulse = 0.85f + sin(t * 38f + side) * 0.18f
                curToonStyle = element.shaderKind
                drawFromMatrix(bone2Matrix, flameSculptMesh, 0f, -0.68f * pulse, -0.40f, 180f, t * 260f, 0f, 0.32f, 1.38f * pulse, 0.32f, element.glR, element.glG, element.glB, 0.74f, glowR * 1.15f, glowG * 1.15f, glowB * 1.15f)
                curToonStyle = -1f
                drawFromMatrix(bone2Matrix, coneMesh, 0f, -0.40f * pulse, -0.40f, 180f, 0f, 0f, 0.12f, 0.78f * pulse, 0.12f, 1f, 0.96f, 0.85f, 0.90f, glowR, glowG, glowB)
            }
        }

        if (isDeflecting) {
            curToonStyle = element.shaderKind
            drawMesh(
                ringMesh, x + fwdX * 0.85f, y + 1.32f, z + fwdZ * 0.85f,
                yawDeg, 1.15f, 3.2f, 1.15f,
                element.glGlowR, element.glGlowG, element.glGlowB, 0.8f,
                element.glR * 0.9f, element.glG * 0.9f, element.glB * 0.9f
            )
            curToonStyle = -1f
        }

        // Visual sculpted elemental status aura around afflicted bender
        when (status) {
            ElementStatus.BURN -> {
                curToonStyle = ElementType.FIRE.shaderKind
                for (k in 0 until 3) {
                    val ang = sim.simTime * 6f + k * 2.1f
                    drawMeshEuler(flameSculptMesh, x + cos(ang) * 0.5f, y + 1.1f + (k * 0.15f), z + sin(ang) * 0.5f, 0f, sim.simTime * 140f, sin(ang) * 14f, 0.34f, 0.92f, 0.34f, 1f, 0.42f, 0.08f, 0.84f, 1f, 0.48f, 0.05f)
                }
                curToonStyle = -1f
            }
            ElementStatus.CHILL -> {
                curToonStyle = ElementType.WATER.shaderKind
                for (k in 0 until 4) {
                    val ang = k * 1.57f
                    drawMeshEuler(iceClusterMesh, x + cos(ang) * 0.48f, y + 0.55f, z + sin(ang) * 0.48f, 10f, k * 90f, 18f, 0.42f, 0.98f, 0.42f, 0.45f, 0.92f, 1f, 0.82f, 0.22f, 0.75f, 1f)
                }
                curToonStyle = -1f
            }
            ElementStatus.CRACK -> {
                drawMeshEuler(ringMesh, x, y + 0.35f, z, 0f, sim.simTime * 80f, 0f, 0.88f, 1.1f, 0.88f, 0.38f, 0.92f, 0.38f, 0.75f, 0.25f, 0.85f, 0.28f)
            }
            ElementStatus.LIFT -> {
                curToonStyle = ElementType.AIR.shaderKind
                drawMeshEuler(windVortexMesh, x, y + 1.35f, z, 12f, sim.simTime * 300f, -10f, 1.05f, 1.65f, 1.05f, 0.88f, 0.96f, 1f, 0.72f, 0.55f, 0.78f, 1f)
                curToonStyle = -1f
            }
            ElementStatus.NONE -> {}
        }

        // Blazing golden 4-element orbit when Avatar State / Rival Surge is active!
        if (avatarActive) {
            drawMeshEuler(ringMesh, x, y + 1.25f, z, 28f, sim.simTime * 190f, 18f, 1.52f, 0.55f, 1.52f, 1f, 0.90f, 0.36f, 0.82f, 1f, 0.82f, 0.22f)
            drawMeshEuler(ringMesh, x, y + 1.25f, z, -30f, -sim.simTime * 210f, 14f, 1.38f, 0.55f, 1.38f, 1f, 0.96f, 0.65f, 0.72f, 1f, 0.85f, 0.35f)
            val elements = ElementType.entries
            for (k in elements.indices) {
                val oe = elements[k]
                val ang = sim.simTime * 3.8f + k * 1.57f
                val ox = x + cos(ang) * 1.22f
                val oy = y + 1.38f + sin(sim.simTime * 5f + k) * 0.28f
                val oz = z + sin(ang) * 1.22f
                curToonStyle = oe.shaderKind
                val orbMesh = when (oe) {
                    ElementType.FIRE -> flameSculptMesh
                    ElementType.WATER -> iceClusterMesh
                    ElementType.EARTH -> boulderSculptMesh
                    ElementType.AIR -> windVortexMesh
                }
                drawMeshEuler(orbMesh, ox, oy, oz, 0f, sim.simTime * 180f, 0f, 0.30f, 0.36f, 0.30f, oe.glGlowR, oe.glGlowG, oe.glGlowB, 0.95f, oe.glR, oe.glG, oe.glB)
            }
            curToonStyle = -1f
        }
    }

    /**
     * Sculpted First-Person POV martial-arts hands with TRUE hierarchical skeletal chaining:
     * bent forearm sleeve -> cloth wraps & gold rune bracer -> rounded wrist -> sculpted arched palm
     * -> thenar thumb pad -> 4 connected 3-joint fingers + 2-joint opposable thumb with knuckle spheres
     * and natural fingernails. Zero floating twigs, zero per-frame allocations, framed cleanly above HUD!
     */
    private fun drawFirstPersonHands() {
        val el = sim.playerElement
        val stance = sim.playerStance
        val isFlying = sim.playerFlying || stance == BenderStance.FLY
        val stanceT = (sim.playerAnimTimer / 0.35f).coerceIn(0f, 1f)
        val t = sim.simTime

        val fwdX = -sin(sim.playerYaw)
        val fwdZ = -cos(sim.playerYaw)
        val rightX = cos(sim.playerYaw)
        val rightZ = -sin(sim.playerYaw)
        val yawDeg = Math.toDegrees(sim.playerYaw.toDouble()).toFloat()

        // Warm natural skin + player's equipped RobeStyle sleeve & trim + HandGlowStyle aura!
        val robe = sim.playerRobe
        val handGlow = sim.playerHandGlow
        val gR = handGlow.resolveR(el)
        val gG = handGlow.resolveG(el)
        val gB = handGlow.resolveB(el)
        val skinR = 0.80f; val skinG = 0.61f; val skinB = 0.47f
        val skinShadeR = 0.66f; val skinShadeG = 0.47f; val skinShadeB = 0.35f
        val sleeveR = robe.tunicR; val sleeveG = robe.tunicG; val sleeveB = robe.tunicB
        val trimR = robe.trimR; val trimG = robe.trimG; val trimB = robe.trimB
        val wrapR = 0.26f; val wrapG = 0.21f; val wrapB = 0.17f

        val smoothAlpha = (1f - kotlin.math.exp(-lastFrameDt * 13f)).coerceIn(0.06f, 1f)

        for (hi in 0 until 2) {
            val side = handSides[hi] // -1 = left hand, +1 = right hand
            val isLead = side > 0f
            val isCastingHand = (side > 0f && sim.playerStanceHandSign > 0f) || (side < 0f && sim.playerStanceHandSign < 0f)
            val thumbSign = -side // thumb sits on inner edge toward screen center

            // Phase-offset figure-8 martial-arts breathing weave so hands feel alive and fluid
            val phase = if (isLead) 0f else 2.2f
            val breatheY = sin(t * 2.6f + phase) * 0.015f
            val weaveX = cos(t * 1.9f + phase) * 0.010f
            val weaveRoll = sin(t * 2.1f + phase) * 4.5f
            val weaveCurl = sin(t * 2.8f + phase) * 4.5f

            val tgtFwd: Float
            val tgtVert: Float
            val tgtSpread: Float
            val tgtPitch: Float
            val tgtYaw: Float
            val tgtRoll: Float
            val tgtCurl: Float      // Negative curls fingers naturally downward/inward around palm
            val tgtSplay: Float
            val tgtThumbCurl: Float

            when {
                isFlying -> {
                    // Iron Man dual-hand stabilizer hover pose (clearly framed above HUD!)
                    val tremor = sin(t * 18f + side) * 1.6f
                    tgtFwd = 0.72f
                    tgtVert = -0.175f + sin(t * 8f + phase) * 0.012f
                    tgtSpread = 0.42f
                    tgtPitch = -36f + tremor       // Wrist tilted so open repulsor palms face down/forward
                    tgtYaw = side * -12f
                    tgtRoll = side * -14f
                    tgtCurl = 8f                   // Fingers splayed taut back against thrust!
                    tgtSplay = 1.38f
                    tgtThumbCurl = -6f
                }
                stance == BenderStance.WALL -> {
                    // Dual rising tiger palms pressing firmly upward
                    tgtFwd = 0.74f + stanceT * 0.12f
                    tgtVert = -0.04f + stanceT * 0.12f
                    tgtSpread = 0.30f
                    tgtPitch = 46f                 // Palms tilted steeply upright!
                    tgtYaw = side * -18f
                    tgtRoll = side * 10f
                    tgtCurl = -10f
                    tgtSplay = 1.28f
                    tgtThumbCurl = -14f
                }
                stance == BenderStance.SHOCKWAVE -> {
                    // Powerful plunging downward fist/palm slam
                    tgtFwd = 0.74f
                    tgtVert = -0.24f - stanceT * 0.08f
                    tgtSpread = 0.27f
                    tgtPitch = -48f
                    tgtYaw = side * -24f
                    tgtRoll = side * 18f
                    tgtCurl = -52f                 // Deep fierce curved grip!
                    tgtSplay = 0.68f
                    tgtThumbCurl = -36f
                }
                stance == BenderStance.DEFLECT -> {
                    // Circular flowing tai-chi deflect guard crossing in front
                    tgtFwd = 0.66f
                    tgtVert = -0.11f + breatheY * 0.5f
                    tgtSpread = 0.19f
                    tgtPitch = 28f
                    tgtYaw = side * -38f
                    tgtRoll = side * 34f
                    tgtCurl = -18f
                    tgtSplay = 1.15f
                    tgtThumbCurl = -18f
                }
                stance == BenderStance.CAST && isCastingHand -> {
                    // Whipping forward dragon-palm strike with slight wrist twist
                    tgtFwd = 0.90f + stanceT * 0.18f
                    tgtVert = -0.11f
                    tgtSpread = 0.23f
                    tgtPitch = 14f
                    tgtYaw = side * -10f
                    tgtRoll = side * 12f
                    tgtCurl = -12f
                    tgtSplay = 1.05f
                    tgtThumbCurl = -16f
                }
                stance == BenderStance.SWEEP -> {
                    // Wide horizontal sweeping wave blade across the viewport
                    val arc = sin(stanceT * PI.toFloat()) * 0.24f * sim.playerStanceHandSign
                    tgtFwd = 0.78f
                    tgtVert = -0.13f
                    tgtSpread = 0.36f - arc * side
                    tgtPitch = 12f
                    tgtYaw = side * -22f - arc * 55f
                    tgtRoll = side * 46f
                    tgtCurl = -20f
                    tgtSplay = 1.18f
                    tgtThumbCurl = -18f
                }
                else -> {
                    // Asymmetric relaxed kung-fu "dragon claw" guard clearly framed ABOVE bottom HUD buttons!
                    tgtFwd = if (isLead) 0.72f else 0.64f
                    tgtVert = (if (isLead) -0.145f else -0.175f) + breatheY
                    tgtSpread = (if (isLead) 0.34f else 0.37f) + weaveX * side
                    tgtPitch = (if (isLead) 18f else 24f) + sin(t * 2.1f + phase) * 3f
                    tgtYaw = side * (if (isLead) -24f else -30f)
                    tgtRoll = side * (if (isLead) -28f else -36f) + weaveRoll
                    tgtCurl = (if (isLead) -28f else -34f) + weaveCurl
                    tgtSplay = 1.08f
                    tgtThumbCurl = -24f
                }
            }

            if (!handStateReady) {
                curFwd[hi] = tgtFwd; curVert[hi] = tgtVert; curSpread[hi] = tgtSpread
                curPitch[hi] = tgtPitch; curYaw[hi] = tgtYaw; curRoll[hi] = tgtRoll
                curCurl[hi] = tgtCurl; curSplay[hi] = tgtSplay; curThumbCurl[hi] = tgtThumbCurl
            } else {
                curFwd[hi] += (tgtFwd - curFwd[hi]) * smoothAlpha
                curVert[hi] += (tgtVert - curVert[hi]) * smoothAlpha
                curSpread[hi] += (tgtSpread - curSpread[hi]) * smoothAlpha
                curPitch[hi] += (tgtPitch - curPitch[hi]) * smoothAlpha
                curYaw[hi] += (tgtYaw - curYaw[hi]) * smoothAlpha
                curRoll[hi] += (tgtRoll - curRoll[hi]) * smoothAlpha
                curCurl[hi] += (tgtCurl - curCurl[hi]) * smoothAlpha
                curSplay[hi] += (tgtSplay - curSplay[hi]) * smoothAlpha
                curThumbCurl[hi] += (tgtThumbCurl - curThumbCurl[hi]) * smoothAlpha
            }

            // World-space WRIST pivot positioned cleanly relative to camera
            val wx = camPos[0] + fwdX * curFwd[hi] + rightX * (side * curSpread[hi])
            val wy = camPos[1] + curVert[hi]
            val wz = camPos[2] + fwdZ * curFwd[hi] + rightZ * (side * curSpread[hi])

            Matrix.setIdentityM(handRootMatrix, 0)
            Matrix.translateM(handRootMatrix, 0, wx, wy, wz)
            Matrix.rotateM(handRootMatrix, 0, yawDeg + curYaw[hi], 0f, 1f, 0f)
            Matrix.rotateM(handRootMatrix, 0, curPitch[hi], 1f, 0f, 0f)
            Matrix.rotateM(handRootMatrix, 0, curRoll[hi], 0f, 0f, 1f)

            // 1. Curved bent forearm entering organically from lower-outer screen corner (not straight pipes!)
            Matrix.setIdentityM(childMatrix, 0)
            Matrix.rotateM(childMatrix, 0, side * 18f, 0f, 1f, 0f)
            Matrix.rotateM(childMatrix, 0, 22f, 1f, 0f, 0f)
            Matrix.multiplyMM(bone1Matrix, 0, handRootMatrix, 0, childMatrix, 0)

            // Tapered skin wrist neck bridging smoothly under bracer
            drawFromMatrix(bone1Matrix, forearmMesh, 0f, 0f, 0.14f, 0f, 0f, 0f, 0.095f, 0.080f, 0.15f, skinR, skinG, skinB, 1f, el.glR * 0.04f, el.glG * 0.04f, el.glB * 0.04f)
            // Sculpted tapered forearm martial-arts sleeve (thick at elbow z=+0.48, narrow at wrist cuff z=+0.08)
            drawFromMatrix(bone1Matrix, forearmMesh, 0f, 0f, 0.48f, 0f, 0f, 0f, 0.138f, 0.118f, 0.40f, sleeveR, sleeveG, sleeveB, 1f, el.glR * 0.08f, el.glG * 0.08f, el.glB * 0.08f)
            // Wrapped leather forearm straps for crisp martial-arts detail
            drawFromMatrix(bone1Matrix, ringMesh, 0f, 0f, 0.15f, 90f, 0f, 0f, 0.062f, 0.36f, 0.056f, wrapR, wrapG, wrapB, 1f, 0f, 0f, 0f)
            drawFromMatrix(bone1Matrix, ringMesh, 0f, 0f, 0.24f, 90f, 0f, 0f, 0.068f, 0.36f, 0.060f, wrapR, wrapG, wrapB, 1f, 0f, 0f, 0f)
            // Ornamental robe-matched bracer cuff right above wrist
            drawFromMatrix(bone1Matrix, ringMesh, 0f, 0f, 0.095f, 90f, 0f, 0f, 0.062f, 0.44f, 0.054f, trimR, trimG, trimB, 1f, trimR * 0.38f, trimG * 0.32f, trimB * 0.12f)
            // Secondary delicate outer braided cuff ring
            drawFromMatrix(bone1Matrix, ringMesh, 0f, 0f, 0.34f, 90f, 0f, 0f, 0.072f, 0.28f, 0.062f, trimR * 0.85f, trimG * 0.85f, trimB * 0.85f, 1f, trimR * 0.18f, trimG * 0.14f, trimB * 0.04f)
            // Thin recessed glowing elemental channel along outer forearm (HandGlowStyle!)
            drawFromMatrix(bone1Matrix, capsuleMesh, 0f, 0.048f, 0.28f, 0f, 0f, 0f, 0.017f, 0.011f, 0.20f, gR, gG, gB, 1f, gR * 0.78f, gG * 0.78f, gB * 0.78f)

            // 2. Organic wrist joint & sculpted arched palm anchored at wrist pivot (0,0,0) -> knuckles (0,0,-0.105)
            Matrix.setIdentityM(childMatrix, 0)
            Matrix.rotateM(childMatrix, 0, sin(t * 2.4f + phase) * 2.5f, 1f, 0f, 0f)
            Matrix.multiplyMM(palmMatrix, 0, handRootMatrix, 0, childMatrix, 0)

            // Wrist carpal bridge sphere (smooth transition from cuff to palm)
            drawFromMatrix(palmMatrix, sphereMesh, 0f, 0f, 0.005f, 0f, 0f, 0f, 0.044f, 0.028f, 0.042f, skinR, skinG, skinB, 1f, el.glR * 0.04f, el.glG * 0.04f, el.glB * 0.04f)
            // Main sculpted beveled anatomical palm (extends from z=0 to z=-0.108)
            drawFromMatrix(palmMatrix, palmMesh, 0f, 0f, 0f, 0f, 0f, 0f, 0.145f, 0.135f, 0.108f, skinR, skinG, skinB, 1f, el.glR * 0.06f, el.glG * 0.06f, el.glB * 0.06f)
            // Prominent muscular thenar eminence (thumb pad) blending into palm
            drawFromMatrix(palmMatrix, sphereMesh, thumbSign * 0.036f, -0.010f, -0.036f, 0f, thumbSign * 22f, 0f, 0.031f, 0.023f, 0.044f, skinR, skinG, skinB, 1f, el.glR * 0.04f, el.glG * 0.04f, el.glB * 0.04f)
            // Hypothenar heel pad (outer pinky side)
            drawFromMatrix(palmMatrix, sphereMesh, -thumbSign * 0.038f, -0.007f, -0.046f, 0f, thumbSign * -12f, 0f, 0.024f, 0.019f, 0.042f, skinShadeR, skinShadeG, skinShadeB, 1f, 0f, 0f, 0f)

            // 3. Four TRUE hierarchically chained 3-joint fingers (Index, Middle, Ring, Pinky) — ZERO floating sticks!
            val curlBase = curCurl[hi]
            val splay = curSplay[hi]
            for (fi in 0 until 4) {
                val kx = thumbSign * fingerXBase[fi] * (0.94f + (splay - 1f) * 0.18f)
                val ky = fingerYBase[fi]
                val kz = fingerZBase[fi]
                val l1 = fingerLen1[fi]
                val l2 = fingerLen2[fi]
                val l3 = fingerLen3[fi]
                val rad = fingerRad[fi]

                // Natural progressive cascade curl (pinky curls slightly more than index!)
                val fiBias = fi * -3.5f
                val splayYaw = thumbSign * (1.4f - fi) * 7.5f * splay
                val c1 = (curlBase * 0.72f + fiBias).coerceIn(-82f, 22f)
                val c2 = (curlBase * 1.02f - 4f + fiBias).coerceIn(-88f, 12f)
                val c3 = (curlBase * 0.68f - 4f).coerceIn(-68f, 10f)

                // MCP Knuckle joint
                Matrix.setIdentityM(childMatrix, 0)
                Matrix.translateM(childMatrix, 0, kx, ky, kz)
                Matrix.rotateM(childMatrix, 0, splayYaw, 0f, 1f, 0f)
                Matrix.rotateM(childMatrix, 0, c1, 1f, 0f, 0f)
                Matrix.multiplyMM(bone1Matrix, 0, palmMatrix, 0, childMatrix, 0)

                drawFromMatrix(bone1Matrix, sphereMesh, 0f, 0.002f, 0f, 0f, 0f, 0f, rad * 0.56f, rad * 0.52f, rad * 0.56f, skinR, skinG, skinB, 1f, el.glR * 0.06f, el.glG * 0.06f, el.glB * 0.06f)
                drawFromMatrix(bone1Matrix, capsuleMesh, 0f, 0f, 0f, 0f, 0f, 0f, rad, rad * 0.90f, l1, skinR, skinG, skinB, 1f, el.glR * 0.08f, el.glG * 0.08f, el.glB * 0.08f)

                // PIP Middle joint (strictly anchored at tip of proximal bone z = -l1!)
                Matrix.setIdentityM(childMatrix, 0)
                Matrix.translateM(childMatrix, 0, 0f, 0f, -l1)
                Matrix.rotateM(childMatrix, 0, c2, 1f, 0f, 0f)
                Matrix.multiplyMM(bone2Matrix, 0, bone1Matrix, 0, childMatrix, 0)

                drawFromMatrix(bone2Matrix, sphereMesh, 0f, 0f, 0f, 0f, 0f, 0f, rad * 0.48f, rad * 0.44f, rad * 0.48f, skinR, skinG, skinB, 1f, el.glR * 0.08f, el.glG * 0.08f, el.glB * 0.08f)
                drawFromMatrix(bone2Matrix, capsuleMesh, 0f, 0f, 0f, 0f, 0f, 0f, rad * 0.85f, rad * 0.78f, l2, skinR, skinG, skinB, 1f, el.glR * 0.14f, el.glG * 0.14f, el.glB * 0.14f)

                // DIP Distal fingertip (strictly anchored at tip of middle bone z = -l2!)
                Matrix.setIdentityM(childMatrix, 0)
                Matrix.translateM(childMatrix, 0, 0f, 0f, -l2)
                Matrix.rotateM(childMatrix, 0, c3, 1f, 0f, 0f)
                Matrix.multiplyMM(bone3Matrix, 0, bone2Matrix, 0, childMatrix, 0)

                drawFromMatrix(bone3Matrix, sphereMesh, 0f, 0f, 0f, 0f, 0f, 0f, rad * 0.40f, rad * 0.36f, rad * 0.40f, skinR, skinG, skinB, 1f, el.glR * 0.14f, el.glG * 0.14f, el.glB * 0.14f)
                drawFromMatrix(bone3Matrix, capsuleMesh, 0f, 0f, 0f, 0f, 0f, 0f, rad * 0.74f, rad * 0.66f, l3, skinR * 0.94f + el.glR * 0.10f, skinG * 0.94f + el.glG * 0.10f, skinB * 0.94f + el.glB * 0.10f, 1f, el.glR * 0.24f, el.glG * 0.24f, el.glB * 0.24f)
                // Crisp fingernail plate catching subtle rim highlight
                drawFromMatrix(bone3Matrix, sphereMesh, 0f, rad * 0.28f, -l3 * 0.72f, 0f, 0f, 0f, rad * 0.30f, rad * 0.08f, rad * 0.34f, 0.94f, 0.85f, 0.79f, 1f, el.glR * 0.18f, el.glG * 0.18f, el.glB * 0.18f)
            }

            // 4. Connected Opposable Thumb (2 chained phalanges pivoting directly from thenar pad!)
            val thCurl = curThumbCurl[hi]
            Matrix.setIdentityM(childMatrix, 0)
            Matrix.translateM(childMatrix, 0, thumbSign * 0.052f, -0.011f, -0.036f)
            Matrix.rotateM(childMatrix, 0, thumbSign * 42f, 0f, 1f, 0f)
            Matrix.rotateM(childMatrix, 0, thCurl * 0.55f, 1f, 0f, 0f)
            Matrix.rotateM(childMatrix, 0, thumbSign * -22f, 0f, 0f, 1f)
            Matrix.multiplyMM(bone1Matrix, 0, palmMatrix, 0, childMatrix, 0)

            drawFromMatrix(bone1Matrix, sphereMesh, 0f, 0f, 0f, 0f, 0f, 0f, 0.017f, 0.015f, 0.017f, skinR, skinG, skinB, 1f, el.glR * 0.05f, el.glG * 0.05f, el.glB * 0.05f)
            drawFromMatrix(bone1Matrix, capsuleMesh, 0f, 0f, 0f, 0f, 0f, 0f, 0.028f, 0.024f, 0.042f, skinR, skinG, skinB, 1f, el.glR * 0.08f, el.glG * 0.08f, el.glB * 0.08f)

            Matrix.setIdentityM(childMatrix, 0)
            Matrix.translateM(childMatrix, 0, 0f, 0f, -0.042f)
            Matrix.rotateM(childMatrix, 0, thCurl * 0.85f, 1f, 0f, 0f)
            Matrix.rotateM(childMatrix, 0, thumbSign * -14f, 0f, 1f, 0f)
            Matrix.multiplyMM(bone2Matrix, 0, bone1Matrix, 0, childMatrix, 0)

            drawFromMatrix(bone2Matrix, sphereMesh, 0f, 0f, 0f, 0f, 0f, 0f, 0.013f, 0.012f, 0.013f, skinR, skinG, skinB, 1f, el.glR * 0.12f, el.glG * 0.12f, el.glB * 0.12f)
            drawFromMatrix(bone2Matrix, capsuleMesh, 0f, 0f, 0f, 0f, 0f, 0f, 0.023f, 0.020f, 0.032f, skinR * 0.94f + el.glR * 0.10f, skinG * 0.94f + el.glG * 0.10f, skinB * 0.94f + el.glB * 0.10f, 1f, el.glR * 0.22f, el.glG * 0.22f, el.glB * 0.22f)
            drawFromMatrix(bone2Matrix, sphereMesh, 0f, 0.007f, -0.022f, 0f, 0f, 0f, 0.008f, 0.003f, 0.010f, 0.94f, 0.85f, 0.79f, 1f, el.glR * 0.18f, el.glG * 0.18f, el.glB * 0.18f)

            // 5. Sleek glowing Palm Focus Core / Iron Man Repulsor (tinted with HandGlowStyle!)
            val glowBoost = if (isFlying || sim.playerDeflecting || stance != BenderStance.IDLE) 1.15f else 0.65f
            drawFromMatrix(
                palmMatrix, sphereMesh, 0f, -0.022f, -0.056f, 0f, 0f, 0f,
                if (isFlying) 0.036f else 0.028f,
                if (isFlying) 0.015f else 0.013f,
                if (isFlying) 0.036f else 0.028f,
                1f, 0.96f, 0.90f, 1f,
                gR * glowBoost, gG * glowBoost, gB * glowBoost
            )

            // 6. Sculpted Elemental Palm Manifestation / Flight Thruster Plumes
            curToonStyle = el.shaderKind
            if (isFlying) {
                val pulse = 0.86f + sin(t * 42f + side) * 0.16f
                val jetMesh = if (el == ElementType.AIR) windVortexMesh else flameSculptMesh
                drawFromMatrix(
                    palmMatrix, jetMesh, 0f, -0.34f * pulse, -0.056f, 180f, t * 280f * side, 0f,
                    0.16f, 0.72f * pulse, 0.16f,
                    gR, gG, gB, 0.78f,
                    gR * 1.12f, gG * 1.12f, gB * 1.12f
                )
                drawFromMatrix(
                    palmMatrix, coneMesh, 0f, -0.20f * pulse, -0.056f, 180f, 0f, 0f,
                    0.068f, 0.36f * pulse, 0.068f,
                    1f, 0.98f, 0.90f, 0.90f,
                    gR * 1.25f, gG * 1.25f, gB * 1.25f
                )
                drawFromMatrix(
                    palmMatrix, ringMesh, 0f, -0.10f - ((t * 3.2f) % 0.36f), -0.056f,
                    0f, t * 240f * side, 0f,
                    0.13f + ((t * 1.2f) % 0.12f), 0.24f, 0.13f + ((t * 1.2f) % 0.12f),
                    gR, gG, gB, 0.85f,
                    gR * 0.9f, gG * 0.9f, gB * 0.9f
                )
            } else {
                // Hovering real sculpted elemental manifestation (Flame plume, Ice cluster, Floating basalt rock, or Wind helix!)
                val hoverY = 0.080f + sin(t * 4.2f + phase) * 0.008f
                when (el) {
                    ElementType.FIRE -> {
                        drawFromMatrix(
                            palmMatrix, flameSculptMesh, 0f, hoverY, -0.062f,
                            0f, t * 170f * side, 0f,
                            0.068f, 0.105f, 0.068f,
                            1f, 0.50f, 0.08f, 0.92f,
                            gR * glowBoost, gG * glowBoost, gB * glowBoost
                        )
                    }
                    ElementType.WATER -> {
                        drawFromMatrix(
                            palmMatrix, iceClusterMesh, 0f, hoverY, -0.062f,
                            12f, t * 120f * side, side * -10f,
                            0.072f, 0.095f, 0.072f,
                            0.46f, 0.92f, 1f, 0.90f,
                            gR * glowBoost * 0.8f, gG * glowBoost * 0.8f, gB * glowBoost * 0.8f
                        )
                    }
                    ElementType.EARTH -> {
                        drawFromMatrix(
                            palmMatrix, boulderSculptMesh, 0f, hoverY, -0.062f,
                            t * 75f, t * 110f * side, 0f,
                            0.058f, 0.058f, 0.058f,
                            0.42f, 0.36f, 0.28f, 1f,
                            gR * 0.45f, gG * 0.72f, gB * 0.40f
                        )
                    }
                    ElementType.AIR -> {
                        drawFromMatrix(
                            palmMatrix, windVortexMesh, 0f, hoverY, -0.062f,
                            14f, t * 320f * side, side * -12f,
                            0.074f, 0.098f, 0.074f,
                            0.82f, 0.98f, 1f, 0.82f,
                            gR * glowBoost * 0.75f, gG * glowBoost * 0.75f, gB * glowBoost * 0.75f
                        )
                    }
                }
                // Inner orbiting elemental sigil ring + crisp slender counter-rotating rune halo!
                drawFromMatrix(
                    palmMatrix, ringMesh, 0f, 0.068f, -0.062f,
                    18f, t * 145f * side, side * -12f,
                    0.092f, 0.20f, 0.092f,
                    gR, gG, gB, 0.90f,
                    gR * glowBoost, gG * glowBoost, gB * glowBoost
                )
                drawFromMatrix(
                    palmMatrix, ringMesh, 0f, 0.055f, -0.066f,
                    -36f, -t * 210f * side, side * 24f,
                    0.120f, 0.12f, 0.120f,
                    trimR, trimG, trimB, 0.65f,
                    gR * 0.55f, gG * 0.55f, gB * 0.55f
                )
            }
            curToonStyle = -1f
        }
        handStateReady = true

        // Translucent elemental deflect shield wall right in front of crossed palms
        if (sim.playerDeflecting) {
            curToonStyle = el.shaderKind
            drawMeshEuler(
                ringMesh,
                camPos[0] + fwdX * 1.05f, camPos[1] - 0.08f, camPos[2] + fwdZ * 1.05f,
                90f, yawDeg, t * 140f,
                0.72f, 0.42f, 0.72f,
                gR, gG, gB, 0.68f,
                gR * 0.85f, gG * 0.85f, gB * 0.85f
            )
            drawMeshEuler(
                ringMesh,
                camPos[0] + fwdX * 1.02f, camPos[1] - 0.08f, camPos[2] + fwdZ * 1.02f,
                90f, yawDeg, -t * 190f,
                0.48f, 0.36f, 0.48f,
                1f, 0.98f, 0.92f, 0.44f,
                gR, gG, gB
            )
            curToonStyle = -1f
        }

        // First-person golden Avatar State elemental crown aura framing hands!
        if (sim.playerAvatarActive) {
            for (side in handSides) {
                drawMeshEuler(
                    ringMesh,
                    camPos[0] + fwdX * 0.82f + rightX * (side * 0.42f),
                    camPos[1] - 0.14f,
                    camPos[2] + fwdZ * 0.82f + rightZ * (side * 0.42f),
                    32f, yawDeg + t * 220f * side, side * 18f,
                    0.26f, 0.28f, 0.26f,
                    1f, 0.90f, 0.35f, 0.72f,
                    1f, 0.82f, 0.20f
                )
            }
        }
    }

    /**
     * Distinct sculpted 3D elemental barrier walls grounded directly into terrain height:
     * - FIRE: Multi-layered curved roaring flame curtains + licking tongues over molten scorch base (zero stick seam!)
     * - EARTH: Interlocking craggy basalt monolith slabs + erupting talus boulders + recessed jade cracks
     * - WATER/ICE: Fused translucent crystalline glacier ridge + angled ice shards + frost apron & wave curls
     * - AIR: Nested billowing crescent gale curtains + razor wind crests over floor vortex
     */
    private fun drawBarriers() {
        for (i in 0 until DuelSimulation.MAX_BARRIERS) {
            val b = sim.barriers[i]
            if (!b.active) continue
            val yawDeg = Math.toDegrees(b.yaw.toDouble()).toFloat()
            val h = b.currentHeight
            val flash = b.hitFlash * 0.65f
            val tanX = -b.dirZ
            val tanZ = b.dirX

            curToonStyle = b.element.shaderKind
            when (b.element) {
                ElementType.FIRE -> if (!renderingShadowPass) drawFireWall(b, yawDeg, h, flash, tanX, tanZ)
                ElementType.EARTH -> drawEarthWall(b, yawDeg, h, flash, tanX, tanZ)
                ElementType.WATER -> drawWaterIceWall(b, yawDeg, h, flash, tanX, tanZ)
                ElementType.AIR -> if (!renderingShadowPass) drawAirVortexWall(b, yawDeg, h, flash, tanX, tanZ)
            }
            curToonStyle = -1f
        }
    }

    /** Crisp sumi-e ink outlines strictly on solid Earth rock cliffs & Ice glacier walls. */
    private fun drawBarrierOutlines() {
        for (i in 0 until DuelSimulation.MAX_BARRIERS) {
            val b = sim.barriers[i]
            if (!b.active) continue
            val yawDeg = Math.toDegrees(b.yaw.toDouble()).toFloat()
            val h = b.currentHeight
            val tanX = -b.dirZ
            val tanZ = b.dirX
            when (b.element) {
                ElementType.EARTH -> {
                    GLES30.glUniform1f(uOutlineWidth, 0.016f)
                    GLES30.glUniform3f(uOutlineColor, 0.028f, 0.022f, 0.032f)
                    drawEarthWall(b, yawDeg, h, 0f, tanX, tanZ)
                }
                ElementType.WATER -> {
                    GLES30.glUniform1f(uOutlineWidth, 0.012f)
                    GLES30.glUniform3f(uOutlineColor, 0.02f, 0.09f, 0.24f)
                    drawWaterIceWall(b, yawDeg, h, 0f, tanX, tanZ)
                }
                else -> Unit
            }
        }
        GLES30.glUniform1f(uOutlineWidth, 0.014f)
        GLES30.glUniform3f(uOutlineColor, 0.03f, 0.025f, 0.055f)
    }

    private fun drawFireWall(b: BarrierSlot, yawDeg: Float, h: Float, flash: Float, tanX: Float, tanZ: Float) {
        val t = sim.simTime
        val wallW = b.halfWidth * 2.18f
        val sway = sin(t * 7.8f + b.x * 1.3f) * 3.5f

        // 1. Flat ground-hugging scorched ember glow patch (zero rectangular stick bar!)
        if (!renderingShadowPass && !renderingOutlinePass) {
            GLES30.glDepthMask(false)
            curToonStyle = -1f
            drawMesh(
                cylMesh, b.x, b.y + 0.025f, b.z, yawDeg,
                b.halfWidth * 1.15f, 0.02f, b.halfDepth * 2.4f,
                0.08f, 0.02f, 0.02f, 0.70f,
                0.78f + flash, 0.16f, 0.02f
            )
        }

        // 2. Three dense overlapping curved volumetric flame curtains anchored deep inside the floor
        curToonStyle = ElementType.FIRE.shaderKind
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        if (!renderingShadowPass && !renderingOutlinePass) {
            GLES30.glDepthMask(false)
        }

        val rearH = h * (1.10f + sin(t * 6.5f) * 0.05f)
        drawMeshEuler(
            flameCurtainMesh,
            b.x - b.dirX * 0.22f, b.y - 0.18f + rearH * 0.5f, b.z - b.dirZ * 0.22f,
            -4f, yawDeg + 180f, -sway * 0.6f,
            wallW * 1.04f, rearH, 1.35f,
            0.78f, 0.10f + flash * 0.35f, 0.02f, 0.90f,
            0.18f + flash, 0.03f, 0f
        )

        val midH = h * (1.20f + sin(t * 8.4f + 1.1f) * 0.07f)
        drawMeshEuler(
            flameCurtainMesh,
            b.x, b.y - 0.18f + midH * 0.5f, b.z,
            2f, yawDeg, sway,
            wallW, midH, 1.55f,
            0.96f, 0.24f + flash * 0.45f, 0.03f, 0.94f,
            0.32f + flash, 0.09f, 0.01f
        )

        val frontH = h * (0.94f + sin(t * 10.6f + 2.3f) * 0.06f)
        drawMeshEuler(
            flameCurtainMesh,
            b.x + b.dirX * 0.20f, b.y - 0.16f + frontH * 0.5f, b.z + b.dirZ * 0.20f,
            6f, yawDeg + 180f, sway * 0.8f,
            wallW * 0.90f, frontH, 1.15f,
            1.0f, 0.54f + flash * 0.3f, 0.08f, 0.88f,
            0.42f + flash, 0.18f, 0.02f
        )

        // 3. Organic roaring upper flame tongues flaring outward along the crest (never spaced-out sticks!)
        val lickCount = 7
        for (k in 0 until lickCount) {
            val frac = (k.toFloat() / (lickCount - 1)) * 2f - 1f
            val lx = b.x + tanX * (frac * b.halfWidth * 0.86f)
            val lz = b.z + tanZ * (frac * b.halfWidth * 0.86f)
            val ly = ArenaGeometry.getArenaHeight(lx, lz)
            val wave = sin(t * (10.2f + k * 1.1f) + k * 1.7f)
            val crown = 0.68f + (1f - kotlin.math.abs(frac) * 0.68f) * 0.62f + wave * 0.12f
            val fH = h * crown
            val lean = wave * 12f + frac * 10f
            val offZ = (if (k % 2 == 0) 0.16f else -0.14f)
            drawMeshEuler(
                flameSculptMesh,
                lx + b.dirX * offZ, ly - 0.12f + fH * 0.48f, lz + b.dirZ * offZ,
                wave * 7f, yawDeg + k * 37f + t * 90f, lean,
                0.74f, fH * 1.06f, 0.62f,
                0.98f, 0.28f + flash * 0.4f, 0.03f, 0.88f,
                0.28f + flash, 0.08f, 0.01f
            )
        }
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    private fun drawEarthWall(b: BarrierSlot, yawDeg: Float, h: Float, flash: Float, tanX: Float, tanZ: Float) {
        // 7 heavily overlapping craggy basalt rock monoliths rooted deep into real ground height (ZERO base stick!)
        val heights = floatArrayOf(0.68f, 0.90f, 1.04f, 1.18f, 1.06f, 0.86f, 0.64f)
        val widths = floatArrayOf(0.88f, 1.04f, 1.12f, 1.24f, 1.10f, 1.02f, 0.86f)
        val depths = floatArrayOf(0.92f, 1.08f, 1.18f, 1.28f, 1.14f, 1.04f, 0.90f)
        val pitchTilts = floatArrayOf(8f, -5f, 6f, -3f, 7f, -6f, 9f)
        val rollTilts = floatArrayOf(-16f, -8f, -3f, 2f, 6f, 11f, 18f)
        val zOffsets = floatArrayOf(-0.14f, 0.10f, -0.06f, 0.05f, -0.10f, 0.08f, -0.12f)

        for (k in 0 until 7) {
            val frac = (k.toFloat() / 6f) * 2f - 1f
            val rx = b.x + tanX * (frac * b.halfWidth * 0.88f)
            val rz = b.z + tanZ * (frac * b.halfWidth * 0.88f)
            val gy = ArenaGeometry.getArenaHeight(rx, rz)
            val slabH = h * heights[k]
            drawMeshEuler(
                rockSlabMesh,
                rx + b.dirX * zOffsets[k], gy - 0.18f + slabH * 0.50f, rz + b.dirZ * zOffsets[k],
                pitchTilts[k], yawDeg + k * 21f, rollTilts[k],
                widths[k], slabH, depths[k],
                0.38f + flash, 0.31f + flash, 0.24f + flash, 1f,
                0.04f + flash, 0.12f + flash, 0.04f
            )
        }

        // 8 erupting angled talus rubble boulders framing front & back base so it looks blasted up from the stone floor!
        for (k in 0 until 8) {
            val side = if (k % 2 == 0) 1f else -1f
            val frac = ((k / 2).toFloat() / 3f) * 2f - 1f
            val bx = b.x + tanX * (frac * b.halfWidth * 0.78f) + b.dirX * side * (0.48f + (k % 3) * 0.08f)
            val bz = b.z + tanZ * (frac * b.halfWidth * 0.78f) + b.dirZ * side * (0.48f + (k % 3) * 0.08f)
            val gy = ArenaGeometry.getArenaHeight(bx, bz)
            val rH = h * (0.24f + (k % 3) * 0.06f)
            drawMeshEuler(
                boulderSculptMesh,
                bx, gy - 0.06f + rH * 0.44f, bz,
                side * (22f + (k % 3) * 6f), yawDeg + k * 47f, frac * 18f,
                0.76f + (k % 2) * 0.18f, rH * 1.15f, 0.72f,
                0.30f + flash, 0.25f + flash, 0.20f + flash, 1f,
                0.03f, 0.09f, 0.03f
            )
        }
    }

    private fun drawWaterIceWall(b: BarrierSlot, yawDeg: Float, h: Float, flash: Float, tanX: Float, tanZ: Float) {
        val t = sim.simTime
        // 1. Soft floor-hugging frost bloom apron (zero rectangular blue stick!)
        if (!renderingShadowPass && !renderingOutlinePass) {
            GLES30.glDepthMask(false)
            curToonStyle = -1f
            drawMesh(
                cylMesh, b.x, b.y + 0.025f, b.z, yawDeg,
                b.halfWidth * 1.18f, 0.018f, b.halfDepth * 2.5f,
                0.42f, 0.84f, 1.0f, 0.44f,
                0.18f + flash, 0.56f, 0.82f
            )
            GLES30.glDepthMask(true)
        }

        // 2. Dense fused crystalline glacier ridge (9 overlapping sharp faceted ice wall shards rooted in ground!)
        curToonStyle = ElementType.WATER.shaderKind
        val heights = floatArrayOf(0.60f, 0.84f, 0.96f, 1.12f, 1.24f, 1.08f, 0.94f, 0.78f, 0.56f)
        val widths = floatArrayOf(0.68f, 0.82f, 0.92f, 0.98f, 1.08f, 0.96f, 0.88f, 0.78f, 0.64f)
        val tilts = floatArrayOf(-24f, -15f, -8f, -3f, 2f, 7f, 13f, 19f, 26f)
        val zOff = floatArrayOf(-0.12f, 0.08f, -0.04f, 0.06f, 0f, -0.06f, 0.07f, -0.05f, -0.14f)

        for (k in 0 until 9) {
            val frac = (k.toFloat() / 8f) * 2f - 1f
            val ix = b.x + tanX * (frac * b.halfWidth * 0.90f)
            val iz = b.z + tanZ * (frac * b.halfWidth * 0.90f)
            val gy = ArenaGeometry.getArenaHeight(ix, iz)
            val shimmer = sin(t * 3.4f + k * 0.9f) * 0.025f
            val shardH = h * (heights[k] + shimmer)
            drawMeshEuler(
                iceShardMesh,
                ix + b.dirX * zOff[k], gy - 0.16f + shardH * 0.50f, iz + b.dirZ * zOff[k],
                10f + (k % 2) * 4f, yawDeg + k * 14f, tilts[k],
                widths[k], shardH, 0.92f,
                0.20f + flash, 0.72f + flash * 0.2f, 1.0f, 0.97f,
                0.08f + flash, 0.34f, 0.56f
            )
        }

        // 3. Jutting angled translucent base ice spurs & surging Hokusai wave-crest fins (ZERO floating donuts!)
        if (!renderingOutlinePass) {
            for (k in 0 until 6) {
                val side = if (k % 2 == 0) 1f else -1f
                val frac = ((k / 2).toFloat() / 2f) * 2f - 1f
                val sx = b.x + tanX * (frac * b.halfWidth * 0.66f) + b.dirX * side * 0.42f
                val sz = b.z + tanZ * (frac * b.halfWidth * 0.66f) + b.dirZ * side * 0.42f
                val gy = ArenaGeometry.getArenaHeight(sx, sz)
                val spurH = h * (0.42f + (k % 2) * 0.10f)
                drawMeshEuler(
                    iceClusterMesh,
                    sx, gy - 0.06f + spurH * 0.46f, sz,
                    side * 28f, yawDeg + side * 20f + frac * 18f, frac * 22f,
                    0.78f, spurH * 1.12f, 0.76f,
                    0.44f + flash, 0.88f, 1.0f, 0.94f,
                    0.18f + flash, 0.48f, 0.72f
                )
            }
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            GLES30.glDepthMask(false)
            // Twin crashing frost-spray fins sweeping over the ridge crest
            for (side in handSides) {
                drawMeshEuler(
                    waveArcMesh,
                    b.x + tanX * (side * 0.55f), b.y + h * 0.62f, b.z + tanZ * (side * 0.55f),
                    24f, yawDeg + side * 12f, side * -14f,
                    b.halfWidth * 1.15f, h * 0.56f, 0.82f,
                    0.72f + flash, 0.95f, 1.0f, 0.72f,
                    0.26f + flash, 0.58f, 0.78f
                )
            }
            GLES30.glDepthMask(true)
            GLES30.glEnable(GLES30.GL_CULL_FACE)
        }
    }

    private fun drawAirVortexWall(b: BarrierSlot, yawDeg: Float, h: Float, flash: Float, tanX: Float, tanZ: Float) {
        val t = sim.simTime
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(false)

        // 1. Swirling ground-hugging floor gale vortex (no stick base!)
        curToonStyle = -1f
        drawMesh(
            cylMesh, b.x, b.y + 0.025f, b.z, yawDeg + t * 140f,
            b.halfWidth * 1.15f, 0.016f, b.halfDepth * 2.4f,
            0.70f, 0.95f, 0.96f, 0.32f,
            0.22f + flash, 0.58f, 0.64f
        )

        // 2. Three nested billowing curved gale-shear curtains sweeping across the barrier!
        curToonStyle = ElementType.AIR.shaderKind
        val wallW = b.halfWidth * 1.48f
        for (k in 0 until 3) {
            val phase = (t * (1.25f + k * 0.25f) + k * 2.1f)
            val swayY = sin(phase) * 0.08f
            val yawOff = sin(phase * 0.7f) * 14f + (if (k == 1) 180f else 0f)
            val cH = h * (0.94f + k * 0.14f)
            drawMeshEuler(
                windRibbonMesh,
                b.x + b.dirX * ((k - 1) * 0.24f), b.y - 0.06f + cH * 0.50f + swayY, b.z + b.dirZ * ((k - 1) * 0.24f),
                sin(phase * 0.9f) * 6f, yawDeg + yawOff, cos(phase) * 8f,
                wallW * (0.96f + k * 0.08f), cH, 1.35f + k * 0.22f,
                0.76f + flash, 0.96f, 0.98f, 0.68f - k * 0.08f,
                0.22f + flash, 0.48f, 0.54f
            )
        }

        // 3. Flanking sculpted helical wind vortices + sweeping crescent blade gusts!
        for (side in handSides) {
            val vx = b.x + tanX * (side * b.halfWidth * 0.86f)
            val vz = b.z + tanZ * (side * b.halfWidth * 0.86f)
            drawMeshEuler(
                windVortexMesh,
                vx, b.y + h * 0.50f, vz,
                0f, t * 380f * side, side * 6f,
                0.95f, h * 1.05f, 0.95f,
                0.78f + flash, 0.97f, 1.0f, 0.74f,
                0.24f + flash, 0.56f, 0.62f
            )
        }
        for (k in 0 until 4) {
            val frac = (k.toFloat() / 3f) * 2f - 1f
            val phase = ((k * 0.25f + t * 0.9f) % 1f)
            val gx = b.x + tanX * (frac * b.halfWidth * 0.70f)
            val gz = b.z + tanZ * (frac * b.halfWidth * 0.70f)
            drawMeshEuler(
                waveArcMesh,
                gx, b.y + 0.35f + phase * h * 0.76f, gz,
                56f, yawDeg + sin(t * 7f + k) * 24f, frac * 28f,
                1.45f, 0.95f, 0.85f,
                0.86f + flash, 0.98f, 1.0f, (1f - phase * 0.55f) * 0.72f,
                0.24f + flash, 0.54f, 0.60f
            )
        }

        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    private fun drawShockwaves() {
        for (i in 0 until DuelSimulation.MAX_SHOCKWAVES) {
            val w = sim.shockwaves[i]
            if (!w.active) continue
            val fade = 1f - (w.life / w.duration).coerceIn(0f, 1f)
            val el = w.element
            curToonStyle = el.shaderKind
            val r = if (w.isClash) 1.0f else el.glGlowR
            val g = if (w.isClash) 0.88f else el.glGlowG
            val b = if (w.isClash) 0.45f else el.glGlowB
            drawMesh(
                ringMesh, w.x, w.y, w.z, sim.simTime * 120f,
                w.radius, 0.65f + fade * 1.6f, w.radius,
                r, g, b, fade,
                r * fade * 0.95f, g * fade * 0.95f, b * fade * 0.95f
            )
            // Secondary expanding vertical/inner halo ring for high-impact clashes & combos
            if (w.isClash) {
                drawMeshEuler(
                    ringMesh, w.x, w.y, w.z, 90f, sim.simTime * -180f, 0f,
                    w.radius * 0.78f, 0.55f + fade, w.radius * 0.78f,
                    1f, 0.96f, 0.78f, fade * 0.85f,
                    r * fade, g * fade, b * fade
                )
            }
        }
        curToonStyle = -1f
    }

    private fun drawProjectiles() {
        for (i in 0 until DuelSimulation.MAX_PROJECTILES) {
            val p = sim.projectiles[i]
            if (!p.active) continue
            val el = p.element
            val cr = if (p.reflected) 1f else el.glGlowR
            val cg = if (p.reflected) 0.95f else el.glGlowG
            val cb = if (p.reflected) 0.45f else el.glGlowB
            val headingDeg = Math.toDegrees(atan2(-p.vx.toDouble(), -p.vz.toDouble())).toFloat()

            // Subtle grounded contact shadow beneath projectile for crisp 3D depth reading
            curToonStyle = -1f
            val gY = ArenaGeometry.getArenaHeight(p.x, p.z) + 0.03f
            drawMesh(cylMesh, p.x, gY, p.z, 0f, p.radius * 1.05f, 0.02f, p.radius * 1.05f, 0.02f, 0.02f, 0.04f, 0.34f, 0f, 0f, 0f)

            // Crisp anime cel-shading for every elemental projectile!
            curToonStyle = el.shaderKind
            if (p.isArc) {
                // Wide dramatic sweeping anime elemental wave arc blade!
                drawMeshEuler(waveArcMesh, p.x, p.y, p.z, if (el == ElementType.AIR) 82f else 0f, headingDeg, 0f, p.radius * 2.55f, p.radius * 1.85f, p.radius * 1.25f, el.glR, el.glG, el.glB, 0.88f, cr * 0.95f, cg * 0.95f, cb * 0.95f)
                drawMeshEuler(ringMesh, p.x, p.y, p.z, 0f, headingDeg + sim.simTime * 280f, 0f, p.radius * 1.72f, 0.52f, p.radius * 1.72f, cr, cg, cb, 0.72f, cr * 0.9f, cg * 0.9f, cb * 0.9f)
            } else {
                when (el) {
                    ElementType.FIRE -> {
                        // Sculpted twisting living Fireball plume + blazing incandescent core!
                        drawMeshEuler(flameSculptMesh, p.x, p.y, p.z, 90f, headingDeg, sim.simTime * 340f, p.radius * 1.48f, p.radius * 3.1f, p.radius * 1.48f, 1f, 0.36f, 0.05f, 0.92f, 1f, 0.48f, 0.06f)
                        drawMesh(sphereMesh, p.x, p.y, p.z, headingDeg, p.radius * 0.88f, p.radius * 0.88f, p.radius * 0.88f, 1f, 0.94f, 0.56f, 1f, 1f, 0.68f, 0.18f)
                    }
                    ElementType.EARTH -> {
                        // Sculpted angular tectonic volcanic basalt Boulder Shot + glowing jade spin ring!
                        drawMeshEuler(boulderSculptMesh, p.x, p.y, p.z, sim.simTime * 340f, sim.simTime * 270f, 0f, p.radius * 1.38f, p.radius * 1.38f, p.radius * 1.38f, 0.42f, 0.36f, 0.28f, 1f, 0.24f, 0.65f, 0.20f)
                        drawMeshEuler(ringMesh, p.x, p.y, p.z, 65f, headingDeg - sim.simTime * 210f, 0f, p.radius * 1.52f, 0.42f, p.radius * 1.52f, 0.38f, 0.96f, 0.52f, 0.76f, 0.28f, 0.85f, 0.35f)
                    }
                    ElementType.WATER -> {
                        // Sculpted multi-prong Glacier Ice Crystal Spear + curling Hokusai frost wave!
                        drawMeshEuler(iceClusterMesh, p.x, p.y, p.z, -90f, headingDeg, sim.simTime * 210f, p.radius * 1.18f, p.radius * 3.1f, p.radius * 1.18f, 0.48f, 0.94f, 1f, 0.94f, 0.32f, 0.88f, 1f)
                        drawMeshEuler(waveArcMesh, p.x, p.y, p.z, 18f, headingDeg + sim.simTime * 240f, 0f, p.radius * 1.48f, p.radius * 0.98f, p.radius * 1.08f, 0.22f, 0.86f, 1f, 0.78f, 0.32f, 0.82f, 1f)
                    }
                    ElementType.AIR -> {
                        // Sculpted triple-helix Wind Vortex Lance + twin razor gale rings!
                        drawMeshEuler(windVortexMesh, p.x, p.y, p.z, -90f, headingDeg, sim.simTime * 520f, p.radius * 1.48f, p.radius * 2.95f, p.radius * 1.48f, cr, cg, cb, 0.86f, cr * 0.92f, cg * 0.95f, cb * 0.98f)
                        drawMeshEuler(ringMesh, p.x, p.y, p.z, 18f, headingDeg + sim.simTime * 420f, 0f, p.radius * 1.72f, 0.68f, p.radius * 1.72f, cr, cg, cb, 0.84f, cr * 0.95f, cg * 0.95f, cb * 0.95f)
                    }
                }
            }

            if (p.reflected) {
                drawMesh(ringMesh, p.x, p.y, p.z, sim.simTime * 380f, p.radius * 1.98f, 0.82f, p.radius * 1.98f, 1f, 0.92f, 0.42f, 0.92f, 1f, 0.88f, 0.28f)
            }
        }
        curToonStyle = -1f
    }

    /** Packs up to 6 brightest active elemental walls & projectiles as live dynamic point lights in LIT_FRAG. */
    private fun uploadDynamicProjectileLights() {
        var count = 0
        val t = sim.simTime
        // Reserve up to 2 lights for active elemental barrier walls so Fire/Ice/Earth walls illuminate floor & fighters!
        for (i in 0 until DuelSimulation.MAX_BARRIERS) {
            if (count >= 2) break
            val b = sim.barriers[i]
            if (!b.active) continue
            val pIdx = count * 3
            projLightPosBuf[pIdx] = b.x
            projLightPosBuf[pIdx + 1] = b.y + b.currentHeight * 0.48f
            projLightPosBuf[pIdx + 2] = b.z
            val flicker = when (b.element) {
                ElementType.FIRE -> 0.90f + sin(t * 21f + i * 2.1f) * 0.20f
                ElementType.WATER -> 0.94f + sin(t * 7f + i * 1.3f) * 0.08f
                ElementType.EARTH -> 0.92f + sin(t * 6f + i * 1.7f) * 0.10f
                ElementType.AIR -> 0.90f + sin(t * 16f + i * 2.5f) * 0.14f
            }
            val wallBoost = when (b.element) {
                ElementType.FIRE -> 3.6f
                ElementType.WATER -> 2.4f
                ElementType.EARTH -> 1.5f
                ElementType.AIR -> 1.9f
            } * flicker
            projLightColBuf[pIdx] = b.element.glGlowR
            projLightColBuf[pIdx + 1] = b.element.glGlowG
            projLightColBuf[pIdx + 2] = b.element.glGlowB
            projLightIntBuf[count] = wallBoost
            count++
        }
        for (i in 0 until DuelSimulation.MAX_PROJECTILES) {
            if (count >= 6) break
            val p = sim.projectiles[i]
            if (!p.active) continue
            val pIdx = count * 3
            projLightPosBuf[pIdx] = p.x
            projLightPosBuf[pIdx + 1] = p.y
            projLightPosBuf[pIdx + 2] = p.z

            val flicker = when (p.element) {
                ElementType.FIRE -> 0.88f + sin(t * 28f + i * 2.3f) * 0.22f
                ElementType.WATER -> 0.92f + sin(t * 14f + i * 1.7f) * 0.14f
                ElementType.EARTH -> 0.95f + sin(t * 9f + i * 1.1f) * 0.12f
                ElementType.AIR -> 0.90f + sin(t * 24f + i * 3.1f) * 0.16f
            }
            val boost = (if (p.isArc) 3.4f else 2.2f) * (if (p.reflected) 1.35f else 1f) * flicker
            projLightColBuf[pIdx] = if (p.reflected) 1f else p.element.glGlowR
            projLightColBuf[pIdx + 1] = if (p.reflected) 0.92f else p.element.glGlowG
            projLightColBuf[pIdx + 2] = if (p.reflected) 0.36f else p.element.glGlowB
            projLightIntBuf[count] = boost
            count++
        }
        GLES30.glUniform1i(uLitProjLightCount, count)
        if (count > 0) {
            GLES30.glUniform3fv(uLitProjLightPos, count, projLightPosBuf, 0)
            GLES30.glUniform3fv(uLitProjLightColor, count, projLightColBuf, 0)
            GLES30.glUniform1fv(uLitProjLightIntensity, count, projLightIntBuf, 0)
        }
    }

    /** Projects active 3D shockwaves into screen UV space for refractive distortion ripples & chromatic dispersion. */
    private fun uploadShockwaveUniforms() {
        var count = 0
        for (i in 0 until DuelSimulation.MAX_SHOCKWAVES) {
            if (count >= 6) break
            val w = sim.shockwaves[i]
            if (!w.active) continue
            tmpWorldVec[0] = w.x
            tmpWorldVec[1] = w.y
            tmpWorldVec[2] = w.z
            tmpWorldVec[3] = 1f
            Matrix.multiplyMV(tmpClipVec, 0, vpMatrix, 0, tmpWorldVec, 0)
            val cw = tmpClipVec[3]
            if (cw <= 0.25f) continue

            val uvX = (tmpClipVec[0] / cw) * 0.5f + 0.5f
            val uvY = (tmpClipVec[1] / cw) * 0.5f + 0.5f
            if (uvX < -0.6f || uvX > 1.6f || uvY < -0.6f || uvY > 1.6f) continue

            val progress = (w.life / w.duration).coerceIn(0f, 1f)
            val fade = (1f - progress) * (1f - progress)
            val uvRadius = ((w.radius * 0.72f) / cw).coerceIn(0.02f, 0.95f)
            val strength = (if (w.isClash) 0.044f else 0.026f) * fade
            val thick = if (w.isClash) 0.115f else 0.075f

            val idx = count * 4
            shockWaveBuf[idx] = uvX
            shockWaveBuf[idx + 1] = uvY
            shockWaveBuf[idx + 2] = uvRadius
            shockWaveBuf[idx + 3] = strength

            shockColBuf[idx] = if (w.isClash) 1.0f else w.element.glGlowR
            shockColBuf[idx + 1] = if (w.isClash) 0.90f else w.element.glGlowG
            shockColBuf[idx + 2] = if (w.isClash) 0.48f else w.element.glGlowB
            shockColBuf[idx + 3] = thick
            count++
        }
        GLES30.glUniform1i(uCompShockCount, count)
        GLES30.glUniform1f(uCompShockAspect, viewAspect)
        if (count > 0) {
            GLES30.glUniform4fv(uCompShockWaves, count, shockWaveBuf, 0)
            GLES30.glUniform4fv(uCompShockColors, count, shockColBuf, 0)
        }
    }

    /** Batched single-draw-call camera-facing anime elemental ribbon trails behind every flying projectile. */
    private fun drawProjectileTrails() {
        var vertCount = 0
        var offset = 0
        for (i in 0 until DuelSimulation.MAX_PROJECTILES) {
            val p = sim.projectiles[i]
            if (!p.active || p.trailCount < 2) continue
            val nPts = p.trailCount
            val oldest = (p.trailHead - nPts + DuelSimulation.TRAIL_LEN) % DuelSimulation.TRAIL_LEN
            val baseHalfW = if (p.isArc) p.radius * 1.05f else p.radius * 0.62f
            val r = if (p.reflected) 1f else p.element.glGlowR
            val g = if (p.reflected) 0.94f else p.element.glGlowG
            val b = if (p.reflected) 0.42f else p.element.glGlowB
            val kind = p.element.shaderKind

            for (s in 0 until nPts - 1) {
                if (vertCount + 6 > maxTrailVerts) break
                val i0 = (oldest + s) % DuelSimulation.TRAIL_LEN
                val i1 = (oldest + s + 1) % DuelSimulation.TRAIL_LEN
                val x0 = p.trailX[i0]; val y0 = p.trailY[i0]; val z0 = p.trailZ[i0]
                val x1 = p.trailX[i1]; val y1 = p.trailY[i1]; val z1 = p.trailZ[i1]

                // Segment tangent
                val tx = x1 - x0; val ty = y1 - y0; val tz = z1 - z0
                // Vector toward camera
                val vx = camPos[0] - x0; val vy = camPos[1] - y0; val vz = camPos[2] - z0
                // Cross(tangent, toCam) = billboard ribbon side axis
                var sx = ty * vz - tz * vy
                var sy = tz * vx - tx * vz
                var sz = tx * vy - ty * vx
                val slen = kotlin.math.sqrt(sx * sx + sy * sy + sz * sz)
                if (slen < 0.0001f) continue
                val inv = 1f / slen
                sx *= inv; sy *= inv; sz *= inv

                val u0 = s.toFloat() / (nPts - 1).toFloat()
                val u1 = (s + 1).toFloat() / (nPts - 1).toFloat()
                val w0 = baseHalfW * (0.18f + u0 * 0.82f)
                val w1 = baseHalfW * (0.18f + u1 * 0.82f)
                val a0 = u0 * 0.92f
                val a1 = u1 * 0.92f

                // Triangle 1: (0,bottom), (0,top), (1,bottom)
                offset = putTrailVert(offset, x0 - sx * w0, y0 - sy * w0, z0 - sz * w0, u0, 0f, r, g, b, a0, kind)
                offset = putTrailVert(offset, x0 + sx * w0, y0 + sy * w0, z0 + sz * w0, u0, 1f, r, g, b, a0, kind)
                offset = putTrailVert(offset, x1 - sx * w1, y1 - sy * w1, z1 - sz * w1, u1, 0f, r, g, b, a1, kind)
                // Triangle 2: (1,bottom), (0,top), (1,top)
                offset = putTrailVert(offset, x1 - sx * w1, y1 - sy * w1, z1 - sz * w1, u1, 0f, r, g, b, a1, kind)
                offset = putTrailVert(offset, x0 + sx * w0, y0 + sy * w0, z0 + sz * w0, u0, 1f, r, g, b, a0, kind)
                offset = putTrailVert(offset, x1 + sx * w1, y1 + sy * w1, z1 + sz * w1, u1, 1f, r, g, b, a1, kind)
                vertCount += 6
            }
        }
        if (vertCount == 0) return

        trailBuffer.position(0)
        trailBuffer.put(trailData, 0, vertCount * trailStrideFloats)
        trailBuffer.position(0)

        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        // Alpha-blend inked ukiyo-e ribbons so dark sumi-e outlines & Prussian wave lines stay razor-sharp!
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)

        GLES30.glUseProgram(trailProgram)
        GLES30.glUniformMatrix4fv(uTrailVp, 1, false, vpMatrix, 0)
        GLES30.glUniform1f(uTrailTime, sim.simTime)

        GLES30.glBindVertexArray(trailVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, trailVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, vertCount * trailStrideFloats * 4, trailBuffer)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertCount)
        GLES30.glBindVertexArray(0)

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    private fun putTrailVert(
        off: Int,
        x: Float, y: Float, z: Float,
        u: Float, v: Float,
        r: Float, g: Float, b: Float, a: Float,
        kind: Float,
    ): Int {
        var o = off
        trailData[o++] = x
        trailData[o++] = y
        trailData[o++] = z
        trailData[o++] = u
        trailData[o++] = v
        trailData[o++] = r
        trailData[o++] = g
        trailData[o++] = b
        trailData[o++] = a
        trailData[o++] = kind
        return o
    }

    private fun drawParticles() {
        var count = 0
        var offset = 0
        for (i in 0 until DuelSimulation.MAX_PARTICLES) {
            val p = sim.particles[i]
            if (!p.active) continue
            particleData[offset++] = p.x
            particleData[offset++] = p.y
            particleData[offset++] = p.z
            particleData[offset++] = p.size
            particleData[offset++] = p.r
            particleData[offset++] = p.g
            particleData[offset++] = p.b
            particleData[offset++] = p.alpha
            particleData[offset++] = p.kind
            count++
        }
        if (count == 0) return

        particleBuffer.position(0)
        particleBuffer.put(particleData, 0, count * particleStrideFloats)
        particleBuffer.position(0)

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glDepthMask(false)

        GLES30.glUseProgram(particleProgram)
        GLES30.glUniformMatrix4fv(uPartVp, 1, false, vpMatrix, 0)
        GLES30.glUniform1f(uPartScale, viewHeight * 0.62f)
        GLES30.glUniform1f(uPartTime, sim.simTime)

        GLES30.glBindVertexArray(particleVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, count * particleStrideFloats * 4, particleBuffer)
        GLES30.glDrawArrays(GLES30.GL_POINTS, 0, count)
        GLES30.glBindVertexArray(0)

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawFromMatrix(
        parent: FloatArray,
        mesh: MeshHandle,
        lx: Float, ly: Float, lz: Float,
        rx: Float, ry: Float, rz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float,
        er: Float, eg: Float, eb: Float,
    ) {
        if (a < 0.99f && !renderingShadowPass && !renderingOutlinePass) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        }
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, lx, ly, lz)
        if (ry != 0f) Matrix.rotateM(childMatrix, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(childMatrix, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(childMatrix, 0, rz, 0f, 0f, 1f)
        Matrix.scaleM(childMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(modelMatrix, 0, parent, 0, childMatrix, 0)

        if (renderingShadowPass) {
            if (a < 0.90f) return
            Matrix.multiplyMM(mvpMatrix, 0, lightSpaceMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uShadowLightMvp, 1, false, mvpMatrix, 0)
            mesh.bindAndDraw()
            return
        }
        if (renderingOutlinePass) {
            if (a < 0.96f) return
            GLES30.glUniformMatrix4fv(uOutlineModel, 1, false, modelMatrix, 0)
            mesh.bindAndDraw()
            return
        }

        val isGold = (r > 0.80f && g > 0.60f && b < 0.36f && er > 0.15f)
        val matM = if (isGold) 0.90f else curMetallic
        val matR = if (isGold) 0.22f else 0.48f
        val surfMode = if (isGold) 2f else curSurfaceMode

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uLitMvp, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uLitModel, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(uLitColor, r, g, b, a)
        GLES30.glUniform3f(uLitEmissive, er, eg, eb)
        GLES30.glUniform2f(uLitMaterial, matM, matR)
        GLES30.glUniform1f(uLitToonStyle, curToonStyle)
        GLES30.glUniform1f(uLitSurfaceMode, surfMode)
        mesh.bindAndDraw()
        if (a < 0.99f) {
            GLES30.glDisable(GLES30.GL_BLEND)
        }
    }

    private fun drawLocalMesh(
        mesh: MeshHandle,
        lx: Float, ly: Float, lz: Float,
        rx: Float, ry: Float, rz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float,
        er: Float, eg: Float, eb: Float,
    ) {
        if (a < 0.99f && !renderingShadowPass && !renderingOutlinePass) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        }
        Matrix.setIdentityM(childMatrix, 0)
        Matrix.translateM(childMatrix, 0, lx, ly, lz)
        if (ry != 0f) Matrix.rotateM(childMatrix, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(childMatrix, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(childMatrix, 0, rz, 0f, 0f, 1f)
        Matrix.scaleM(childMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(modelMatrix, 0, handRootMatrix, 0, childMatrix, 0)

        if (renderingShadowPass) {
            if (a < 0.90f) return
            Matrix.multiplyMM(mvpMatrix, 0, lightSpaceMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uShadowLightMvp, 1, false, mvpMatrix, 0)
            mesh.bindAndDraw()
            return
        }
        if (renderingOutlinePass) {
            if (a < 0.96f) return
            GLES30.glUniformMatrix4fv(uOutlineModel, 1, false, modelMatrix, 0)
            mesh.bindAndDraw()
            return
        }

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uLitMvp, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uLitModel, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(uLitColor, r, g, b, a)
        GLES30.glUniform3f(uLitEmissive, er, eg, eb)
        GLES30.glUniform2f(uLitMaterial, curMetallic, curRoughness)
        GLES30.glUniform1f(uLitToonStyle, curToonStyle)
        GLES30.glUniform1f(uLitSurfaceMode, curSurfaceMode)
        mesh.bindAndDraw()
        if (a < 0.99f) {
            GLES30.glDisable(GLES30.GL_BLEND)
        }
    }

    private fun drawMesh(
        mesh: MeshHandle,
        x: Float, y: Float, z: Float, yawDeg: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float,
        er: Float, eg: Float, eb: Float,
    ) {
        drawMeshEuler(mesh, x, y, z, 0f, yawDeg, 0f, sx, sy, sz, r, g, b, a, er, eg, eb)
    }

    private fun drawMeshEuler(
        mesh: MeshHandle,
        x: Float, y: Float, z: Float,
        rx: Float, ry: Float, rz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float,
        er: Float, eg: Float, eb: Float,
    ) {
        if ((renderingShadowPass && a < 0.90f) || (renderingOutlinePass && a < 0.96f)) return
        if (a < 0.99f && !renderingShadowPass && !renderingOutlinePass) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        }
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (ry != 0f) Matrix.rotateM(modelMatrix, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(modelMatrix, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(modelMatrix, 0, rz, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)

        if (renderingShadowPass) {
            Matrix.multiplyMM(mvpMatrix, 0, lightSpaceMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uShadowLightMvp, 1, false, mvpMatrix, 0)
            mesh.bindAndDraw()
            return
        }
        if (renderingOutlinePass) {
            GLES30.glUniformMatrix4fv(uOutlineModel, 1, false, modelMatrix, 0)
            mesh.bindAndDraw()
            return
        }

        // Auto-infer crisp PBR metallic/roughness & procedural surface cues from gold/ice tones
        val isGold = (r > 0.80f && g > 0.60f && b < 0.36f && er > 0.15f)
        val isIce = (b > 0.85f && g > 0.72f && a < 0.95f)
        val matM = if (isGold) 0.92f else if (isIce) 0.18f else curMetallic
        val matR = if (isGold) 0.22f else if (isIce) 0.14f else curRoughness
        val surfMode = if (isGold) 2f else curSurfaceMode

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uLitMvp, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uLitModel, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(uLitColor, r, g, b, a)
        GLES30.glUniform3f(uLitEmissive, er, eg, eb)
        GLES30.glUniform2f(uLitMaterial, matM, matR)
        GLES30.glUniform1f(uLitToonStyle, curToonStyle)
        GLES30.glUniform1f(uLitSurfaceMode, surfMode)
        mesh.bindAndDraw()
        if (a < 0.99f) {
            GLES30.glDisable(GLES30.GL_BLEND)
        }
    }

    private fun initShadowFbo() {
        val fbos = IntArray(1)
        val texs = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        shadowFbo = fbos[0]
        shadowDepthTex = texs[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24,
            shadowSize, shadowSize, 0,
            GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowDepthTex, 0)
        GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
        GLES30.glReadBuffer(GLES30.GL_NONE)
        shadowsReady = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun initPostFbos(width: Int, height: Int) {
        if (sceneFbo != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(sceneFbo), 0)
            GLES30.glDeleteTextures(1, intArrayOf(sceneColorTex), 0)
            GLES30.glDeleteRenderbuffers(1, intArrayOf(sceneDepthRb), 0)
            GLES30.glDeleteFramebuffers(2, bloomFbo, 0)
            GLES30.glDeleteTextures(2, bloomTex, 0)
        }

        val internalFmt = if (useHdrColor) GLES30.GL_RGBA16F else GLES30.GL_RGBA8
        val pixType = if (useHdrColor) GLES30.GL_HALF_FLOAT else GLES30.GL_UNSIGNED_BYTE

        // Scene FBO
        val fbos = IntArray(1)
        val texs = IntArray(1)
        val rbs = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        GLES30.glGenRenderbuffers(1, rbs, 0)
        sceneFbo = fbos[0]
        sceneColorTex = texs[0]
        sceneDepthRb = rbs[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneColorTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, internalFmt, width, height, 0, GLES30.GL_RGBA, pixType, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, sceneDepthRb)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT24, width, height)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, sceneColorTex, 0)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, sceneDepthRb)
        var ok = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE

        // Fallback safely to RGBA8 if device lied about half-float color buffer support
        if (!ok && useHdrColor) {
            useHdrColor = false
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneColorTex)
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, width, height, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
            ok = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE
        }

        // Half-Res Ping-Pong Bloom FBOs
        bloomW = (width / 2).coerceAtLeast(1)
        bloomH = (height / 2).coerceAtLeast(1)
        val bFmt = if (useHdrColor) GLES30.GL_RGBA16F else GLES30.GL_RGBA8
        val bType = if (useHdrColor) GLES30.GL_HALF_FLOAT else GLES30.GL_UNSIGNED_BYTE
        GLES30.glGenFramebuffers(2, bloomFbo, 0)
        GLES30.glGenTextures(2, bloomTex, 0)
        for (i in 0 until 2) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, bloomTex[i])
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, bFmt, bloomW, bloomH, 0, GLES30.GL_RGBA, bType, null)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, bloomFbo[i])
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, bloomTex[i], 0)
            ok = ok && GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        postReady = ok
    }

    private fun initFullscreenQuad() {
        val verts = floatArrayOf(
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
            -1f,  1f, 0f, 1f,
             1f,  1f, 1f, 1f,
        )
        val bb = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer().apply { put(verts); position(0) }
        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        quadVao = vaos[0]
        quadVbo = vbos[0]
        GLES30.glBindVertexArray(quadVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, fb, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 4 * 4, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 4 * 4, 2 * 4)
        GLES30.glBindVertexArray(0)
    }

    /** Renders destructible Stone Toro Lanterns, Temple Braziers, and inner Ceramic Spirit Urns. */
    private fun drawDestructibleProps() {
        val t = sim.simTime
        curSurfaceMode = 1f
        for (i in sim.props.indices) {
            val pr = sim.props[i]
            val flash = pr.hitFlash * 0.72f
            val sx = if (pr.shake > 0.02f) sin(t * 58f + i) * pr.shake * 0.09f else 0f
            val sz = if (pr.shake > 0.02f) cos(t * 52f + i) * pr.shake * 0.07f else 0f
            val px = pr.x + sx
            val pz = pr.z + sz
            val py = pr.y

            if (pr.destroyed) {
                // Low cracked rubble base remains after shattering!
                drawMesh(cylMesh, pr.x, py + 0.09f, pr.z, pr.yawDeg, pr.radius * 0.95f, 0.18f, pr.radius * 0.95f, 0.14f, 0.14f, 0.19f, 1f, 0.02f, 0.01f, 0.01f)
                drawMeshEuler(boulderSculptMesh, pr.x + 0.22f, py + 0.11f, pr.z - 0.16f, 18f, pr.yawDeg + 32f, 24f, 0.24f, 0.16f, 0.22f, 0.22f, 0.22f, 0.28f, 1f, 0f, 0f, 0f)
                drawMeshEuler(boulderSculptMesh, pr.x - 0.19f, py + 0.10f, pr.z + 0.21f, -14f, pr.yawDeg - 40f, -18f, 0.22f, 0.14f, 0.20f, 0.18f, 0.17f, 0.23f, 1f, 0f, 0f, 0f)
                continue
            }

            when (pr.kind) {
                PropKind.LANTERN -> {
                    val flick = 0.82f + sin(t * 8.5f + pr.index * 2.1f) * 0.16f
                    drawMesh(cubeMesh, px, py + 0.18f, pz, pr.yawDeg, 0.86f, 0.36f, 0.86f, 0.18f + flash, 0.20f + flash, 0.28f + flash, 1f, 0.01f, 0.01f, 0.02f)
                    drawMesh(cylMesh, px, py + 0.96f, pz, pr.yawDeg, 0.22f, 1.28f, 0.22f, 0.22f + flash, 0.24f + flash, 0.33f + flash, 1f, 0.01f, 0.01f, 0.02f)
                    drawMesh(cubeMesh, px, py + 1.66f, pz, pr.yawDeg, 0.74f, 0.16f, 0.74f, 0.26f + flash, 0.28f + flash, 0.38f + flash, 1f, 0.02f, 0.02f, 0.04f)
                    drawMesh(cubeMesh, px, py + 2.02f, pz, pr.yawDeg, 0.44f, 0.56f, 0.44f, 1.0f, 0.74f, 0.28f, 0.95f, 0.92f * flick + flash, 0.52f * flick, 0.12f * flick)
                    drawMesh(coneMesh, px, py + 2.52f, pz, pr.yawDeg, 0.74f, 0.46f, 0.74f, 0.16f + flash, 0.18f + flash, 0.26f + flash, 1f, 0.02f, 0.02f, 0.04f)
                    drawMesh(sphereMesh, px, py + 2.78f, pz, 0f, 0.11f, 0.14f, 0.11f, 0.92f, 0.72f, 0.24f, 1f, 0.42f, 0.26f, 0.05f)
                }
                PropKind.BRAZIER -> {
                    val flicker = 0.85f + sin(t * 13f + pr.index * 2.3f) * 0.18f
                    drawMesh(cylMesh, px, py + 1.0f, pz, 0f, 0.42f, 2.0f, 0.42f, 0.20f + flash, 0.23f + flash, 0.30f + flash, 1f, 0.04f, 0.03f, 0.05f)
                    drawMesh(ringMesh, px, py + 2.0f, pz, 0f, 0.62f, 0.6f, 0.62f, 0.92f, 0.72f, 0.24f, 1f, 0.45f + flash, 0.28f, 0.04f)
                    if (!renderingShadowPass) {
                        curToonStyle = ElementType.FIRE.shaderKind
                        drawMeshEuler(flameSculptMesh, px, py + 2.48f * flicker * 0.96f, pz, 0f, t * 75f, 0f, 0.48f, 1.05f * flicker, 0.48f, 1f, 0.54f, 0.12f, 0.90f, 1f, 0.62f, 0.18f)
                        curToonStyle = -1f
                    }
                }
                PropKind.URN -> {
                    // Ornate celadon-gold temple ceramic spirit jar flanking the center dais!
                    drawMesh(cylMesh, px, py + 0.10f, pz, pr.yawDeg, 0.46f, 0.20f, 0.46f, 0.18f, 0.20f, 0.28f, 1f, 0f, 0f, 0f)
                    curSurfaceMode = 0f
                    drawMesh(sphereMesh, px, py + 0.68f, pz, pr.yawDeg, 0.46f, 0.56f, 0.46f, 0.14f + flash, 0.46f + flash * 0.6f, 0.48f + flash * 0.5f, 1f, 0.06f + flash * 0.4f, 0.28f, 0.30f)
                    drawMesh(ringMesh, px, py + 0.72f, pz, 0f, 0.49f, 0.35f, 0.49f, 0.94f, 0.74f, 0.24f, 1f, 0.42f, 0.28f, 0.06f)
                    drawMesh(cylMesh, px, py + 1.18f, pz, pr.yawDeg, 0.26f, 0.24f, 0.26f, 0.14f + flash, 0.42f + flash * 0.5f, 0.44f + flash * 0.4f, 1f, 0.05f, 0.18f, 0.20f)
                    val bob = sin(t * 3.5f + pr.index) * 0.05f
                    drawMesh(sphereMesh, px, py + 1.44f + bob, pz, 0f, 0.14f, 0.16f, 0.14f, 0.98f, 0.88f, 0.42f, 0.90f, 0.95f, 0.76f, 0.22f)
                    curSurfaceMode = 1f
                }
            }
        }
        curSurfaceMode = 0f
    }

    /** Renders elemental ground decals: Fire scorch rings, Water frost stars, Earth crater cracks, Air wind spirals. */
    private fun drawGroundDecals() {
        GLES30.glDepthMask(false)
        curToonStyle = -1f
        for (i in 0 until DuelSimulation.MAX_DECALS) {
            val d = sim.decals[i]
            if (!d.active) continue
            val lifeFrac = (d.life / d.maxLife).coerceIn(0f, 1f)
            val fade = if (lifeFrac > 0.65f) (1f - lifeFrac) / 0.35f else 1f
            val r = d.radius
            val gy = d.y + 0.048f

            when (d.element) {
                ElementType.FIRE -> {
                    // Charred obsidian scorch mark + glowing fading ember crack ring
                    drawMesh(cylMesh, d.x, gy, d.z, d.yawDeg, r * 0.92f, 0.015f, r * 0.92f, 0.05f, 0.03f, 0.03f, 0.66f * fade, 0.04f, 0.01f, 0f)
                    drawMesh(ringMesh, d.x, gy + 0.008f, d.z, d.yawDeg, r * 0.96f, 0.08f, r * 0.96f, 1.0f, 0.34f, 0.06f, 0.72f * fade, 0.95f * fade, 0.30f * fade, 0.04f)
                    if (d.isBig) {
                        drawMesh(ringMesh, d.x, gy + 0.012f, d.z, -d.yawDeg, r * 0.56f, 0.06f, r * 0.56f, 1.0f, 0.66f, 0.14f, 0.65f * fade, 0.90f * fade, 0.45f * fade, 0.08f)
                    }
                }
                ElementType.WATER -> {
                    // Crystalline ice-frost patch & star rays
                    drawMesh(cylMesh, d.x, gy, d.z, d.yawDeg, r * 0.90f, 0.015f, r * 0.90f, 0.18f, 0.68f, 0.98f, 0.42f * fade, 0.10f * fade, 0.38f * fade, 0.62f * fade)
                    drawMesh(ringMesh, d.x, gy + 0.008f, d.z, d.yawDeg, r * 0.94f, 0.06f, r * 0.94f, 0.72f, 0.95f, 1.0f, 0.64f * fade, 0.30f * fade, 0.68f * fade, 0.85f * fade)
                    for (k in 0 until 3) {
                        drawMesh(cubeMesh, d.x, gy + 0.01f, d.z, d.yawDeg + k * 60f, r * 1.65f, 0.012f, 0.09f, 0.76f, 0.96f, 1.0f, 0.48f * fade, 0.25f * fade, 0.62f * fade, 0.80f * fade)
                    }
                }
                ElementType.EARTH -> {
                    // Radial fractured basalt crater cracks with faint jade tectonic glow!
                    drawMesh(cylMesh, d.x, gy, d.z, d.yawDeg, r * 0.82f, 0.018f, r * 0.82f, 0.10f, 0.09f, 0.08f, 0.62f * fade, 0.03f, 0.08f, 0.03f)
                    drawMesh(ringMesh, d.x, gy + 0.009f, d.z, d.yawDeg, r * 0.86f, 0.10f, r * 0.86f, 0.34f, 0.28f, 0.22f, 0.76f * fade, 0.06f * fade, 0.26f * fade, 0.08f * fade)
                    for (k in 0 until 4) {
                        drawMesh(cubeMesh, d.x, gy + 0.012f, d.z, d.yawDeg + k * 45f, r * 1.75f, 0.014f, 0.08f, 0.24f, 0.88f, 0.42f, 0.62f * fade, 0.18f * fade, 0.70f * fade, 0.24f * fade)
                    }
                }
                ElementType.AIR -> {
                    // Crisp swirling scuff wind rings
                    drawMesh(ringMesh, d.x, gy + 0.008f, d.z, d.yawDeg + sim.simTime * 40f, r * 0.92f, 0.06f, r * 0.92f, 0.74f, 0.96f, 0.98f, 0.48f * fade, 0.24f * fade, 0.56f * fade, 0.62f * fade)
                    drawMesh(ringMesh, d.x, gy + 0.012f, d.z, -d.yawDeg - sim.simTime * 55f, r * 0.52f, 0.05f, r * 0.52f, 0.92f, 1.0f, 1.0f, 0.38f * fade, 0.32f * fade, 0.64f * fade, 0.70f * fade)
                }
            }
        }
        GLES30.glDepthMask(true)
    }

    /** Renders dramatic 3D elemental ultimates: Flame Dragon, Water Dragon, Earth Meteor Crush, and Typhoon Gale. */
    private fun drawUltimates() {
        val t = sim.simTime
        for (i in 0 until DuelSimulation.MAX_ULTIMATES) {
            val u = sim.ultimates[i]
            if (!u.active) continue
            val el = u.element
            val fade = ((u.maxLife - u.life) / 0.35f).coerceIn(0f, 1f)
            val headingDeg = Math.toDegrees(atan2(-u.dirX.toDouble(), -u.dirZ.toDouble())).toFloat()
            curToonStyle = el.shaderKind

            when (el) {
                ElementType.FIRE -> {
                    // Articulated Sculpted Flame Dragon (blazing sculpted horns + roaring flame mane + undulating serpent!)
                    drawMeshEuler(sphereMesh, u.x, u.y, u.z, 0f, headingDeg, 0f, 0.92f, 0.78f, 1.38f, 1f, 0.34f, 0.04f, 0.95f * fade, 1f, 0.42f, 0.06f)
                    drawMeshEuler(flameSculptMesh, u.x + u.dirX * 0.85f, u.y - 0.10f, u.z + u.dirZ * 0.85f, 82f, headingDeg, 0f, 0.74f, 1.18f, 0.62f, 1f, 0.58f, 0.10f, 0.95f * fade, 1f, 0.52f, 0.08f)
                    val tanX = -u.dirZ; val tanZ = u.dirX
                    for (side in handSides) {
                        // Sweeping sculpted golden flame dragon horns
                        drawMeshEuler(flameSculptMesh, u.x + tanX * side * 0.58f - u.dirX * 0.35f, u.y + 0.72f, u.z + tanZ * side * 0.58f - u.dirZ * 0.35f, -38f, headingDeg, side * -32f, 0.34f, 1.75f, 0.34f, 1f, 0.86f, 0.24f, 0.96f * fade, 1f, 0.76f, 0.14f)
                        drawMesh(sphereMesh, u.x + u.dirX * 0.55f + tanX * side * 0.46f, u.y + 0.26f, u.z + u.dirZ * 0.55f + tanZ * side * 0.46f, headingDeg, 0.17f, 0.12f, 0.16f, 1f, 0.98f, 0.65f, 1f, 1f, 0.95f, 0.45f)
                    }
                    val n = u.spineCount
                    val oldest = (u.spineHead - n + UltimateSlot.SPINE_LEN) % UltimateSlot.SPINE_LEN
                    for (s in 0 until n) {
                        val idx = (oldest + s) % UltimateSlot.SPINE_LEN
                        val frac = (s + 1).toFloat() / n.coerceAtLeast(1).toFloat()
                        val segR = 0.28f + frac * 0.68f
                        val isCore = s % 2 == 0
                        drawMesh(sphereMesh, u.spineX[idx], u.spineY[idx], u.spineZ[idx], headingDeg + t * 180f, segR, segR * 0.88f, segR * 1.15f, if (isCore) 1f else 0.92f, if (isCore) 0.62f else 0.18f, if (isCore) 0.10f else 0.03f, 0.90f * fade, if (isCore) 0.95f else 0.45f, if (isCore) 0.45f else 0.12f, 0.04f)
                        if (s % 2 == 0) {
                            drawMeshEuler(flameSculptMesh, u.spineX[idx], u.spineY[idx] + segR * 0.75f, u.spineZ[idx], -22f, headingDeg + t * 150f, 0f, segR * 0.95f, segR * 1.65f, segR * 0.95f, 1f, 0.66f, 0.12f, 0.84f * fade, 1f, 0.48f, 0.06f)
                        }
                    }
                }
                ElementType.WATER -> {
                    // Sculpted Glacier Ice & Tidal Water Dragon (crystalline antlers + wave crests!)
                    drawMeshEuler(sphereMesh, u.x, u.y, u.z, 0f, headingDeg, 0f, 0.96f, 0.78f, 1.44f, 0.08f, 0.48f, 0.96f, 0.94f * fade, 0.24f, 0.72f, 1f)
                    drawMeshEuler(waveArcMesh, u.x, u.y + 0.32f, u.z, -16f, headingDeg, 0f, 1.85f, 1.15f, 1.2f, 0.72f, 0.96f, 1f, 0.90f * fade, 0.45f, 0.88f, 1f)
                    val tanX = -u.dirZ; val tanZ = u.dirX
                    for (side in handSides) {
                        drawMeshEuler(iceClusterMesh, u.x + tanX * side * 0.60f - u.dirX * 0.35f, u.y + 0.66f, u.z + tanZ * side * 0.60f - u.dirZ * 0.35f, -34f, headingDeg, side * -34f, 0.56f, 1.68f, 0.52f, 0.64f, 0.94f, 1f, 0.94f * fade, 0.42f, 0.86f, 1f)
                        drawMesh(sphereMesh, u.x + u.dirX * 0.58f + tanX * side * 0.48f, u.y + 0.24f, u.z + u.dirZ * 0.58f + tanZ * side * 0.48f, headingDeg, 0.16f, 0.12f, 0.15f, 0.92f, 1f, 1f, 1f, 0.75f, 0.98f, 1f)
                    }
                    val n = u.spineCount
                    val oldest = (u.spineHead - n + UltimateSlot.SPINE_LEN) % UltimateSlot.SPINE_LEN
                    for (s in 0 until n) {
                        val idx = (oldest + s) % UltimateSlot.SPINE_LEN
                        val frac = (s + 1).toFloat() / n.coerceAtLeast(1).toFloat()
                        val segR = 0.28f + frac * 0.70f
                        val isFoam = s % 2 == 0
                        drawMesh(sphereMesh, u.spineX[idx], u.spineY[idx], u.spineZ[idx], headingDeg - t * 140f, segR, segR * 0.85f, segR * 1.18f, if (isFoam) 0.52f else 0.06f, if (isFoam) 0.90f else 0.42f, if (isFoam) 1f else 0.88f, 0.88f * fade, if (isFoam) 0.35f else 0.08f, if (isFoam) 0.72f else 0.44f, 0.92f)
                        if (s % 2 == 0) {
                            drawMeshEuler(iceClusterMesh, u.spineX[idx], u.spineY[idx] + segR * 0.65f, u.spineZ[idx], -18f, headingDeg, 0f, segR * 0.85f, segR * 1.35f, segR * 0.85f, 0.74f, 0.96f, 1f, 0.84f * fade, 0.38f, 0.80f, 1f)
                        }
                    }
                }
                ElementType.EARTH -> {
                    val gY = ArenaGeometry.getArenaHeight(u.targetX, u.targetZ) + 0.08f
                    val warnPulse = 0.75f + sin(t * 22f) * 0.25f
                    drawMesh(ringMesh, u.x, gY, u.z, t * 140f, 4.4f * warnPulse, 0.32f, 4.4f * warnPulse, 0.28f, 0.96f, 0.45f, 0.82f * fade, 0.22f, 0.88f, 0.36f)
                    if (!u.impacted) {
                        // Colossal spinning sculpted tectonic basalt Meteor Boulder + jade rune halo rings
                        drawMeshEuler(boulderSculptMesh, u.x, u.y, u.z, t * 175f, t * 135f, t * 85f, 2.75f, 2.75f, 2.75f, 0.32f, 0.26f, 0.20f, 1f, 0.16f, 0.65f, 0.24f)
                        drawMeshEuler(ringMesh, u.x, u.y, u.z, 62f, t * 260f, 0f, 3.1f, 0.62f, 3.1f, 0.34f, 0.98f, 0.48f, 0.88f, 0.26f, 0.90f, 0.38f)
                        drawMeshEuler(ringMesh, u.x, u.y, u.z, -48f, -t * 220f, 22f, 2.65f, 0.48f, 2.65f, 1f, 0.66f, 0.18f, 0.76f, 0.90f, 0.45f, 0.10f)
                    } else {
                        drawMeshEuler(boulderSculptMesh, u.x, gY + 0.65f, u.z, 14f, 28f, 18f, 2.15f * fade, 2.15f * fade, 2.15f * fade, 0.30f, 0.24f, 0.19f, fade, 0.20f * fade, 0.75f * fade, 0.28f * fade)
                    }
                }
                ElementType.AIR -> {
                    // Colossal sculpted triple-helix Wind Vortex Funnel + swirling gale rings & blades!
                    drawMeshEuler(windVortexMesh, u.x, u.y + 3.6f, u.z, 0f, t * 440f, 0f, 3.15f, 7.2f, 3.15f, 0.78f, 0.97f, 1.0f, 0.82f * fade, 0.32f, 0.74f, 0.84f)
                    drawMeshEuler(windVortexMesh, u.x, u.y + 3.4f, u.z, 0f, -t * 360f + 60f, 0f, 2.10f, 6.6f, 2.10f, 0.92f, 1.0f, 1.0f, 0.72f * fade, 0.40f, 0.82f, 0.90f)
                    for (k in 0 until 6) {
                        val frac = k.toFloat() / 5f
                        val ry = u.y + 0.45f + frac * 6.5f
                        val rx = 1.35f + frac * 2.25f
                        val spin = t * (if (k % 2 == 0) 420f else -360f) + k * 48f
                        drawMeshEuler(
                            ringMesh, u.x, ry, u.z,
                            sin(t * 7f + k) * 9f, spin, cos(t * 6f + k) * 9f,
                            rx, 0.52f, rx * 0.92f,
                            0.74f, 0.96f, 1.0f, (0.82f - frac * 0.26f) * fade,
                            0.28f, 0.68f, 0.78f
                        )
                    }
                    for (k in 0 until 3) {
                        val ang = t * 5.2f + k * 2.094f
                        drawMeshEuler(waveArcMesh, u.x + cos(ang) * 2.5f, u.y + 1.8f + k * 1.4f, u.z + sin(ang) * 2.5f, 78f, Math.toDegrees(-ang.toDouble()).toFloat(), 0f, 1.9f, 1.4f, 1.0f, 0.85f, 0.98f, 1f, 0.85f * fade, 0.42f, 0.84f, 0.95f)
                    }
                }
            }
        }
        curToonStyle = -1f
    }

    /** Projects active 3D world damage numbers to fractional screen space for crisp Compose overlay rendering. */
    private fun projectDamagePops() {
        projectedPops.clear()
        for (i in 0 until DuelSimulation.MAX_DAMAGE_POPS) {
            val p = sim.damagePops[i]
            if (!p.active) continue
            tmpWorldVec[0] = p.x
            tmpWorldVec[1] = p.y
            tmpWorldVec[2] = p.z
            tmpWorldVec[3] = 1f
            Matrix.multiplyMV(tmpClipVec, 0, vpMatrix, 0, tmpWorldVec, 0)
            val cw = tmpClipVec[3]
            if (cw <= 0.2f) continue
            val nx = (tmpClipVec[0] / cw) * 0.5f + 0.5f
            val ny = 0.5f - (tmpClipVec[1] / cw) * 0.5f
            if (nx < 0.02f || nx > 0.98f || ny < 0.02f || ny > 0.94f) continue

            val progress = (p.life / p.maxLife).coerceIn(0f, 1f)
            val alpha = if (progress > 0.58f) (1f - progress) / 0.42f else 1f
            val popScale = if (progress < 0.14f) 0.72f + (progress / 0.14f) * 0.52f else 1.24f - (progress * 0.26f)
            projectedPops.add(
                ScreenDamagePop(
                    xFrac = nx,
                    yFrac = ny,
                    text = p.text,
                    color = androidx.compose.ui.graphics.Color(p.r, p.g, p.b),
                    alpha = alpha.coerceIn(0f, 1f),
                    scale = popScale.coerceIn(0.75f, 1.35f),
                    isBig = p.isBig,
                )
            )
        }
        if (projectedPops.isNotEmpty() || lastEmittedPopCount != 0) {
            lastEmittedPopCount = projectedPops.size
            onDamagePops(projectedPops.toList())
        }
    }
}
