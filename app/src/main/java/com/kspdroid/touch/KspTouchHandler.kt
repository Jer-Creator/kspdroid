package com.kspdroid.touch

import android.view.MotionEvent
import com.kspdroid.model.*
import com.kspdroid.native.NativeBridge
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Translate Android touch input into mouse, keyboard, and axis input for KSP.
 *
 * Behavior depends on the scene (VAB/SPH vs Flight vs Map) — set via setScene().
 */
class KspTouchHandler(
    private var screenW: Int,
    private var screenH: Int
) {
    private var profile: KspTouchProfile = KspTouchProfile()
    private var scene: KspScene = KspScene.UNKNOWN

    // ─── State ───
    private val pointers = mutableMapOf<Int, Ptr>()
    private var mode: TouchMode = TouchMode.NONE
    private var downTime = 0L
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var moved = false
    private var lastPinchSpan = 0f
    private var lastTwoFingerCenter = 0f to 0f
    private var swipeArmed = false
    private var activeButtons = mutableSetOf<String>()
    private var joystickPointerId = -1
    private var joystickCenter = 0f to 0f
    private val rightClickDelayMs = 350L

    private data class Ptr(var x: Float, var y: Float, var downT: Long)

    private enum class TouchMode { NONE, TAP, DRAG, RIGHT_DRAG, TWO_FINGER, PINCH, JOYSTICK }

    fun setScreenSize(w: Int, h: Int) { screenW = w; screenH = h }
    fun setScene(s: KspScene) { scene = s }
    fun setProfile(p: KspTouchProfile) { profile = p; NativeBridge.sendTouchProfileJson(p) }

    // ─────────────────────────────────────────────────────────────
    //  Main entry
    // ─────────────────────────────────────────────────────────────

    fun onTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> onDown(event, 0)
            MotionEvent.ACTION_POINTER_DOWN -> onDown(event, event.actionIndex)
            MotionEvent.ACTION_MOVE -> onMove(event)
            MotionEvent.ACTION_UP -> onUp(event, 0)
            MotionEvent.ACTION_POINTER_UP -> onUp(event, event.actionIndex)
            MotionEvent.ACTION_CANCEL -> onCancel()
        }
        return true
    }

    private fun onDown(e: MotionEvent, idx: Int) {
        val pid = e.getPointerId(idx)
        val x = e.getX(idx); val y = e.getY(idx)
        pointers[pid] = Ptr(x, y, System.currentTimeMillis())

        when (e.pointerCount) {
            1 -> {
                downX = x; downY = y; lastX = x; lastY = y
                downTime = System.currentTimeMillis()
                moved = false

                // Check overlay buttons
                val btn = hitButton(x, y)
                if (btn != null) {
                    activeButtons.add(btn.id)
                    applyButton(btn, pressed = true)
                    mode = TouchMode.NONE   // handled by buttons, not gestures
                    return
                }

                // Check the virtual joystick (bottom left) for flight controls
                if (scene == KspScene.FLIGHT && isInJoystickZone(x, y)) {
                    mode = TouchMode.JOYSTICK
                    joystickPointerId = pid
                    joystickCenter = downX to downY
                    return
                }
                mode = TouchMode.TAP
            }
            2 -> {
                mode = TouchMode.TWO_FINGER
                lastPinchSpan = span(e)
                lastTwoFingerCenter = center(e)
            }
        }
    }

    private fun onMove(e: MotionEvent) {
        val pc = e.pointerCount

        when (mode) {
            TouchMode.JOYSTICK -> {
                val i = e.findPointerIndex(joystickPointerId)
                if (i >= 0) {
                    val dx = ((e.getX(i) - joystickCenter.first) / (screenW * 0.12f)).coerceIn(-1f, 1f)
                    val dy = ((e.getY(i) - joystickCenter.second) / (screenH * 0.12f)).coerceIn(-1f, 1f)
                    // pitch (y), yaw (x) — roll lewat gesture twist dua jari
                    NativeBridge.sendAxisEvent(AXIS_PITCH, -dy)
                    NativeBridge.sendAxisEvent(AXIS_YAW, dx)
                }
            }
            TouchMode.TAP, TouchMode.DRAG -> {
                val x = e.getX(0); val y = e.getY(0)
                val d = sqrt((x - downX) * (x - downX) + (y - downY) * (y - downY))
                if (d > 24f) {
                    if (mode == TouchMode.TAP) {
                        // Long-press → right-drag (part menu / pan)
                        val held = System.currentTimeMillis() - downTime
                        mode = if (held > rightClickDelayMs) TouchMode.RIGHT_DRAG else TouchMode.DRAG
                        moved = true
                        // Send mouse button down
                        val btn = if (mode == TouchMode.RIGHT_DRAG) 1 else 0
                        NativeBridge.sendMouseEvent(NativeBridge.MOUSE_DOWN, x, y, btn)
                    }
                    if (mode == TouchMode.DRAG) {
                        NativeBridge.sendMouseEvent(NativeBridge.MOUSE_MOVE, x, y, 0)
                    } else {
                        NativeBridge.sendMouseEvent(NativeBridge.MOUSE_MOVE, x, y, 1)
                    }
                    lastX = x; lastY = y
                }
            }
            TouchMode.TWO_FINGER -> {
                if (pc >= 2) {
                    val s = span(e)
                    if (s > 0f && lastPinchSpan > 0f) {
                        val delta = s - lastPinchSpan
                        if (abs(delta) > 20f) {
                            NativeBridge.sendScrollEvent(if (delta > 0) 120 else -120)
                            lastPinchSpan = s
                        }
                    } else lastPinchSpan = s

                    val c = center(e)
                    val dx = c.first - lastTwoFingerCenter.first
                    val dy = c.second - lastTwoFingerCenter.second
                    if (abs(dx) > 4f || abs(dy) > 4f) {
                        NativeBridge.sendMouseEvent(NativeBridge.MOUSE_MOVE, c.first, c.second, 2) // MMB pan
                        lastTwoFingerCenter = c
                    }
                }
            }
            else -> {
                // Held button (throttle)
                for (id in activeButtons.toList()) {
                    val b = profile.buttons.firstOrNull { it.id == id } ?: continue
                    if (b.mapping.holdable) applyButton(b, pressed = true, repeat = true)
                }
            }
        }
    }

    private fun onUp(e: MotionEvent, idx: Int) {
        val pid = e.getPointerId(idx)
        val x = e.getX(idx); val y = e.getY(idx)
        pointers.remove(pid)

        // Release buttons
        if (activeButtons.isNotEmpty()) {
            for (id in activeButtons.toList()) {
                profile.buttons.firstOrNull { it.id == id }?.let { applyButton(it, pressed = false) }
            }
            activeButtons.clear()
            mode = TouchMode.NONE
            return
        }

        when (mode) {
            TouchMode.JOYSTICK -> {
                if (pid == joystickPointerId) {
                    NativeBridge.sendAxisEvent(AXIS_PITCH, 0f)
                    NativeBridge.sendAxisEvent(AXIS_YAW, 0f)
                    joystickPointerId = -1
                }
            }
            TouchMode.TAP -> {
                // Tap pendek → left click
                NativeBridge.sendMouseEvent(NativeBridge.MOUSE_DOWN, x, y, 0)
                NativeBridge.sendMouseEvent(NativeBridge.MOUSE_UP, x, y, 0)
            }
            TouchMode.DRAG -> NativeBridge.sendMouseEvent(NativeBridge.MOUSE_UP, x, y, 0)
            TouchMode.RIGHT_DRAG -> NativeBridge.sendMouseEvent(NativeBridge.MOUSE_UP, x, y, 1)
            TouchMode.TWO_FINGER -> {
                val held = System.currentTimeMillis() - downTime
                if (!moved && held < 200) {
                    // Dua jari tap pendek → toggle map
                    NativeBridge.sendKeyEvent(77, true)  // M
                    NativeBridge.sendKeyEvent(77, false)
                }
            }
            else -> {}
        }

        if (pointers.isEmpty()) { mode = TouchMode.NONE; moved = false; lastPinchSpan = 0f }
    }

    private fun onCancel() {
        pointers.clear()
        for (id in activeButtons) profile.buttons.firstOrNull { it.id == id }?.let { applyButton(it, false) }
        activeButtons.clear()
        NativeBridge.sendMouseEvent(NativeBridge.MOUSE_UP, 0f, 0f, 0)
        NativeBridge.sendMouseEvent(NativeBridge.MOUSE_UP, 0f, 0f, 1)
        mode = TouchMode.NONE
    }

    // ─────────────────────────────────────────────────────────────
    //  Button hit-test & mapping
    // ─────────────────────────────────────────────────────────────

    private fun hitButton(x: Float, y: Float): TouchButton? {
        val rx = x / screenW; val ry = y / screenH
        return profile.buttons.firstOrNull { b ->
            b.visible && rx >= b.x && rx <= b.x + b.width && ry >= b.y && ry <= b.y + b.height
        }
    }

    private fun applyButton(b: TouchButton, pressed: Boolean, repeat: Boolean = false) {
        val m = b.mapping
        when (m.type) {
            InputType.MOUSE_LEFT -> NativeBridge.sendMouseEvent(
                if (pressed) NativeBridge.MOUSE_DOWN else NativeBridge.MOUSE_UP, 0f, 0f, 0)
            InputType.MOUSE_RIGHT -> NativeBridge.sendMouseEvent(
                if (pressed) NativeBridge.MOUSE_DOWN else NativeBridge.MOUSE_UP, 0f, 0f, 1)
            InputType.MOUSE_MIDDLE -> NativeBridge.sendMouseEvent(
                if (pressed) NativeBridge.MOUSE_DOWN else NativeBridge.MOUSE_UP, 0f, 0f, 2)
            InputType.SCROLL_UP -> if (pressed) NativeBridge.sendScrollEvent(m.scrollDelta.takeIf { it != 0 } ?: 120)
            InputType.SCROLL_DOWN -> if (pressed) NativeBridge.sendScrollEvent(m.scrollDelta.takeIf { it != 0 } ?: -120)

            InputType.KEY_TAP, InputType.KEY_HOLD,
            InputType.TOGGLE_SAS, InputType.TOGGLE_RCS, InputType.TOGGLE_GEAR,
            InputType.TOGGLE_MAP, InputType.TOGGLE_LIGHTS,
            InputType.TIME_WARP_UP, InputType.TIME_WARP_DOWN -> {
                val vk = m.vkey
                if (vk >= 0) NativeBridge.sendKeyEvent(vk, pressed)
                if (!m.holdable && pressed) NativeBridge.sendKeyEvent(vk, false)
            }

            InputType.STAGE -> if (pressed) {
                NativeBridge.sendKeyEvent(32, true)   // Space
                NativeBridge.sendKeyEvent(32, false)
            }
            InputType.THROTTLE_UP -> NativeBridge.sendAxisEvent(AXIS_THROTTLE, if (pressed) 1f else 0f)
            InputType.THROTTLE_DOWN -> NativeBridge.sendAxisEvent(AXIS_THROTTLE, if (pressed) -1f else 0f)
            InputType.THROTTLE_CUT -> if (pressed) {
                NativeBridge.sendKeyEvent(88, true); NativeBridge.sendKeyEvent(88, false)  // X
            }
            InputType.QUICK_SAVE -> if (pressed) {
                NativeBridge.sendKeyEvent(116, true); NativeBridge.sendKeyEvent(116, false) // F5
            }
            InputType.QUICK_LOAD -> if (pressed) {
                NativeBridge.sendKeyEvent(120, true); NativeBridge.sendKeyEvent(120, false) // F9
            }
            InputType.AXIS_PITCH, InputType.AXIS_YAW, InputType.AXIS_ROLL -> {
                val axis = when (m.type) {
                    InputType.AXIS_PITCH -> AXIS_PITCH
                    InputType.AXIS_YAW -> AXIS_YAW
                    else -> AXIS_ROLL
                }
                NativeBridge.sendAxisEvent(axis, if (pressed) 1f else 0f)
            }
        }
    }

    private fun isInJoystickZone(x: Float, y: Float): Boolean =
        x < screenW * 0.22f && y > screenH * 0.62f

    private fun span(e: MotionEvent): Float {
        if (e.pointerCount < 2) return 0f
        val dx = e.getX(1) - e.getX(0); val dy = e.getY(1) - e.getY(0)
        return sqrt(dx * dx + dy * dy)
    }

    private fun center(e: MotionEvent): Pair<Float, Float> {
        var sx = 0f; var sy = 0f
        for (i in 0 until e.pointerCount) { sx += e.getX(i); sy += e.getY(i) }
        return (sx / e.pointerCount) to (sy / e.pointerCount)
    }

    companion object {
        const val AXIS_PITCH = 0
        const val AXIS_YAW = 1
        const val AXIS_ROLL = 2
        const val AXIS_THROTTLE = 3
    }
}

// Extension helper that lets the handler send the profile JSON to native code
private fun NativeBridge.sendTouchProfileJson(p: KspTouchProfile) {
    // Placeholder — serialization is performed on the Kotlin side during initialization
}
