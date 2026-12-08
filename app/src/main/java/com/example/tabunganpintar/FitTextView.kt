package com.example.tabunganpintar

import android.content.Context
import android.text.TextPaint
import android.util.AttributeSet
import android.util.TypedValue
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.withStyledAttributes

/**
 * Base of [PixelTextView] and [PixelButton]. With [fitWidth] on (app:pixelFitWidth in a layout), a line that
 * is wider than the view gets a smaller text size instead of being cut off or wrapped, down to 11dp (the app's
 * smallest text at the normal system font size), and its own size again as soon as it fits. So an amount stays
 * readable on a narrow phone and with a large system font.
 *
 * Android's autoSizeText is not used: it needs a fixed height and skips setTextSize, which the pixel
 * shadows of the subclasses follow.
 */
abstract class FitTextView(
    context: Context,
    attrs: AttributeSet?,
    defStyleAttr: Int
) : AppCompatTextView(context, attrs, defStyleAttr) {
    var fitWidth: Boolean = false
        set(value) {
            field = value
            requestLayout()
        }
    /** The size asked for by the layout or the code, in pixels; the fitted size is never larger. */
    private var wantedSize = textSize
    private val sizeStep = resources.displayMetrics.density
    private val smallestSize = SMALLEST_DP * sizeStep
    private val probe = TextPaint()
    /** True while onMeasure changes the size, which must not count as a new wanted size or ask for a layout. */
    private var fitting = false
    /** False while the super constructor runs, which already calls the overrides below. */
    private var fitReady = false

    init {
        context.withStyledAttributes(attrs, R.styleable.FitTextView, defStyleAttr, 0) {
            fitWidth = getBoolean(R.styleable.FitTextView_pixelFitWidth, false)
        }
        fitReady = true
    }

    override fun setTextSize(unit: Int, size: Float) {
        super.setTextSize(unit, size)
        if (fitReady && !fitting) wantedSize = textSize
    }

    override fun onTextChanged(text: CharSequence?, start: Int, lengthBefore: Int, lengthAfter: Int) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter)
        // A view with a fixed width keeps its layout when the text changes, so ask for one if the size must change.
        if (fitReady && fitWidth && width > 0 && fittedSize(width) != textSize) requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (fitWidth) {
            val size = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
                wantedSize
            } else {
                fittedSize(MeasureSpec.getSize(widthMeasureSpec))
            }
            if (size != textSize) {
                fitting = true
                setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
                fitting = false
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    /** A parent may measure twice with different widths; a layout request from here would then never settle. */
    override fun requestLayout() {
        if (!fitting) super.requestLayout()
    }

    /** The largest size, in 1dp steps from [wantedSize], at which the longest line fits a view [viewWidth] wide. */
    private fun fittedSize(viewWidth: Int): Float {
        val room = viewWidth - compoundPaddingLeft - compoundPaddingRight
        if (room <= 0) return wantedSize
        probe.set(paint)
        val lines = text.split('\n')
        var size = wantedSize
        while (size > smallestSize) {
            probe.textSize = size
            if (lines.all { probe.measureText(it) <= room }) break
            size = (size - sizeStep).coerceAtLeast(smallestSize)
        }
        return size
    }

    private companion object {
        const val SMALLEST_DP = 11f
    }
}
