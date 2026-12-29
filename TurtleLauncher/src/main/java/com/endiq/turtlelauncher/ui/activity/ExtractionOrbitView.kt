package com.endiq.turtlelauncher.ui.activity

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.endiq.turtlelauncher.context.LauncherThemeManager
import kotlin.math.cos
import kotlin.math.sin

/** Theme-aware orbit art used by the first-run component extraction step. */
class ExtractionOrbitView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var progress = 0f

    fun setProgress(value: Float) {
        progress = value.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val palette = LauncherThemeManager.current(context)
        val density = resources.displayMetrics.density
        val cx = width / 2f
        val cy = height / 2f
        val radius = minOf(width, height) * .34f
        if (radius <= 0f) return

        paint.style = Paint.Style.FILL
        paint.color = LauncherThemeManager.alpha(palette.accent, 24)
        canvas.drawCircle(cx, cy, radius * 1.55f, paint)
        paint.color = LauncherThemeManager.alpha(palette.highlight, 16)
        canvas.drawCircle(cx, cy, radius * 1.15f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.25f * density
        paint.color = LauncherThemeManager.alpha(palette.highlight, 62)
        canvas.drawCircle(cx, cy, radius * 1.34f, paint)
        paint.strokeWidth = 3.5f * density
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = LauncherThemeManager.alpha(palette.highlight, 48)
        canvas.drawArc(RectF(cx - radius, cy - radius, cx + radius, cy + radius), -90f, 360f, false, paint)
        paint.color = palette.accent
        canvas.drawArc(RectF(cx - radius, cy - radius, cx + radius, cy + radius), -90f, 360f * progress, false, paint)

        // Three luminous component tiles orbit the emblem, echoing the chosen onboarding art.
        paint.style = Paint.Style.FILL
        val tileSize = 10f * density
        val colors = intArrayOf(palette.highlight, palette.accent, palette.onAccent)
        for (index in 0..2) {
            val angle = Math.toRadians((-140.0 + index * 120.0).toDouble())
            val distance = radius * 1.34f
            val x = cx + cos(angle).toFloat() * distance
            val y = cy + sin(angle).toFloat() * distance
            paint.color = LauncherThemeManager.alpha(colors[index], 35)
            canvas.drawRoundRect(x - tileSize, y - tileSize, x + tileSize, y + tileSize, 5f * density, 5f * density, paint)
            paint.color = colors[index]
            canvas.drawRoundRect(x - tileSize * .52f, y - tileSize * .52f, x + tileSize * .52f, y + tileSize * .52f,
                3f * density, 3f * density, paint)
        }
    }
}
