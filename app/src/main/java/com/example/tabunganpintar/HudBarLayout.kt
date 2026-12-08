package com.example.tabunganpintar

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.view.marginEnd
import androidx.core.view.marginStart
import androidx.core.widget.doAfterTextChanged

/**
 * The money HUD's row: balance, income per second and the campus badge side by side. When the row is full,
 * the balance and the rate shrink together, by the same share, until both fit, so neither is cut off. They
 * grow back to their own size as soon as there is room (a wider phone, a shorter amount, no badge).
 */
class HudBarLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {
    private lateinit var display: View
    private lateinit var coin: View
    private lateinit var balance: TextView
    private lateinit var chip: View
    private lateinit var rateIcon: View
    private lateinit var rate: TextView
    private lateinit var badge: TextView
    /** The sizes from the layout, in pixels: the largest the texts get. */
    private var balanceSize = 0f
    private var rateSize = 0f

    override fun onFinishInflate() {
        super.onFinishInflate()
        display = findViewById(R.id.hudDisplay)
        coin = findViewById(R.id.hudCoin)
        balance = findViewById(R.id.hudBalance)
        chip = findViewById(R.id.hudRateChip)
        rateIcon = findViewById(R.id.hudRateIcon)
        rate = findViewById(R.id.hudRate)
        badge = findViewById(R.id.hudBoostBadge)
        balanceSize = balance.textSize
        rateSize = rate.textSize
        // The balance has a fixed width, so a new amount alone does not measure this row again.
        balance.doAfterTextChanged { refitIfNeeded() }
        rate.doAfterTextChanged { refitIfNeeded() }
    }

    private fun refitIfNeeded() {
        if (width > 0 && balanceSize * fittingShare(width) != balance.textSize) requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            val share = fittingShare(MeasureSpec.getSize(widthMeasureSpec))
            resize(balance, balanceSize * share)
            resize(rate, rateSize * share)
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun resize(view: TextView, size: Float) {
        if (view.textSize != size) view.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
    }

    /** 1 when both texts fit at full size in a row [rowWidth] wide, otherwise the largest share that fits. */
    private fun fittingShare(rowWidth: Int): Float {
        var room = rowWidth - paddingStart - paddingEnd
        room -= display.paddingStart + display.paddingEnd + coin.layoutParams.width + balance.marginStart + balance.marginEnd
        room -= chip.marginStart + chip.paddingStart + chip.paddingEnd + rateIcon.layoutParams.width + rate.marginStart
        if (badge.isVisible) {
            room -= badge.marginStart + badge.paddingStart + badge.paddingEnd + badge.paint.measureText(badge.text.toString()).toInt() + 1
        }
        // TextView rounds a line's width up to whole pixels.
        room -= 2
        val balanceText = steadyWidth(balance.text)
        val rateText = steadyWidth(rate.text)
        var share = 1f
        while (share > SMALLEST_SHARE && widthAt(balance, balanceText, balanceSize * share) + widthAt(rate, rateText, rateSize * share) > room) {
            share -= SHARE_STEP
        }
        return share
    }

    private fun widthAt(view: TextView, text: String, size: Float): Float {
        val probe = android.text.TextPaint(view.paint)
        probe.textSize = size
        return probe.measureText(text)
    }

    /**
     * The amount with its widest digits and a decimal, so the size does not flicker while the balance rolls
     * (Rp57,9Jt, Rp58Jt, Rp58,1Jt); it changes only with another number of digits or another suffix.
     */
    private fun steadyWidth(text: CharSequence): String =
        AMOUNT.replace(text) { match -> "8".repeat(match.groupValues[1].length) + ",8" }

    private companion object {
        val AMOUNT = Regex("""(\d+)(?:[.,]\d)?""")
        const val SHARE_STEP = 0.02f
        const val SMALLEST_SHARE = 0.3f
    }
}
