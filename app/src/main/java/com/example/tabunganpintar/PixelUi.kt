package com.example.tabunganpintar

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DimenRes
import androidx.core.content.res.ResourcesCompat
import androidx.core.content.withStyledAttributes
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import java.util.Locale

// ---------------------------------------------------------------------------------------------
// Fragment plumbing shared by every screen.
// ---------------------------------------------------------------------------------------------

internal fun Fragment.host() = requireActivity() as MainActivity

internal fun Fragment.collectSnapshot(update: (GameSnapshot) -> Unit) {
    viewLifecycleOwner.lifecycleScope.launch {
        viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            host().gameSnapshots.collect { snapshot -> if (snapshot != null) update(snapshot) }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Units and tokens.
// ---------------------------------------------------------------------------------------------

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

internal fun Context.dimenPx(@DimenRes id: Int): Int = resources.getDimensionPixelSize(id)

/** One pixel-art unit (2dp), rounded to whole screen pixels so edges stay crisp. */
internal fun Context.pixelUnit(): Int = resources.getDimensionPixelSize(R.dimen.pixel_unit).coerceAtLeast(1)

internal fun TextView.setTextSizeRes(@DimenRes id: Int) =
    setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(id))

internal fun pixelFont(context: Context): Typeface? = ResourcesCompat.getFont(context, R.font.silkscreen_bold)

/**
 * Game motion runs only when the in-game "Animasi game" switch is on and Android's
 * "remove animations" accessibility setting (animator duration scale 0) is not active.
 */
internal fun motionEnabled(context: Context): Boolean {
    if (!GamePreferences.animationsEnabled(context)) return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        ValueAnimator.areAnimatorsEnabled()
    } else {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
}

/**
 * Haptic feedback levels. They go through View.performHapticFeedback, so they follow the
 * system's own touch-feedback setting and need no permission.
 */
internal object Haptics {
    /** Light tick: piggy taps, tab switches, the gacha crank. */
    const val TAP = HapticFeedbackConstants.KEYBOARD_TAP
    /** Successful action: purchases and new pets. */
    val CONFIRM: Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
    /** Failed action. */
    val REJECT: Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.VIRTUAL_KEY
    /** Big moment: combo milestones, a pet reveal, balance milestones. */
    const val HEAVY = HapticFeedbackConstants.LONG_PRESS
}

/** A color for enabled views and a separate one for disabled views. */
internal fun enabledColors(enabled: Int, disabled: Int) = ColorStateList(
    arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
    intArrayOf(disabled, enabled)
)

// ---------------------------------------------------------------------------------------------
// Pixel frame: the one shape used for panels, keys, chips, badges and shop cards.
// ---------------------------------------------------------------------------------------------

/**
 * A pixel-art box drawn in whole pixel units: a 1-unit border with stepped corners (one or two steps),
 * and optionally a bevel (light top-left, dark bottom-right edges), a gloss band over the upper half
 * with a dithered edge, a hard drop shadow, and a key side.
 *
 * A frame with [depth] > 0 is a key: its face sits on a darker side [depth] units tall. When
 * [reactsToState] is on and the view is pressed, the face sinks into the side (and over the shadow),
 * so the press reads as a real button travel. Disabled frames use the grey palette.
 *
 * The space for the side and the shadow is always reserved at the bottom/right, so nothing jumps.
 */
class PixelFrameDrawable(context: Context) : Drawable() {
    private val unit = context.pixelUnit().toFloat()
    private val paint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.FILL
    }

    var fillColor: Int = context.getColor(R.color.panel)
    var borderColor: Int = context.getColor(R.color.outline)
    /** Transparent means no shadow. */
    var shadowColor: Int = Color.TRANSPARENT
    /** Transparent means no extra highlight line along the inside top edge. */
    var highlightColor: Int = Color.TRANSPARENT
    /** Key travel in pixel units; 0 means a flat frame. */
    var depth: Int = 0
    /** Color of the key side; null derives it from the border. */
    var depthColor: Int? = null
    /** 1 = raised bevel, -1 = recessed bevel, 0 = none. */
    var bevel: Int = 0
    /** Lighter upper half with a dithered edge, like light on a glossy arcade button. */
    var gloss: Boolean = false
    /** Corner steps, 1 or 2. Two steps read as a softly rounded pixel corner. */
    var corner: Int = 1
    var disabledFillColor: Int = context.getColor(R.color.disabled_panel)
    var disabledBorderColor: Int = context.getColor(R.color.disabled_stroke)
    var reactsToState: Boolean = false
    /** Fill of a savings bar along the inner bottom edge, 0 to 1; negative hides it. */
    var progress: Float = -1f
    var progressColor: Int = Color.TRANSPARENT
    /** Shine sweep position from 0 (left) to 1 (right); negative means no shine. */
    var glint: Float = -1f
        set(value) {
            field = value
            invalidateSelf()
        }

    private var pressed = false
    private var enabled = true

    private val hasShadow get() = Color.alpha(shadowColor) != 0
    private val sideHeight get() = depth.coerceAtLeast(0) * unit

    /** How far the face (and so the label) moves while pressed. */
    val pushOffsetX: Float get() = if (isPushed()) (if (hasShadow) unit else 0f) else 0f
    val pushOffsetY: Float get() = if (isPushed()) sideHeight + (if (hasShadow) unit else 0f) else 0f

    /** Space kept free below and to the right of the face for the side and the shadow. */
    val reservedBottom: Float get() = sideHeight + (if (hasShadow) unit else 0f)
    val reservedRight: Float get() = if (hasShadow) unit else 0f

    private fun isPushed() = reactsToState && pressed && enabled && (depth > 0 || hasShadow)

    override fun draw(canvas: Canvas) {
        val b = bounds
        val pushed = isPushed()
        val dx = pushOffsetX
        val dy = pushOffsetY
        val left = b.left + dx
        val top = b.top + dy
        val right = b.right - reservedRight + dx
        val bottom = b.bottom - reservedBottom + dy
        if (right - left < 3 * unit || bottom - top < 3 * unit) return

        if (!pushed) {
            if (hasShadow && enabled) {
                paint.color = shadowColor
                shape(canvas, left + unit, top + unit, right + unit, bottom + sideHeight + unit, corner)
            }
            if (depth > 0) {
                paint.color = if (enabled) {
                    depthColor ?: PixelPalette.darken(borderColor, 0.45f)
                } else {
                    PixelPalette.darken(disabledBorderColor, 0.35f)
                }
                shape(canvas, left, top + sideHeight, right, bottom + sideHeight, corner)
            }
        }
        drawFace(canvas, left, top, right, bottom)
    }

    private fun drawFace(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        val fill = if (enabled) fillColor else disabledFillColor
        paint.color = if (enabled) borderColor else disabledBorderColor
        shape(canvas, left, top, right, bottom, corner)
        paint.color = fill
        shape(canvas, left + unit, top + unit, right - unit, bottom - unit, 1)

        val innerHeight = bottom - top - 2 * unit
        if (gloss && enabled && innerHeight >= 4 * unit) {
            // Upper ~45% one shade lighter, ending in a checkerboard row of single units.
            val mid = top + unit + kotlin.math.floor(innerHeight * 0.45f / unit) * unit
            paint.color = PixelPalette.lighten(fill, 0.08f)
            canvas.drawRect(left + 2 * unit, top + unit, right - 2 * unit, top + 2 * unit, paint)
            canvas.drawRect(left + unit, top + 2 * unit, right - unit, mid, paint)
            var x = left + unit
            var i = 0
            while (x < right - unit) {
                // Clamp the last cell: widths are not always whole units, and it must not spill onto the border.
                if (i % 2 == 0) canvas.drawRect(x, mid, kotlin.math.min(x + unit, right - unit), mid + unit, paint)
                x += unit
                i += 1
            }
        }
        if (bevel != 0 && enabled) {
            val light = PixelPalette.lighten(fill, 0.18f)
            val dark = PixelPalette.darken(fill, 0.38f)
            paint.color = if (bevel > 0) light else dark
            canvas.drawRect(left + 2 * unit, top + unit, right - 2 * unit, top + 2 * unit, paint)
            canvas.drawRect(left + unit, top + 2 * unit, left + 2 * unit, bottom - 2 * unit, paint)
            paint.color = if (bevel > 0) dark else light
            canvas.drawRect(left + 2 * unit, bottom - 2 * unit, right - 2 * unit, bottom - unit, paint)
            canvas.drawRect(right - 2 * unit, top + 2 * unit, right - unit, bottom - 2 * unit, paint)
        }
        if (enabled && Color.alpha(highlightColor) != 0) {
            paint.color = highlightColor
            canvas.drawRect(left + 2 * unit, top + unit, right - 2 * unit, top + 2 * unit, paint)
        }
        if (progress >= 0f) {
            // Savings bar: a dark two-unit track with a gold fill, a lighter top edge and tick marks.
            val innerLeft = left + 2 * unit
            val innerRight = right - 2 * unit
            val barTop = bottom - 4 * unit
            val barBottom = bottom - 2 * unit
            paint.color = 0x88000000.toInt()
            canvas.drawRect(innerLeft, barTop, innerRight, barBottom, paint)
            val filled = innerLeft + (innerRight - innerLeft) * progress.coerceIn(0f, 1f)
            val fillRight = (kotlin.math.floor(filled / unit) * unit).coerceAtLeast(innerLeft)
            paint.color = progressColor
            canvas.drawRect(innerLeft, barTop, fillRight, barBottom, paint)
            paint.color = PixelPalette.lighten(progressColor, 0.35f)
            canvas.drawRect(innerLeft, barTop, fillRight, barTop + unit, paint)
            paint.color = 0x55000000
            for (k in 1..4) {
                val x = kotlin.math.floor((innerLeft + (innerRight - innerLeft) * k / 5f) / unit) * unit
                canvas.drawRect(x, barTop, x + unit, barBottom, paint)
            }
        }
        if (glint >= 0f) {
            // Two pixel bands, wide then thin, sweeping across the fill.
            val innerLeft = left + unit
            val innerRight = right - unit
            val band = 4 * unit
            val x = kotlin.math.floor((innerLeft - 2 * band + glint * (innerRight - innerLeft + 3 * band)) / unit) * unit
            canvas.save()
            canvas.clipRect(innerLeft, top + unit, innerRight, bottom - unit)
            paint.color = 0x40FFFFFF
            canvas.drawRect(x, top, x + band, bottom, paint)
            canvas.drawRect(x + band + unit, top, x + band + 2 * unit, bottom, paint)
            canvas.restore()
        }
    }

    /** Runs one shine sweep across the frame; skipped when motion is off. */
    fun playGlint(context: Context) {
        if (!motionEnabled(context)) return
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 560
            addUpdateListener { glint = it.animatedValue as Float }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    glint = -1f
                }
            })
            start()
        }
    }

    /** A rectangle with stepped corners: [steps] units cut in a staircase from each corner. */
    private fun shape(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, steps: Int) {
        val s = if (steps >= 2 && right - left > 5 * unit && bottom - top > 5 * unit) 2 else 1
        if (right - left <= 2 * unit || bottom - top <= 2 * unit) {
            canvas.drawRect(left, top, right, bottom, paint)
            return
        }
        if (s == 2) {
            canvas.drawRect(left + 2 * unit, top, right - 2 * unit, bottom, paint)
            canvas.drawRect(left + unit, top + unit, right - unit, bottom - unit, paint)
            canvas.drawRect(left, top + 2 * unit, right, bottom - 2 * unit, paint)
        } else {
            canvas.drawRect(left + unit, top, right - unit, bottom, paint)
            canvas.drawRect(left, top + unit, right, bottom - unit, paint)
        }
    }

    override fun isStateful(): Boolean = reactsToState

    override fun onStateChange(state: IntArray): Boolean {
        if (!reactsToState) return false
        val nowPressed = state.contains(android.R.attr.state_pressed)
        val nowEnabled = state.contains(android.R.attr.state_enabled)
        val changed = nowPressed != pressed || nowEnabled != enabled
        pressed = nowPressed
        enabled = nowEnabled
        if (changed) invalidateSelf()
        return changed
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/** Non-interactive panel: slate fill, quiet outline, raised bevel and two-step corners. */
internal fun panelFrame(
    context: Context,
    border: Int = context.getColor(R.color.outline),
    fill: Int = context.getColor(R.color.panel)
) = PixelFrameDrawable(context).apply {
    borderColor = border
    fillColor = fill
    bevel = 1
    corner = 2
}

/** Dark recessed window: inset bevel (dark top-left, light bottom-right). */
internal fun insetFrame(
    context: Context,
    border: Int = context.getColor(R.color.outline),
    fill: Int = context.getColor(R.color.panel_inset)
) = PixelFrameDrawable(context).apply {
    borderColor = border
    fillColor = fill
    bevel = -1
}

/**
 * Pressable card: accent border, a key side one unit deep, raised bevel; reacts to pressed and
 * disabled states. Used for shop cards and other large tap targets.
 */
internal fun buttonFrame(context: Context, accent: Int) = PixelFrameDrawable(context).apply {
    fillColor = context.getColor(R.color.panel)
    borderColor = accent
    depth = 1
    depthColor = PixelPalette.darken(accent, 0.55f)
    bevel = 1
    corner = 2
    reactsToState = true
}

// ---------------------------------------------------------------------------------------------
// Pixel button.
// ---------------------------------------------------------------------------------------------

/**
 * Arcade key: pixel frame with a two-unit key side that the face sinks into when pressed, Silkscreen
 * label with a one-font-pixel hard shadow, and a 48dp minimum height.
 *
 * - [setPrimary]: a bright key filled with the accent, dark label. For the main action on a screen.
 * - [setAccent] / secondary: a dark key with an accent border and an accent label.
 * - [setGhost]: flat, no travel; for unselected segments.
 *
 * A layout picks the kind with the custom attributes app:pixelKey, app:pixelAccent and app:pixelLabel
 * (values/attrs.xml), usually through a style such as Widget.TabunganPintar.PixelButton.Primary in
 * styles.xml (Praktek 2). Keys whose look follows the game (a selected tab, LEMBUR) change it in code.
 */
class PixelButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : FitTextView(context, attrs, defStyleAttr) {
    val frame: PixelFrameDrawable = PixelFrameDrawable(context).apply { reactsToState = true }
    private var labelShadow: Int = context.getColor(R.color.pixel_shadow)
    private var ready = false
    /** Space left and right of the label; a narrow key uses less. */
    var sidePadding: Int = context.dimenPx(R.dimen.space_medium)
        set(value) {
            field = value
            refresh()
        }

    init {
        background = frame
        isClickable = true
        isFocusable = true
        gravity = Gravity.CENTER
        typeface = pixelFont(context)
        minHeight = context.dimenPx(R.dimen.touch_target)
        ready = true
        // The key from the layout tag or its style; without either, a secondary gold key.
        context.withStyledAttributes(attrs, R.styleable.PixelButton, defStyleAttr, 0) {
            val kind = getInt(R.styleable.PixelButton_pixelKey, KEY_ACCENT)
            val accent = getColor(
                R.styleable.PixelButton_pixelAccent,
                context.getColor(if (kind == KEY_GHOST) R.color.outline else R.color.gold)
            )
            val label = getColor(
                R.styleable.PixelButton_pixelLabel,
                context.getColor(
                    when (kind) {
                        KEY_PRIMARY -> R.color.key_ink
                        KEY_GHOST -> R.color.muted
                        else -> R.color.gold
                    }
                )
            )
            when (kind) {
                KEY_PRIMARY -> setPrimary(accent, label)
                KEY_GHOST -> setGhost(accent, label)
                else -> setAccent(accent, label)
            }
        }
    }

    /** Secondary key: dark face tinted by [accent], accent border, [textColor] label. */
    fun setAccent(accent: Int, textColor: Int = context.getColor(R.color.gold)) {
        val panel = context.getColor(R.color.panel)
        frame.fillColor = PixelPalette.mix(panel, accent, 0.12f)
        frame.borderColor = accent
        frame.depth = 2
        frame.depthColor = PixelPalette.darken(accent, 0.55f)
        frame.shadowColor = Color.TRANSPARENT
        frame.bevel = 1
        frame.gloss = true
        frame.corner = 2
        labelShadow = context.getColor(R.color.pixel_shadow)
        setTextColor(enabledColors(textColor, context.getColor(R.color.disabled_text)))
        refresh()
    }

    /** Primary key: face filled with [accent], darker border and side, key_ink label (dark at night, white by day). */
    fun setPrimary(accent: Int, textColor: Int = context.getColor(R.color.key_ink)) {
        frame.fillColor = accent
        frame.borderColor = PixelPalette.darken(accent, 0.55f)
        frame.depth = 2
        frame.depthColor = PixelPalette.darken(accent, 0.42f)
        frame.shadowColor = Color.TRANSPARENT
        frame.bevel = 1
        frame.gloss = true
        frame.corner = 2
        // An engraved label: the "shadow" is a tint of the face, lighter below a dark label, darker below a light one.
        labelShadow = PixelPalette.engrave(accent, textColor)
        setTextColor(enabledColors(textColor, context.getColor(R.color.disabled_text)))
        refresh()
    }

    /** Flat frame with no travel: an unselected segment or a quiet option. */
    fun setGhost(border: Int, textColor: Int) {
        frame.fillColor = context.getColor(R.color.page_background)
        frame.borderColor = border
        frame.depth = 0
        frame.depthColor = null
        frame.shadowColor = Color.TRANSPARENT
        frame.bevel = 0
        frame.gloss = false
        frame.corner = 2
        labelShadow = context.getColor(R.color.pixel_shadow)
        setTextColor(enabledColors(textColor, context.getColor(R.color.disabled_text)))
        refresh()
    }

    private fun refresh() {
        if (!ready) return
        val unit = context.pixelUnit()
        val side = sidePadding
        // Two units above the label; below it the same, plus the space the key side takes.
        val reservedBottom = frame.reservedBottom.toInt()
        setPadding(side, unit * 2 + context.dp(2), side + frame.reservedRight.toInt(), unit * 2 + context.dp(2) + reservedBottom)
        applyLabelShadow()
        frame.invalidateSelf()
        invalidate()
    }

    override fun setTextSize(unit: Int, size: Float) {
        super.setTextSize(unit, size)
        if (ready) applyLabelShadow()
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        if (ready) applyLabelShadow()
    }

    /** One Silkscreen pixel (an eighth of the text size), straight down. Disabled labels stay flat. */
    private fun applyLabelShadow() {
        val offset = kotlin.math.max(1f, kotlin.math.round(textSize / 8f))
        if (isEnabled) setShadowLayer(0.01f, 0f, offset, labelShadow) else setShadowLayer(0f, 0f, 0f, 0)
    }

    override fun onDraw(canvas: Canvas) {
        // The label rides on the face: when the face sinks, the label sinks with it.
        val dx = frame.pushOffsetX
        val dy = frame.pushOffsetY
        if (dx != 0f || dy != 0f) {
            canvas.save()
            canvas.translate(dx, dy)
            super.onDraw(canvas)
            canvas.restore()
        } else {
            super.onDraw(canvas)
        }
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        invalidate()
    }

    override fun getAccessibilityClassName(): CharSequence = Button::class.java.name

    private companion object {
        // Values of app:pixelKey in values/attrs.xml.
        const val KEY_ACCENT = 0
        const val KEY_PRIMARY = 1
        const val KEY_GHOST = 2
    }
}

// ---------------------------------------------------------------------------------------------
// Text and layout helpers for screens built in code.
// ---------------------------------------------------------------------------------------------

/** Body text in monospace: names, descriptions, stats and hints. */
internal fun makeText(
    context: Context,
    value: String,
    @DimenRes size: Int = R.dimen.text_body,
    bold: Boolean = false
): TextView = TextView(context).apply {
    text = value
    setTextSizeRes(size)
    setTextColor(context.getColor(R.color.ink))
    typeface = Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
    setLineSpacing(context.dp(2).toFloat(), 1f)
}

/** Display and label text in the Silkscreen pixel font, with a hard pixel shadow. */
internal fun makePixelText(context: Context, value: String, @DimenRes size: Int): PixelTextView = PixelTextView(context).apply {
    text = value
    setTextSizeRes(size)
    setTextColor(context.getColor(R.color.ink))
    setLineSpacing(context.dp(2).toFloat(), 1f)
}

internal fun addSpace(parent: LinearLayout, context: Context, @DimenRes height: Int = R.dimen.space_medium) {
    parent.addView(View(context), LinearLayout.LayoutParams(1, context.dimenPx(height)))
}

/**
 * Screen title: an optional sprite and the title in gold, the subtitle in muted text, and a dithered
 * gold rule underneath.
 */
internal fun addTitle(
    parent: LinearLayout,
    context: Context,
    title: String,
    subtitle: String? = null,
    sprite: PixelSprite? = null
) {
    val row = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    if (sprite != null) {
        row.addView(PixelSpriteView(context).apply { this.sprite = sprite }, LinearLayout.LayoutParams(context.dp(28), context.dp(28)).apply {
            marginEnd = context.dimenPx(R.dimen.space_small)
        })
    }
    row.addView(makePixelText(context, title.uppercase(Locale.forLanguageTag("id-ID")), R.dimen.text_title).apply {
        setTextColor(context.getColor(R.color.gold))
    })
    parent.addView(row)
    if (subtitle != null) {
        addSpace(parent, context, R.dimen.space_xs)
        parent.addView(makeText(context, subtitle, R.dimen.text_label).apply { setTextColor(context.getColor(R.color.muted)) })
    }
    addSpace(parent, context, R.dimen.space_small)
    parent.addView(PixelRuleView(context), LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        context.pixelUnit() * 2
    ))
    addSpace(parent, context, R.dimen.space_large)
}

/** Vertical panel with the standard pixel frame and padding, full width, 12dp gap below. */
internal fun makePanel(context: Context, frame: PixelFrameDrawable = panelFrame(context)): LinearLayout =
    LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = frame
        val padding = context.dimenPx(R.dimen.space_medium)
        setPadding(padding, padding, padding, padding)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = context.dimenPx(R.dimen.space_medium) }
    }

/** Short scale pulse; cancelling first keeps repeated taps responsive. */
internal fun popView(view: View, peak: Float, upMillis: Long, downMillis: Long) {
    view.animate().cancel()
    view.scaleX = 1f
    view.scaleY = 1f
    view.animate().scaleX(peak).scaleY(peak).setDuration(upMillis).withEndAction {
        view.animate().scaleX(1f).scaleY(1f).setDuration(downMillis).start()
    }.start()
}

/** Children of [content] rise into place one after another. Skipped when motion is off. */
internal fun staggerIn(content: LinearLayout, stepMillis: Long = 35L) {
    val context = content.context
    if (!motionEnabled(context)) return
    val offset = context.dp(24).toFloat()
    for (index in 0 until content.childCount) {
        val child = content.getChildAt(index)
        child.alpha = 0f
        child.translationY = offset
        child.animate().alpha(1f).translationY(0f)
            .setStartDelay(stepMillis * index).setDuration(240)
            .setInterpolator(android.view.animation.DecelerateInterpolator(1.6f)).start()
    }
}

internal fun animateButtonPress(context: Context, view: View) {
    if (!motionEnabled(context)) return
    popView(view, 0.97f, 50, 110)
}

internal fun makeButton(context: Context, label: String, action: () -> Unit): PixelButton = PixelButton(context).apply {
    text = label
    setTextSizeRes(R.dimen.text_body)
    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    setOnClickListener {
        animateButtonPress(context, this)
        action()
    }
}
