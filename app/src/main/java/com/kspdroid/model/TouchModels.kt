package com.kspdroid.model

/**
 * KSP touch-control profile (can be saved per user).
 */
data class KspTouchProfile(
    val name: String = "KSP Default (Landscape)",
    val buttons: List<TouchButton> = defaultKspButtons(),
    val gestures: List<TouchGesture> = defaultKspGestures(),
    val overlayOpacity: Float = 0.6f,
    val buttonScale: Float = 1.0f,
    val leftHanded: Boolean = false
)

data class TouchButton(
    val id: String,
    val label: String,
    val x: Float,            // 0..1 relative to screen
    val y: Float,
    val width: Float,
    val height: Float,
    val mapping: InputMapping,
    val group: ButtonGroup = ButtonGroup.FLIGHT,
    val color: Long = 0x66000000,
    val visible: Boolean = true
)

enum class ButtonGroup { FLIGHT, EDITOR, MAP, GLOBAL }

data class InputMapping(
    val type: InputType,
    val androidKeyCode: Int = -1,     // KeyEvent.KEYCODE_*
    val mouseButton: Int = -1,        // 0=L, 1=R, 2=M
    val scrollDelta: Int = 0,
    val vkey: Int = -1,               // Windows/Unity virtual keycode
    val holdable: Boolean = false     // true for held buttons (throttle)
)

enum class InputType {
    MOUSE_LEFT, MOUSE_RIGHT, MOUSE_MIDDLE,
    SCROLL_UP, SCROLL_DOWN,
    KEY_TAP, KEY_HOLD,
    AXIS_PITCH, AXIS_YAW, AXIS_ROLL,   // analog — via virtual joystick
    THROTTLE_UP, THROTTLE_DOWN, THROTTLE_CUT,
    STAGE, TOGGLE_SAS, TOGGLE_RCS, TOGGLE_GEAR,
    TOGGLE_MAP, TOGGLE_LIGHTS,
    TIME_WARP_UP, TIME_WARP_DOWN,
    QUICK_SAVE, QUICK_LOAD
}

data class TouchGesture(
    val type: GestureType,
    val mapping: InputMapping,
    val enabled: Boolean = true,
    val sensitivity: Float = 1.0f
)

enum class GestureType {
    TAP,                    // left click
    LONG_PRESS,             // right click / part info
    DOUBLE_TAP,             // focus / center camera
    DRAG,                   // camera orbit / part move
    TWO_FINGER_DRAG,        // camera pan
    TWO_FINGER_PINCH,       // zoom
    THREE_FINGER_TAP,       // toggle map
    SWIPE_UP,               // throttle up
    SWIPE_DOWN              // throttle down
}

/**
 * Default KSP buttons for landscape phones/tablets.
 * Layout: flight controls in the lower left and right, editor tools at the top.
 */
fun defaultKspButtons(): List<TouchButton> = listOf(
    // ─── LEFT: Attitude control (pitch/yaw/roll) ───
    // (The virtual analog joystick is handled separately; these are buttons only)
    TouchButton("pitch_up", "▲", 0.06f, 0.70f, 0.09f, 0.09f,
        InputMapping(InputType.AXIS_PITCH, vkey = 87), ButtonGroup.FLIGHT),   // W
    TouchButton("pitch_dn", "▼", 0.06f, 0.88f, 0.09f, 0.09f,
        InputMapping(InputType.AXIS_PITCH, vkey = 83), ButtonGroup.FLIGHT),   // S
    TouchButton("yaw_l",   "◀", 0.01f, 0.79f, 0.09f, 0.09f,
        InputMapping(InputType.AXIS_YAW, vkey = 65), ButtonGroup.FLIGHT),     // A
    TouchButton("yaw_r",   "▶", 0.11f, 0.79f, 0.09f, 0.09f,
        InputMapping(InputType.AXIS_YAW, vkey = 68), ButtonGroup.FLIGHT),     // D

    // ─── LOWER RIGHT: Throttle & Stage ───
    TouchButton("thr_up",   "THR+", 0.86f, 0.82f, 0.11f, 0.07f,
        InputMapping(InputType.THROTTLE_UP, vkey = 16, holdable = true)),     // Shift
    TouchButton("thr_dn",   "THR−", 0.86f, 0.90f, 0.11f, 0.07f,
        InputMapping(InputType.THROTTLE_DOWN, vkey = 17, holdable = true)),   // Ctrl
    TouchButton("stage",    "STAGE", 0.86f, 0.70f, 0.11f, 0.09f,
        InputMapping(InputType.STAGE, vkey = 32)),                            // Space

    // ─── UPPER RIGHT: Toggles ───
    TouchButton("sas",   "SAS", 0.90f, 0.06f, 0.08f, 0.06f,
        InputMapping(InputType.TOGGLE_SAS, vkey = 84)),                       // T
    TouchButton("rcs",   "RCS", 0.90f, 0.14f, 0.08f, 0.06f,
        InputMapping(InputType.TOGGLE_RCS, vkey = 82)),                       // R
    TouchButton("gear",  "GEAR", 0.90f, 0.22f, 0.08f, 0.06f,
        InputMapping(InputType.TOGGLE_GEAR, vkey = 71)),                      // G
    TouchButton("light", "LIGHT", 0.90f, 0.30f, 0.08f, 0.06f,
        InputMapping(InputType.TOGGLE_LIGHTS, vkey = 85)),                    // U

    // ─── UPPER LEFT: Time warp ───
    TouchButton("warp_up", ",", 0.02f, 0.05f, 0.06f, 0.05f,
        InputMapping(InputType.TIME_WARP_UP, vkey = 190)),                    // .
    TouchButton("warp_dn", ",,", 0.09f, 0.05f, 0.06f, 0.05f,
        InputMapping(InputType.TIME_WARP_DOWN, vkey = 188)),                  // ,

    // ─── TOP CENTER: Map & Menu ───
    TouchButton("map",   "MAP", 0.45f, 0.02f, 0.07f, 0.05f,
        InputMapping(InputType.TOGGLE_MAP, vkey = 77)),                       // M
    TouchButton("qs",    "F5", 0.53f, 0.02f, 0.05f, 0.05f,
        InputMapping(InputType.QUICK_SAVE, androidKeyCode = 140)),
    TouchButton("ql",    "F9", 0.59f, 0.02f, 0.05f, 0.05f,
        InputMapping(InputType.QUICK_LOAD, androidKeyCode = 143)),
)

fun defaultKspGestures(): List<TouchGesture> = listOf(
    TouchGesture(GestureType.TAP,
        InputMapping(InputType.MOUSE_LEFT, mouseButton = 0)),
    TouchGesture(GestureType.LONG_PRESS,
        InputMapping(InputType.MOUSE_RIGHT, mouseButton = 1)),
    TouchGesture(GestureType.DOUBLE_TAP,
        InputMapping(InputType.TOGGLE_MAP, vkey = 77)),
    TouchGesture(GestureType.DRAG,
        InputMapping(InputType.AXIS_PITCH), sensitivity = 1.0f),   // camera orbit / part move
    TouchGesture(GestureType.TWO_FINGER_DRAG,
        InputMapping(InputType.MOUSE_MIDDLE, mouseButton = 2)),    // camera pan
    TouchGesture(GestureType.TWO_FINGER_PINCH,
        InputMapping(InputType.SCROLL_UP), sensitivity = 2.0f),    // zoom
    TouchGesture(GestureType.THREE_FINGER_TAP,
        InputMapping(InputType.TOGGLE_MAP, vkey = 77)),
)
