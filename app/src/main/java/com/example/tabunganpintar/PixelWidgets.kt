package com.example.tabunganpintar

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Checkable
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

// Small pixel-art widgets and drawables shared by the screens.

/**
 * Draws one [PixelSprite] centred, in whole screen pixels per sprite pixel, with an optional hard
 * shadow. [accent] colors the accent keys ('#', 'h', 's'); [dim] fades every color toward grey.
 */
class PixelSpriteView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val paint = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
    private val shadowColor = context.getColor(R.color.pixel_shadow)

    internal var sprite: PixelSprite? = null
        set(value) { field = value; invalidate() }
    var accent: Int = context.getColor(R.color.gold)
        set(value) { field = value; invalidate() }
    var dim: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }
    var drawShadow: Boolean = true
        set(value) { field = value; invalidate() }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val sprite = sprite ?: return
        val extra = if (drawShadow) 1 else 0
        val cell = floor(min(
            (width - paddingLeft - paddingRight).toFloat() / (sprite.width + extra),
            (height - paddingTop - paddingBottom).toFloat() / (sprite.height + extra)
        )).coerceAtLeast(1f)
        val left = floor(paddingLeft + (width - paddingLeft - paddingRight - (sprite.width + extra) * cell) / 2f)
        val top = floor(paddingTop + (height - paddingTop - paddingBottom - (sprite.height + extra) * cell) / 2f)
        val light = PixelPalette.lighten(accent, 0.45f)
        val dark = PixelPalette.darken(accent, 0.45f)
        val fade = dim
        sprite.draw(canvas, paint, left, top, cell, if (drawShadow) shadowColor else null) { key ->
            val color = when (key) {
                '#' -> accent
                'h' -> light
                's' -> dark
                else -> PixelPalette.color(key)
            } ?: return@draw null
            if (fade > 0f) PixelPalette.dim(color, fade) else color
        }
    }
}

/**
 * The same pixel sprite as [PixelSpriteView], as a Drawable: BottomNavigationView takes its icons as
 * drawables. Drawn centred in whole screen pixels per sprite pixel, with the hard shadow.
 */
internal class PixelSpriteDrawable(
    context: Context,
    private val sprite: PixelSprite,
    private val dim: Float = 0f,
    private val sizePx: Int = context.dp(26)
) : Drawable() {
    private val paint = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
    private val shadowColor = context.getColor(R.color.pixel_shadow)

    override fun draw(canvas: Canvas) {
        val b = bounds
        val cell = floor(min(
            b.width().toFloat() / (sprite.width + 1),
            b.height().toFloat() / (sprite.height + 1)
        )).coerceAtLeast(1f)
        val left = floor(b.left + (b.width() - (sprite.width + 1) * cell) / 2f)
        val top = floor(b.top + (b.height() - (sprite.height + 1) * cell) / 2f)
        sprite.draw(canvas, paint, left, top, cell, shadowColor) { key ->
            val color = PixelPalette.color(key) ?: return@draw null
            if (dim > 0f) PixelPalette.dim(color, dim) else color
        }
    }

    override fun getIntrinsicWidth(): Int = sizePx
    override fun getIntrinsicHeight(): Int = sizePx
    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/** A gold rule with dithered ends and a hard shadow line under it. */
class PixelRuleView(context: Context) : View(context) {
    private val paint = Paint().apply { isAntiAlias = false }
    private val unit = context.pixelUnit().toFloat()
    private val lineColor = context.getColor(R.color.gold_dark)
    private val shadowColor = context.getColor(R.color.pixel_shadow)

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cells = (width / unit).toInt()
        val fadeCells = min(10, cells / 4)
        for (i in 0 until cells) {
            val fromEnd = min(i, cells - 1 - i)
            // Solid in the middle; toward each end every other cell, then every third.
            val on = when {
                fromEnd >= fadeCells -> true
                fromEnd >= fadeCells / 2 -> i % 2 == 0
                else -> i % 3 == 0
            }
            if (!on) continue
            val x = i * unit
            paint.color = lineColor
            canvas.drawRect(x, 0f, x + unit, unit, paint)
            paint.color = shadowColor
            canvas.drawRect(x, unit, x + unit, 2 * unit, paint)
        }
    }
}

/**
 * The HUD coin: turns over every few seconds, and spins fast on [spinFast]. With motion off it
 * shows the coin face.
 */
class CoinSpinView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val paint = Paint().apply { isAntiAlias = false }
    private val shadowColor = context.getColor(R.color.pixel_shadow)
    private var frame = 0
    private val queue = ArrayDeque<Int>()
    private var frameMillis = 70L

    private val tick = object : Runnable {
        override fun run() {
            if (!isAttachedToWindow) return
            if (!motionEnabled(context)) {
                queue.clear()
                if (frame != 0) { frame = 0; invalidate() }
                postDelayed(this, IDLE_MS)
                return
            }
            val next = queue.removeFirstOrNull()
            if (next != null) {
                frame = next
                invalidate()
                postDelayed(this, frameMillis)
            } else {
                // Idle: one slow turn, then a pause.
                frameMillis = 80L
                queue.addAll(TURN)
                postDelayed(this, IDLE_MS)
            }
        }
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Two quick turns, for a big gain. */
    fun spinFast() {
        if (!motionEnabled(context)) return
        queue.clear()
        frameMillis = 40L
        repeat(2) { queue.addAll(TURN) }
        removeCallbacks(tick)
        post(tick)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(tick)
        postDelayed(tick, IDLE_MS)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val sprite = Sprites.COIN_FRAMES[frame.coerceIn(0, Sprites.COIN_FRAMES.size - 1)]
        val face = Sprites.COIN0
        val cell = floor(min(width.toFloat() / (face.width + 1), height.toFloat() / (face.height + 1))).coerceAtLeast(1f)
        val left = floor((width - sprite.width * cell) / 2f)
        val top = floor((height - (face.height + 1) * cell) / 2f)
        sprite.draw(canvas, paint, left, top, cell, shadowColor)
    }

    private companion object {
        val TURN = listOf(1, 2, 3, 2, 1, 0)
        const val IDLE_MS = 2_600L
    }
}

/**
 * A segmented pixel meter in a recessed track: [segments] blocks, lit up to [fraction].
 * The lit blocks have a lighter top edge; the next block blinks when [blinkNext] is on.
 */
class PixelMeterView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val paint = Paint().apply { isAntiAlias = false }
    private val unit = context.pixelUnit().toFloat()
    private val track = insetFrame(context)
    private val offColor = context.getColor(R.color.meter_off)

    var segments: Int = 10
        set(value) { field = value.coerceAtLeast(1); invalidate() }
    var fraction: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }
    var color: Int = context.getColor(R.color.gold)
        set(value) { field = value; invalidate() }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        track.setBounds(0, 0, width, height)
        track.draw(canvas)
        val left = 2 * unit
        val right = width - 2 * unit
        val top = 2 * unit
        val bottom = height - 2 * unit
        if (right <= left || bottom <= top) return
        val gap = unit
        val segmentWidth = floor(((right - left) - gap * (segments - 1)) / segments / unit) * unit
        if (segmentWidth < unit) return
        val lit = kotlin.math.round(fraction * segments).toInt()
        val used = segmentWidth * segments + gap * (segments - 1)
        var x = left + floor((right - left - used) / 2f / unit) * unit
        for (i in 0 until segments) {
            paint.color = if (i < lit) color else offColor
            canvas.drawRect(x, top, x + segmentWidth, bottom, paint)
            if (i < lit) {
                paint.color = PixelPalette.lighten(color, 0.4f)
                canvas.drawRect(x, top, x + segmentWidth, top + unit, paint)
            }
            x += segmentWidth + gap
        }
    }
}

/** A SeekBar drawn as a recessed track with a green fill and a square pixel knob. */
class PixelSeekBar(context: Context) : androidx.appcompat.widget.AppCompatSeekBar(context) {
    private val paint = Paint().apply { isAntiAlias = false }
    private val unit = context.pixelUnit()
    private val track = insetFrame(context)
    private val fillColor = context.getColor(R.color.green)
    private val knob = PixelFrameDrawable(context).apply {
        fillColor = context.getColor(R.color.frame)
        borderColor = PixelPalette.darken(context.getColor(R.color.frame), 0.5f)
        bevel = 1
    }

    init {
        // The knob's center travels between the paddings, which is also how SeekBar maps touches.
        setPadding(KNOB_HALF * unit, 0, KNOB_HALF * unit, 0)
    }

    override fun onDraw(canvas: Canvas) {
        val middle = height / 2
        val fraction = if (max > 0) progress.toFloat() / max else 0f
        val along = ((width - paddingLeft - paddingRight) * fraction).toInt()
        val x = if (layoutDirection == LAYOUT_DIRECTION_RTL) width - paddingRight - along else paddingLeft + along
        track.setBounds(0, middle - 3 * unit, width, middle + 3 * unit)
        track.draw(canvas)
        paint.color = fillColor
        val start = if (layoutDirection == LAYOUT_DIRECTION_RTL) width - 2 * unit else 2 * unit
        canvas.drawRect(
            minOf(start, x).toFloat(), (middle - unit).toFloat(), maxOf(start, x).toFloat(), (middle + unit).toFloat(), paint
        )
        knob.setBounds(x - KNOB_HALF * unit, middle - 5 * unit, x + KNOB_HALF * unit, middle + 5 * unit)
        knob.draw(canvas)
    }

    private companion object {
        const val KNOB_HALF = 4
    }
}

/**
 * A setting row: label on the left, a pixel toggle on the right. The whole row is the switch for
 * touch and for screen readers.
 */
class PixelSwitchRow(context: Context, label: String) : LinearLayout(context), Checkable {
    private val labelView: TextView = makeText(context, label, R.dimen.text_body).apply {
        setTextColor(context.getColor(R.color.ink))
    }
    private val toggle = PixelToggle(context)
    private var checkedState = false
    var onCheckedChange: ((Boolean) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isClickable = true
        isFocusable = true
        minimumHeight = context.dimenPx(R.dimen.touch_target)
        addView(labelView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(toggle, LayoutParams(context.pixelUnit() * 16, context.pixelUnit() * 9))
        setOnClickListener {
            performHapticFeedback(Haptics.TAP)
            toggle()
            onCheckedChange?.invoke(checkedState)
        }
    }

    override fun isChecked(): Boolean = checkedState

    override fun setChecked(checked: Boolean) {
        if (checkedState == checked) return
        checkedState = checked
        toggle.setOn(checked, animate = isAttachedToWindow && motionEnabled(context))
        refreshDrawableState()
    }

    override fun toggle() {
        isChecked = !checkedState
    }

    override fun getAccessibilityClassName(): CharSequence = android.widget.Switch::class.java.name

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.isCheckable = true
        info.isChecked = checkedState
    }

    /** The toggle itself: a recessed track and a knob in the frame color that slides; green when on. */
    private class PixelToggle(context: Context) : View(context) {
        private val paint = Paint().apply { isAntiAlias = false }
        private val unit = context.pixelUnit().toFloat()
        private val trackOff = insetFrame(context)
        private val trackOn = insetFrame(context, context.getColor(R.color.green), context.getColor(R.color.green_dark))
        private val knob = PixelFrameDrawable(context).apply {
            fillColor = context.getColor(R.color.frame)
            borderColor = PixelPalette.darken(context.getColor(R.color.frame), 0.5f)
            bevel = 1
        }
        private val onMark = context.getColor(R.color.green)
        private val offMark = context.getColor(R.color.disabled_text)
        private val insetColor = context.getColor(R.color.panel_inset)
        private var position = 0f
        private var on = false
        private var animator: ValueAnimator? = null

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        fun setOn(value: Boolean, animate: Boolean) {
            on = value
            animator?.cancel()
            val target = if (value) 1f else 0f
            if (!animate) {
                position = target
                invalidate()
                return
            }
            animator = ValueAnimator.ofFloat(position, target).apply {
                duration = 160
                interpolator = OvershootInterpolator(1.5f)
                addUpdateListener { position = it.animatedValue as Float; invalidate() }
                start()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val track = if (on) trackOn else trackOff
            track.setBounds(0, 0, width, height)
            track.draw(canvas)
            // ON mark ("I") on the left half, OFF mark ("O") on the right half; the knob covers one.
            val mid = height / 2f
            paint.color = if (on) onMark else offMark
            val markX = floor(width * 0.27f / unit) * unit
            canvas.drawRect(markX, mid - 2 * unit, markX + unit, mid + unit, paint)
            val offX = floor(width * 0.68f / unit) * unit
            canvas.drawRect(offX, mid - 2 * unit, offX + 3 * unit, mid + unit, paint)
            paint.color = if (on) PixelPalette.darken(onMark, 0.6f) else insetColor
            canvas.drawRect(offX + unit, mid - unit, offX + 2 * unit, mid, paint)

            val knobWidth = floor(width * 0.5f / unit) * unit
            val travel = width - knobWidth
            val x = floor(travel * position.coerceIn(-0.1f, 1.1f) / unit) * unit
            knob.setBounds(x.toInt().coerceIn(0, travel.toInt()), 0, (x + knobWidth).toInt().coerceAtMost(width), height)
            knob.draw(canvas)
        }
    }
}

/** Page background: the navy page with a faint diamond lattice of single pixel units. */
class PixelPatternDrawable(context: Context) : Drawable() {
    private val paint = Paint().apply { isAntiAlias = false }
    private val unit = context.pixelUnit().toFloat()
    private val base = context.getColor(R.color.page_background)
    private val dot = context.getColor(R.color.page_pattern)

    override fun draw(canvas: Canvas) {
        val b = bounds
        paint.color = base
        canvas.drawRect(b, paint)
        paint.color = dot
        val step = 8 * unit
        var row = 0
        var y = b.top + 4 * unit
        while (y < b.bottom) {
            var x = b.left + (if (row % 2 == 0) 2 * unit else 6 * unit)
            while (x < b.right) {
                canvas.drawRect(x, y, x + unit, y + unit, paint)
                x += step
            }
            y += step / 2
            row += 1
        }
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}

/**
 * Money HUD strip: slate fill and, along the bottom, a gold rail with rivets over a dark edge and a
 * hard shadow. Three pixel units at the bottom belong to the rail.
 */
class HudDrawable(context: Context) : Drawable() {
    private val paint = Paint().apply { isAntiAlias = false }
    private val unit = context.pixelUnit().toFloat()
    private val fill = context.getColor(R.color.panel)
    private val fillLight = context.getColor(R.color.panel_light)
    private val gold = context.getColor(R.color.gold)
    private val goldDark = context.getColor(R.color.gold_dark)
    private val goldLight = context.getColor(R.color.gold_light)
    private val shadow = context.getColor(R.color.pixel_shadow)

    override fun draw(canvas: Canvas) {
        val b = bounds
        val left = b.left.toFloat()
        val right = b.right.toFloat()
        val bottom = b.bottom.toFloat()
        paint.color = fill
        canvas.drawRect(left, b.top.toFloat(), right, bottom - 3 * unit, paint)
        paint.color = fillLight
        canvas.drawRect(left, b.top.toFloat(), right, b.top + unit, paint)
        paint.color = gold
        canvas.drawRect(left, bottom - 3 * unit, right, bottom - 2 * unit, paint)
        paint.color = goldDark
        canvas.drawRect(left, bottom - 2 * unit, right, bottom - unit, paint)
        paint.color = shadow
        canvas.drawRect(left, bottom - unit, right, bottom, paint)
        // Rivets along the rail.
        var x = left + 4 * unit
        while (x < right - unit) {
            paint.color = goldLight
            canvas.drawRect(x, bottom - 3 * unit, x + unit, bottom - 2 * unit, paint)
            paint.color = shadow
            canvas.drawRect(x, bottom - 2 * unit, x + unit, bottom - unit, paint)
            x += 12 * unit
        }
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}

/**
 * Tab bar background: slate strip under a gold-brown edge, and a gold key that slides to the selected
 * tab. [moveTo] places it; with [animate] it glides there with a small overshoot.
 */
class TabBarDrawable(private val context: Context) : Drawable() {
    private val paint = Paint().apply { isAntiAlias = false }
    private val unit = context.pixelUnit().toFloat()
    private val fill = context.getColor(R.color.panel)
    private val edge = context.getColor(R.color.gold_dark)
    private val highlight = context.getColor(R.color.panel_light)
    private val key = PixelFrameDrawable(context).apply {
        val gold = context.getColor(R.color.gold)
        fillColor = PixelPalette.mix(context.getColor(R.color.panel), gold, 0.16f)
        borderColor = gold
        depth = 2
        depthColor = PixelPalette.darken(gold, 0.55f)
        bevel = 1
        gloss = true
        corner = 2
    }
    private var left = -1f
    private var top = 0f
    private var right = -1f
    private var bottom = 0f
    private var animator: ValueAnimator? = null

    /** Room the key's frame takes inside its bounds: the border above the face... */
    val keyFrameTop: Int get() = unit.toInt()
    /** ...and below it the border plus the key side. A tab's icon and label must stay clear of both. */
    val keyFrameBottom: Int get() = (key.reservedBottom + unit).toInt()

    private var targetLeft = -1f
    private var targetRight = -1f

    fun moveTo(newLeft: Float, newTop: Float, newRight: Float, newBottom: Float, animate: Boolean) {
        // A layout pass that changes nothing must not cut a running slide short.
        if (newLeft == targetLeft && newRight == targetRight && newTop == top && newBottom == bottom) return
        targetLeft = newLeft
        targetRight = newRight
        animator?.cancel()
        top = newTop
        bottom = newBottom
        if (!animate || left < 0f) {
            left = newLeft
            right = newRight
            invalidateSelf()
            return
        }
        val fromLeft = left
        val fromRight = right
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240
            interpolator = OvershootInterpolator(1.1f)
            addUpdateListener {
                val t = it.animatedValue as Float
                left = fromLeft + (newLeft - fromLeft) * t
                right = fromRight + (newRight - fromRight) * t
                invalidateSelf()
            }
            start()
        }
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        paint.color = edge
        canvas.drawRect(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.top + unit, paint)
        paint.color = highlight
        canvas.drawRect(b.left.toFloat(), b.top + unit, b.right.toFloat(), b.top + 2 * unit, paint)
        paint.color = fill
        canvas.drawRect(b.left.toFloat(), b.top + 2 * unit, b.right.toFloat(), b.bottom.toFloat(), paint)
        if (right > left) {
            val snapLeft = (floor(left / unit) * unit).toInt()
            val snapRight = (floor(right / unit) * unit).toInt()
            key.setBounds(snapLeft, top.toInt(), max(snapLeft + 1, snapRight), bottom.toInt())
            key.draw(canvas)
        }
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}

/** Rises one sprite view with a short hop; used when a tab is selected. */
internal fun hop(view: View) {
    if (!motionEnabled(view.context)) return
    view.animate().cancel()
    view.translationY = 0f
    val lift = -view.context.pixelUnit() * 2f
    view.animate().translationY(lift).setDuration(90).setInterpolator(DecelerateInterpolator()).withEndAction {
        view.animate().translationY(0f).setDuration(200).setInterpolator(OvershootInterpolator(3f)).start()
    }.start()
}

/**
 * A horizontal row whose background is a pressable [PixelFrameDrawable] key. While pressed, the
 * children move down with the key face, so the whole card reads as one button.
 */
class PressableRow(context: Context, val frame: PixelFrameDrawable) : LinearLayout(context) {
    init {
        orientation = HORIZONTAL
        background = frame
    }

    override fun dispatchDraw(canvas: Canvas) {
        val dx = frame.pushOffsetX
        val dy = frame.pushOffsetY
        if (dx != 0f || dy != 0f) {
            canvas.save()
            canvas.translate(dx, dy)
            super.dispatchDraw(canvas)
            canvas.restore()
        } else {
            super.dispatchDraw(canvas)
        }
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        invalidate()
    }
}
