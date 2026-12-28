package com.kspdroid.touch

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import com.kspdroid.model.TouchButton
import com.kspdroid.model.ButtonGroup

/**
 * Overlay transparan yang menggambar tombol touch control di atas SurfaceView game.
 */
@SuppressLint("ViewConstructor")
class TouchOverlayView(context: Context) : View(context) {

    private var buttons: List<TouchButton> = emptyList()
    private var screenW = 1
    private var screenH = 1
    private var pressed = mutableSetOf<String>()

    var onTouchListener: ((MotionEvent) -> Boolean)? = null

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0x99FFFFFF.toInt()
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    init {
        setBackgroundColor(Color.TRANSPARENT)
        isClickable = true
    }

    fun setScreenSize(w: Int, h: Int) { screenW = w; screenH = h; invalidate() }

    fun setButtons(b: List<TouchButton>) { buttons = b; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()

        for (b in buttons) {
            if (!b.visible) continue
            val rect = RectF(
                b.x * w, b.y * h,
                (b.x + b.width) * w, (b.y + b.height) * h
            )
            val isPressed = b.id in pressed

            fillPaint.color = groupColor(b.group, isPressed)
            canvas.drawRoundRect(rect, 16f, 16f, fillPaint)
            canvas.drawRoundRect(rect, 16f, 16f, strokePaint)

            textPaint.textSize = minOf(rect.width(), rect.height()) * 0.42f
            val cy = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(b.label, rect.centerX(), cy, textPaint)
        }
    }

    private fun groupColor(g: ButtonGroup, pressed: Boolean): Int {
        val base = when (g) {
            ButtonGroup.FLIGHT -> 0x662196F3.toInt()
            ButtonGroup.EDITOR -> 0x664CAF50.toInt()
            ButtonGroup.MAP -> 0x66FF9800.toInt()
            ButtonGroup.GLOBAL -> 0x66757575.toInt()
        }
        return if (pressed) base or 0xAA000000.toInt() else base
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Update pressed state untuk visual feedback
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = event.actionIndex
                hitButton(event.getX(idx), event.getY(idx))?.let { pressed.add(it.id) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                pressed.clear()
            }
        }
        invalidate()
        return onTouchListener?.invoke(event) ?: super.onTouchEvent(event)
    }

    private fun hitButton(x: Float, y: Float): TouchButton? {
        val w = width.toFloat(); val h = height.toFloat()
        val rx = x / w; val ry = y / h
        return buttons.firstOrNull { b ->
            b.visible && rx >= b.x && rx <= b.x + b.width && ry >= b.y && ry <= b.y + b.height
        }
    }
}
