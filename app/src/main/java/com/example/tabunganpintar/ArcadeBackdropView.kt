package com.example.tabunganpintar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Stage for the Main tab, all in pixel units. Its colors are resources: at night (GELAP, values-night/)
 * a starry sky and a moon, by day (TERANG, values/) a blue sky with the same disc drawn as the sun,
 * and no stars ([R.bool.stage_stars]).
 * - a sky in four bands joined by checkerboard dither rows, stars (some with four-point glints),
 *   a cratered moon with a dithered halo and two drifting clouds;
 * - a dithered spotlight glow behind the piggy bank ([setFocus]);
 * - a far, unlit skyline and a near campus skyline with lit windows and a blinking antenna;
 * - a stage floor of tiles that get bigger toward the viewer. [horizonY] lines it up with the coin pile.
 *
 * With motion on, stars twinkle, windows flicker, clouds drift and a shooting star crosses now and then.
 * It redraws about five times a second, and every frame only while a shooting star is flying. The layers
 * that never move (sky, moon, glow, far skyline, floor) are drawn once into a bitmap and reused.
 */
class ArcadeBackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    private val paint = Paint().apply { isAntiAlias = false }
    private val unit = context.pixelUnit().toFloat()
    private val skyTop = context.getColor(R.color.sky_top)
    private val skyMid = context.getColor(R.color.sky_mid)
    private val skyLow = context.getColor(R.color.sky_low)
    private val skyGlow = context.getColor(R.color.sky_glow)
    private val floorColor = context.getColor(R.color.page_background)
    private val tileDark = context.getColor(R.color.stage_tile_dark)
    private val tileLight = context.getColor(R.color.stage_tile_light)
    private val horizonColor = context.getColor(R.color.gold_dark)
    private val horizonLight = context.getColor(R.color.gold)
    private val showStars = context.resources.getBoolean(R.bool.stage_stars)
    private val starColor = 0xDDF2E8D0.toInt()
    private val dimStarColor = 0x55F2E8D0
    private val brightStarColor = context.getColor(R.color.gold)
    private val farBuildingColor = context.getColor(R.color.stage_far_building)
    private val buildingColor = context.getColor(R.color.stage_building)
    private val buildingEdgeColor = context.getColor(R.color.stage_building_edge)
    private val windowOnColor = context.getColor(R.color.stage_window_on)
    private val windowWarmColor = context.getColor(R.color.stage_window_warm)
    private val windowOffColor = context.getColor(R.color.stage_window_off)
    private val antennaOn = context.getColor(R.color.red)
    private val antennaOff = context.getColor(R.color.stage_antenna_off)
    private val moonColor = context.getColor(R.color.stage_moon)
    private val moonShadeColor = context.getColor(R.color.stage_moon_shade)
    private val moonCraterColor = context.getColor(R.color.stage_moon_crater)
    private val haloColor = context.getColor(R.color.stage_halo)
    private val cloudColor = context.getColor(R.color.stage_cloud)
    private val cloudLight = context.getColor(R.color.stage_cloud_light)
    private val focusInner = context.getColor(R.color.stage_focus)

    /** Star positions as fractions of the view, kind (0 dot, 1 bright dot, 2 glint), and a twinkle offset. */
    private val stars = arrayOf(
        floatArrayOf(0.07f, 0.06f, 0f, 0f), floatArrayOf(0.22f, 0.15f, 1f, 3f), floatArrayOf(0.36f, 0.04f, 2f, 1f),
        floatArrayOf(0.55f, 0.11f, 0f, 4f), floatArrayOf(0.62f, 0.03f, 1f, 2f), floatArrayOf(0.93f, 0.22f, 2f, 5f),
        floatArrayOf(0.12f, 0.30f, 0f, 6f), floatArrayOf(0.95f, 0.38f, 0f, 1f), floatArrayOf(0.04f, 0.46f, 1f, 3f),
        floatArrayOf(0.88f, 0.50f, 0f, 7f), floatArrayOf(0.47f, 0.24f, 0f, 2f), floatArrayOf(0.30f, 0.40f, 1f, 5f),
        floatArrayOf(0.17f, 0.09f, 0f, 8f), floatArrayOf(0.72f, 0.31f, 0f, 9f), floatArrayOf(0.44f, 0.14f, 1f, 10f),
        floatArrayOf(0.84f, 0.06f, 0f, 11f), floatArrayOf(0.27f, 0.25f, 0f, 4f), floatArrayOf(0.66f, 0.45f, 0f, 6f),
        floatArrayOf(0.08f, 0.19f, 2f, 9f), floatArrayOf(0.52f, 0.36f, 0f, 1f)
    )

    /** Near skyline: x as a percentage of width, width and height in pixel units. */
    private val buildings = arrayOf(
        intArrayOf(0, 9, 14), intArrayOf(8, 7, 22), intArrayOf(15, 10, 11), intArrayOf(24, 6, 26),
        intArrayOf(30, 12, 16), intArrayOf(43, 8, 30), intArrayOf(51, 11, 13), intArrayOf(62, 7, 20),
        intArrayOf(70, 13, 17), intArrayOf(83, 6, 27), intArrayOf(89, 11, 12)
    )
    /** Far skyline: same format, taller and unlit. */
    private val farBuildings = arrayOf(
        intArrayOf(3, 8, 24), intArrayOf(12, 6, 32), intArrayOf(20, 9, 20), intArrayOf(34, 7, 36),
        intArrayOf(47, 10, 26), intArrayOf(57, 6, 34), intArrayOf(66, 9, 22), intArrayOf(77, 7, 38), intArrayOf(92, 8, 28)
    )
    private val cloud = arrayOf(
        "....###.......",
        "..#######.###.",
        ".############+",
        "##############",
        ".############."
    )

    /** Y of the horizon in this view's coordinates; below 0 means "use 70% of the height". */
    var horizonY: Float = -1f
        set(value) {
            if (field != value) {
                field = value
                staticDirty = true
                invalidate()
            }
        }

    private var staticLayer: Bitmap? = null
    private var staticDirty = true

    private var focusX = -1f
    private var focusY = -1f
    private var focusRadius = 0f

    /** Centre and radius, in this view's coordinates, of the spotlight glow behind the piggy bank. */
    fun setFocus(x: Float, y: Float, radius: Float) {
        if (x == focusX && y == focusY && radius == focusRadius) return
        focusX = x
        focusY = y
        focusRadius = radius
        staticDirty = true
        invalidate()
    }

    private var tick = 0
    private var shootingStartedAt = -1L
    private var nextShootingTick = 30
    private var shootingFromLeft = true

    private val animationTick = object : Runnable {
        override fun run() {
            if (!isAttachedToWindow) return
            if (!motionEnabled(context)) {
                shootingStartedAt = -1L
                postDelayed(this, SLOW_TICK_MS)
                return
            }
            tick += 1
            if (showStars && shootingStartedAt < 0 && tick >= nextShootingTick) {
                shootingStartedAt = SystemClock.uptimeMillis()
                shootingFromLeft = Math.random() < 0.5
                nextShootingTick = tick + 35 + (Math.random() * 30).toInt()
            }
            invalidate()
            if (shootingStartedAt >= 0) postOnAnimation(this) else postDelayed(this, SLOW_TICK_MS)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(animationTick)
        post(animationTick)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(animationTick)
        staticLayer?.recycle()
        staticLayer = null
        staticDirty = true
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val motion = motionEnabled(context)
        if (width <= 0 || height <= 0) return
        val horizon = snap(if (horizonY >= 0f) horizonY else h * 0.7f)

        val layer = staticLayer(w, h, horizon)
        if (layer != null) {
            canvas.drawBitmap(layer, 0f, 0f, null)
        } else {
            drawStatic(canvas, w, h, horizon)
        }
        if (showStars) drawStars(canvas, w, h, motion)
        drawClouds(canvas, w, h, motion)
        drawShootingStar(canvas, w, h)
        drawSkyline(canvas, w, horizon, motion)
    }

    /** The layers that never move. */
    private fun drawStatic(canvas: Canvas, w: Float, h: Float, horizon: Float) {
        drawSky(canvas, w, horizon)
        drawMoon(canvas, snap(w * 0.80f), snap(h * 0.06f))
        drawFocus(canvas)
        drawFarSkyline(canvas, w, horizon)
        drawFloor(canvas, w, h, horizon)
    }

    /** The static layers as a bitmap, redrawn only when the size, horizon or glow changes. */
    private fun staticLayer(w: Float, h: Float, horizon: Float): Bitmap? {
        val current = staticLayer
        if (current != null && !staticDirty && current.width == width && current.height == height) return current
        val bitmap = if (current != null && current.width == width && current.height == height) {
            current
        } else {
            current?.recycle()
            try {
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            } catch (error: OutOfMemoryError) {
                staticLayer = null
                return null
            }
        }
        bitmap.eraseColor(0)
        drawStatic(Canvas(bitmap), w, h, horizon)
        staticLayer = bitmap
        staticDirty = false
        return bitmap
    }

    /** Four flat bands from dark to light toward the horizon, each joined by a checkerboard row. */
    private fun drawSky(canvas: Canvas, w: Float, horizon: Float) {
        val colors = intArrayOf(skyTop, skyMid, skyLow, skyGlow)
        val bandHeight = snap(horizon / colors.size)
        for (i in colors.indices) {
            val top = i * bandHeight
            val bottom = if (i == colors.size - 1) horizon else top + bandHeight
            paint.color = colors[i]
            canvas.drawRect(0f, top, w, bottom, paint)
        }
        for (i in 1 until colors.size) {
            val y = i * bandHeight
            // Row above the edge: every other unit in the lower color; two above: every fourth.
            dither(canvas, w, y - unit, colors[i], 2, 0)
            dither(canvas, w, y - 2 * unit, colors[i], 4, 1)
            dither(canvas, w, y, colors[i - 1], 4, 3)
        }
    }

    private fun dither(canvas: Canvas, w: Float, y: Float, color: Int, every: Int, offset: Int) {
        paint.color = color
        var x = 0f
        var i = 0
        while (x < w) {
            if ((i + offset) % every == 0) canvas.drawRect(x, y, x + unit, y + unit, paint)
            x += unit
            i += 1
        }
    }

    private fun drawStars(canvas: Canvas, w: Float, h: Float, motion: Boolean) {
        stars.forEach { star ->
            val kind = star[2].toInt()
            val lit = !motion || ((tick + star[3].toInt()) / 4) % 3 != 0
            val left = snap(w * star[0])
            val top = snap(h * star[1])
            paint.color = when {
                !lit -> dimStarColor
                kind >= 1 -> brightStarColor
                else -> starColor
            }
            canvas.drawRect(left, top, left + unit, top + unit, paint)
            if (kind == 2 && lit) {
                // Four-point glint whose arms pulse.
                val arm = if (!motion || (tick + star[3].toInt()) % 6 < 3) 2 else 1
                paint.color = starColor
                for (k in 1..arm) {
                    canvas.drawRect(left - k * unit, top, left - (k - 1) * unit, top + unit, paint)
                    canvas.drawRect(left + k * unit, top, left + (k + 1) * unit, top + unit, paint)
                    canvas.drawRect(left, top - k * unit, left + unit, top - (k - 1) * unit, paint)
                    canvas.drawRect(left, top + k * unit, left + unit, top + (k + 1) * unit, paint)
                }
            }
        }
    }

    /** An 11×11 moon with craters and a shaded edge, inside a dithered halo. */
    private fun drawMoon(canvas: Canvas, left: Float, top: Float) {
        val rows = arrayOf(
            "...#####...", ".#########.", ".###c##+++#", "####cc##+++", "#########++",
            "###c######+", "##cc#####++", "#######c+++", ".#######++.", ".####+++++.", "...#####..."
        )
        // Halo: checkerboard ring around the moon.
        val cx = left + 5.5f * unit
        val cy = top + 5.5f * unit
        paint.color = haloColor
        for (gy in -9..9) for (gx in -9..9) {
            val d = sqrt((gx * gx + gy * gy).toFloat())
            if (d in 6.5f..9f && (gx + gy) % 2 == 0) {
                val x = snap(cx + gx * unit)
                val y = snap(cy + gy * unit)
                canvas.drawRect(x, y, x + unit, y + unit, paint)
            }
        }
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                if (c == '.') return@forEachIndexed
                paint.color = when (c) {
                    '+' -> moonShadeColor
                    'c' -> moonCraterColor
                    else -> moonColor
                }
                canvas.drawRect(left + x * unit, top + y * unit, left + (x + 1) * unit, top + (y + 1) * unit, paint)
            }
        }
    }

    /** Two pixel clouds drifting right, one unit every other tick, wrapping around. */
    private fun drawClouds(canvas: Canvas, w: Float, h: Float, motion: Boolean) {
        val cloudWidth = cloud[0].length * unit
        val span = w + cloudWidth
        val drift = if (motion) (tick / 2) * unit else 0f
        drawCloud(canvas, snap((w * 0.1f + drift) % span - cloudWidth), snap(h * 0.17f))
        drawCloud(canvas, snap((w * 0.62f + drift * 0.6f) % span - cloudWidth), snap(h * 0.29f))
    }

    private fun drawCloud(canvas: Canvas, left: Float, top: Float) {
        cloud.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                if (c == '.') return@forEachIndexed
                paint.color = if (c == '+' || y == 1) cloudLight else cloudColor
                canvas.drawRect(left + x * unit, top + y * unit, left + (x + 1) * unit, top + (y + 1) * unit, paint)
            }
        }
    }

    /** A short diagonal streak of fading pixels that crosses the upper sky in about 0.7 seconds. */
    private fun drawShootingStar(canvas: Canvas, w: Float, h: Float) {
        if (shootingStartedAt < 0) return
        val t = (SystemClock.uptimeMillis() - shootingStartedAt) / SHOOTING_MS.toFloat()
        if (t >= 1f) {
            shootingStartedAt = -1L
            return
        }
        val startX = if (shootingFromLeft) w * 0.05f else w * 0.95f
        val direction = if (shootingFromLeft) 1f else -1f
        val headX = startX + direction * w * 0.7f * t
        val headY = h * 0.05f + h * 0.22f * t
        for (i in 0 until 8) {
            val alpha = ((1f - i / 8f) * (1f - t) * 255).toInt().coerceIn(0, 255)
            paint.color = if (i == 0) brightStarColor else starColor
            paint.alpha = alpha
            val x = snap(headX - direction * i * unit * 1.5f)
            val y = snap(headY - i * unit * 0.5f)
            canvas.drawRect(x, y, x + unit, y + unit, paint)
        }
        paint.alpha = 255
    }

    /** Spotlight behind the piggy bank: a solid core with a checkerboard edge. */
    private fun drawFocus(canvas: Canvas) {
        if (focusRadius <= 0f) return
        val steps = (focusRadius / unit).toInt()
        for (gy in -steps..steps) {
            for (gx in -steps..steps) {
                val d = sqrt((gx * gx + gy * gy).toFloat()) / steps
                if (d > 1f) continue
                val checker = (gx + gy) and 1 == 0
                val color = when {
                    d < 0.55f -> focusInner
                    d < 0.75f -> if (checker) focusInner else skyGlow
                    checker -> skyGlow
                    else -> continue
                }
                paint.color = color
                val x = snap(focusX + gx * unit)
                val y = snap(focusY + gy * unit)
                canvas.drawRect(x, y, x + unit, y + unit, paint)
            }
        }
    }

    private fun drawFarSkyline(canvas: Canvas, w: Float, horizon: Float) {
        paint.color = farBuildingColor
        farBuildings.forEach { building ->
            val left = snap(w * building[0] / 100f)
            canvas.drawRect(left, horizon - building[2] * unit, left + building[1] * unit, horizon, paint)
        }
    }

    /** Campus skyline silhouettes standing on the horizon, with lit windows and an antenna light. */
    private fun drawSkyline(canvas: Canvas, w: Float, horizon: Float, motion: Boolean) {
        buildings.forEachIndexed { index, building ->
            val left = snap(w * building[0] / 100f)
            val right = left + building[1] * unit
            val top = horizon - building[2] * unit
            paint.color = buildingEdgeColor
            canvas.drawRect(left, top, right, horizon, paint)
            paint.color = buildingColor
            canvas.drawRect(left + unit, top + unit, right, horizon, paint)
            var row = 0
            var y = top + 3 * unit
            while (y + unit < horizon - 2 * unit) {
                var column = 0
                var x = left + 2 * unit
                while (x + unit < right - unit) {
                    val seed = (index * 31 + row * 7 + column * 13) % 11
                    val flicker = motion && seed == 3 && ((tick / 10 + index) % 4 == 0)
                    val lit = (seed % 3 != 0) xor flicker
                    paint.color = when {
                        !lit -> windowOffColor
                        seed % 4 == 1 -> windowWarmColor
                        else -> windowOnColor
                    }
                    paint.alpha = if (lit) 0xB0 else 0xFF
                    canvas.drawRect(x, y, x + unit, y + unit, paint)
                    paint.alpha = 255
                    column += 1
                    x += 3 * unit
                }
                row += 1
                y += 3 * unit
            }
        }
        // Antenna on the tallest building, with a light that blinks once a second or so.
        val tallest = buildings.maxByOrNull { it[2] } ?: return
        val mastX = snap(w * tallest[0] / 100f) + floor(tallest[1] / 2f) * unit
        val mastTop = horizon - tallest[2] * unit - 5 * unit
        paint.color = buildingEdgeColor
        canvas.drawRect(mastX, mastTop, mastX + unit, horizon - tallest[2] * unit, paint)
        paint.color = if (!motion || (tick / 3) % 2 == 0) antennaOn else antennaOff
        canvas.drawRect(mastX - unit, mastTop - unit, mastX + 2 * unit, mastTop + unit, paint)
    }

    /** Horizon rail, then tile rows that grow toward the viewer: a cheap sense of depth. */
    private fun drawFloor(canvas: Canvas, w: Float, h: Float, horizon: Float) {
        paint.color = floorColor
        canvas.drawRect(0f, horizon, w, h, paint)
        paint.color = horizonColor
        canvas.drawRect(0f, horizon, w, horizon + unit, paint)
        paint.color = horizonLight
        var x = 0f
        var i = 0
        while (x < w) {
            if (i % 6 == 0) canvas.drawRect(x, horizon, x + unit, horizon + unit, paint)
            x += unit
            i += 1
        }
        var y = horizon + unit
        var rowHeight = 2
        var tileWidth = 6
        var row = 0
        while (y < h && row < 6) {
            val bottom = (y + rowHeight * unit).coerceAtMost(h)
            var tx = -(row % 2) * (tileWidth / 2) * unit
            var col = 0
            while (tx < w) {
                paint.color = if ((col + row) % 2 == 0) tileDark else tileLight
                canvas.drawRect(tx, y, tx + tileWidth * unit, bottom, paint)
                tx += tileWidth * unit
                col += 1
            }
            y = bottom
            rowHeight += 1
            tileWidth += 3
            row += 1
        }
    }

    private fun snap(value: Float): Float = floor(value / unit) * unit

    private companion object {
        const val SLOW_TICK_MS = 200L
        const val SHOOTING_MS = 700L
    }
}
