package com.example.tabunganpintar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import kotlin.math.floor
import kotlin.math.min

/** A pet's idle animation: 72 frames of 120 ms, 12 to a row, all the same size. */
internal class PetSheet(val bitmap: Bitmap) {
    val frameWidth = bitmap.width / COLUMNS
    val frameHeight = bitmap.height / ROWS

    /** Draws [frame] with its bottom center at ([centerX], [bottom]), each art pixel [cellX] by [cellY] screen pixels. */
    fun draw(canvas: Canvas, paint: Paint, frame: Int, centerX: Float, bottom: Float, cellX: Float, cellY: Float = cellX) {
        val index = frame.mod(FRAMES)
        src.set(0, 0, frameWidth, frameHeight)
        src.offset(index % COLUMNS * frameWidth, index / COLUMNS * frameHeight)
        val left = floor(centerX - frameWidth * cellX / 2f)
        dst.set(left, bottom - frameHeight * cellY, left + frameWidth * cellX, bottom)
        canvas.drawBitmap(bitmap, src, dst, paint)
    }

    private val src = Rect()
    private val dst = RectF()

    companion object {
        const val FRAMES = 72
        const val FRAME_MS = 120L
        private const val COLUMNS = 12
        private const val ROWS = 6
        /** The widest and tallest pet frames, so every pet can be drawn at one shared scale. */
        const val MAX_WIDTH = 44
        const val MAX_HEIGHT = 42
    }
}

/** Pet sheets and human portraits from drawable-nodpi, decoded once and kept (about 2 MB in all). */
internal object PetArt {
    private val sheets = HashMap<String, PetSheet>()
    private val portraits = HashMap<String, Bitmap>()

    fun sheet(context: Context, petId: String): PetSheet = sheets.getOrPut(petId) {
        PetSheet(decode(context, when (petId) {
            "kapas" -> R.drawable.pet_kapas
            "mizu" -> R.drawable.pet_mizu
            "lili" -> R.drawable.pet_lili
            "sora" -> R.drawable.pet_sora
            else -> R.drawable.pet_zamrud
        }))
    }

    fun portrait(context: Context, petId: String): Bitmap = portraits.getOrPut(petId) {
        decode(context, when (petId) {
            "kapas" -> R.drawable.portrait_kapas
            "mizu" -> R.drawable.portrait_mizu
            "lili" -> R.drawable.portrait_lili
            "sora" -> R.drawable.portrait_sora
            else -> R.drawable.portrait_zamrud
        })
    }

    private fun decode(context: Context, id: Int): Bitmap =
        BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false })

    /** Nearest-neighbor paint: pixel art must never be smoothed. */
    fun paint() = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
        isDither = false
    }

    // The gacha's own colors, the same in GELAP and TERANG like the piggy bank.
    fun color(rarity: PetRarity): Int = when (rarity) {
        PetRarity.COMMON -> 0xFFBFD3E6.toInt()
        PetRarity.RARE -> 0xFF4FB4FF.toInt()
        PetRarity.EPIC -> 0xFFC274FF.toInt()
        PetRarity.LEGENDARY -> 0xFFFFC93C.toInt()
    }
}

/**
 * A pet standing on the view's bottom edge with its idle animation. All pets share one scale, so the
 * dragon stays bigger than the rabbit. With [silhouette] set it is a still shape in that color (not
 * owned yet). With motion off it stands still.
 */
class PetView(context: Context) : View(context) {
    private val paint = PetArt.paint()
    private var tick = (Math.random() * PetSheet.FRAMES).toInt()

    var petId: String? = null
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }
    var silhouette: Int? = null
        set(value) {
            field = value
            paint.colorFilter = value?.let { PorterDuffColorFilter(it, PorterDuff.Mode.SRC_IN) }
            invalidate()
        }

    private val idle = object : Runnable {
        override fun run() {
            if (!isAttachedToWindow) return
            if (petId != null && silhouette == null && motionEnabled(context)) {
                tick = (tick + 1) % PetSheet.FRAMES
                invalidate()
            }
            postDelayed(this, PetSheet.FRAME_MS)
        }
    }

    /** A happy little jump. */
    fun jump() {
        if (motionEnabled(context)) petHop(this)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(idle)
        post(idle)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(idle)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val id = petId ?: return
        val cell = floor(min(width.toFloat() / PetSheet.MAX_WIDTH, height.toFloat() / PetSheet.MAX_HEIGHT)).coerceAtLeast(1f)
        val still = silhouette != null || !motionEnabled(context)
        PetArt.sheet(context, id).draw(canvas, paint, if (still) 0 else tick, width / 2f, height.toFloat(), cell)
    }
}

/** A pet's human form as a square picture in a pixel frame; a padlock on a dark card while [petId] is null. */
class PortraitView(context: Context) : View(context) {
    private val paint = PetArt.paint()
    private val frame = insetFrame(context)
    private val dst = Rect()
    var petId: String? = null
        set(value) { field = value; invalidate() }
    var border: Int = context.getColor(R.color.outline)
        set(value) { field = value; frame.borderColor = value; invalidate() }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(size, size)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        frame.setBounds(0, 0, width, height)
        frame.draw(canvas)
        val unit = context.pixelUnit()
        val id = petId
        if (id != null) {
            dst.set(unit, unit, width - unit, height - unit)
            canvas.drawBitmap(PetArt.portrait(context, id), null, dst, paint)
        } else {
            val lock = Sprites.LOCK
            val cell = floor(width * 0.4f / lock.width).coerceAtLeast(1f)
            lock.draw(canvas, paint, floor((width - lock.width * cell) / 2f), floor((height - lock.height * cell) / 2f), cell)
        }
    }
}

/**
 * The square stage on Main. Alone, the piggy bank fills it; with a companion the bank moves to the left
 * at [PIGGY_SHARE] of the size and the pet stands on the same floor line at the right.
 */
class PiggyStageLayout @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : android.widget.FrameLayout(context, attrs) {
    val piggy = PiggyBankView(context)
    val pet = PetView(context).apply { visibility = GONE }

    init {
        addView(piggy, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.BOTTOM or Gravity.START))
        addView(pet, LayoutParams(0, 0, Gravity.BOTTOM or Gravity.END))
    }

    /** Where feet and coins land, in this layout's coordinates. */
    val floorLine: Float get() = piggy.top + piggy.floorY(piggy.width, piggy.height)

    fun setCompanion(petId: String?) {
        if (pet.petId == petId) return
        pet.petId = petId
        pet.visibility = if (petId == null) GONE else VISIBLE
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = min(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
        val bank = piggy.layoutParams as LayoutParams
        if (pet.petId == null) {
            bank.width = LayoutParams.MATCH_PARENT
            bank.height = LayoutParams.MATCH_PARENT
        } else {
            bank.width = (size * PIGGY_SHARE).toInt()
            bank.height = bank.width
            val place = pet.layoutParams as LayoutParams
            place.width = (size * PET_SHARE).toInt()
            place.height = place.width
            place.bottomMargin = (bank.height - piggy.floorY(bank.width, bank.height)).toInt()
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private companion object {
        const val PIGGY_SHARE = 0.68f
        const val PET_SHARE = 0.4f
    }
}

/** Up, down and a small squash on landing. */
private fun petHop(view: View) {
    view.animate().cancel()
    view.pivotY = view.height.toFloat()
    view.translationY = 0f
    view.scaleY = 1f
    view.animate().translationY(-view.height * 0.22f).scaleY(1.06f).setDuration(130).withEndAction {
        view.animate().translationY(0f).scaleY(0.88f).setDuration(120).withEndAction {
            view.animate().scaleY(1f).setDuration(110).start()
        }.start()
    }.start()
}
