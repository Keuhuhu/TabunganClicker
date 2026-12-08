package com.example.tabunganpintar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** A pixel capsule: colored lid, white bowl, dark outline; shared by the machine and the reveal. */
internal object Capsule {
    private const val OUTLINE = 0xFF1B1230.toInt()

    fun draw(canvas: Canvas, paint: Paint, x: Float, y: Float, radius: Float, color: Int, turn: Float = 0f) {
        paint.style = Paint.Style.FILL
        canvas.save()
        canvas.rotate(turn, x, y)
        paint.color = OUTLINE
        canvas.drawCircle(x, y, radius + 1f, paint)
        paint.color = 0xFFF6F1FF.toInt()
        canvas.drawCircle(x, y, radius, paint)
        paint.color = 0xFFC9BEDD.toInt()
        canvas.drawArc(x - radius, y - radius, x + radius, y + radius, 20f, 70f, true, paint)
        paint.color = color
        canvas.drawArc(x - radius, y - radius, x + radius, y + radius, 180f, 180f, true, paint)
        paint.color = PixelPalette.darken(color, 0.25f)
        canvas.drawArc(x - radius, y - radius, x + radius, y + radius, 310f, 50f, true, paint)
        paint.color = OUTLINE
        val band = (radius * 0.09f).coerceAtLeast(0.5f)
        canvas.drawRect(x - radius, y - band, x + radius, y + band, paint)
        paint.color = Color.WHITE
        canvas.drawRect(x - radius * 0.55f, y - radius * 0.65f, x - radius * 0.25f, y - radius * 0.35f, paint)
        canvas.restore()
    }
}

/**
 * The capsule machine: a glass dome of capsules that really tumble, a gold knob, a chute and running
 * bulbs. It is drawn on a small bitmap and scaled up without smoothing, so every edge is a true pixel.
 *
 * [crank] turns the knob in three jerks while the capsules jump, then a capsule rolls out. The machine
 * does not know the result, so nothing here can give it away.
 */
class GachaMachineView(context: Context) : View(context) {
    private class Ball(var x: Float, var y: Float, val color: Int) {
        var vx = 0f
        var vy = 0f
        var turn = (Math.random() * 360).toFloat()
    }

    private val art = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    private val artCanvas = Canvas(art)
    private val paint = Paint().apply { isAntiAlias = false }
    private val blit = PetArt.paint()
    private val dst = Rect()
    private val balls = List(11) { i ->
        Ball(DOME_X - 15f + i % 4 * 10f, DOME_Y + 14f - i / 4 * 13f, BALL_COLORS[i % BALL_COLORS.size])
    }
    private var lastFrame = 0L
    private var time = 0f
    private var crankTime = -1f
    private var clicks = 0
    private var onClick: ((Int) -> Unit)? = null
    private var onDone: (() -> Unit)? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        repeat(150) { simulate(1f / 60f) }
    }

    /** [onClick] runs at each of the three jerks, [onDone] once the capsule is out. */
    fun crank(onClick: (Int) -> Unit, onDone: () -> Unit) {
        this.onClick = onClick
        this.onDone = onDone
        crankTime = 0f
        clicks = 0
        lastFrame = 0L
        invalidate()
    }

    /** Ends the crank at once (the player tapped to skip). */
    fun finish() {
        if (crankTime < 0f) return
        crankTime = -1f
        onDone.also { onDone = null }?.invoke()
    }

    fun cancel() {
        crankTime = -1f
        onDone = null
        onClick = null
    }

    private fun advance() {
        val now = android.os.SystemClock.uptimeMillis()
        val dt = if (lastFrame == 0L) 0f else ((now - lastFrame) / 1000f).coerceAtMost(0.05f)
        lastFrame = now
        time += dt
        if (crankTime >= 0f) {
            crankTime += dt
            if (clicks < 3 && crankTime >= 0.1f + clicks * JERK) {
                balls.forEach {
                    it.vx += ((Math.random() - 0.5) * 260).toFloat()
                    it.vy -= (90 + Math.random() * 150).toFloat()
                }
                onClick?.invoke(clicks)
                clicks++
            }
        }
        simulate(dt)
        // Outside the draw pass: the callback changes other views.
        if (crankTime >= CRANK_SECONDS) post { finish() }
    }

    private fun simulate(dt: Float) {
        if (dt <= 0f) return
        for (b in balls) {
            b.vy += 320f * dt
            b.vx *= 0.985f
            b.x += b.vx * dt
            b.y += b.vy * dt
            b.turn += b.vx * dt * 9f
        }
        repeat(3) {
            for (i in balls.indices) for (j in i + 1 until balls.size) {
                val a = balls[i]
                val b = balls[j]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val d = hypot(dx, dy).coerceAtLeast(0.01f)
                val overlap = BALL * 2 + 1 - d
                if (overlap <= 0f) continue
                val nx = dx / d
                val ny = dy / d
                a.x -= nx * overlap / 2; a.y -= ny * overlap / 2
                b.x += nx * overlap / 2; b.y += ny * overlap / 2
                val push = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny
                if (push < 0) {
                    a.vx += push * nx * 0.6f; a.vy += push * ny * 0.6f
                    b.vx -= push * nx * 0.6f; b.vy -= push * ny * 0.6f
                }
            }
            for (b in balls) {
                val dx = b.x - DOME_X
                val dy = b.y - DOME_Y
                val d = hypot(dx, dy)
                val limit = DOME_R - BALL - 2
                if (d <= limit) continue
                val nx = dx / d
                val ny = dy / d
                b.x = DOME_X + nx * limit
                b.y = DOME_Y + ny * limit
                val out = b.vx * nx + b.vy * ny
                if (out > 0) { b.vx -= out * nx * 1.4f; b.vy -= out * ny * 1.4f }
            }
        }
    }

    private fun rect(l: Float, t: Float, r: Float, b: Float, color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
        artCanvas.drawRect(l, t, r, b, paint)
    }

    private fun circle(x: Float, y: Float, r: Float, color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
        artCanvas.drawCircle(x, y, r, paint)
    }

    private fun drawArt(motion: Boolean) {
        val c = artCanvas
        art.eraseColor(Color.TRANSPARENT)
        val cranking = crankTime >= 0f
        c.save()
        if (cranking) c.translate(floor(sin(crankTime * 60f) * 1.6f), 0f)
        // Glow behind the dome, stronger while the machine works.
        circle(DOME_X, DOME_Y, DOME_R + if (cranking) 6f else 3f, 0x33FFD55A)
        // Dome.
        circle(DOME_X, DOME_Y, DOME_R + 2, DARK)
        circle(DOME_X, DOME_Y, DOME_R + 1, GLASS_EDGE)
        circle(DOME_X, DOME_Y, DOME_R - 1, GLASS)
        // At this size a fully turned capsule is unreadable, so it only tilts.
        for (b in balls) Capsule.draw(c, paint, floor(b.x) + 0.5f, floor(b.y) + 0.5f, BALL, b.color, sin(b.turn / 57f) * 35f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = 0x88FFFFFF.toInt()
        c.drawArc(DOME_X - 27, DOME_Y - 27, DOME_X + 27, DOME_Y + 27, 190f, 50f, false, paint)
        // Cap and base.
        rect(51f, 1f, 77f, 8f, DARK); rect(52f, 2f, 76f, 7f, GOLD); rect(52f, 5f, 76f, 7f, GOLD_DARK)
        rect(29f, 62f, 99f, 103f, DARK); rect(30f, 63f, 98f, 102f, RED); rect(30f, 63f, 34f, 102f, RED_LIGHT); rect(92f, 63f, 98f, 102f, RED_DARK)
        rect(26f, 60f, 102f, 67f, DARK); rect(27f, 61f, 101f, 66f, GOLD); rect(27f, 64f, 101f, 66f, GOLD_DARK)
        rect(25f, 101f, 103f, 107f, DARK); rect(26f, 102f, 102f, 106f, GOLD_DARK)
        // Bulbs under the rim: a slow chase, fast while cranking.
        val phase = if (motion) (time * if (cranking) 18f else 4f).toInt() else 0
        for (i in 0 until 11) {
            val lit = (i + phase) % 3 == 0
            rect(31f + i * 6, 69f, 34f + i * 6, 72f, if (lit) 0xFFFFF6B8.toInt() else 0xFF7A2430.toInt())
        }
        // Knob: a quarter turn per jerk.
        val jerk = if (!cranking) 0f else ((crankTime - 0.1f) / JERK).coerceIn(0f, 3f)
        val step = floor(jerk) + ((jerk % 1f) * 2.6f).coerceAtMost(1f)
        circle(50f, 87f, 12f, DARK); circle(50f, 87f, 11f, 0xFFF6F1FF.toInt()); circle(50f, 87f, 9f, 0xFFC9BEDD.toInt())
        c.save()
        c.rotate(step * 90f, 50f, 87f)
        rect(40f, 84f, 60f, 90f, DARK); rect(41f, 85f, 59f, 89f, GOLD); rect(41f, 87f, 59f, 89f, GOLD_DARK)
        c.restore()
        // Chute, and the capsule that rolls out of it.
        rect(70f, 77f, 91f, 99f, DARK); rect(72f, 79f, 89f, 99f, 0xFF120A1C.toInt())
        val drop = ((crankTime - CRANK_SECONDS + 0.4f) / 0.3f).coerceIn(0f, 1f)
        if (cranking && drop > 0f) {
            c.save()
            c.clipRect(72f, 79f, 89f, 100f)
            Capsule.draw(c, paint, 80.5f, 72f + drop * drop * 20f, 6f, Color.WHITE, drop * 300f)
            c.restore()
        }
        c.restore()
        // Twinkles around the dome.
        if (motion) for (i in 0 until 5) {
            val t = (time * 0.6f + i * 0.37f) % 1f
            if (t > 0.5f) continue
            val angle = i * 1.26f + floor(time * 0.6f + i * 0.37f) * 2.1f
            val x = floor(DOME_X + cos(angle) * 46f)
            val y = floor(DOME_Y + 4 + sin(angle) * 30f)
            val arm = if (t in 0.12f..0.38f) 2f else 1f
            rect(x - arm, y, x + arm + 1, y + 1, GOLD); rect(x, y - arm, x + 1, y + arm + 1, GOLD)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val motion = motionEnabled(context)
        if (motion) advance()
        drawArt(motion)
        val cell = min(width.toFloat() / W, height.toFloat() / H).let { if (it >= 1f) floor(it) else it }
        val w = (W * cell).toInt()
        val h = (H * cell).toInt()
        dst.set((width - w) / 2, height - h, (width + w) / 2, height)
        canvas.drawBitmap(art, null, dst, blit)
        if (motion) postInvalidateOnAnimation()
    }

    private companion object {
        const val W = 128
        const val H = 108
        const val DOME_X = 64f
        const val DOME_Y = 35f
        const val DOME_R = 30f
        const val BALL = 6f
        /** Candy colors; they say nothing about what comes out. */
        val BALL_COLORS = intArrayOf(0xFFFF6FA8.toInt(), 0xFF45C8F5.toInt(), 0xFFFFC93C.toInt(), 0xFF6EDB7B.toInt(), 0xFFB67BFF.toInt())
        const val JERK = 0.3f
        const val CRANK_SECONDS = 1.45f
        const val DARK = 0xFF1B1230.toInt()
        const val GLASS = 0xFF2B2A55.toInt()
        const val GLASS_EDGE = 0xFFA9C8F5.toInt()
        const val GOLD = 0xFFFFD55A.toInt()
        const val GOLD_DARK = 0xFFB98432.toInt()
        const val RED = 0xFFD8434F.toInt()
        const val RED_LIGHT = 0xFFF5767A.toInt()
        const val RED_DARK = 0xFF9C2740.toInt()
    }
}
