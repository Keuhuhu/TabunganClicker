package com.example.tabunganpintar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import com.google.android.material.button.MaterialButton
import kotlin.math.ceil

/** Renders selected display text at a smaller resolution, then enlarges it without smoothing. */
private object PixelTextRasterizer {
    fun draw(canvas: Canvas, width: Int, height: Int, scale: Float, content: (Canvas) -> Unit) {
        if (width <= 0 || height <= 0 || scale >= 0.99f) {
            content(canvas)
            return
        }
        val bitmapWidth = ceil(width * scale).toInt().coerceAtLeast(1)
        val bitmapHeight = ceil(height * scale).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        try {
            val lowResolutionCanvas = Canvas(bitmap)
            lowResolutionCanvas.scale(scale, scale)
            content(lowResolutionCanvas)
            val nearestNeighbor = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
            canvas.drawBitmap(bitmap, Rect(0, 0, bitmapWidth, bitmapHeight), Rect(0, 0, width, height), nearestNeighbor)
        } finally {
            bitmap.recycle()
        }
    }
}

class PixelTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : AppCompatTextView(context, attrs, defStyleAttr) {
    var pixelScale: Float = 0.70f

    override fun onDraw(canvas: Canvas) {
        PixelTextRasterizer.draw(canvas, width, height, pixelScale) { lowCanvas -> super.onDraw(lowCanvas) }
    }
}

class PixelMaterialButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = com.google.android.material.R.attr.materialButtonStyle
) : MaterialButton(context, attrs, defStyleAttr) {
    var pixelScale: Float = 0.76f

    override fun onDraw(canvas: Canvas) {
        PixelTextRasterizer.draw(canvas, width, height, pixelScale) { lowCanvas -> super.onDraw(lowCanvas) }
    }
}
