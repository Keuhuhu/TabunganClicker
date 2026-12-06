package com.example.tabunganpintar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.floor
import kotlin.math.min

/**
 * Pixel-art piggy bank standing on a coin pile, drawn from [Sprites] in whole screen pixels so it stays
 * sharp at any size. Layers, back to front: coin pile, legs, body (which breathes one pixel down and
 * up), eyes, the coin spinning above the slot, and twinkles.
 *
 * Idle life: breathing, blinking, a spinning coin and twinkles. [react] shows happy eyes for a moment
 * after a tap. With motion off it stands still with open eyes.
 */
class PiggyBankView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    private val pixel = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
    private val pressedFilter = PorterDuffColorFilter(0xFFC8C8C8.toInt(), PorterDuff.Mode.MULTIPLY)
    private val shadowColor = PixelPalette.ART_SHADOW
    private val twinkleColor = PixelPalette.ART_GOLD_LIGHT

    private var bob = 0
    private var blinking = false
    private var tick = 0
    private var nextBlinkTick = 20
    private var happyUntil = 0L
    private var coinFrame = 0
    private val idleTick = object : Runnable {
        override fun run() {
            if (!isAttachedToWindow) return
            if (motionEnabled(context)) {
                tick += 1
                bob = (tick / 6) % 2
                blinking = tick == nextBlinkTick
                if (tick > nextBlinkTick) nextBlinkTick = tick + 18 + (Math.random() * 22).toInt()
                coinFrame = COIN_SPIN[tick % COIN_SPIN.size]
                invalidate()
            } else if (bob != 0 || blinking || coinFrame != 0) {
                bob = 0
                blinking = false
                coinFrame = 0
                invalidate()
            }
            postDelayed(this, IDLE_TICK_MS)
        }
    }

    init {
        isClickable = true
        isFocusable = true
        contentDescription = context.getString(R.string.piggy_default_description)
    }

    /** Happy eyes for a short moment; call on every tap. */
    fun react() {
        if (!motionEnabled(context)) return
        happyUntil = SystemClock.uptimeMillis() + HAPPY_MS
        invalidate()
        removeCallbacks(endHappy)
        postDelayed(endHappy, HAPPY_MS)
    }

    private val endHappy = Runnable { invalidate() }

    /** Cell size in screen pixels and the grid's top-left, for a view of the given size. */
    private fun fit(viewWidth: Int, viewHeight: Int): Triple<Float, Float, Float> {
        val cell = floor(min(viewWidth.toFloat() / Sprites.PIG_GRID_WIDTH, viewHeight.toFloat() / Sprites.PIG_GRID_HEIGHT))
            .coerceAtLeast(1f)
        val left = floor((viewWidth - Sprites.PIG_GRID_WIDTH * cell) / 2f)
        val top = floor((viewHeight - Sprites.PIG_GRID_HEIGHT * cell) / 2f)
        return Triple(cell, left, top)
    }

    /** Y, within a view of the given size, where the coin pile meets the floor. Used to align the stage horizon. */
    fun floorY(viewWidth: Int, viewHeight: Int): Float {
        val (cell, _, top) = fit(viewWidth, viewHeight)
        return top + Sprites.PIG_FLOOR_ROW * cell
    }

    /** Center of the floating coin above the slot, in this view's coordinates: where tap coins burst from. */
    fun slotPoint(): PointF {
        val (cell, left, top) = fit(width, height)
        val coin = Sprites.COIN0
        return PointF(
            left + (Sprites.PIG_COIN_X + coin.width / 2f) * cell,
            top + (Sprites.PIG_COIN_Y + coin.height / 2f) * cell
        )
    }

    /** Center of the pig's body, in this view's coordinates. */
    fun bodyCenter(): PointF {
        val (cell, left, top) = fit(width, height)
        return PointF(left + Sprites.PIG_GRID_WIDTH / 2f * cell, top + (Sprites.PIG_BODY_TOP + 9) * cell)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(idleTick)
        post(idleTick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(idleTick)
        removeCallbacks(endHappy)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val (cell, left, top) = fit(width, height)

        Sprites.PIG_PILE.draw(canvas, pixel, left, top + Sprites.PIG_PILE_TOP * cell, cell)

        // While a finger is down the bank darkens slightly, so a tap is acknowledged even with motion off.
        pixel.colorFilter = if (isPressed) pressedFilter else null
        Sprites.PIG_LEGS.draw(canvas, pixel, left, top + Sprites.PIG_LEGS_TOP * cell, cell)
        val bodyTop = top + (Sprites.PIG_BODY_TOP + bob) * cell
        Sprites.PIG_BODY.draw(canvas, pixel, left, bodyTop, cell)
        val eyes = when {
            SystemClock.uptimeMillis() < happyUntil -> Sprites.PIG_EYES_HAPPY
            blinking -> Sprites.PIG_EYES_BLINK
            else -> Sprites.PIG_EYES_OPEN
        }
        val eyeLeft = if (eyes === Sprites.PIG_EYES_HAPPY) Sprites.PIG_EYE_X - 1 else Sprites.PIG_EYE_X
        eyes.draw(canvas, pixel, left + eyeLeft * cell, top + (Sprites.PIG_EYE_Y + bob) * cell, cell)
        pixel.colorFilter = null

        // The coin above the slot spins in place and bobs against the body.
        val coin = Sprites.COIN_FRAMES[coinFrame]
        val coinLeft = left + (Sprites.PIG_COIN_X + (Sprites.COIN0.width - coin.width) / 2) * cell
        coin.draw(canvas, pixel, coinLeft, top + (Sprites.PIG_COIN_Y + 1 - bob) * cell, cell, shadowColor)

        // Twinkles: a small plus that hops between three spots on the pig and the pile.
        if (motionEnabled(context)) {
            val spot = TWINKLES[(tick / 5) % TWINKLES.size]
            val phase = tick % 5
            pixel.color = twinkleColor
            val x = left + spot[0] * cell
            val y = top + spot[1] * cell
            canvas.drawRect(x, y, x + cell, y + cell, pixel)
            if (phase in 1..3) {
                canvas.drawRect(x - cell, y, x, y + cell, pixel)
                canvas.drawRect(x + cell, y, x + 2 * cell, y + cell, pixel)
                canvas.drawRect(x, y - cell, x + cell, y, pixel)
                canvas.drawRect(x, y + cell, x + cell, y + 2 * cell, pixel)
            }
        }
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        invalidate()
    }

    private companion object {
        const val IDLE_TICK_MS = 120L
        const val HAPPY_MS = 260L
        val COIN_SPIN = intArrayOf(0, 0, 0, 0, 0, 1, 2, 3, 2, 1)
        /** Twinkle spots in grid cells: on the back, on the left coin stack, on the right coin stack. */
        val TWINKLES = arrayOf(intArrayOf(6, 12), intArrayOf(2, 26), intArrayOf(26, 27))
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
