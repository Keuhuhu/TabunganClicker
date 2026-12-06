package com.example.tabunganpintar

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max

/**
 * Three-reel pixel slot machine for the Judi tab: a lit JACKPOT marquee, a maroon cabinet with chase
 * lights around the reels, drum-shaded reels behind glass, and a lever that is pulled on every spin.
 *
 * This is presentation only: the game decides the result first (IncrementalGame.gamble), and [spin]
 * just rolls the reels to symbols that show that result. Three sevens = jackpot, three matching
 * symbols = a win, anything else = a loss. Losing symbols are picked at random; near misses are not staged.
 *
 * With motion off, [spin] shows the final symbols at once and calls back immediately.
 */
class SlotMachineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    enum class Outcome { JACKPOT, WIN, LOSS }

    private class Symbol(val rows: Array<String>, val outline: Int, val main: Int, val light: Int, val accent: Int)

    private val symbols = arrayOf(
        // 0: seven (jackpot).
        Symbol(
            arrayOf("ooooooooo", "oaaaaaaao", "obbbbbbao", "ooooooaao", "....oaao.", "...oaao..", "...oaao..", "..oaao...", "..oooo..."),
            0xFF5A1020.toInt(), 0xFFFF4D5E.toInt(), 0xFFFF9AA5.toInt(), 0
        ),
        // 1: coin.
        Symbol(
            arrayOf("..ooooo..", ".oaaaaao.", "oabbaaaao", "oabaacaao", "oaaacaaao", "oaaacaaao", "oaaaaaaao", ".oaaaaao.", "..ooooo.."),
            0xFF8B6725.toInt(), 0xFFFFD55A.toInt(), 0xFFFFF1A4.toInt(), 0xFFE5A92F.toInt()
        ),
        // 2: heart.
        Symbol(
            arrayOf(".........", ".oo...oo.", "oaboooaao", "oabaaaaao", "oaaaaaaao", ".oaaaaao.", "..oaaao..", "...oao...", "....o...."),
            0xFF5A1838.toInt(), 0xFFFF6FA8.toInt(), 0xFFFFC0D8.toInt(), 0
        ),
        // 3: diamond.
        Symbol(
            arrayOf(".........", "..ooooo..", ".obbaaao.", "obbaaaaao", ".oaaaaao.", "..oaaao..", "...oao...", "....o....", "........."),
            0xFF134A5A.toInt(), 0xFF62DDF2.toInt(), 0xFFD6F8FF.toInt(), 0
        ),
        // 4: star.
        Symbol(
            arrayOf("....o....", "...oao...", "oooobaooo", "oabbaaaao", ".oaaaaao.", "..oaaao..", ".oaaoaao.", ".oao.oao.", ".oo...oo."),
            0xFF3E2A6E.toInt(), 0xFFC49BFF.toInt(), 0xFFEBDDFF.toInt(), 0
        ),
        // 5: bell.
        Symbol(
            arrayOf("....o....", "...oao...", "..obaao..", "..obaao..", ".obaaaao.", ".obaaaao.", "oaaaaaaao", "ooooooooo", "...oco..."),
            0xFF6B4A12.toInt(), 0xFFFFB93E.toInt(), 0xFFFFE39A.toInt(), 0xFF3A2A0A.toInt()
        )
    )

    /** Symbol order on each reel; different per reel so the reels do not move in lockstep. */
    private val strips = arrayOf(
        intArrayOf(0, 1, 2, 3, 4, 5, 1, 3, 2, 5, 4, 1),
        intArrayOf(3, 5, 1, 0, 2, 4, 3, 1, 5, 2, 1, 4),
        intArrayOf(5, 2, 4, 1, 3, 0, 2, 5, 1, 4, 3, 1)
    )

    private val unit = context.pixelUnit().toFloat()
    private val paint = Paint().apply { isAntiAlias = false }
    private val textPaint = Paint().apply {
        isAntiAlias = true
        typeface = pixelFont(context)
        textAlign = Paint.Align.CENTER
    }
    private val cabinetColor = 0xFF3A1622.toInt()
    private val cabinetLight = 0xFF55212F.toInt()
    private val trimColor = PixelPalette.ART_GOLD_DARK
    private val marqueeColor = 0xFF5A1020.toInt()
    private val marqueeText = PixelPalette.ART_GOLD
    private val reelColor = PixelPalette.ART_CREAM
    private val reelShadeColor = 0xFFB8AC90.toInt()
    private val reelBorderColor = PixelPalette.ART_SHADOW
    private val reelLitColor = PixelPalette.ART_GOLD_LIGHT
    private val leverSlotColor = 0xFF160A0E.toInt()
    private val leverStickColor = 0xFF9AA3AD.toInt()
    private val leverKnobColor = PixelPalette.ART_RED
    private val leverKnobLight = 0xFFFF9A92.toInt()
    private val shadowColor = PixelPalette.ART_SHADOW
    private var leverPull = 0f
    private var leverAnimator: ValueAnimator? = null
    private val lightOffColor = 0xFF3A2A12.toInt()
    private val lightOnColor = PixelPalette.ART_GOLD
    // Marquee words, from string resources so they follow the app language.
    private val marqueeIdle = context.getString(R.string.slot_marquee_idle)
    private val marqueeWin = context.getString(R.string.slot_marquee_win)
    private val marqueeJackpot = context.getString(R.string.slot_marquee_jackpot)
    private val lightHotColor = 0xFFFFFFFF.toInt()
    private val winLineColor = PixelPalette.ART_ORANGE

    /** Reel positions measured in symbols along each strip. */
    private val positions = floatArrayOf(0f, 4f, 2f)
    private val starts = FloatArray(3)
    private val finals = FloatArray(3)
    private val stopped = BooleanArray(3) { true }
    private var animator: ValueAnimator? = null

    private var lightPhase = 0
    private var lightMode = LightMode.IDLE
    private var lightModeUntil = 0L
    private var winLine = false
    private var winLineBlink = false

    private enum class LightMode { IDLE, SPIN, WIN, JACKPOT, LOSS }

    /** Total time from [spin] to the last reel settling, for holding the money HUD. */
    val spinDurationMillis: Long get() = stopTime(2) + SETTLE_MS

    private val lightTick = object : Runnable {
        override fun run() {
            if (!isAttachedToWindow) return
            val now = android.os.SystemClock.uptimeMillis()
            if (lightMode != LightMode.IDLE && lightMode != LightMode.SPIN && now > lightModeUntil) {
                lightMode = LightMode.IDLE
                winLineBlink = false
            }
            val motion = motionEnabled(context)
            if (motion) {
                lightPhase += 1
                invalidate()
            }
            val delay = when {
                !motion -> 400L
                lightMode == LightMode.IDLE -> 380L
                lightMode == LightMode.LOSS -> 200L
                else -> 70L
            }
            postDelayed(this, delay)
        }
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(lightTick)
        post(lightTick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(lightTick)
        leverAnimator?.cancel()
        animator?.removeAllListeners()
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    /**
     * Rolls the reels to show [outcome]. [onReelStop] fires as each reel lands (0, 1, 2) and [onDone]
     * after the last one settles. A new spin replaces one still running; the old callbacks are dropped.
     */
    fun spin(outcome: Outcome, onReelStop: (Int) -> Unit, onDone: () -> Unit) {
        val targets = targetsFor(outcome)
        animator?.removeAllListeners()
        animator?.cancel()
        winLine = false
        winLineBlink = false
        if (!motionEnabled(context)) {
            for (i in 0..2) {
                positions[i] = indexOf(i, targets[i], floor(positions[i]).toInt()).toFloat()
                stopped[i] = true
            }
            finishSpin(outcome)
            invalidate()
            onDone()
            return
        }
        pullLever()
        for (i in 0..2) {
            starts[i] = positions[i]
            // At least two full turns plus a bit more for each later reel, landing exactly on the target.
            val minimum = floor(positions[i]).toInt() + strips[i].size * (2 + i)
            finals[i] = indexOf(i, targets[i], minimum).toFloat()
            stopped[i] = false
        }
        lightMode = LightMode.SPIN
        val total = spinDurationMillis
        animator = ValueAnimator.ofFloat(0f, total.toFloat()).apply {
            duration = total
            interpolator = LinearInterpolator()
            addUpdateListener { animation ->
                val t = animation.animatedValue as Float
                for (i in 0..2) {
                    val stopAt = stopTime(i).toFloat()
                    if (t < stopAt) {
                        val x = t / stopAt
                        val ease = 1f - (1f - x) * (1f - x) * (1f - x)
                        positions[i] = starts[i] + (finals[i] - starts[i]) * ease
                    } else {
                        // Landing wobble: a small overshoot that settles.
                        val x = ((t - stopAt) / SETTLE_MS).coerceIn(0f, 1f)
                        positions[i] = finals[i] + 0.16f * (1f - x) * cos(x * PI.toFloat())
                        if (!stopped[i]) {
                            stopped[i] = true
                            onReelStop(i)
                        }
                    }
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    for (i in 0..2) {
                        positions[i] = finals[i]
                        if (!stopped[i]) {
                            stopped[i] = true
                            onReelStop(i)
                        }
                    }
                    animator = null
                    finishSpin(outcome)
                    invalidate()
                    onDone()
                }
            })
            start()
        }
    }

    /** The lever drops fast and springs back. */
    private fun pullLever() {
        leverAnimator?.cancel()
        leverAnimator = ValueAnimator.ofFloat(0f, 1f, 0f).apply {
            duration = 520
            addUpdateListener {
                leverPull = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun finishSpin(outcome: Outcome) {
        val now = android.os.SystemClock.uptimeMillis()
        winLine = outcome != Outcome.LOSS
        winLineBlink = winLine
        lightMode = when (outcome) {
            Outcome.JACKPOT -> LightMode.JACKPOT
            Outcome.WIN -> LightMode.WIN
            Outcome.LOSS -> LightMode.LOSS
        }
        lightModeUntil = now + if (outcome == Outcome.JACKPOT) 2_600L else 1_200L
    }

    /** Center of reel [index]'s payline symbol, in this view's coordinates. */
    fun reelCenter(index: Int): PointF {
        val g = geometry()
        return PointF(g.reelsLeft + index * (g.reelWidth + g.gap) + g.reelWidth / 2f, g.reelsTop + g.reelHeight / 2f)
    }

    private fun stopTime(index: Int): Long = FIRST_STOP_MS + index * NEXT_STOP_MS

    private fun targetsFor(outcome: Outcome): IntArray {
        val random = java.util.Random()
        return when (outcome) {
            Outcome.JACKPOT -> intArrayOf(0, 0, 0)
            Outcome.WIN -> (1 + random.nextInt(symbols.size - 1)).let { intArrayOf(it, it, it) }
            Outcome.LOSS -> {
                var picks: IntArray
                do {
                    picks = IntArray(3) { random.nextInt(symbols.size) }
                } while (picks[0] == picks[1] && picks[1] == picks[2])
                picks
            }
        }
    }

    /** The first position at or after [from] where reel [reel] shows [symbol]. */
    private fun indexOf(reel: Int, symbol: Int, from: Int): Int {
        val strip = strips[reel]
        var position = from
        while (strip[Math.floorMod(position, strip.size)] != symbol) position += 1
        return position
    }

    private class Geometry(
        val lightBand: Float,
        val reelsLeft: Float,
        val reelsTop: Float,
        val reelWidth: Float,
        val reelHeight: Float,
        val gap: Float,
        /** Bottom of the marquee sign and left edge of the lever column. */
        val marqueeBottom: Float,
        val leverLeft: Float
    )

    private fun geometry(): Geometry {
        val lightBand = 4 * unit
        val gap = 3 * unit
        val marqueeBottom = paddingTop + snap((height - paddingTop - paddingBottom) * 0.2f).coerceAtLeast(9 * unit)
        val leverLeft = width - paddingRight - LEVER_UNITS * unit
        val left = paddingLeft + lightBand + unit
        val right = leverLeft - lightBand - unit
        val top = marqueeBottom + lightBand + unit
        val bottom = height - paddingBottom - lightBand - unit
        val reelWidth = snap((right - left - 2 * gap) / 3f)
        return Geometry(lightBand, left, top, reelWidth, snap(bottom - top), gap, marqueeBottom, leverLeft)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val g = geometry()
        val left = paddingLeft.toFloat()
        val top = paddingTop.toFloat()
        val right = g.leverLeft
        val bottom = height.toFloat() - paddingBottom
        val motion = motionEnabled(context)

        drawMarquee(canvas, left, top, right, g.marqueeBottom, motion)

        // Cabinet: maroon body with a gold trim line and a lighter top edge.
        paint.color = cabinetColor
        canvas.drawRect(left, g.marqueeBottom, right, bottom, paint)
        paint.color = cabinetLight
        canvas.drawRect(left, g.marqueeBottom, right, g.marqueeBottom + unit, paint)
        paint.color = trimColor
        canvas.drawRect(left + unit, g.marqueeBottom + g.lightBand - unit, right - unit, g.marqueeBottom + g.lightBand, paint)
        canvas.drawRect(left + unit, bottom - g.lightBand, right - unit, bottom - g.lightBand + unit, paint)
        drawLights(canvas, left, g.marqueeBottom, right, bottom, g.lightBand)

        // Each reel shows the payline symbol in full plus half of the symbols above and below.
        val cell = g.reelHeight / 2f
        val lit = winLine && lightMode != LightMode.IDLE && motion && (lightPhase / 2) % 2 == 0
        for (i in 0..2) {
            val reelLeft = g.reelsLeft + i * (g.reelWidth + g.gap)
            val reelRight = reelLeft + g.reelWidth
            val reelBottom = g.reelsTop + g.reelHeight
            paint.color = reelBorderColor
            canvas.drawRect(reelLeft - unit, g.reelsTop - unit, reelRight + unit, reelBottom + unit, paint)
            paint.color = reelColor
            canvas.drawRect(reelLeft, g.reelsTop, reelRight, reelBottom, paint)
            val centerY = g.reelsTop + g.reelHeight / 2f
            if (lit) {
                // Winning payline cells glow while the lights celebrate.
                paint.color = reelLitColor
                canvas.drawRect(reelLeft, snap(centerY - cell / 2f), reelRight, snap(centerY + cell / 2f), paint)
            }
            canvas.save()
            canvas.clipRect(reelLeft, g.reelsTop, reelRight, reelBottom)
            val position = positions[i]
            val base = floor(position).toInt()
            val fraction = position - base
            // A reel still spinning fast is drawn half-transparent with a ghost copy above: motion blur.
            val blur = !stopped[i] && animator != null
            for (k in -2..2) {
                val symbol = strips[i][Math.floorMod(base + k, strips[i].size)]
                val y = snap(centerY - (k - fraction) * cell)
                if (blur) {
                    drawSymbol(canvas, symbols[symbol], reelLeft + g.reelWidth / 2f, y - snap(cell / 4f), cell, 70)
                    drawSymbol(canvas, symbols[symbol], reelLeft + g.reelWidth / 2f, y, cell, 170)
                } else {
                    drawSymbol(canvas, symbols[symbol], reelLeft + g.reelWidth / 2f, y, cell, 255)
                }
            }
            drawDrumShade(canvas, reelLeft, g.reelsTop, reelRight, reelBottom)
            // Glass glare: a faint vertical streak near the left edge.
            paint.color = 0x30FFFFFF
            canvas.drawRect(reelLeft + 2 * unit, g.reelsTop + 3 * unit, reelLeft + 3 * unit, reelBottom - 3 * unit, paint)
            canvas.restore()
        }

        // Payline markers, and the lit line across all three reels on a win.
        val lineY = snap(g.reelsTop + g.reelHeight / 2f)
        paint.color = winLineColor
        canvas.drawRect(g.reelsLeft - g.lightBand, lineY - unit, g.reelsLeft - unit, lineY + unit, paint)
        val reelsRight = g.reelsLeft + 3 * g.reelWidth + 2 * g.gap
        canvas.drawRect(reelsRight + unit, lineY - unit, reelsRight + g.lightBand, lineY + unit, paint)
        val lineVisible = winLine && (!winLineBlink || (lightPhase / 2) % 2 == 0 || !motion)
        if (lineVisible) {
            paint.alpha = 170
            canvas.drawRect(g.reelsLeft, lineY - unit / 2f, reelsRight, lineY + unit / 2f, paint)
            paint.alpha = 255
        }

        drawLever(canvas, g.leverLeft, g.marqueeBottom, bottom)
    }

    /** Lit sign: dark red panel, gold border, chasing bulbs along its edge and the JACKPOT title. */
    private fun drawMarquee(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, motion: Boolean) {
        paint.color = trimColor
        canvas.drawRect(left + unit, top, right - unit, bottom, paint)
        canvas.drawRect(left, top + unit, right, bottom - unit, paint)
        paint.color = marqueeColor
        canvas.drawRect(left + unit, top + unit, right - unit, bottom - unit, paint)
        // Bulbs along the top and bottom edges of the sign.
        val step = 4 * unit
        var x = left + 2 * unit
        var n = 0
        while (x + unit < right - unit) {
            val on = !motion || (n + lightPhase) % 3 == 0
            paint.color = if (on) lightOnColor else lightOffColor
            canvas.drawRect(x, top + unit, x + unit, top + 2 * unit, paint)
            paint.color = if (!motion || (n + lightPhase + 1) % 3 == 0) lightOnColor else lightOffColor
            canvas.drawRect(x, bottom - 2 * unit, x + unit, bottom - unit, paint)
            x += step
            n += 1
        }
        val label = when {
            lightMode == LightMode.JACKPOT -> marqueeJackpot
            lightMode == LightMode.WIN -> marqueeWin
            else -> marqueeIdle
        }
        val hot = motion && (lightMode == LightMode.JACKPOT || lightMode == LightMode.WIN) && lightPhase % 2 == 0
        val available = bottom - top - 5 * unit
        textPaint.textSize = available.coerceAtLeast(unit * 3)
        while (textPaint.measureText(label) > (right - left) - 10 * unit && textPaint.textSize > unit * 2) {
            textPaint.textSize -= unit / 2
        }
        val baseline = top + (bottom - top) / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        val cx = (left + right) / 2f
        val px = (textPaint.textSize / 8f).coerceAtLeast(1f)
        textPaint.color = shadowColor
        canvas.drawText(label, cx + px, baseline + px, textPaint)
        textPaint.color = if (hot) lightHotColor else marqueeText
        canvas.drawText(label, cx, baseline, textPaint)
    }

    /** Darker dithered rows at the top and bottom of a reel, so the strip reads as a curved drum. */
    private fun drawDrumShade(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        paint.color = reelShadeColor
        canvas.drawRect(left, top, right, top + unit, paint)
        canvas.drawRect(left, bottom - unit, right, bottom, paint)
        var x = left
        var i = 0
        while (x < right) {
            if (i % 2 == 0) {
                canvas.drawRect(x, top + unit, x + unit, top + 2 * unit, paint)
                canvas.drawRect(x, bottom - 2 * unit, x + unit, bottom - unit, paint)
            }
            if (i % 4 == 1) {
                canvas.drawRect(x, top + 2 * unit, x + unit, top + 3 * unit, paint)
                canvas.drawRect(x, bottom - 3 * unit, x + unit, bottom - 2 * unit, paint)
            }
            x += unit
            i += 1
        }
    }

    /** The lever: a dark slot on the cabinet's side, a steel stick and a red ball that drops when pulled. */
    private fun drawLever(canvas: Canvas, left: Float, top: Float, bottom: Float) {
        val slotLeft = left + unit
        val slotRight = left + 3 * unit
        val slotTop = top + 6 * unit
        val slotBottom = bottom - 6 * unit
        paint.color = cabinetColor
        canvas.drawRect(left, slotTop - 2 * unit, left + 4 * unit, slotBottom + 2 * unit, paint)
        paint.color = leverSlotColor
        canvas.drawRect(slotLeft, slotTop, slotRight, slotBottom, paint)
        val travel = snap((slotBottom - slotTop) * 0.55f)
        val pivotY = snap(slotTop + travel * leverPull.coerceIn(0f, 1f))
        val knobTop = (pivotY - 8 * unit).coerceAtLeast(top)
        paint.color = leverStickColor
        canvas.drawRect(slotLeft + unit / 2, knobTop + 3 * unit, slotRight - unit / 2, pivotY + 2 * unit, paint)
        // Ball knob, 4×4 units with a light corner and a hard shadow.
        val knobLeft = slotLeft - unit
        paint.color = shadowColor
        canvas.drawRect(knobLeft + unit, knobTop + unit, knobLeft + 5 * unit, knobTop + 5 * unit, paint)
        paint.color = leverKnobColor
        canvas.drawRect(knobLeft + unit, knobTop, knobLeft + 3 * unit, knobTop + 4 * unit, paint)
        canvas.drawRect(knobLeft, knobTop + unit, knobLeft + 4 * unit, knobTop + 3 * unit, paint)
        paint.color = leverKnobLight
        canvas.drawRect(knobLeft + unit, knobTop + unit, knobLeft + 2 * unit, knobTop + 2 * unit, paint)
    }

    /** A row of bulbs along the top and bottom bands; their pattern follows the current mode. */
    private fun drawLights(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, band: Float) {
        val bulb = 2 * unit
        val step = 5 * unit
        val count = max(1, ((right - left - band) / step).toInt())
        val motion = motionEnabled(context)
        for (row in 0..1) {
            val y = if (row == 0) top + unit else bottom - unit - bulb
            for (n in 0 until count) {
                val x = snap(left + band / 2f + n * step)
                val index = if (row == 0) n else count - 1 - n
                paint.color = when {
                    !motion -> lightOnColor
                    lightMode == LightMode.JACKPOT -> if ((index + lightPhase) % 2 == 0) lightHotColor else lightOnColor
                    lightMode == LightMode.LOSS -> if (lightPhase % 2 == 0) lightOffColor else 0xFF6B4A1E.toInt()
                    lightMode == LightMode.IDLE -> if ((index + lightPhase) % 4 == 0) lightOnColor else lightOffColor
                    else -> if ((index + lightPhase) % 3 == 0) lightOnColor else lightOffColor
                }
                canvas.drawRect(x, y, x + bulb, y + bulb, paint)
            }
        }
    }

    private fun drawSymbol(canvas: Canvas, symbol: Symbol, centerX: Float, centerY: Float, cell: Float, alpha: Int) {
        val px = max(1f, floor(cell * 0.78f / 9f))
        val size = px * 9
        val left = floor(centerX - size / 2f)
        val top = floor(centerY - size / 2f)
        symbol.rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                val color = when (c) {
                    'o' -> symbol.outline
                    'a' -> symbol.main
                    'b' -> symbol.light
                    'c' -> symbol.accent
                    else -> return@forEachIndexed
                }
                paint.color = color
                paint.alpha = alpha
                canvas.drawRect(left + x * px, top + y * px, left + (x + 1) * px, top + (y + 1) * px, paint)
            }
        }
    }

    private fun snap(value: Float): Float = floor(value / unit) * unit

    private companion object {
        const val FIRST_STOP_MS = 850L
        const val NEXT_STOP_MS = 380L
        const val SETTLE_MS = 180L
        /** Width of the lever column on the right, in pixel units. */
        const val LEVER_UNITS = 6
    }
}
