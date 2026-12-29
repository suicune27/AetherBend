package com.example.game

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs
import kotlin.math.hypot

data class JoystickUiState(
    val active: Boolean = false,
    val originX: Float = 0f,
    val originY: Float = 0f,
    val thumbX: Float = 0f,
    val thumbY: Float = 0f,
    val radiusPx: Float = 160f,
)

/**
 * 60 FPS GLSurfaceView with dual-zone multitouch controls:
 * - Left screen: Drag = Orbital Footwork (auto-locked facing opponent) with dynamic visual joystick ring,
 *                Quick Flick = Elemental Dash
 * - Right screen: Tap = Bolt, Swipe L/R = Wide Sweeping Arc, Swipe UP = Barrier Wall,
 *                 Swipe DOWN = Ground Shockwave / Wall Shatter, Hold = Deflect Stance (250ms release-reflect)
 * Also handles WASD + arrow keys + X (Avatar State) + V (Flight) for desktop/emulator testing.
 */
@SuppressLint("ViewConstructor")
class DuelSurfaceView(
    context: Context,
    private val sim: DuelSimulation,
    private val onJoystickUpdate: (JoystickUiState) -> Unit = {},
    onDamagePops: (List<ScreenDamagePop>) -> Unit = {},
) : GLSurfaceView(context) {

    private val renderer = AetherRenderer(sim, onDamagePops)
    private val handler = Handler(Looper.getMainLooper())

    // Left pointer tracking (movement + flick dash)
    private var leftPointerId = -1
    private var leftDownX = 0f
    private var leftDownY = 0f
    private var leftDownTime = 0L

    // Right pointer tracking (combat gestures)
    private var rightPointerId = -1
    private var rightDownX = 0f
    private var rightDownY = 0f
    private var rightDownTime = 0L
    private var rightMoved = false
    private var rightHoldActive = false

    // Keyboard state for emulator/desktop testing
    private val keysDown = mutableSetOf<Int>()

    private val holdRunnable = Runnable {
        if (rightPointerId != -1 && !rightMoved) {
            rightHoldActive = true
            sim.queueDeflect(true)
        }
    }

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        isFocusable = true
        isFocusableInTouchMode = true
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val actionMasked = event.actionMasked
        val actionIndex = event.actionIndex
        val pointerId = event.getPointerId(actionIndex)
        val halfW = width * 0.5f
        val density = resources.displayMetrics.density
        val swipeThreshold = 34f * density
        val dragRadius = 72f * density

        when (actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(actionIndex)
                val y = event.getY(actionIndex)
                if (x < halfW && leftPointerId == -1) {
                    leftPointerId = pointerId
                    leftDownX = x
                    leftDownY = y
                    leftDownTime = event.eventTime
                    onJoystickUpdate(JoystickUiState(true, x, y, x, y, dragRadius))
                } else if (x >= halfW && rightPointerId == -1) {
                    rightPointerId = pointerId
                    rightDownX = x
                    rightDownY = y
                    rightDownTime = event.eventTime
                    rightMoved = false
                    rightHoldActive = false
                    handler.removeCallbacks(holdRunnable)
                    handler.postDelayed(holdRunnable, 165L)
                }
            }

            MotionEvent.ACTION_MOVE -> {
                val count = event.pointerCount
                for (i in 0 until count) {
                    val id = event.getPointerId(i)
                    val x = event.getX(i)
                    val y = event.getY(i)
                    if (id == leftPointerId) {
                        val dx = x - leftDownX
                        val dy = y - leftDownY
                        val dist = hypot(dx, dy)
                        val clampDist = dist.coerceAtMost(dragRadius)
                        val tx = if (dist > 0.01f) leftDownX + (dx / dist) * clampDist else leftDownX
                        val ty = if (dist > 0.01f) leftDownY + (dy / dist) * clampDist else leftDownY
                        sim.moveInputRight = (dx / dragRadius).coerceIn(-1f, 1f)
                        sim.moveInputForward = (-dy / dragRadius).coerceIn(-1f, 1f)
                        onJoystickUpdate(JoystickUiState(true, leftDownX, leftDownY, tx, ty, dragRadius))
                    } else if (id == rightPointerId) {
                        val d = hypot(x - rightDownX, y - rightDownY)
                        if (d > swipeThreshold * 0.55f) {
                            rightMoved = true
                            handler.removeCallbacks(holdRunnable)
                        }
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (pointerId == leftPointerId) {
                    val x = event.getX(actionIndex)
                    val y = event.getY(actionIndex)
                    val dx = x - leftDownX
                    val dy = y - leftDownY
                    val dist = hypot(dx, dy)
                    val dtMs = (event.eventTime - leftDownTime).coerceAtLeast(1L)
                    if (dist >= swipeThreshold && dtMs <= 210L) {
                        sim.queueDash(dx / dist, -dy / dist)
                    }
                    sim.moveInputRight = 0f
                    sim.moveInputForward = 0f
                    leftPointerId = -1
                    onJoystickUpdate(JoystickUiState(active = false))
                } else if (pointerId == rightPointerId) {
                    handler.removeCallbacks(holdRunnable)
                    val x = event.getX(actionIndex)
                    val y = event.getY(actionIndex)
                    val dx = x - rightDownX
                    val dy = y - rightDownY
                    val dist = hypot(dx, dy)
                    if (rightHoldActive) {
                        sim.queueDeflect(false)
                    } else if (dist >= swipeThreshold) {
                        if (abs(dx) > abs(dy)) {
                            sim.queueSweep(sweepRight = dx > 0f)
                        } else if (dy < 0f) {
                            sim.queueWall()
                        } else {
                            sim.queueShockwave()
                        }
                    } else {
                        sim.queueBolt()
                    }
                    rightHoldActive = false
                    rightMoved = false
                    rightPointerId = -1
                }
            }
        }
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keysDown.add(keyCode)) {
            updateKeyboardMove()
            when (keyCode) {
                KeyEvent.KEYCODE_SPACE -> sim.queueBolt()
                KeyEvent.KEYCODE_Q -> sim.queueSweep(false)
                KeyEvent.KEYCODE_E -> sim.queueSweep(true)
                KeyEvent.KEYCODE_R -> sim.queueWall()
                KeyEvent.KEYCODE_F -> sim.queueShockwave()
                KeyEvent.KEYCODE_SHIFT_LEFT -> sim.queueDeflect(true)
                KeyEvent.KEYCODE_C -> sim.toggleCameraMode()
                KeyEvent.KEYCODE_V -> sim.queueFlightToggle()
                KeyEvent.KEYCODE_X -> sim.queueAvatarState()
                KeyEvent.KEYCODE_U -> sim.queueUltimate()
                KeyEvent.KEYCODE_TAB -> sim.queueElementSwap()
            }
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        keysDown.remove(keyCode)
        updateKeyboardMove()
        if (keyCode == KeyEvent.KEYCODE_SHIFT_LEFT) {
            sim.queueDeflect(false)
        }
        return true
    }

    private fun updateKeyboardMove() {
        var r = 0f
        var f = 0f
        if (KeyEvent.KEYCODE_A in keysDown || KeyEvent.KEYCODE_DPAD_LEFT in keysDown) r -= 1f
        if (KeyEvent.KEYCODE_D in keysDown || KeyEvent.KEYCODE_DPAD_RIGHT in keysDown) r += 1f
        if (KeyEvent.KEYCODE_W in keysDown || KeyEvent.KEYCODE_DPAD_UP in keysDown) f += 1f
        if (KeyEvent.KEYCODE_S in keysDown || KeyEvent.KEYCODE_DPAD_DOWN in keysDown) f -= 1f
        sim.moveInputRight = r
        sim.moveInputForward = f
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(holdRunnable)
        super.onDetachedFromWindow()
    }
}
