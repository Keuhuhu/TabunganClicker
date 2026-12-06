package com.example.tabunganpintar

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.animation.LinearInterpolator
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Spinner
import androidx.appcompat.widget.TooltipCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlin.math.floor
import kotlin.math.min

// The arcade look for the standard Android controls. The widgets stay the platform's own (AlertDialog,
// EditText, Spinner, ProgressBar, ImageButton); only their backgrounds, fonts and colors change.

/**
 * An AlertDialog builder in the arcade look: a pixel panel with a gold frame, a Silkscreen title and
 * pixel text buttons (ThemeOverlay.TabunganPintar.Dialog). The pop-in window animation follows the
 * motion setting.
 */
internal fun pixelDialogBuilder(context: Context): MaterialAlertDialogBuilder {
    val overlay = if (motionEnabled(context)) R.style.ThemeOverlay_TabunganPintar_Dialog
    else R.style.ThemeOverlay_TabunganPintar_Dialog_Still
    return MaterialAlertDialogBuilder(context, overlay).setBackground(
        PixelFrameDrawable(context).apply {
            fillColor = context.getColor(R.color.panel)
            borderColor = context.getColor(R.color.gold)
            bevel = 1
            corner = 2
        }
    )
}

/**
 * A text field in the arcade look: an inset pixel frame whose border turns gold while the field has
 * focus, and bold monospace ink text.
 */
internal fun EditText.stylePixelField() {
    val context = context
    background = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_focused), insetFrame(context, context.getColor(R.color.gold)))
        addState(intArrayOf(), insetFrame(context))
    }
    val unit = context.pixelUnit()
    setPadding(unit * 4, unit * 3, unit * 4, unit * 3)
    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    setTextColor(context.getColor(R.color.ink))
    setHintTextColor(context.getColor(R.color.muted))
}

/**
 * A Spinner in the arcade look: an inset pixel frame with a pixel arrow on the right, and a framed
 * pixel panel for the drop-down list. The adapter and its item layouts stay as they are.
 */
internal fun Spinner.stylePixelSpinner() {
    val context = context
    val unit = context.pixelUnit()
    val arrow = PixelArrowDrawable(context)
    background = LayerDrawable(arrayOf(insetFrame(context), arrow)).apply {
        setLayerGravity(1, Gravity.END or Gravity.CENTER_VERTICAL)
        setLayerInsetEnd(1, unit * 5)
    }
    setPadding(unit * 2, unit, arrow.intrinsicWidth + unit * 8, unit)
    setPopupBackgroundDrawable(
        LayerDrawable(arrayOf(panelFrame(context, context.getColor(R.color.gold)))).apply {
            setPadding(unit * 2, unit * 2, unit * 2, unit * 2)
        }
    )
}

/**
 * An ImageButton in the arcade look (style Widget.TabunganPintar.IconButton): a flat outline frame that
 * turns gold while pressed, and a flat key filled with [selectedAccent] while selected (View.isSelected),
 * for a toolbar choice such as DAFTAR / GRID. The icon's tint follows the same states (color/pixel_icon_ink).
 */
internal fun ImageButton.stylePixelIconButton(selectedAccent: Int = context.getColor(R.color.orange)) {
    val context = context
    fun flat(fill: Int, border: Int, lit: Boolean) = PixelFrameDrawable(context).apply {
        fillColor = fill
        borderColor = border
        depth = 0
        bevel = if (lit) 1 else 0
        gloss = lit
        corner = 2
    }
    val page = context.getColor(R.color.page_background)
    background = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_selected), flat(selectedAccent, PixelPalette.darken(selectedAccent, 0.55f), lit = true))
        addState(intArrayOf(android.R.attr.state_pressed), flat(page, context.getColor(R.color.gold), lit = false))
        addState(intArrayOf(), flat(page, context.getColor(R.color.outline), lit = false))
    }
    // A long press shows the description, since the key has no text label.
    TooltipCompat.setTooltipText(this, contentDescription)
}

/** A small down-pointing pixel triangle in gold, for the Spinner. */
private class PixelArrowDrawable(context: Context) : Drawable() {
    private val paint = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
    private val cell = context.pixelUnit() * 2
    private val color = context.getColor(R.color.gold)
    private val shadow = context.getColor(R.color.pixel_shadow)

    override fun draw(canvas: Canvas) {
        val left = bounds.left.toFloat()
        val top = bounds.top.toFloat()
        for ((layer, ink) in listOf(1 to shadow, 0 to color)) {
            paint.color = ink
            // Rows of 5, 3 and 1 cells, the shadow one cell down.
            for (row in 0..2) {
                val y = top + (row + layer) * cell
                val x = left + row * cell
                canvas.drawRect(x, y, x + (5 - 2 * row) * cell, y + cell, paint)
            }
        }
    }

    override fun getIntrinsicWidth(): Int = cell * 5
    override fun getIntrinsicHeight(): Int = cell * 4
    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * Loading indicator for a ProgressBar (setIndeterminateDrawable): a spinning pixel coin. ProgressBar
 * starts and stops it; with motion off it shows a still coin.
 */
internal class PixelCoinSpinnerDrawable(private val context: Context) : Drawable(), Animatable {
    private val paint = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
    private val shadow = context.getColor(R.color.pixel_shadow)
    private var frame = 0
    private var animator: ValueAnimator? = null

    override fun draw(canvas: Canvas) {
        val sprite = Sprites.COIN_FRAMES[SPIN[frame]]
        val cell = floor(min(bounds.width(), bounds.height()) / 8f).coerceAtLeast(1f)
        val left = floor(bounds.left + (bounds.width() - sprite.width * cell) / 2f)
        val top = floor(bounds.top + (bounds.height() - 8 * cell) / 2f)
        sprite.draw(canvas, paint, left, top, cell, shadow)
    }

    override fun start() {
        if (animator != null || !motionEnabled(context)) return
        animator = ValueAnimator.ofInt(0, SPIN.size).apply {
            duration = SPIN.size * FRAME_MILLIS
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                val next = (it.animatedValue as Int).coerceAtMost(SPIN.size - 1)
                if (next != frame) {
                    frame = next
                    invalidateSelf()
                }
            }
            start()
        }
    }

    override fun stop() {
        animator?.cancel()
        animator = null
        frame = 0
        invalidateSelf()
    }

    override fun isRunning(): Boolean = animator != null
    override fun getIntrinsicWidth(): Int = context.dp(20)
    override fun getIntrinsicHeight(): Int = context.dp(20)
    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        val SPIN = intArrayOf(0, 1, 2, 3, 2, 1)
        const val FRAME_MILLIS = 100L
    }
}
