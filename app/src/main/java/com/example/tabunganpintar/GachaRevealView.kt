package com.example.tabunganpintar

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Full-screen gacha reveal above the whole app (under the FxLayer, which adds coins and confetti).
 *
 * One pull: the capsule drops, its heart beats, and each beat may lift its color one rarity step. The
 * color never goes above the real result, so a step up is always a promise, never a fake near-miss. An
 * Epic holds its breath before it opens and a Legendary goes dark first. The third copy then turns the
 * pet into its human form.
 *
 * Ten pulls: ten capsules rain down, show their colors together and pop one by one; a new pet, an Epic,
 * a Legendary or a human form gets its own short scene, and a summary ends it.
 *
 * A tap skips ahead. Full-screen flashes stay under three a second. With motion off only the final
 * picture is shown. The pull is already saved before this opens, so closing the app loses nothing.
 */
@SuppressLint("ViewConstructor")
class GachaRevealView(
    private val host: MainActivity,
    private val onTapWhileWaiting: () -> Unit,
    private val onAgain: () -> Unit,
    private val onClose: () -> Unit
) : FrameLayout(host) {
    private enum class Scene { WAIT, SOLO, BATCH, SUMMARY }

    /** Something that happens once when the scene's clock passes [at]. */
    private class Cue(val at: Float, val run: () -> Unit)

    /** The clock of one pull's scene, in seconds; worked out up front from its rarity. */
    private class Solo(val pull: PetPull, val quick: Boolean) {
        val spec = Pets.find(pull.petId) ?: Pets.all.first()
        val tier = spec.rarity.ordinal
        val beats = if (quick) 1 else tier + 1
        val hushAt = LAND + 0.15f + beats * BEAT
        val open = hushAt + when (spec.rarity) {
            PetRarity.LEGENDARY -> 1.3f
            PetRarity.EPIC -> 0.45f
            else -> 0f
        }
        val color = open + 0.5f
        val stars = tier + 2
        val info = color + 0.2f + stars * STAR_STEP
        val human = info + 0.8f
        val humanShow = human + 1.6f
        val end = if (pull.unlockedHuman) humanShow + 0.9f else info + 0.35f

        /** The color step shown at [t]: one up per finished beat, never above the real rarity. */
        fun shownTier(t: Float): Int =
            if (quick) tier else ((t - LAND - 0.15f) / BEAT).toInt().coerceIn(0, tier)
    }

    private val sounds get() = host.sounds
    private val fx get() = host.fx
    private val motion = motionEnabled(host)
    private val density = resources.displayMetrics.density
    /** The backdrop and capsules are drawn this coarse, then scaled up without smoothing. */
    private val cell = host.dp(3).coerceAtLeast(1).toFloat()
    private var art: Bitmap? = null
    private var artCanvas = Canvas()
    private val dst = Rect()
    private val blit = PetArt.paint()
    private val petPaint = PetArt.paint()
    private val paint = Paint().apply { isAntiAlias = false }
    private val text = Paint().apply {
        isAntiAlias = true
        typeface = pixelFont(host)
        textAlign = Paint.Align.CENTER
    }
    private val white = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
    private val ray = Path()
    private val hsv = floatArrayOf(0f, 0.65f, 1f)

    private var pulls: List<PetPull> = emptyList()
    private var scene = Scene.WAIT
    private var time = 0f
    /** Never jumps on a skip: turns the rays and runs the idle animation. */
    private var clock = 0f
    private var lastFrame = 0L
    private var cues: List<Cue> = emptyList()
    private var nextCue = 0
    private var solo: Solo? = null
    private var batchTime = 0f
    private var batchCues: List<Cue> = emptyList()
    private var batchNext = 0
    private var opened = BooleanArray(0)
    private var fast = false
    private var shakeLeft = 0f
    private var shakeSize = 0f

    private val againButton = makeButton(host, "") { onAgain() }.apply {
        fitWidth = true
        setPrimary(PetArt.color(PetRarity.LEGENDARY), INK)
    }
    private val closeButton = makeButton(host, host.getString(R.string.gacha_done)) { onClose() }.apply {
        fitWidth = true
        setPrimary(0xFFD9CEF2.toInt(), INK)
    }
    private val buttons = LinearLayout(host).apply {
        orientation = LinearLayout.HORIZONTAL
        visibility = View.GONE
        addView(closeButton, LinearLayout.LayoutParams(0, host.dp(60), 1f))
        addView(againButton, LinearLayout.LayoutParams(0, host.dp(60), 1.4f).apply { marginStart = host.dp(8) })
    }
    private val bottomInset = host.findViewById<View>(R.id.main).paddingBottom

    init {
        setWillNotDraw(false)
        isClickable = true
        isFocusable = true
        setOnClickListener { tap() }
        val side = host.dp(16)
        addView(buttons, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
            setMargins(side, 0, side, side + bottomInset)
        })
    }

    /** Starts the show; before this the view is an invisible shield that only passes on taps. */
    fun play(results: List<PetPull>) {
        pulls = results
        buttons.visibility = View.GONE
        opened = BooleanArray(results.size)
        lastFrame = 0L
        if (results.size == 1) startSolo(Solo(results.first(), quick = false)) else startBatch()
        if (!motion) {
            if (results.size > 1) showSummary() else solo?.let { skipTo(it.end) }
            runCues()
        }
        invalidate()
    }

    /** Back to the invisible shield, while the machine cranks for another pull. */
    fun waitForMachine() {
        scene = Scene.WAIT
        solo = null
        cues = emptyList()
        nextCue = 0
        buttons.visibility = View.GONE
        invalidate()
    }

    /** A tap (or Back): skip to the pet, then to the end of the scene, then on. */
    fun tap() {
        val current = solo
        when (scene) {
            Scene.WAIT -> onTapWhileWaiting()
            Scene.BATCH -> fast = true
            Scene.SUMMARY -> Unit
            Scene.SOLO -> if (current != null) when {
                time < current.open -> skipTo(current.open)
                current.pull.unlockedHuman && time < current.humanShow -> skipTo(current.humanShow)
                time < current.end -> skipTo(current.end)
                pulls.size > 1 -> resumeBatch()
            }
        }
        invalidate()
    }

    /** Back closes the reveal once the buttons are up; before that it skips like a tap. */
    fun back() {
        if (buttons.visibility == View.VISIBLE) onClose() else tap()
    }

    // ----- Scenes -----

    private fun startSolo(next: Solo) {
        solo = next
        scene = Scene.SOLO
        time = 0f
        fast = false
        val rarity = next.spec.rarity
        val color = PetArt.color(rarity)
        cues = buildList {
            add(Cue(LAND) {
                sounds.play(Sfx.REEL_STOP, 0.7f)
                performHapticFeedback(Haptics.TAP)
                shake(5f, 0.25f)
                fx.sparkle(cx, cy + CAPSULE * cell, 14, Color.WHITE, 1f)
            })
            for (beat in 0 until next.beats) {
                val at = LAND + 0.15f + beat * BEAT
                add(Cue(at) {
                    sounds.play(Sfx.HEARTBEAT, 1f + beat * 0.18f)
                    performHapticFeedback(Haptics.TAP)
                })
                // The beat ends in a color step, unless this is the one that opens the capsule.
                if (!next.quick && beat < next.tier) add(Cue(at + BEAT - 0.01f) {
                    val up = PetArt.color(PetRarity.entries[beat + 1])
                    sounds.play(Sfx.TIER_UP, 0.85f + beat * 0.2f)
                    performHapticFeedback(Haptics.CONFIRM)
                    fx.flash(up, 0.3f, 300)
                    fx.ring(cx, cy, up, width * (0.4f + beat * 0.15f))
                    fx.sparkle(cx, cy, 18 + beat * 10, up, 1.4f)
                    shake(4f + beat * 3f, 0.3f)
                })
            }
            if (rarity >= PetRarity.EPIC) add(Cue(next.hushAt) { sounds.play(Sfx.CHARGE, if (rarity == PetRarity.EPIC) 1.8f else 0.8f) })
            add(Cue(next.open) {
                sounds.play(if (rarity == PetRarity.LEGENDARY) Sfx.LEGENDARY else if (rarity == PetRarity.EPIC) Sfx.EPIC else Sfx.POP)
                performHapticFeedback(Haptics.HEAVY)
                fx.flash(Color.WHITE, 0.55f + next.tier * 0.12f, 420L + next.tier * 120L)
                shake(6f + next.tier * 4f, 0.35f + next.tier * 0.15f)
                fx.ring(cx, cy, color, width * 0.6f)
                fx.ring(cx, cy, Color.WHITE, width * 0.4f, delay = 0.1f)
                fx.sparkle(cx, cy, 20 + next.tier * 14, color, 1.6f)
                if (rarity >= PetRarity.EPIC) {
                    fx.ring(cx, cy, color, width * 0.95f, delay = 0.2f)
                    fx.confetti(cx, cy, if (rarity == PetRarity.LEGENDARY) 140 else 70, 1.3f)
                }
            })
            if (rarity == PetRarity.LEGENDARY) {
                add(Cue(next.open + 0.35f) { fx.coinBurst(cx, cy, 36, power = 1.6f) })
                add(Cue(next.open + 0.9f) {
                    fx.coinRain(0f, width.toFloat(), 0f, height * 0.94f, 34)
                    performHapticFeedback(Haptics.HEAVY)
                })
            }
            for (star in 0 until next.stars) add(Cue(next.color + 0.2f + star * STAR_STEP) {
                sounds.play(Sfx.STAR, 0.8f + star * 0.14f)
                performHapticFeedback(Haptics.TAP)
                fx.sparkle(starX(star, next.stars), starY(), 5, color, 0.6f)
            })
            add(Cue(next.info) {
                if (next.pull.isNew && rarity <= PetRarity.RARE) sounds.play(Sfx.WIN)
                describe(soloDescription(next))
            })
            if (next.pull.unlockedHuman) {
                add(Cue(next.human) { sounds.play(Sfx.EVOLVE) })
                add(Cue(next.humanShow) {
                    sounds.play(if (rarity == PetRarity.LEGENDARY) Sfx.LEGENDARY else Sfx.EPIC)
                    performHapticFeedback(Haptics.HEAVY)
                    fx.flash(Color.WHITE, 0.8f, 600)
                    fx.ring(cx, cy, PINK, width * 0.9f)
                    fx.confetti(cx, cy, 110, 1.3f)
                    fx.sparkle(cx, cy, 40, PINK, 1.8f)
                    shake(9f, 0.5f)
                    describe(soloDescription(next))
                })
            }
            if (pulls.size == 1) add(Cue(next.end) { showButtons() })
        }.sortedBy { it.at }
        nextCue = 0
    }

    private fun isSpecial(pull: PetPull): Boolean =
        pull.isNew || pull.unlockedHuman || (Pets.find(pull.petId)?.rarity ?: PetRarity.COMMON) >= PetRarity.EPIC

    private fun startBatch() {
        solo = null
        scene = Scene.BATCH
        time = 0f
        fast = false
        val best = pulls.maxOf { Pets.find(it.petId)?.rarity ?: PetRarity.COMMON }
        cues = buildList {
            pulls.indices.forEach { i ->
                add(Cue(i * DROP_STEP + DROP) {
                    sounds.play(Sfx.REEL_STOP, 0.9f + i * 0.06f, 0.7f)
                    performHapticFeedback(Haptics.TAP)
                    shake(2f, 0.1f)
                })
            }
            add(Cue(GLEAM - 0.5f) { sounds.play(Sfx.CHARGE, 1.9f) })
            // All ten show their colors at once: the moment you look for gold.
            add(Cue(GLEAM) {
                val color = PetArt.color(best)
                sounds.play(Sfx.TIER_UP, 0.8f + best.ordinal * 0.2f)
                performHapticFeedback(if (best >= PetRarity.EPIC) Haptics.HEAVY else Haptics.CONFIRM)
                fx.flash(color, 0.25f + best.ordinal * 0.12f, 400)
                if (best >= PetRarity.EPIC) shake(8f, 0.4f)
                pulls.forEachIndexed { i, pull ->
                    val tier = Pets.find(pull.petId)?.rarity ?: PetRarity.COMMON
                    if (tier >= PetRarity.EPIC) fx.ring(gridX(i), gridY(i), PetArt.color(tier), width * 0.25f)
                    fx.sparkle(gridX(i), gridY(i), 3 + tier.ordinal * 4, PetArt.color(tier), 0.7f)
                }
            })
            pulls.forEachIndexed { i, pull ->
                add(Cue(OPEN_START + i * OPEN_STEP) {
                    opened[i] = true
                    if (isSpecial(pull)) {
                        batchTime = time
                        batchCues = cues
                        batchNext = nextCue
                        startSolo(Solo(pull, quick = true))
                    } else {
                        val color = PetArt.color(Pets.find(pull.petId)?.rarity ?: PetRarity.COMMON)
                        sounds.play(Sfx.POP, 0.8f + i * 0.08f)
                        performHapticFeedback(Haptics.TAP)
                        fx.sparkle(gridX(i), gridY(i), 10, color, 0.9f)
                        fx.ring(gridX(i), gridY(i), color, gridSize * 0.9f)
                    }
                })
            }
            add(Cue(OPEN_START + pulls.size * OPEN_STEP + 0.4f) { showSummary() })
        }.sortedBy { it.at }
        nextCue = 0
    }

    private fun resumeBatch() {
        solo = null
        scene = Scene.BATCH
        time = batchTime
        cues = batchCues
        nextCue = batchNext
    }

    private fun showSummary() {
        scene = Scene.SUMMARY
        solo = null
        cues = emptyList()
        nextCue = 0
        opened.fill(true)
        sounds.play(Sfx.MILESTONE)
        describe(pulls.groupingBy { it.petId }.eachCount().entries.joinToString(", ") { (id, count) ->
            "${context.getString(CatalogText.petName(id))} ×$count"
        })
        showButtons()
    }

    private fun showButtons() {
        val state = host.gameState ?: return
        val count = pulls.size
        againButton.text = context.getString(R.string.gacha_again, formatCompactMoney(Pets.cost(state, count)))
        againButton.isEnabled = Pets.canPull(state, count)
        buttons.visibility = View.VISIBLE
        // A moment without touch, so a tap meant to skip never buys another pull.
        againButton.isClickable = false
        closeButton.isClickable = false
        postDelayed({
            againButton.isClickable = true
            closeButton.isClickable = true
        }, BUTTON_GUARD_MS)
        if (motion) {
            buttons.alpha = 0f
            buttons.translationY = host.dp(30).toFloat()
            buttons.animate().alpha(1f).translationY(0f).setDuration(260).start()
        }
    }

    private fun describe(value: String) {
        contentDescription = value
        ViewCompat.setAccessibilityPaneTitle(this, value)
    }

    private fun soloDescription(solo: Solo): String = listOf(
        context.getString(CatalogText.rarity(solo.spec.rarity)),
        context.getString(CatalogText.petName(solo.spec.id)),
        context.getString(CatalogText.species(solo.spec.id)),
        statusText(solo.pull)
    ).joinToString(". ")

    private fun statusText(pull: PetPull): String = when {
        pull.isNew -> context.getString(R.string.gacha_new)
        pull.unlockedHuman -> context.getString(R.string.gacha_human_open)
        pull.refund > 0L -> context.getString(R.string.gacha_refund, formatCompactMoney(pull.refund))
        else -> context.getString(R.string.gacha_copies, pull.copies.coerceAtMost(Pets.HUMAN_COPIES), Pets.HUMAN_COPIES)
    }

    // ----- Clock -----

    /** Moves the scene to [at]; what would have happened before it is dropped, not played in a burst. */
    private fun skipTo(at: Float) {
        while (nextCue < cues.size && cues[nextCue].at < at) nextCue++
        time = at
        solo?.let { if (at >= it.info) describe(soloDescription(it)) }
        if (!motion) nextCue = cues.indexOfLast { it.at >= at }.coerceAtLeast(0)
    }

    private fun runCues() {
        while (nextCue < cues.size && cues[nextCue].at <= time) {
            val before = cues
            val cue = cues[nextCue++]
            cue.run()
            // The cue switched scenes: the rest belongs to the old one.
            if (cues !== before) return
        }
    }

    private fun advance() {
        val now = SystemClock.uptimeMillis()
        val dt = if (lastFrame == 0L) 0f else ((now - lastFrame) / 1000f).coerceAtMost(0.05f)
        lastFrame = now
        clock += dt
        time += if (fast && scene == Scene.BATCH) dt * 5f else dt
        if (shakeLeft > 0f) shakeLeft -= dt
        runCues()
    }

    private fun shake(sizeDp: Float, seconds: Float) {
        shakeSize = sizeDp * density / seconds
        shakeLeft = seconds
    }

    // ----- Geometry -----

    private val cx get() = width / 2f
    private val cy get() = height * 0.42f
    private val petCell get() = floor(min(width * 0.62f / PetSheet.MAX_WIDTH, height * 0.32f / PetSheet.MAX_HEIGHT)).coerceAtLeast(1f)
    private val cardSize get() = min(width * 0.62f, height * 0.34f)
    /** Half the height kept free for the pet or its picture; the texts sit above and below it. */
    private val half get() = maxOf(petCell * PetSheet.MAX_HEIGHT, cardSize) / 2f
    private val starCell get() = host.dp(4).toFloat()
    private fun starX(index: Int, count: Int) = cx + (index - (count - 1) / 2f) * starCell * 9f
    private fun starY() = cy - half - 30f * density

    /** The ten capsules stand in rows of three, four and three. */
    private val gridSize get() = min(width / 4.25f, height * 0.6f / 3.5f)
    private fun gridRow(i: Int) = if (i < 3) 0 else if (i < 7) 1 else 2
    private fun gridX(i: Int): Float = when (gridRow(i)) {
        0 -> cx + (i - 1) * gridSize
        1 -> cx + (i - 4.5f) * gridSize
        else -> cx + (i - 8) * gridSize
    }
    private fun gridY(i: Int): Float = height * 0.43f + (gridRow(i) - 1) * gridSize * 1.22f

    // ----- Drawing -----

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        art = Bitmap.createBitmap((w / cell).toInt() + 1, (h / cell).toInt() + 1, Bitmap.Config.ARGB_8888).also { artCanvas = Canvas(it) }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val art = art ?: return
        if (scene == Scene.WAIT) return
        if (motion) advance()
        canvas.save()
        if (motion && shakeLeft > 0f) {
            val reach = shakeSize * shakeLeft
            canvas.translate(
                floor(((Math.random() * 2 - 1) * reach / cell).toFloat()) * cell,
                floor(((Math.random() * 2 - 1) * reach / cell).toFloat()) * cell
            )
        }
        val current = solo
        if (scene == Scene.SOLO && current != null) drawSoloBack(current) else drawBatchBack()
        // One coarse cell of overdraw on each side hides the edge while the screen shakes.
        dst.set(0, 0, (art.width * cell).toInt(), (art.height * cell).toInt())
        canvas.drawColor(NIGHT)
        canvas.drawBitmap(art, null, dst, blit)
        if (scene == Scene.SOLO && current != null) drawSoloFront(canvas, current) else drawBatchFront(canvas)
        canvas.restore()
        if (motion) postInvalidateOnAnimation()
    }

    /** Legendary light runs slowly through the rainbow; every other rarity keeps its color. */
    private fun lightColor(tier: Int, offset: Float = 0f): Int {
        if (tier < PetRarity.LEGENDARY.ordinal) return PetArt.color(PetRarity.entries[tier])
        hsv[0] = ((clock * 50f + offset * 360f) % 360f + 360f) % 360f
        return Color.HSVToColor(hsv)
    }

    private fun drawRays(x: Float, y: Float, tier: Int, strength: Float, count: Int = 14) {
        if (strength <= 0.01f) return
        val reach = hypot(artCanvas.width.toFloat(), artCanvas.height.toFloat())
        paint.style = Paint.Style.FILL
        for (i in 0 until count) {
            val angle = i * 2 * PI.toFloat() / count + clock * 0.35f
            val wide = PI.toFloat() / count * (0.55f + 0.2f * sin(clock * 2f + i * 1.7f))
            ray.rewind()
            ray.moveTo(x, y)
            ray.lineTo(x + cos(angle - wide) * reach, y + sin(angle - wide) * reach)
            ray.lineTo(x + cos(angle + wide) * reach, y + sin(angle + wide) * reach)
            ray.close()
            paint.color = lightColor(tier, i / count.toFloat())
            paint.alpha = (strength * 120).toInt().coerceIn(0, 255)
            artCanvas.drawPath(ray, paint)
        }
        // A stepped halo instead of a smooth gradient.
        for (step in 3 downTo 1) {
            paint.color = lightColor(tier)
            paint.alpha = (strength * 46).toInt().coerceIn(0, 255)
            artCanvas.drawCircle(x, y, 18f + step * 13f * (0.6f + strength * 0.6f), paint)
        }
        paint.alpha = 255
    }

    private fun drawSoloBack(s: Solo) {
        val c = artCanvas
        val x = cx / cell
        val y = cy / cell
        val tier = s.shownTier(time)
        val before = time < s.open
        val hush = before && s.spec.rarity >= PetRarity.EPIC && time >= s.hushAt
        val progress = ((time - LAND) / (s.hushAt - LAND)).coerceIn(0f, 1f)
        c.drawColor(if (hush) 0xFF040208.toInt() else PixelPalette.mix(NIGHT, lightColor(tier), if (before) 0.06f + progress * 0.08f else 0.2f))
        when {
            hush -> Unit
            before -> drawRays(x, y, tier, (progress * (0.35f + tier * 0.15f)).coerceAtMost(0.8f))
            else -> drawRays(x, y, s.tier, (1f - (time - s.open) * 0.25f).coerceAtLeast(0.55f + s.tier * 0.1f), 14 + s.tier * 2)
        }
        if (before) {
            drawInflow(x, y, if (hush) s.tier else tier, if (hush) 1f else progress)
            drawCapsule(s, x, y, tier, hush)
        } else {
            drawShell(s, x, y)
            drawFloaters(s.tier)
        }
    }

    /** Pixels of light that are sucked into the capsule, more and faster as it gets ready to open. */
    private fun drawInflow(x: Float, y: Float, tier: Int, strength: Float) {
        if (time < LAND) return
        val count = (14 + strength * 46).toInt()
        paint.style = Paint.Style.FILL
        for (i in 0 until count) {
            val seed = (i * 0.61803f) % 1f
            val phase = (clock * (0.7f + strength * 0.9f) + seed * 7f) % 1f
            val radius = (1f - phase).pow(1.6f) * 95f + CAPSULE * 0.8f
            val angle = seed * 44f + phase * 1.1f
            val size = if (phase < 0.6f) 2f else 1f
            paint.color = if (i % 4 == 0) Color.WHITE else lightColor(tier, seed)
            val px = floor(x + cos(angle) * radius)
            val py = floor(y + sin(angle) * radius)
            artCanvas.drawRect(px, py, px + size, py + size, paint)
        }
    }

    private fun drawCapsule(s: Solo, x: Float, y: Float, tier: Int, hush: Boolean) {
        val c = artCanvas
        val fall = (time / LAND).coerceAtMost(1f)
        val top = y - (1f - fall * fall) * (y + CAPSULE * 2)
        val beatTime = ((time - LAND - 0.15f) % BEAT).coerceAtLeast(0f)
        val beating = time > LAND + 0.15f && !hush
        // Heartbeat: a quick swell; then a wobble that grows with every beat.
        val swell = if (beating) (1f - (beatTime / 0.22f).coerceAtMost(1f)) * 0.16f else 0f
        val beat = ((time - LAND - 0.15f) / BEAT).toInt().coerceAtLeast(0)
        val wobble = when {
            hush -> sin(time * 75f) * 4f
            beating -> sin(beatTime * 34f) * (7f + beat * 4f) * (beatTime / BEAT)
            else -> 0f
        }
        val squash = if (time in LAND..(LAND + 0.15f)) 1f - (time - LAND) / 0.15f else 0f
        c.save()
        c.scale(1f + squash * 0.25f + swell, 1f - squash * 0.25f + swell, x, top + CAPSULE * squash)
        Capsule.draw(c, paint, x, top, CAPSULE, if (tier == 3) PetArt.color(PetRarity.LEGENDARY) else lightColor(tier), wobble + (1f - fall) * 240f)
        c.restore()
        // Light breaks out of the seam while everything else is dark.
        if (hush) {
            val p = ((time - s.hushAt) / (s.open - s.hushAt)).coerceIn(0f, 1f)
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            val seam = CAPSULE * (0.3f + p * 1.1f)
            c.drawRect(x - seam, y - 1f - p * 2f, x + seam, y + 1f + p * 2f, paint)
            for (i in 0 until (p * 11).toInt()) {
                val angle = i * 2.4f + 0.3f
                val reach = CAPSULE * (0.5f + p * p * 3.4f)
                ray.rewind()
                ray.moveTo(x, y)
                ray.lineTo(x + cos(angle - 0.05f) * reach, y + sin(angle - 0.05f) * reach)
                ray.lineTo(x + cos(angle + 0.05f) * reach, y + sin(angle + 0.05f) * reach)
                ray.close()
                paint.color = if (i % 2 == 0) Color.WHITE else lightColor(s.tier, i / 11f)
                c.drawPath(ray, paint)
            }
        }
    }

    /** The two halves of the capsule fly apart. */
    private fun drawShell(s: Solo, x: Float, y: Float) {
        val p = (time - s.open) / 0.45f
        if (p >= 1f) return
        val color = PetArt.color(s.spec.rarity)
        val away = p * 70f
        for (side in intArrayOf(-1, 1)) {
            artCanvas.save()
            artCanvas.translate(side * away * 0.5f, side * away)
            artCanvas.rotate(side * p * 120f, x, y)
            if (side < 0) artCanvas.clipRect(x - CAPSULE - 2, y - CAPSULE - 2, x + CAPSULE + 2, y)
            else artCanvas.clipRect(x - CAPSULE - 2, y, x + CAPSULE + 2, y + CAPSULE + 2)
            Capsule.draw(artCanvas, paint, x, y, CAPSULE, color)
            artCanvas.restore()
        }
    }

    /** Slow sparks that rise behind the pet. */
    private fun drawFloaters(tier: Int) {
        paint.style = Paint.Style.FILL
        for (i in 0 until 10 + tier * 10) {
            val seed = (i * 0.61803f) % 1f
            val rise = (clock * (0.08f + seed * 0.12f) + seed * 5f) % 1f
            val x = floor((seed * 7f % 1f) * artCanvas.width + sin(clock * 1.5f + i) * 3f)
            val y = floor((1f - rise) * artCanvas.height)
            paint.color = if (i % 3 == 0) Color.WHITE else lightColor(tier, seed)
            artCanvas.drawRect(x, y, x + 1, y + 1, paint)
            if (i % 4 == 0) {
                artCanvas.drawRect(x - 1, y, x + 2, y + 1, paint)
                artCanvas.drawRect(x, y - 1, x + 1, y + 2, paint)
            }
        }
    }

    private val idleFrame get() = if (motion) (clock * 1000 / PetSheet.FRAME_MS).toInt() else 0

    /** 0 to 1 with a springy overshoot. */
    private fun spring(p: Float): Float {
        if (p <= 0f) return 0f
        if (p >= 1f) return 1f
        val q = p - 1f
        return 1f + 2.9f * q * q * q + 1.9f * q * q
    }

    private fun drawSoloFront(canvas: Canvas, s: Solo) {
        if (time < s.open) {
            if (time > LAND) drawText(canvas, context.getString(R.string.gacha_tap_skip), height - bottomInset - 28f * density, 11f, 0xFF8E82AE.toInt())
            return
        }
        val color = PetArt.color(s.spec.rarity)
        val human = s.pull.unlockedHuman && time >= s.humanShow
        val morphing = s.pull.unlockedHuman && time >= s.human && !human
        val sheet = PetArt.sheet(context, s.spec.id)
        val feet = cy + sheet.frameHeight * petCell / 2f
        when {
            human -> drawPortrait(canvas, s, spring((time - s.humanShow) / 0.5f))
            morphing -> {
                // White shapes trade places faster and faster; both are white, so nothing flickers.
                val p = (time - s.human) / (s.humanShow - s.human)
                if ((p * p * 7f).toInt() % 2 == 1) {
                    paint.style = Paint.Style.FILL
                    paint.color = Color.WHITE
                    val r = cardSize / 2f
                    canvas.drawRect(cx - r, cy - r, cx + r, cy + r, paint)
                } else {
                    petPaint.colorFilter = white
                    sheet.draw(canvas, petPaint, 0, cx, feet, petCell)
                    petPaint.colorFilter = null
                }
            }
            else -> {
                val grow = spring((time - s.open) / 0.5f)
                val hidden = time < s.color
                petPaint.colorFilter = if (hidden) white else null
                val bounce = if (hidden || !motion) 0f else abs(sin((time - s.color) * 9f)) * (1f - (time - s.color) / 0.8f).coerceAtLeast(0f) * 26f * density
                sheet.draw(canvas, petPaint, idleFrame, cx, cy + (feet - cy) * grow - bounce, petCell * grow)
                petPaint.colorFilter = null
            }
        }
        if (time < s.color) return

        // Rarity slams in from large to normal, then the stars, then the name and what the copy did.
        val slam = 1f + (1f - ((time - s.color) / 0.18f).coerceAtMost(1f)) * 1.6f
        drawText(canvas, context.getString(CatalogText.rarity(s.spec.rarity)) + if (s.tier == 3) "!!" else "", starY() - 26f * density, (18f + s.tier * 4f) * slam, if (s.tier == 3) lightColor(3) else color)
        for (i in 0 until s.stars) {
            val p = (time - s.color - 0.2f - i * STAR_STEP) / 0.16f
            if (p <= 0f) continue
            val size = starCell * (1f + (1f - p.coerceAtMost(1f)) * 1.5f)
            val star = Sprites.STAR
            star.draw(canvas, paint, starX(i, s.stars) - star.width * size / 2f, starY() - star.height * size / 2f, size, 0xFF2A1A08.toInt())
        }
        if (time < s.info) return
        val pop = spring((time - s.info) / 0.3f)
        val under = cy + half + 38f * density
        drawText(canvas, context.getString(CatalogText.petName(s.spec.id)), under, 30f * pop, Color.WHITE)
        val state = host.gameState
        val bonus = if (state == null) "" else CatalogText.bonus(context, Pets.tapBonus(state, s.spec), Pets.incomeBonus(state, s.spec))
        drawText(canvas, bonus, under + 24f * density, 13f, 0xFFD9CEF2.toInt())
        val status = if (s.pull.unlockedHuman && !human) context.getString(R.string.gacha_copies, Pets.HUMAN_COPIES, Pets.HUMAN_COPIES) else statusText(s.pull)
        drawText(canvas, status, under + 54f * density, if (s.pull.isNew || human) 20f * pop else 15f, if (human) PINK else if (s.pull.isNew) 0xFF8CF29A.toInt() else color)
        if (pulls.size > 1 && time >= s.end) {
            drawText(canvas, context.getString(R.string.gacha_tap_next), height - bottomInset - 40f * density, 13f, 0xFFD9CEF2.toInt())
        }
    }

    /** The human form as a card that turns over into view, with the pet at its corner. */
    private fun drawPortrait(canvas: Canvas, s: Solo, turn: Float) {
        val r = cardSize / 2f
        val edge = cell * 2f
        val color = if (s.tier == 3) lightColor(3) else PetArt.color(s.spec.rarity)
        canvas.save()
        canvas.scale(turn.coerceAtLeast(0.02f), 1f, cx, cy)
        paint.style = Paint.Style.FILL
        paint.color = INK
        canvas.drawRect(cx - r - edge * 1.5f, cy - r - edge * 1.5f, cx + r + edge * 1.5f, cy + r + edge * 1.5f, paint)
        paint.color = color
        canvas.drawRect(cx - r - edge, cy - r - edge, cx + r + edge, cy + r + edge, paint)
        dst.set((cx - r).toInt(), (cy - r).toInt(), (cx + r).toInt(), (cy + r).toInt())
        canvas.drawBitmap(PetArt.portrait(context, s.spec.id), null, dst, blit)
        canvas.restore()
        val small = floor(petCell * 0.42f).coerceAtLeast(1f)
        PetArt.sheet(context, s.spec.id).draw(canvas, petPaint, idleFrame, cx + r * 0.86f, cy + r + edge * 2, small)
    }

    private fun drawBatchBack() {
        val c = artCanvas
        val lit = time >= GLEAM || scene == Scene.SUMMARY
        val best = pulls.maxOfOrNull { Pets.find(it.petId)?.rarity?.ordinal ?: 0 } ?: 0
        c.drawColor(if (lit) PixelPalette.mix(NIGHT, lightColor(best), 0.1f) else NIGHT)
        drawRays(cx / cell, height * 0.43f / cell, if (lit) best else 0, if (lit) 0.35f + best * 0.1f else 0.15f)
        drawFloaters(if (lit) best else 0)
        pulls.forEachIndexed { i, pull ->
            if (opened[i]) return@forEachIndexed
            val fall = ((time - i * DROP_STEP) / DROP).coerceIn(0f, 1f)
            if (fall <= 0f) return@forEachIndexed
            val x = gridX(i) / cell
            val end = gridY(i) / cell
            val y = end - (1f - fall * fall) * (end + 20f)
            val tier = Pets.find(pull.petId)?.rarity?.ordinal ?: 0
            val wait = (OPEN_START + i * OPEN_STEP - time).coerceAtLeast(0f)
            val shiver = if (lit && wait < 0.5f) sin(time * 60f) * 12f else 0f
            if (lit && tier >= 2) {
                paint.style = Paint.Style.FILL
                paint.color = lightColor(tier, i / 10f)
                paint.alpha = 110
                c.drawCircle(x, y, 13f + sin(clock * 8f) * 1.5f, paint)
                paint.alpha = 255
            }
            Capsule.draw(c, paint, x, y, min(9f, gridSize / cell * 0.36f), if (lit) PetArt.color(PetRarity.entries[tier]) else Color.WHITE, (1f - fall) * 300f + shiver)
        }
    }

    private fun drawBatchFront(canvas: Canvas) {
        val small = floor(gridSize * 0.8f / PetSheet.MAX_WIDTH).coerceAtLeast(1f)
        pulls.forEachIndexed { i, pull ->
            if (!opened[i]) return@forEachIndexed
            val spec = Pets.find(pull.petId) ?: return@forEachIndexed
            val x = gridX(i)
            val y = gridY(i)
            val r = gridSize * 0.46f
            val color = if (spec.rarity == PetRarity.LEGENDARY) lightColor(3, i / 10f) else PetArt.color(spec.rarity)
            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawRect(x - r, y - r, x + r, y + r * 1.25f, paint)
            paint.color = PixelPalette.mix(NIGHT, color, 0.22f)
            canvas.drawRect(x - r + cell, y - r + cell, x + r - cell, y + r * 1.25f - cell, paint)
            PetArt.sheet(context, spec.id).draw(canvas, petPaint, idleFrame + i * 7, x, y + r * 0.8f, small)
            val label = when {
                pull.isNew -> context.getString(R.string.gacha_new)
                pull.unlockedHuman -> context.getString(R.string.gacha_human_short)
                pull.refund > 0L -> "+" + formatCompactMoney(pull.refund)
                else -> "${pull.copies}/${Pets.HUMAN_COPIES}"
            }
            drawText(canvas, label, y + r * 1.13f, 10f, if (pull.isNew) 0xFF8CF29A.toInt() else if (pull.unlockedHuman) PINK else Color.WHITE, x, r * 1.75f)
        }
        val top = gridY(0) - gridSize * 0.85f
        if (scene == Scene.SUMMARY) {
            drawText(canvas, context.getString(R.string.gacha_summary_title), top, 22f, PetArt.color(PetRarity.LEGENDARY))
        } else {
            drawText(canvas, context.getString(R.string.gacha_tap_fast), height - bottomInset - 28f * density, 11f, 0xFF8E82AE.toInt())
        }
    }

    /** Pixel-font text with a hard shadow, shrunk to fit [maxWidth]. [size] is in sp-like dp. */
    private fun drawText(canvas: Canvas, value: String, y: Float, size: Float, color: Int, x: Float = cx, maxWidth: Float = width * 0.92f) {
        if (value.isEmpty() || size <= 0.5f) return
        text.textSize = size * density
        val wide = text.measureText(value)
        if (wide > maxWidth) text.textSize *= maxWidth / wide
        val drop = (text.textSize / 9f).coerceAtLeast(1f)
        text.color = INK
        canvas.drawText(value, x + drop, y + drop, text)
        text.color = color
        canvas.drawText(value, x, y, text)
    }

    private companion object {
        const val LAND = 0.42f
        const val BEAT = 0.72f
        const val STAR_STEP = 0.17f
        /** Capsule radius in coarse cells. */
        const val CAPSULE = 20f
        const val DROP = 0.36f
        const val DROP_STEP = 0.09f
        const val GLEAM = 1.9f
        const val OPEN_START = 2.7f
        const val OPEN_STEP = 0.3f
        const val BUTTON_GUARD_MS = 450L
        // Cinema colors, the same in GELAP and TERANG.
        const val NIGHT = 0xFF120A22.toInt()
        const val INK = 0xFF140B24.toInt()
        const val PINK = 0xFFFF8FC0.toInt()
    }
}
