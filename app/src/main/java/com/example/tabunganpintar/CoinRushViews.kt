package com.example.tabunganpintar

import android.animation.TimeAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// Decoration for Kejar Koin (Praktek 5). Both views are extra layers inside the screen's FrameLayout; the
// background ImageView, the target, the score and the timer stay as the course builds them.

/**
 * The sky in front of Kejar Koin's background ImageView: twinkling pixel stars, faint coins falling
 * slowly (the "hujan koin"), and a skyline with lit windows along the bottom. Without motion everything
 * stands still. It never takes touches and is hidden from screen readers.
 */
class RushSkyView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val paint = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
    private val unit = context.pixelUnit().toFloat()
    private val sparkle = context.getColor(R.color.rush_sky_sparkle)
    private val skyline = context.getColor(R.color.rush_skyline)
    private val window = context.getColor(R.color.rush_window)
    private val motion = motionEnabled(context)

    private class Star(val x: Float, val y: Float, val big: Boolean, val phase: Float, val speed: Float)
    private class Faller(val x: Float, val startY: Float, val speed: Float, val cell: Float, val phase: Float)
    private class Building(val left: Float, val right: Float, val top: Float, val windows: List<Pair<Float, Float>>)

    private var stars: List<Star> = emptyList()
    private var fallers: List<Faller> = emptyList()
    private var buildings: List<Building> = emptyList()
    private var clock: TimeAnimator? = null
    private var time = 0f

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        isClickable = false
        isFocusable = false
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        // The same sky for the same screen size, so it does not jump on a relayout.
        val random = Random(w * 31 + h)
        fun snap(value: Float) = floor(value / unit) * unit
        stars = List(STAR_COUNT) {
            Star(snap(random.nextFloat() * w), snap(random.nextFloat() * h * 0.72f), random.nextInt(4) == 0,
                random.nextFloat() * 6.3f, 1.2f + random.nextFloat() * 2.4f)
        }
        fallers = List(FALLER_COUNT) {
            Faller(snap(random.nextFloat() * (w - COIN_SIZE * 2 * unit)), random.nextFloat() * h,
                resources.displayMetrics.density * (14f + random.nextFloat() * 18f),
                unit * (if (random.nextBoolean()) 1f else 2f), random.nextFloat() * 6f)
        }
        val list = mutableListOf<Building>()
        var x = -random.nextInt(4) * unit
        while (x < w) {
            val width = snap((8 + random.nextInt(12)) * unit)
            val top = snap(h - h * (0.05f + random.nextFloat() * 0.11f))
            val windows = mutableListOf<Pair<Float, Float>>()
            var wy = top + 3 * unit
            while (wy < h - 3 * unit) {
                var wx = x + 2 * unit
                while (wx < x + width - 3 * unit) {
                    if (random.nextInt(3) == 0) windows += wx to wy
                    wx += 3 * unit
                }
                wy += 4 * unit
            }
            list += Building(x, x + width, top, windows)
            x += width + random.nextInt(2) * unit
        }
        buildings = list
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!motion) return
        clock = TimeAnimator().apply {
            setTimeListener { _, total, _ ->
                time = total / 1_000f
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        clock?.cancel()
        clock = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val h = height.toFloat()
        for (star in stars) {
            val glow = if (motion) 0.5f + 0.5f * sin(time * star.speed + star.phase) else 0.7f
            paint.color = ColorUtils.setAlphaComponent(sparkle, (60 + 170 * glow).toInt())
            canvas.drawRect(star.x, star.y, star.x + unit, star.y + unit, paint)
            if (star.big && glow > 0.6f) {
                canvas.drawRect(star.x - unit, star.y, star.x, star.y + unit, paint)
                canvas.drawRect(star.x + unit, star.y, star.x + 2 * unit, star.y + unit, paint)
                canvas.drawRect(star.x, star.y - unit, star.x + unit, star.y, paint)
                canvas.drawRect(star.x, star.y + unit, star.x + unit, star.y + 2 * unit, paint)
            }
        }
        for (faller in fallers) {
            val size = COIN_SIZE * faller.cell
            val span = h + size
            val y = floor((((faller.startY + faller.speed * time) % span) - size) / unit) * unit
            val frame = if (motion) SPIN[((time * 5f + faller.phase).toInt()) % SPIN.size] else 0
            Sprites.COIN_FRAMES[frame].draw(canvas, paint, faller.x, y, faller.cell) { key ->
                PixelPalette.color(key)?.let { ColorUtils.setAlphaComponent(it, FALLER_ALPHA) }
            }
        }
        for (building in buildings) {
            paint.color = skyline
            canvas.drawRect(building.left, building.top, building.right, h, paint)
            // A stepped roof corner, one pixel unit in.
            canvas.drawRect(building.left + unit, building.top - unit, building.right - unit, building.top, paint)
            paint.color = window
            for ((wx, wy) in building.windows) canvas.drawRect(wx, wy, wx + unit, wy + 2 * unit, paint)
        }
    }

    private companion object {
        const val STAR_COUNT = 44
        const val FALLER_COUNT = 7
        const val FALLER_ALPHA = 70
        const val COIN_SIZE = 7
        val SPIN = intArrayOf(0, 1, 2, 3, 2, 1)
    }
}

/**
 * Drawn behind the Kejar Koin coin, inside its touch target: a pulsing dithered gold glow, and a ring of
 * pixel lights that go out one by one until the coin jumps elsewhere (the 1.5 seconds of the course's
 * optional extra). The lights turn orange, then red, as time runs out. Without motion only the glow is
 * drawn, still.
 */
class RushHaloView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val paint = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
    private val unit = context.pixelUnit().toFloat()
    private val motion = motionEnabled(context)
    private var clock: TimeAnimator? = null
    private var startedAt = 0L
    private var lifeMillis = 1L
    private var frozenFraction = -1f

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        isClickable = false
    }

    /** The coin has just appeared: all lights on, going out over [millis]. */
    fun restart(millis: Long) {
        startedAt = SystemClock.uptimeMillis()
        lifeMillis = millis.coerceAtLeast(1L)
        frozenFraction = -1f
        if (motion && clock == null && isAttachedToWindow) startClock()
        invalidate()
    }

    /** Pause: the lights stop where they are. */
    fun freeze() {
        frozenFraction = fractionLeft()
        clock?.cancel()
        clock = null
        invalidate()
    }

    private fun fractionLeft(): Float {
        if (frozenFraction >= 0f) return frozenFraction
        if (startedAt == 0L) return 1f
        return (1f - (SystemClock.uptimeMillis() - startedAt).toFloat() / lifeMillis).coerceIn(0f, 1f)
    }

    private fun startClock() {
        clock = TimeAnimator().apply {
            setTimeListener { _, _, _ -> invalidate() }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (motion && frozenFraction < 0f) startClock()
    }

    override fun onDetachedFromWindow() {
        clock?.cancel()
        clock = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) / 2f - unit
        if (radius <= 2 * unit) return
        val now = SystemClock.uptimeMillis() / 1_000f
        // Glow: half the cells inside, a sparse quarter near the edge; it breathes while motion is on.
        val pulse = if (motion && frozenFraction < 0f) 0.85f + 0.15f * sin(now * 6f) else 1f
        val glowRadius = radius * 0.92f * pulse
        val cells = (glowRadius / unit).toInt() + 1
        for (gy in -cells..cells) {
            for (gx in -cells..cells) {
                val d = sqrt((gx * gx + gy * gy).toFloat()) * unit
                if (d > glowRadius) continue
                val inner = d < glowRadius * 0.6f
                if (if (inner) (gx + gy) and 1 != 0 else (gx + 2 * gy) and 3 != 0) continue
                paint.color = ColorUtils.setAlphaComponent(PixelPalette.ART_GOLD, if (inner) 90 else 60)
                val x = floor(cx + gx * unit - unit / 2f)
                val y = floor(cy + gy * unit - unit / 2f)
                canvas.drawRect(x, y, x + unit, y + unit, paint)
            }
        }
        if (!motion) return
        // Timer ring: RING_LIGHTS squares clockwise from the top; the last ones lit are the first to go.
        val left = fractionLeft()
        val lit = kotlin.math.ceil(left * RING_LIGHTS).toInt()
        val litColor = when {
            left > 0.5f -> PixelPalette.ART_GOLD_LIGHT
            left > 0.25f -> PixelPalette.ART_ORANGE
            else -> PixelPalette.ART_RED
        }
        val size = max(unit, floor(radius / 9f / unit) * unit + unit)
        val ringRadius = radius - size / 2f
        for (i in 0 until RING_LIGHTS) {
            val angle = -PI / 2 + 2 * PI * i / RING_LIGHTS
            val x = floor((cx + cos(angle) * ringRadius - size / 2f).toFloat() / unit) * unit
            val y = floor((cy + sin(angle) * ringRadius - size / 2f).toFloat() / unit) * unit
            paint.color = if (i < lit) litColor else ColorUtils.setAlphaComponent(PixelPalette.ART_SHADOW, 90)
            canvas.drawRect(x, y, x + size, y + size, paint)
        }
    }

    private companion object {
        const val RING_LIGHTS = 12
    }
}
