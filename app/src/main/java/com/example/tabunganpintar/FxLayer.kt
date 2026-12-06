package com.example.tabunganpintar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Full-screen effects overlay drawn above the whole app: pixel coins, sparkles, confetti, pop-up text,
 * shockwave rings, screen flashes and screen shake.
 *
 * - It never takes touches and is hidden from screen readers.
 * - It runs one Choreographer loop only while something is alive, so it costs nothing when idle.
 * - Every effect is a no-op when [motionEnabled] is false, i.e. when the in-game animation switch is
 *   off or Android's "remove animations" setting is on.
 */
class FxLayer @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private enum class Kind { COIN, SPARK, CONFETTI, TEXT, RING, RAYS }

    private class Particle {
        var kind = Kind.SPARK
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var gravity = 0f
        var drag = 0f
        var age = 0f
        var life = 1f
        var delay = 0f
        var size = 0f
        var color = 0
        var spin = 0f
        var phase = 0f
        var floorY = Float.NaN
        var bounces = 0
        var text: String? = null
        var textSize = 0f
        var rise = 0f
    }

    private val unit = context.pixelUnit().toFloat()
    private val density = resources.displayMetrics.density
    private val particles = ArrayList<Particle>(MAX_PARTICLES)
    private val pool = ArrayDeque<Particle>()
    private val random = java.util.Random()
    private val paint = Paint().apply { isAntiAlias = false }
    private val textPaint = Paint().apply {
        isAntiAlias = true
        typeface = pixelFont(context)
        textAlign = Paint.Align.CENTER
    }
    private val shadowColor = context.getColor(R.color.pixel_shadow)
    private val outlineColor = context.getColor(R.color.fx_outline)
    private val rayPath = android.graphics.Path()
    private val confettiColors = intArrayOf(
        context.getColor(R.color.gold), context.getColor(R.color.cyan), context.getColor(R.color.green),
        context.getColor(R.color.orange), context.getColor(R.color.violet), context.getColor(R.color.pink), Color.WHITE
    )

    private var flashColor = 0
    private var flashAlpha = 0f
    private var flashAge = 0f
    private var flashLife = 0f

    private var shakeTarget: View? = null
    private var shakeAmplitude = 0f
    private var shakeAge = 0f
    private var shakeLife = 0f

    private var running = false
    private var lastFrameNanos = 0L
    private val frameCallback = Choreographer.FrameCallback { now -> step(now) }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        isClickable = false
        isFocusable = false
    }

    /** The view that shakes; normally the app's content column, so the overlay itself stays put. */
    fun setShakeTarget(view: View) {
        shakeTarget = view
    }

    // -----------------------------------------------------------------------------------------
    // Coordinates.
    // -----------------------------------------------------------------------------------------

    /** A point given in [view]'s own coordinates, converted to this overlay's coordinates. */
    fun pointIn(view: View, x: Float, y: Float): PointF {
        val target = IntArray(2)
        val self = IntArray(2)
        view.getLocationInWindow(target)
        getLocationInWindow(self)
        return PointF(target[0] - self[0] + x, target[1] - self[1] + y)
    }

    fun centerOf(view: View): PointF = pointIn(view, view.width / 2f, view.height / 2f)

    private fun dp(value: Float) = value * density

    // -----------------------------------------------------------------------------------------
    // Effects.
    // -----------------------------------------------------------------------------------------

    /** Spinning pixel coins thrown upward that fall back down and bounce on [floorY] if given. */
    fun coinBurst(x: Float, y: Float, count: Int, floorY: Float = Float.NaN, power: Float = 1f) {
        if (!motionEnabled(context)) return
        repeat(count) {
            val p = obtain(Kind.COIN) ?: return@repeat
            val angle = Math.toRadians(-90.0 + (random.nextDouble() - 0.5) * 120.0)
            val speed = dp(240f + random.nextFloat() * 300f) * power
            p.x = x
            p.y = y
            p.vx = (cos(angle) * speed).toFloat()
            p.vy = (sin(angle) * speed).toFloat()
            p.gravity = dp(1500f)
            p.life = 0.9f + random.nextFloat() * 0.5f
            p.size = unit * (0.7f + random.nextFloat() * 0.3f)
            p.spin = 9f + random.nextFloat() * 9f
            p.phase = random.nextFloat() * 6f
            p.floorY = floorY
        }
        start()
    }

    /** Coins dropping from [top] somewhere between [left] and [right], landing on [floorY]. */
    fun coinRain(left: Float, right: Float, top: Float, floorY: Float, count: Int) {
        if (!motionEnabled(context)) return
        repeat(count) {
            val p = obtain(Kind.COIN) ?: return@repeat
            p.x = left + random.nextFloat() * (right - left)
            p.y = top
            p.vx = dp((random.nextFloat() - 0.5f) * 40f)
            p.vy = dp(60f + random.nextFloat() * 80f)
            p.gravity = dp(1100f)
            p.life = 1.6f + random.nextFloat() * 0.4f
            p.delay = random.nextFloat() * 0.6f
            p.size = unit * 0.6f
            p.spin = 6f + random.nextFloat() * 6f
            p.phase = random.nextFloat() * 6f
            p.floorY = floorY
        }
        start()
    }

    /** Plus-shaped twinkles that shoot out and shrink. */
    fun sparkle(x: Float, y: Float, count: Int, color: Int = Color.WHITE, spread: Float = 1f) {
        if (!motionEnabled(context)) return
        repeat(count) {
            val p = obtain(Kind.SPARK) ?: return@repeat
            val angle = random.nextDouble() * Math.PI * 2
            val speed = dp(80f + random.nextFloat() * 220f) * spread
            p.x = x
            p.y = y
            p.vx = (cos(angle) * speed).toFloat()
            p.vy = (sin(angle) * speed).toFloat()
            p.drag = 3f
            p.life = 0.35f + random.nextFloat() * 0.35f
            p.size = unit * (1f + random.nextInt(2))
            p.color = color
        }
        start()
    }

    /** Multicolored pixel confetti that bursts up and flutters down. */
    fun confetti(x: Float, y: Float, count: Int, power: Float = 1f) {
        if (!motionEnabled(context)) return
        repeat(count) {
            val p = obtain(Kind.CONFETTI) ?: return@repeat
            val angle = Math.toRadians(-90.0 + (random.nextDouble() - 0.5) * 150.0)
            val speed = dp(300f + random.nextFloat() * 450f) * power
            p.x = x
            p.y = y
            p.vx = (cos(angle) * speed).toFloat()
            p.vy = (sin(angle) * speed).toFloat()
            p.gravity = dp(700f)
            p.drag = 1.8f
            p.life = 1.4f + random.nextFloat() * 0.9f
            p.size = unit * (1f + random.nextFloat() * 0.6f)
            p.color = confettiColors[random.nextInt(confettiColors.size)]
            p.spin = 6f + random.nextFloat() * 10f
            p.phase = random.nextFloat() * 6f
        }
        start()
    }

    /** Pixel-font text that pops in with an overshoot, rises, and fades. */
    fun popText(
        x: Float,
        y: Float,
        text: String,
        color: Int,
        textSizePx: Float,
        life: Float = 0.9f,
        rise: Float = dp(70f),
        delay: Float = 0f
    ) {
        if (!motionEnabled(context)) return
        val p = obtain(Kind.TEXT, force = true) ?: return
        p.x = x
        p.y = y
        p.text = text
        p.color = color
        p.textSize = textSizePx
        p.life = life
        p.rise = rise
        p.delay = delay
        start()
    }

    /** An expanding square pixel shockwave. */
    fun ring(x: Float, y: Float, color: Int, maxRadius: Float = dp(120f), delay: Float = 0f) {
        if (!motionEnabled(context)) return
        val p = obtain(Kind.RING, force = true) ?: return
        p.x = x
        p.y = y
        p.color = color
        p.size = maxRadius
        p.life = 0.45f
        p.delay = delay
        start()
    }

    /**
     * A sunburst: light rays that fan out from ([x], [y]), turn slowly and fade. Drawn under the other
     * particles of the same burst only by order, so call it first.
     */
    fun rays(x: Float, y: Float, color: Int, life: Float = 1.4f, count: Int = 12) {
        if (!motionEnabled(context)) return
        val p = obtain(Kind.RAYS, force = true) ?: return
        p.x = x
        p.y = y
        p.color = color
        p.life = life
        p.size = kotlin.math.hypot(width.toFloat(), height.toFloat())
        p.spin = 0.35f
        p.bounces = count
        p.phase = random.nextFloat() * 6f
        start()
    }

    /** Whole-screen color flash that fades out. [alpha] is the peak opacity, 0 to 1. */
    fun flash(color: Int, alpha: Float, durationMillis: Long) {
        if (!motionEnabled(context)) return
        flashColor = color
        flashAlpha = alpha.coerceIn(0f, 1f)
        flashAge = 0f
        flashLife = durationMillis / 1000f
        start()
    }

    /** Shakes the content column; amplitude decays to zero over the duration. */
    fun shake(amplitudeDp: Float, durationMillis: Long) {
        if (!motionEnabled(context) || shakeTarget == null) return
        // A stronger shake wins over a weaker one that is already running.
        val remaining = if (shakeLife > 0f) shakeAmplitude * (1f - shakeAge / shakeLife) else 0f
        if (dp(amplitudeDp) < remaining) return
        shakeAmplitude = dp(amplitudeDp)
        shakeAge = 0f
        shakeLife = durationMillis / 1000f
        start()
    }

    // -----------------------------------------------------------------------------------------
    // Simulation.
    // -----------------------------------------------------------------------------------------

    private fun obtain(kind: Kind, force: Boolean = false): Particle? {
        // Text and rings may push past the cap so a pop-up is never lost behind a coin storm.
        if (particles.size >= MAX_PARTICLES && !force) return null
        val p = pool.removeFirstOrNull() ?: Particle()
        p.kind = kind
        p.x = 0f; p.y = 0f; p.vx = 0f; p.vy = 0f
        p.gravity = 0f; p.drag = 0f; p.age = 0f; p.life = 1f; p.delay = 0f
        p.size = unit; p.color = Color.WHITE; p.spin = 0f; p.phase = 0f
        p.floorY = Float.NaN; p.bounces = 0; p.text = null; p.textSize = 0f; p.rise = 0f
        particles.add(p)
        return p
    }

    private fun start() {
        if (running) return
        running = true
        lastFrameNanos = 0L
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun step(frameNanos: Long) {
        val dt = if (lastFrameNanos == 0L) 1f / 60f else ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameNanos = frameNanos

        val iterator = particles.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            if (p.delay > 0f) {
                p.delay -= dt
                continue
            }
            p.age += dt
            if (p.age >= p.life) {
                iterator.remove()
                pool.addLast(p)
                continue
            }
            if (p.drag > 0f) {
                val keep = (1f - p.drag * dt).coerceAtLeast(0f)
                p.vx *= keep
                p.vy *= keep
            }
            p.vy += p.gravity * dt
            if (p.kind == Kind.CONFETTI) p.vy = p.vy.coerceAtMost(dp(260f))
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.phase += p.spin * dt
            if (p.kind == Kind.RAYS) continue
            if (!p.floorY.isNaN() && p.y > p.floorY && p.vy > 0f) {
                p.y = p.floorY
                p.bounces += 1
                if (p.bounces > 2) {
                    p.vx = 0f; p.vy = 0f; p.gravity = 0f; p.spin *= 0.5f
                } else {
                    p.vy = -p.vy * 0.42f
                    p.vx *= 0.6f
                }
            }
        }

        if (flashLife > 0f) {
            flashAge += dt
            if (flashAge >= flashLife) flashLife = 0f
        }

        val target = shakeTarget
        if (shakeLife > 0f && target != null) {
            shakeAge += dt
            if (shakeAge >= shakeLife) {
                shakeLife = 0f
                target.translationX = 0f
                target.translationY = 0f
            } else {
                val strength = shakeAmplitude * (1f - shakeAge / shakeLife)
                // Snap to whole pixel units so the shake stays crisp.
                target.translationX = snap((random.nextFloat() * 2f - 1f) * strength)
                target.translationY = snap((random.nextFloat() * 2f - 1f) * strength)
            }
        }

        invalidate()
        if (particles.isNotEmpty() || flashLife > 0f || shakeLife > 0f) {
            Choreographer.getInstance().postFrameCallback(frameCallback)
        } else {
            running = false
        }
    }

    private fun snap(value: Float): Float = floor(value / unit) * unit

    // -----------------------------------------------------------------------------------------
    // Drawing.
    // -----------------------------------------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Rays first, so coins, confetti and text burst on top of them.
        for (p in particles) {
            if (p.kind == Kind.RAYS && p.delay <= 0f) drawRays(canvas, p, p.age / p.life)
        }
        for (p in particles) {
            if (p.delay > 0f || p.kind == Kind.RAYS) continue
            val t = p.age / p.life
            when (p.kind) {
                Kind.COIN -> drawCoin(canvas, p, t)
                Kind.SPARK -> drawSpark(canvas, p, t)
                Kind.CONFETTI -> drawConfetti(canvas, p, t)
                Kind.TEXT -> drawText(canvas, p, t)
                Kind.RING -> drawRing(canvas, p, t)
                Kind.RAYS -> Unit
            }
        }
        if (flashLife > 0f) {
            val alpha = flashAlpha * (1f - flashAge / flashLife)
            paint.color = flashColor
            paint.alpha = (alpha * 255).toInt().coerceIn(0, 255)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.alpha = 255
        }
    }

    private fun fadeAlpha(t: Float, fadeFrom: Float): Int =
        if (t < fadeFrom) 255 else ((1f - (t - fadeFrom) / (1f - fadeFrom)) * 255).toInt().coerceIn(0, 255)

    /**
     * A 7×7 pixel coin sprite (dark rim, gold face, light shine). Its turn picks one of four frames from
     * face-on to edge-on, so it reads as a spinning coin.
     */
    private fun drawCoin(canvas: Canvas, p: Particle, t: Float) {
        val cell = kotlin.math.max(1f, floor(p.size))
        val turn = abs(cos(p.phase))
        val frame = when {
            turn > 0.8f -> 0
            turn > 0.5f -> 1
            turn > 0.2f -> 2
            else -> 3
        }
        val sprite = Sprites.COIN_FRAMES[frame]
        val left = snap(p.x) - floor(sprite.width / 2f) * cell
        val top = snap(p.y) - 3 * cell
        val alpha = fadeAlpha(t, 0.75f)
        sprite.draw(canvas, paint, left, top, cell) { key ->
            val color = PixelPalette.color(key) ?: return@draw null
            (color and 0x00FFFFFF) or (alpha shl 24)
        }
    }

    /** A twinkle: a plus that grows long arms and diagonal tips at its peak, then shrinks to a dot. */
    private fun drawSpark(canvas: Canvas, p: Particle, t: Float) {
        val s = p.size
        val cx = snap(p.x)
        val cy = snap(p.y)
        val grow = if (t < 0.35f) t / 0.35f else 1f - (t - 0.35f) / 0.65f
        val arm = floor(grow * 3f) * s
        paint.color = p.color
        paint.alpha = fadeAlpha(t, 0.6f)
        canvas.drawRect(cx, cy - arm, cx + s, cy + s + arm, paint)
        canvas.drawRect(cx - arm, cy, cx + s + arm, cy + s, paint)
        if (arm >= 2 * s) {
            canvas.drawRect(cx - s, cy - s, cx, cy, paint)
            canvas.drawRect(cx + s, cy - s, cx + 2 * s, cy, paint)
            canvas.drawRect(cx - s, cy + s, cx, cy + 2 * s, paint)
            canvas.drawRect(cx + s, cy + s, cx + 2 * s, cy + 2 * s, paint)
            paint.color = Color.WHITE
            paint.alpha = fadeAlpha(t, 0.6f)
            canvas.drawRect(cx, cy, cx + s, cy + s, paint)
        }
        paint.alpha = 255
    }

    /** Light rays: thin wedges in [Particle.color] with a white core, fading in fast and out slowly. */
    private fun drawRays(canvas: Canvas, p: Particle, t: Float) {
        val fadeIn = (t / 0.12f).coerceAtMost(1f)
        val alpha = (fadeIn * (1f - t) * 0.42f * 255).toInt().coerceIn(0, 255)
        if (alpha <= 0) return
        val count = p.bounces.coerceAtLeast(4)
        val length = p.size
        val start = p.phase
        val half = (Math.PI / count * 0.42).toFloat()
        for (i in 0 until count) {
            val angle = start + (i * 2 * Math.PI / count).toFloat()
            rayPath.reset()
            rayPath.moveTo(p.x, p.y)
            rayPath.lineTo(p.x + cos(angle - half) * length, p.y + sin(angle - half) * length)
            rayPath.lineTo(p.x + cos(angle + half) * length, p.y + sin(angle + half) * length)
            rayPath.close()
            paint.color = if (i % 2 == 0) p.color else Color.WHITE
            paint.alpha = if (i % 2 == 0) alpha else alpha / 2
            canvas.drawPath(rayPath, paint)
        }
        paint.alpha = 255
    }

    private fun drawConfetti(canvas: Canvas, p: Particle, t: Float) {
        val w = p.size * 2f * abs(cos(p.phase)).coerceAtLeast(0.25f)
        val h = p.size * (0.8f + 0.4f * abs(sin(p.phase)))
        val cx = snap(p.x)
        val cy = snap(p.y)
        paint.color = p.color
        paint.alpha = fadeAlpha(t, 0.7f)
        canvas.drawRect(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2, paint)
        paint.alpha = 255
    }

    private fun drawText(canvas: Canvas, p: Particle, t: Float) {
        val text = p.text ?: return
        // Pop in with an overshoot, settle, then rise and fade.
        val scale = when {
            t < 0.12f -> 0.4f + 0.9f * (t / 0.12f)
            t < 0.24f -> 1.3f - 0.3f * ((t - 0.12f) / 0.12f)
            else -> 1f
        }
        val easeOut = 1f - (1f - t) * (1f - t)
        val y = p.y - p.rise * easeOut
        val alpha = fadeAlpha(t, 0.6f)
        textPaint.textSize = p.textSize * scale
        // One Silkscreen pixel (an eighth of the size): an outline all round in the tone opposite the text
        // (dark at night, light by day), then a hard shadow.
        val px = (textPaint.textSize / 8f).coerceAtLeast(1f)
        textPaint.color = shadowColor
        textPaint.alpha = alpha
        canvas.drawText(text, p.x + 2 * px, y + 2 * px, textPaint)
        textPaint.color = outlineColor
        textPaint.alpha = alpha
        for (ox in -1..1) for (oy in -1..1) {
            if (ox != 0 || oy != 0) canvas.drawText(text, p.x + ox * px, y + oy * px, textPaint)
        }
        textPaint.color = p.color
        textPaint.alpha = alpha
        canvas.drawText(text, p.x, y, textPaint)
    }

    private fun drawRing(canvas: Canvas, p: Particle, t: Float) {
        val easeOut = 1f - (1f - t) * (1f - t)
        val r = snap(p.size * easeOut + unit * 2)
        val thick = unit * (2f - t).coerceAtLeast(1f)
        val cx = snap(p.x)
        val cy = snap(p.y)
        paint.color = p.color
        paint.alpha = ((1f - t) * 255).toInt().coerceIn(0, 255)
        // Four bars with the corners left open: a stepped pixel square.
        canvas.drawRect(cx - r + thick, cy - r, cx + r - thick, cy - r + thick, paint)
        canvas.drawRect(cx - r + thick, cy + r - thick, cx + r - thick, cy + r, paint)
        canvas.drawRect(cx - r, cy - r + thick, cx - r + thick, cy + r - thick, paint)
        canvas.drawRect(cx + r - thick, cy - r + thick, cx + r, cy + r - thick, paint)
        paint.alpha = 255
    }

    override fun onDetachedFromWindow() {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        running = false
        particles.clear()
        shakeTarget?.let { it.translationX = 0f; it.translationY = 0f }
        super.onDetachedFromWindow()
    }

    private companion object {
        const val MAX_PARTICLES = 260
    }
}
