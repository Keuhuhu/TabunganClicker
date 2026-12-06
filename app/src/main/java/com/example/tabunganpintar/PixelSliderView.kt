package com.example.tabunganpintar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.math.roundToInt

/**
 * Chunky pixel slider for whole-number values, used by the VIP bet on the Judi tab.
 *
 * Drag or tap anywhere on the track. Ticks mark each quarter. D-pad left/right and the
 * accessibility scroll actions step by one. Every edge is snapped to the pixel unit.
 */
class PixelSliderView(context: Context) : View(context) {
    var min = 1
        private set
    var max = 100
        private set
    var value = 25
        private set

    /** Called whenever the value changes, with fromUser = true for drags, taps, keys and accessibility. */
    var onValueChanged: ((value: Int, fromUser: Boolean) -> Unit)? = null

    var accentColor: Int = context.getColor(R.color.violet)
        set(color) { field = color; invalidate() }

    private val unit = context.pixelUnit().toFloat()
    private val paint = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
    private val trackColor = context.getColor(R.color.panel_inset)
    private val outlineColor = context.getColor(R.color.outline)
    private val thumbColor = context.getColor(R.color.frame)
    private val shadowColor = context.getColor(R.color.pixel_shadow)
    private val tickColor = context.getColor(R.color.outline)

    init {
        isFocusable = true
        isClickable = true
        minimumHeight = context.dimenPx(R.dimen.touch_target)
    }

    fun setRange(min: Int, max: Int) {
        this.min = min
        this.max = max.coerceAtLeast(min)
        setValue(value, fromUser = false)
    }

    fun setValue(newValue: Int, fromUser: Boolean = false) {
        val clamped = newValue.coerceIn(min, max)
        if (clamped == value) return
        value = clamped
        invalidate()
        onValueChanged?.invoke(clamped, fromUser)
    }

    private val thumbWidth get() = unit * 4
    private val trackLeft get() = paddingLeft + thumbWidth / 2
    private val trackRight get() = width - paddingRight - thumbWidth / 2

    private fun snap(v: Float) = (v / unit).roundToInt() * unit

    private fun fraction(): Float = if (max == min) 1f else (value - min).toFloat() / (max - min)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cy = snap(height / 2f)
        val left = snap(trackLeft)
        val right = snap(trackRight)
        val trackTop = cy - unit * 2
        val trackBottom = cy + unit * 2

        // Track: outline, dark well, filled part in the accent.
        paint.color = outlineColor
        canvas.drawRect(left - unit, trackTop - unit, right + unit, trackBottom + unit, paint)
        paint.color = trackColor
        canvas.drawRect(left, trackTop, right, trackBottom, paint)
        val thumbX = snap(left + (right - left) * fraction())
        paint.color = accentColor
        canvas.drawRect(left, trackTop, thumbX, trackBottom, paint)
        // A one-unit lighter stripe on top of the fill reads as a bevel.
        paint.color = blend(accentColor, 0xFFFFFFFF.toInt(), 0.35f)
        canvas.drawRect(left, trackTop, thumbX, trackTop + unit, paint)

        // Quarter ticks under the track.
        paint.color = tickColor
        for (i in 0..4) {
            val x = snap(left + (right - left) * i / 4f)
            canvas.drawRect(x - unit / 2, trackBottom + unit * 2, x + unit / 2, trackBottom + unit * 4, paint)
        }

        // Thumb: hard shadow, cream block, accent core.
        val half = thumbWidth / 2
        val thumbTop = cy - unit * 5
        val thumbBottom = cy + unit * 5
        paint.color = shadowColor
        canvas.drawRect(thumbX - half + unit, thumbTop + unit, thumbX + half + unit, thumbBottom + unit, paint)
        paint.color = thumbColor
        canvas.drawRect(thumbX - half, thumbTop, thumbX + half, thumbBottom, paint)
        paint.color = if (isFocused || isPressed) accentColor else outlineColor
        canvas.drawRect(thumbX - unit / 2, thumbTop + unit * 2, thumbX + unit / 2, thumbBottom - unit * 2, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                isPressed = true
                updateFromTouch(event.x)
            }
            MotionEvent.ACTION_MOVE -> updateFromTouch(event.x)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isPressed = false
                parent?.requestDisallowInterceptTouchEvent(false)
                if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
                invalidate()
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    private fun updateFromTouch(x: Float) {
        val span = (trackRight - trackLeft).coerceAtLeast(1f)
        val f = ((x - trackLeft) / span).coerceIn(0f, 1f)
        val before = value
        setValue(min + (f * (max - min)).roundToInt(), fromUser = true)
        if (value != before && (value == min || value == max || value % 25 == 0)) {
            performHapticFeedback(Haptics.TAP)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_LEFT -> { setValue(value - 1, fromUser = true); true }
        KeyEvent.KEYCODE_DPAD_RIGHT -> { setValue(value + 1, fromUser = true); true }
        else -> super.onKeyDown(keyCode, event)
    }

    override fun getAccessibilityClassName(): CharSequence = android.widget.SeekBar::class.java.name

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.rangeInfo = AccessibilityNodeInfo.RangeInfo.obtain(
            AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, min.toFloat(), max.toFloat(), value.toFloat()
        )
        if (isEnabled) {
            if (value > min) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
            if (value < max) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
        }
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean = when (action) {
        AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> { setValue(value + 5, fromUser = true); true }
        AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> { setValue(value - 5, fromUser = true); true }
        else -> super.performAccessibilityAction(action, arguments)
    }

    private fun blend(from: Int, to: Int, t: Float): Int {
        fun ch(shift: Int) = (((from shr shift) and 0xFF) * (1 - t) + ((to shr shift) and 0xFF) * t).roundToInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}
