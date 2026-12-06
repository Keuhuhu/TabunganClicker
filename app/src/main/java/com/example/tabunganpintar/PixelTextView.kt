package com.example.tabunganpintar

import android.content.Context
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.res.ResourcesCompat

/**
 * Display text (headings, balances, floating rewards) set in the bundled Silkscreen Bold pixel font,
 * with a hard drop shadow one font pixel (an eighth of the text size) down and to the right.
 * The font is licensed under the SIL Open Font License 1.1; see licenses/Silkscreen-OFL.txt.
 */
class PixelTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : AppCompatTextView(context, attrs, defStyleAttr) {
    /** Shadow color; transparent turns the shadow off. */
    var pixelShadowColor: Int = context.getColor(R.color.pixel_shadow)
        set(value) {
            field = value
            applyPixelShadow()
        }
    private var ready = false

    init {
        // Set after XML attributes so the pixel font always wins over any fontFamily/textStyle there.
        typeface = ResourcesCompat.getFont(context, R.font.silkscreen_bold)
        ready = true
        applyPixelShadow()
    }

    override fun setTextSize(unit: Int, size: Float) {
        super.setTextSize(unit, size)
        applyPixelShadow()
    }

    private fun applyPixelShadow() {
        // Called from the super constructor (via setTextSize) before this class is set up: skip until ready.
        if (!ready) return
        if (android.graphics.Color.alpha(pixelShadowColor) == 0) {
            setShadowLayer(0f, 0f, 0f, 0)
            return
        }
        val offset = kotlin.math.max(1f, kotlin.math.round(textSize / 8f))
        // A near-zero radius gives a hard, unblurred copy of the glyphs.
        setShadowLayer(0.01f, offset, offset, pixelShadowColor)
    }
}
