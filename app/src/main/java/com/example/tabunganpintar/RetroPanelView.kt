package com.example.tabunganpintar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.widget.FrameLayout

/** High-contrast rounded arcade panel with a colored status rail and subtle cabinet texture. */
class RetroPanelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {
    private val paint = Paint().apply { isAntiAlias = true }
    private val density = resources.displayMetrics.density
    private var panelColor = context.getColor(R.color.arcade_panel)
    private var accentColor = context.getColor(R.color.arcade_gold)

    init {
        setWillNotDraw(false)
        clipChildren = false
        clipToPadding = false
        setPadding(dp(9), dp(9), dp(9), dp(9))
    }

    fun setPanelColor(color: Int) {
        panelColor = color
        invalidate()
    }

    fun setAccentColor(color: Int) {
        accentColor = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val d = density

        val left = 0.5f * d
        val top = 0.5f * d
        val right = w - 2.5f * d
        val bottom = h - 2.5f * d
        val radius = 14f * d
        val railInset = radius

        // Offset shadow and inset rounded rails make the panel look like a cabinet plate.
        paint.color = 0xB800050B.toInt()
        canvas.drawRoundRect(left + 2f * d, top + 3f * d, right, bottom, radius, radius, paint)
        paint.shader = LinearGradient(
            0f, top, 0f, bottom,
            intArrayOf(0xFF77DDF4.toInt(), 0xFF243E53.toInt(), 0xFF101922.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(left, top, right - d, bottom - d, radius, radius, paint)
        paint.shader = null

        // The colored upper rail and lower brass lip frame the content like a game cabinet.
        paint.color = accentColor
        canvas.drawRect(left + railInset, top + d, right - railInset, top + 2f * d, paint)
        paint.color = 0xFF9B783B.toInt()
        canvas.drawRect(left + railInset, bottom - 2f * d, right - railInset, bottom - d, paint)

        val innerLeft = left + 4f * d
        val innerTop = top + 4f * d
        val innerRight = right - 4f * d
        val innerBottom = bottom - 4f * d
        paint.shader = LinearGradient(
            0f, innerTop, 0f, innerBottom,
            intArrayOf(lighter(panelColor, 27), panelColor, darker(panelColor, 25)),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        val innerRadius = (radius - 4f * d).coerceAtLeast(6f * d)
        canvas.drawRoundRect(innerLeft, innerTop, innerRight, innerBottom, innerRadius, innerRadius, paint)
        paint.shader = null

        // Low contrast scanlines and a tiny grid add texture without hurting legibility.
        paint.color = 0x11FFFFFF
        var y = innerTop + 3f * d
        val step = 7f * d
        while (y < innerBottom) {
            canvas.drawRect(innerLeft + d, y, innerRight - d, y + 0.7f * d, paint)
            y += step
        }
        paint.color = 0x164AD6F2
        var x = innerLeft + 12f * d
        while (x < innerRight) {
            canvas.drawRect(x, innerTop + 2f * d, x + 0.6f * d, innerBottom - 2f * d, paint)
            x += 24f * d
        }

        // Small square rivets keep the pixel-art edge intentional, not ornamental noise.
        val rivet = 2f * d
        paint.color = accentColor
        canvas.drawRect(innerLeft, innerTop, innerLeft + rivet, innerTop + rivet, paint)
        canvas.drawRect(innerRight - rivet, innerTop, innerRight, innerTop + rivet, paint)
        paint.color = 0xFF65727D.toInt()
        canvas.drawRect(innerLeft, innerBottom - rivet, innerLeft + rivet, innerBottom, paint)
        canvas.drawRect(innerRight - rivet, innerBottom - rivet, innerRight, innerBottom, paint)
    }

    private fun lighter(color: Int, amount: Int): Int = Color.rgb(
        (Color.red(color) + amount).coerceAtMost(255),
        (Color.green(color) + amount).coerceAtMost(255),
        (Color.blue(color) + amount).coerceAtMost(255)
    )

    private fun darker(color: Int, amount: Int): Int = Color.rgb(
        (Color.red(color) - amount).coerceAtLeast(0),
        (Color.green(color) - amount).coerceAtLeast(0),
        (Color.blue(color) - amount).coerceAtLeast(0)
    )

    private fun dp(value: Int): Int = (value * density).toInt()
}
