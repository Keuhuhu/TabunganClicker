package com.example.tabunganpintar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/** Chunky pixel-art piggy bank, drawn locally so it stays sharp at any screen size. */
class PiggyBankView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    private val pixel = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
    private val unit = 8f

    init {
        isClickable = true
        isFocusable = true
        contentDescription = "Celengan. Ketuk untuk menambah uang permainan."
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scale = min(width / (25f * unit), height / (22f * unit))
        val left = (width - 25f * unit * scale) / 2f
        val top = (height - 22f * unit * scale) / 2f
        canvas.save()
        canvas.translate(left, top)
        canvas.scale(scale, scale)

        // Small shadow and curly tail.
        rect(canvas, 3, 19, 20, 2, 0x553B6380)
        rect(canvas, 2, 11, 1, 1, 0xFF9D4F70.toInt())
        rect(canvas, 1, 10, 1, 1, 0xFF9D4F70.toInt())
        rect(canvas, 2, 9, 1, 1, 0xFF9D4F70.toInt())
        rect(canvas, 3, 10, 1, 1, 0xFF9D4F70.toInt())

        // Ears.
        rect(canvas, 5, 4, 4, 5, 0xFF793E5A.toInt())
        rect(canvas, 6, 5, 2, 4, 0xFFFFA8C0.toInt())
        rect(canvas, 15, 4, 4, 5, 0xFF793E5A.toInt())
        rect(canvas, 16, 5, 2, 4, 0xFFFFA8C0.toInt())
        rect(canvas, 6, 5, 1, 2, 0xFFFFD0DC.toInt())
        rect(canvas, 16, 5, 1, 2, 0xFFFFD0DC.toInt())

        // Feet behind the body.
        rect(canvas, 5, 16, 3, 3, 0xFF803D5C.toInt())
        rect(canvas, 6, 16, 2, 2, 0xFFFF9DB8.toInt())
        rect(canvas, 10, 17, 3, 2, 0xFF803D5C.toInt())
        rect(canvas, 11, 17, 2, 1, 0xFFFF9DB8.toInt())
        rect(canvas, 15, 17, 3, 2, 0xFF803D5C.toInt())
        rect(canvas, 16, 17, 2, 1, 0xFFFF9DB8.toInt())
        rect(canvas, 19, 15, 3, 4, 0xFF803D5C.toInt())
        rect(canvas, 19, 15, 2, 3, 0xFFFF9DB8.toInt())

        // Block-shaped pig silhouette and shaded body.
        rect(canvas, 5, 7, 13, 1, 0xFF8E4864.toInt())
        rect(canvas, 3, 8, 17, 9, 0xFF8E4864.toInt())
        rect(canvas, 4, 8, 15, 8, 0xFFFFA5BE.toInt())
        rect(canvas, 5, 8, 11, 2, 0xFFFFC1D2.toInt())
        rect(canvas, 4, 14, 15, 2, 0xFFF487A7.toInt())
        rect(canvas, 17, 10, 5, 5, 0xFF8E4864.toInt())
        rect(canvas, 18, 10, 4, 4, 0xFFFFA5BE.toInt())
        rect(canvas, 20, 11, 3, 3, 0xFFFFC0D0.toInt())

        // Eyes and snout.
        rect(canvas, 9, 10, 1, 2, 0xFF42283C.toInt())
        rect(canvas, 14, 10, 1, 2, 0xFF42283C.toInt())
        rect(canvas, 9, 10, 1, 1, Color.WHITE)
        rect(canvas, 14, 10, 1, 1, Color.WHITE)
        rect(canvas, 8, 12, 2, 1, 0xFFFF809F.toInt())
        rect(canvas, 15, 12, 2, 1, 0xFFFF809F.toInt())
        rect(canvas, 17, 12, 5, 3, 0xFFF47E9F.toInt())
        rect(canvas, 18, 12, 3, 1, 0xFFFFB0C4.toInt())
        rect(canvas, 18, 13, 1, 1, 0xFF9D4F70.toInt())
        rect(canvas, 20, 13, 1, 1, 0xFF9D4F70.toInt())

        // Gold coin above the bank and a tiny sparkle.
        rect(canvas, 10, 0, 5, 1, 0xFF8B6725.toInt())
        rect(canvas, 9, 1, 7, 4, 0xFF8B6725.toInt())
        rect(canvas, 10, 1, 5, 3, 0xFFFFD35D.toInt())
        rect(canvas, 10, 1, 3, 1, 0xFFFFF1A4.toInt())
        rect(canvas, 12, 2, 1, 2, 0xFFE5A92F.toInt())
        rect(canvas, 19, 7, 1, 1, 0xFFFFD35D.toInt())
        rect(canvas, 18, 8, 3, 1, 0xFFFFD35D.toInt())
        rect(canvas, 19, 9, 1, 1, 0xFFFFD35D.toInt())

        canvas.restore()
    }

    private fun rect(canvas: Canvas, x: Int, y: Int, width: Int, height: Int, color: Int) {
        pixel.color = color
        canvas.drawRect(x * unit, y * unit, (x + width) * unit, (y + height) * unit, pixel)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
