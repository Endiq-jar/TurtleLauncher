package com.endiq.turtlelauncher.context

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.annotation.RequiresApi
import kotlin.math.max

/**
 * A low-overdraw liquid-glass panel. Android 13+ can use a single AGSL pass for selected static
 * surfaces; older, software-rendered, or low-RAM devices use two inexpensive Canvas paints.
 */
internal class LiquidGlassSurfaceDrawable(
    private val density: Float,
    private val opacity: Float = .84f,
    private val useAgsl: Boolean = false,
    private val baseColor: Int = Color.rgb(18, 31, 53),
    private val accentColor: Int = Color.rgb(104, 214, 234),
    private val highlightColor: Int = Color.rgb(212, 248, 255),
) : Drawable() {
    private val rect = RectF()
    private val path = Path()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = max(1f, density)
    }
    private val radius = 17f * density
    private var agslPass: Api33GlassPass? = null
    private var agslUnavailable = false
    private var drawableAlpha = 255
    private var colorFilter: ColorFilter? = null
    private var pressed = false
    private var hotspotX = -1f
    private var hotspotY = -1f

    override fun onBoundsChange(bounds: Rect) {
        rect.set(bounds)
        path.reset()
        path.addRoundRect(rect, radius, radius, Path.Direction.CW)
        hotspotX = rect.width() * .5f
        hotspotY = rect.height() * .5f
        agslPass = null
        overlayPaint.shader = LinearGradient(
            rect.left, rect.top, rect.right * .58f, rect.bottom * .75f,
            intArrayOf(withAlpha(highlightColor, 0x45), Color.TRANSPARENT, withAlpha(accentColor, 0x1A)),
            floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP,
        )
    }

    override fun draw(canvas: Canvas) {
        if (rect.isEmpty) return
        val save = canvas.save()
        canvas.clipPath(path)
        fillPaint.colorFilter = colorFilter
        fillPaint.alpha = drawableAlpha
        overlayPaint.colorFilter = colorFilter
        overlayPaint.alpha = drawableAlpha

        val drewShader = if (useAgsl && !agslUnavailable && Build.VERSION.SDK_INT >= 33 && canvas.isHardwareAccelerated) {
            runCatching {
                if (agslPass == null) agslPass = Api33GlassPass(radius, baseColor, accentColor, highlightColor)
                agslPass?.draw(canvas, rect, hotspotX, hotspotY, if (pressed) 1f else 0f, drawableAlpha, colorFilter) == true
            }.getOrElse {
                agslUnavailable = true
                false
            }
        } else false

        if (!drewShader) {
            fillPaint.shader = null
            fillPaint.style = Paint.Style.FILL
            fillPaint.color = withAlpha(baseColor, (opacity * 255f * .68f).toInt().coerceIn(0, 255))
            canvas.drawPath(path, fillPaint)
            canvas.drawPath(path, overlayPaint)
        }

        // A narrow double rim provides a polished edge without any full-screen blur layer.
        val inset = max(.75f, density * .5f)
        val edgeRect = RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
        edgePaint.shader = null
        edgePaint.colorFilter = colorFilter
        edgePaint.alpha = drawableAlpha
        edgePaint.color = withAlpha(highlightColor, 94)
        canvas.drawRoundRect(edgeRect, max(0f, radius - inset), max(0f, radius - inset), edgePaint)
        edgePaint.color = withAlpha(accentColor, 46)
        canvas.drawLine(rect.left + radius, rect.bottom - inset, rect.right - radius, rect.bottom - inset, edgePaint)
        canvas.restoreToCount(save)
    }

    override fun setAlpha(alpha: Int) {
        drawableAlpha = alpha.coerceIn(0, 255)
        invalidateSelf()
    }

    override fun setColorFilter(filter: ColorFilter?) {
        colorFilter = filter
        invalidateSelf()
    }

    override fun isStateful(): Boolean = true

    override fun onStateChange(state: IntArray): Boolean {
        val nowPressed = state.contains(android.R.attr.state_pressed)
        if (pressed == nowPressed) return false
        pressed = nowPressed
        invalidateSelf()
        return true
    }

    override fun setHotspot(x: Float, y: Float) {
        hotspotX = (x - bounds.left).coerceIn(0f, rect.width())
        hotspotY = (y - bounds.top).coerceIn(0f, rect.height())
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    @RequiresApi(33)
    private class Api33GlassPass(radius: Float, base: Int, accent: Int, highlight: Int) {
        private val shader = android.graphics.RuntimeShader(SOURCE).apply {
            setColorUniform("baseColor", withAlpha(base, 174))
            setColorUniform("prismColor", highlight)
            setColorUniform("accentColor", accent)
            setFloatUniform("cornerRadius", radius)
        }
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = this@Api33GlassPass.shader }

        fun draw(canvas: Canvas, bounds: RectF, hotspotX: Float, hotspotY: Float, press: Float, alpha: Int, filter: ColorFilter?): Boolean {
            shader.setFloatUniform("size", bounds.width(), bounds.height())
            shader.setFloatUniform("touch", hotspotX, hotspotY)
            shader.setFloatUniform("press", press)
            paint.alpha = alpha
            paint.colorFilter = filter
            canvas.drawRect(bounds, paint)
            return true
        }

        private companion object {
            // One fragment pass with an SDF edge, subtle spectral tint, and touch-following sheen.
            const val SOURCE = """
                uniform float2 size;
                uniform float2 touch;
                uniform float press;
                uniform float cornerRadius;
                uniform float4 baseColor;
                uniform float4 prismColor;
                uniform float4 accentColor;
                half4 main(float2 p) {
                    float2 halfSize = size * 0.5;
                    float2 q = abs(p - halfSize) - (halfSize - cornerRadius);
                    float sdf = length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - cornerRadius;
                    float edge = 1.0 - smoothstep(0.0, 2.4, abs(sdf));
                    float2 uv = p / max(size, float2(1.0));
                    float rim = exp(-max(0.0, min(p.x, size.x - p.x)) * 0.045);
                    float topSheen = exp(-uv.y * 7.5) * (0.10 + 0.09 * sin(uv.x * 5.4));
                    float2 delta = p - touch;
                    float touchGlow = exp(-dot(delta, delta) / max(1.0, size.x * size.x * 0.075)) * press;
                    float3 rgb = baseColor.rgb;
                    rgb += prismColor.rgb * (edge * 0.19 + topSheen * 0.13 + touchGlow * 0.12);
                    rgb += accentColor.rgb * (edge * rim * 0.075);
                    return half4(half3(clamp(rgb, 0.0, 1.0)), baseColor.a);
                }
            """
        }
    }

    private companion object {
        fun withAlpha(color: Int, alpha: Int): Int = Color.argb(
            alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color),
        )
    }
}
