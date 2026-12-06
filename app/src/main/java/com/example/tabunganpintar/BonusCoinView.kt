package com.example.tabunganpintar

import android.animation.TimeAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** The three bonus coins of the Main screen. */
enum class BonusCoinKind { PLAIN, GOLDEN, RUSH }

/**
 * A bonus coin on the Main screen: a pixel coin that spins and bobs, with a dark one-cell outline so it
 * stands out from the piggy bank's gold coin pile on both stages. The plain coin is silver; the golden coin
 * is brighter gold with a pulsing dithered gold halo and twinkles; the Hujan Koin coin is cyan with a cyan
 * halo. Without motion (game switch or system setting) the coin stands still. The owner handles the tap
 * and the coin's lifetime; [expiresAtMillis] (uptime) makes it blink in its last second.
 */
internal class BonusCoinView @JvmOverloads constructor(
    context: Context,
    val kind: BonusCoinKind = BonusCoinKind.PLAIN
) : View(context) {
    private val paint = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
    private val motion = motionEnabled(context)
    private val haloColor = when (kind) {
        BonusCoinKind.PLAIN -> Color.TRANSPARENT
        BonusCoinKind.GOLDEN -> PixelPalette.ART_GOLD
        BonusCoinKind.RUSH -> RUSH_LIGHT
    }
    private var clock: TimeAnimator? = null
    /** Seconds since the coin appeared, while motion is on. */
    private var time = 0f
    var expiresAtMillis = Long.MAX_VALUE

    init {
        isClickable = true
        isFocusable = true
        contentDescription = context.getString(
            when (kind) {
                BonusCoinKind.PLAIN -> R.string.bonus_coin_description
                BonusCoinKind.GOLDEN -> R.string.bonus_coin_golden_description
                BonusCoinKind.RUSH -> R.string.bonus_coin_rush_description
            }
        )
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
        // Last second: blink, so the player sees the coin is about to go.
        if (motion) {
            val left = expiresAtMillis - android.os.SystemClock.uptimeMillis()
            if (left in 0..BLINK_MILLIS && (left / 110L) % 2L == 0L) return
        }
        val special = kind != BonusCoinKind.PLAIN
        val coinShare = if (special) 0.58f else 0.82f
        // The coin plus its outline on both sides and the shadow below-right.
        val cell = floor(width * coinShare / (COIN_SIZE + 3)).coerceAtLeast(1f)
        val centerX = width / 2f
        val centerY = height / 2f
        if (special) drawHalo(canvas, centerX, centerY, cell)

        val spinSpeed = if (special) 12f else 9f
        val frameIndex = if (motion) SPIN[(time * spinSpeed).toInt() % SPIN.size] else 0
        val sprite = Sprites.COIN_FRAMES[frameIndex]
        val bob = if (motion) (sin(time * 4.2f) * 1.4f).roundToInt() * cell else 0f
        val left = floor(centerX - sprite.width * cell / 2f)
        val top = floor(centerY - COIN_SIZE * cell / 2f + bob)
        // Outline: the coin's shape in a dark color, one cell out in every direction and down-right for a
        // hard shadow; then the coin itself on top.
        for ((dx, dy) in OUTLINE_OFFSETS) {
            sprite.draw(canvas, paint, left + dx * cell, top + dy * cell, cell) { OUTLINE }
        }
        sprite.draw(canvas, paint, left, top, cell) { key -> colorOf(key) }

        if (special && motion) drawTwinkles(canvas, centerX, centerY, cell)
    }

    /** Coin colors: silver for a plain coin (unlike the gold pile), a brighter gold, or Hujan Koin cyan. */
    private fun colorOf(key: Char): Int? = when (kind) {
        BonusCoinKind.PLAIN -> when (key) {
            'g' -> SILVER_RIM
            '*' -> SILVER
            'y' -> Color.WHITE
            else -> PixelPalette.color(key)
        }
        BonusCoinKind.GOLDEN -> when (key) {
            'g' -> PixelPalette.ART_ORANGE
            '*' -> PixelPalette.ART_GOLD_LIGHT
            'y' -> Color.WHITE
            else -> PixelPalette.color(key)
        }
        BonusCoinKind.RUSH -> when (key) {
            'g' -> RUSH_DARK
            '*' -> RUSH_LIGHT
            'y' -> Color.WHITE
            else -> PixelPalette.color(key)
        }
    }

    /** A dithered disc that breathes: half the cells inside, a sparse quarter in the outer ring. */
    private fun drawHalo(canvas: Canvas, centerX: Float, centerY: Float, cell: Float) {
        val pulse = if (motion) 0.88f + 0.12f * sin(time * 5f) else 1f
        val radius = (width / 2f - cell) * pulse
        val inner = radius * 0.62f
        val cells = (radius / cell).toInt() + 1
        paint.color = haloColor
        for (gy in -cells..cells) {
            for (gx in -cells..cells) {
                val distance = sqrt((gx * gx + gy * gy).toFloat()) * cell
                if (distance > radius) continue
                val on = if (distance < inner) (gx + gy) and 1 == 0 else (gx + 2 * gy) and 3 == 0
                if (!on) continue
                paint.alpha = if (distance < inner) 110 else 80
                val x = floor(centerX + gx * cell - cell / 2f)
                val y = floor(centerY + gy * cell - cell / 2f)
                canvas.drawRect(x, y, x + cell, y + cell, paint)
            }
        }
        paint.alpha = 255
    }

    /** Two pixel crosses circling the coin, each lit half the time. */
    private fun drawTwinkles(canvas: Canvas, centerX: Float, centerY: Float, cell: Float) {
        val orbit = width / 2f - 2 * cell
        val dot = floor(cell * 0.75f).coerceAtLeast(1f)
        paint.color = Color.WHITE
        for (k in 0..1) {
            if (sin(time * 6f + k * 2.1f) < 0f) continue
            val angle = time * 1.8f + k * Math.PI.toFloat()
            val x = floor(centerX + cos(angle) * orbit)
            val y = floor(centerY + sin(angle) * orbit)
            canvas.drawRect(x - dot / 2f, y - dot * 1.5f, x + dot / 2f, y + dot * 1.5f, paint)
            canvas.drawRect(x - dot * 1.5f, y - dot / 2f, x + dot * 1.5f, y + dot / 2f, paint)
        }
    }

    private companion object {
        /** The widest coin frame (COIN0) is 7 × 7 sprite pixels. */
        const val COIN_SIZE = 7
        /** Turn order: face, three-quarter, edge-on, thin edge, and back. */
        val SPIN = intArrayOf(0, 1, 2, 3, 2, 1)
        const val BLINK_MILLIS = 1_000L
        // Fixed art colors, the same in GELAP and TERANG: silver for plain coins, the palette's 'c'/'C' cyan
        // for Hujan Koin, and a dark slate outline that separates every coin from the stage and the pile.
        val SILVER = 0xFFCAD4E0.toInt()
        val SILVER_RIM = 0xFF6F7D8F.toInt()
        val RUSH_LIGHT = 0xFF62DDF2.toInt()
        val RUSH_DARK = 0xFF1E6A7C.toInt()
        val OUTLINE = 0xFF1A2230.toInt()
        val OUTLINE_OFFSETS = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, 1 to 1, 2 to 1, 1 to 2)
    }
}
