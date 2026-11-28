package com.example.tabunganpintar

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/** A lightweight blue arcade backdrop with blocky stripes and pixel lights. */
class ArcadeBackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    private val paint = Paint().apply { isAntiAlias = false }
    private val density = resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val h = height.toFloat()
        paint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(
                context.getColor(R.color.arcade_blue_top),
                context.getColor(R.color.arcade_blue_mid),
                context.getColor(R.color.arcade_blue_bottom),
                context.getColor(R.color.page_background)
            ),
            floatArrayOf(0f, 0.44f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), h, paint)
        paint.shader = null

        val stripeWidth = 34f * density
        for (index in 0..(width / stripeWidth).toInt()) {
            if (index % 2 == 0) {
                paint.color = 0x0EFFFFFF
                val left = index * stripeWidth
                canvas.drawRect(left, 0f, left + stripeWidth / 2f, h * 0.70f, paint)
            }
        }

        // Pixel specks are fixed so the backdrop does not shimmer between frames.
        paint.color = 0x66B8D9E8
        val specks = arrayOf(
            0.08f to 0.12f, 0.19f to 0.25f, 0.31f to 0.08f, 0.47f to 0.20f,
            0.62f to 0.11f, 0.77f to 0.28f, 0.91f to 0.14f, 0.14f to 0.43f,
            0.86f to 0.48f
        )
        val pixel = 2.5f * density
        specks.forEach { (x, y) ->
            val left = width * x
            val top = h * y
            canvas.drawRect(left, top, left + pixel, top + pixel, paint)
        }

        // A hard horizon separates the blue wall from the dim game floor.
        paint.color = 0x5082A0B5
        val horizon = h * 0.69f
        canvas.drawRect(0f, horizon, width.toFloat(), horizon + 2f * density, paint)
        paint.color = 0x168EA4B5
        canvas.drawRect(0f, horizon + 3f * density, width.toFloat(), horizon + 5f * density, paint)
    }
}
