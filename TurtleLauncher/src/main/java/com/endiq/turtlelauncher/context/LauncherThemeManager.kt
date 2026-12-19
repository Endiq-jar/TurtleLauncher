package com.endiq.turtlelauncher.context

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.setting.AllSettings
import kotlin.math.min

/** Dark, reward-inspired launcher skins. Stable values are saved in launcherTheme. */
object LauncherThemeManager {
    enum class Motif {
        BLOOD_MOON, PUMPKIN_CROWN, EVERGREEN, SOLAR_TURTLE, NINE_PETALS,
        EVIL_SLAYER, DIYA, SEA_GUARDIAN, COUNTDOWN,
    }

    data class Preset(
        val key: String,
        val title: String,
        val top: Int,
        val bottom: Int,
        val accent: Int,
        val highlight: Int,
        val motif: Motif,
    )

    val presets = listOf(
        Preset("reward_blood_moon", "Blood Moon", color("#100D20"), color("#351326"), color("#A8233B"), color("#F06B63"), Motif.BLOOD_MOON),
        Preset("reward_halloween_king", "Halloween King", color("#140E20"), color("#35172A"), color("#A94719"), color("#F1A447"), Motif.PUMPKIN_CROWN),
        Preset("reward_christmas", "Christmas", color("#081B1D"), color("#123A32"), color("#17684D"), color("#E4C773"), Motif.EVERGREEN),
        Preset("reward_solar_turtle", "Solar Turtle", color("#171626"), color("#38261C"), color("#8A5A13"), color("#FFD15C"), Motif.SOLAR_TURTLE),
        Preset("reward_nine_powers", "Nine Powers", color("#1C1024"), color("#401936"), color("#853052"), color("#F18AB5"), Motif.NINE_PETALS),
        Preset("reward_evil_slayer", "Evil Slayer", color("#160D1B"), color("#3A1524"), color("#8D2635"), color("#F07145"), Motif.EVIL_SLAYER),
        Preset("reward_festival_of_lights", "Festival of Lights", color("#1A1221"), color("#47271D"), color("#98501B"), color("#FFD66E"), Motif.DIYA),
        Preset("reward_sea_guardian", "Sea Guardian", color("#071722"), color("#10394B"), color("#125D78"), color("#59D5D0"), Motif.SEA_GUARDIAN),
        Preset("reward_final_countdown", "Final Countdown", color("#0C1026"), color("#20264C"), color("#4C438F"), color("#F1C56E"), Motif.COUNTDOWN),
    )
    private val byKey = presets.associateBy { it.key }

    fun current(): Preset? = byKey[runCatching { AllSettings.launcherTheme.getValue() }.getOrDefault("")]

    /** Installs a themed wallpaper behind each launcher fragment, plus matching home accents. */
    fun applyToView(view: View) {
        val preset = current() ?: return
        view.background = ThemeBackdropDrawable(preset)

        val density = view.resources.displayMetrics.density
        view.findViewById<View>(R.id.home_top_bar)?.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(blend(preset.top, preset.accent, .16f), blend(preset.bottom, preset.accent, .26f)),
        ).apply {
            cornerRadius = 26f * density
            setStroke((density).toInt().coerceAtLeast(1), alpha(preset.highlight, 105))
        }
        view.findViewById<View>(R.id.play_button)?.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(preset.accent, blend(preset.accent, preset.highlight, .3f)),
        ).apply {
            cornerRadius = 18f * density
            setStroke((density).toInt().coerceAtLeast(1), alpha(preset.highlight, 150))
        }
    }

    private fun color(value: String) = Color.parseColor(value)
    internal fun alpha(color: Int, value: Int) = Color.argb(value, Color.red(color), Color.green(color), Color.blue(color))
    internal fun blend(a: Int, b: Int, amount: Float): Int = Color.rgb(
        (Color.red(a) * (1f - amount) + Color.red(b) * amount).toInt(),
        (Color.green(a) * (1f - amount) + Color.green(b) * amount).toInt(),
        (Color.blue(a) * (1f - amount) + Color.blue(b) * amount).toInt(),
    )
}

/** Lightweight vector wallpaper: themed glows, constellations and an oversized reward emblem. */
private class ThemeBackdropDrawable(private val theme: LauncherThemeManager.Preset) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val motifPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var gradient: LinearGradient? = null
    private var glow: RadialGradient? = null
    private var cachedBounds = Rect()
    private var drawableAlpha = 255
    private var filter: ColorFilter? = null

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        cachedBounds = Rect(bounds)
        val w = bounds.width().toFloat().coerceAtLeast(1f)
        val h = bounds.height().toFloat().coerceAtLeast(1f)
        gradient = LinearGradient(0f, 0f, w, h, theme.top, theme.bottom, Shader.TileMode.CLAMP)
        glow = RadialGradient(w * .78f, h * .72f, min(w, h) * .72f,
            intArrayOf(LauncherThemeManager.run { alpha(theme.highlight, 70) },
                LauncherThemeManager.run { alpha(theme.accent, 26) }, Color.TRANSPARENT),
            floatArrayOf(0f, .46f, 1f), Shader.TileMode.CLAMP)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val save = canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        paint.shader = gradient
        paint.alpha = drawableAlpha
        paint.colorFilter = filter
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = glow
        paint.alpha = drawableAlpha
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // Quiet luminous rings and little star points keep large blank panels from feeling flat.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = (min(w, h) * .003f).coerceAtLeast(1f)
        paint.color = LauncherThemeManager.run { alpha(theme.highlight, 22) }
        canvas.drawCircle(w * .80f, h * .70f, min(w, h) * .40f, paint)
        paint.strokeWidth *= 1.6f
        paint.color = LauncherThemeManager.run { alpha(theme.highlight, 13) }
        canvas.drawCircle(w * .80f, h * .70f, min(w, h) * .52f, paint)
        paint.style = Paint.Style.FILL
        val seed = theme.key.hashCode()
        for (i in 0 until 36) {
            val x = ((i * 73 + seed * 3) and 0x7fffffff) % 1000 / 1000f * w
            val y = ((i * 139 + seed * 7) and 0x7fffffff) % 1000 / 1000f * h
            val radius = if (i % 7 == 0) 2.2f else 1.15f
            paint.color = LauncherThemeManager.run { alpha(theme.highlight, if (i % 7 == 0) 105 else 48) }
            canvas.drawCircle(x, y, radius, paint)
            if (i % 7 == 0) {
                paint.color = LauncherThemeManager.run { alpha(theme.highlight, 42) }
                canvas.drawLine(x - 4f, y, x + 4f, y, paint)
                canvas.drawLine(x, y - 4f, x, y + 4f, paint)
            }
        }

        val motifSave = canvas.save()
        val size = min(w, h) * .60f
        canvas.translate(w * .79f, h * .70f)
        canvas.scale(size / 100f, size / 100f)
        drawMotif(canvas)
        canvas.restoreToCount(motifSave)

        // A subtle lower vignette preserves readable text over the artwork.
        paint.shader = LinearGradient(0f, h * .38f, 0f, h,
            intArrayOf(Color.TRANSPARENT, LauncherThemeManager.run { alpha(theme.top, 75) }),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h * .38f, w, h, paint)
        paint.shader = null
        canvas.restoreToCount(save)
    }

    private fun drawMotif(canvas: Canvas) {
        val outline = LauncherThemeManager.run { alpha(theme.highlight, 80) }
        val ink = LauncherThemeManager.run { alpha(theme.accent, 70) }
        val glow = LauncherThemeManager.run { alpha(theme.highlight, 24) }
        motifPaint.colorFilter = filter
        motifPaint.alpha = drawableAlpha
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = glow
        canvas.drawCircle(0f, 0f, 49f, motifPaint)
        motifPaint.color = outline
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 2.4f
        canvas.drawCircle(0f, 0f, 44f, motifPaint)
        canvas.drawCircle(0f, 0f, 49f, motifPaint)
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = ink

        when (theme.motif) {
            LauncherThemeManager.Motif.BLOOD_MOON -> drawMoon(canvas)
            LauncherThemeManager.Motif.PUMPKIN_CROWN -> drawPumpkin(canvas)
            LauncherThemeManager.Motif.EVERGREEN -> drawEvergreen(canvas)
            LauncherThemeManager.Motif.SOLAR_TURTLE -> drawTurtleSun(canvas)
            LauncherThemeManager.Motif.NINE_PETALS -> drawNinePetals(canvas)
            LauncherThemeManager.Motif.EVIL_SLAYER -> drawSlayer(canvas)
            LauncherThemeManager.Motif.DIYA -> drawDiya(canvas)
            LauncherThemeManager.Motif.SEA_GUARDIAN -> drawAnchor(canvas)
            LauncherThemeManager.Motif.COUNTDOWN -> drawClock(canvas)
        }
    }

    private fun drawMoon(canvas: Canvas) {
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 105) }
        canvas.drawCircle(-7f, -4f, 31f, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.top, 220) }
        canvas.drawCircle(8f, -13f, 29f, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 135) }
        for ((x, y, r) in listOf(Triple(-25f, -19f, 4f), Triple(-9f, 9f, 5f), Triple(-30f, 15f, 2.5f))) {
            canvas.drawCircle(x, y, r, motifPaint)
        }
        drawSpark(canvas, 26f, -26f, 5f)
        drawSpark(canvas, -36f, 30f, 3f)
    }

    private fun drawPumpkin(canvas: Canvas) {
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 145) }
        canvas.drawOval(-34f, -20f, 34f, 29f, motifPaint)
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 2.8f
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 145) }
        canvas.drawArc(-28f, -20f, 28f, 29f, 270f, 180f, false, motifPaint)
        canvas.drawArc(-15f, -20f, 15f, 29f, 270f, 180f, false, motifPaint)
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.top, 230) }
        val face = Path().apply {
            moveTo(-21f, -1f); lineTo(-12f, -14f); lineTo(-5f, -1f); close()
            moveTo(7f, -1f); lineTo(15f, -14f); lineTo(22f, -1f); close()
            moveTo(-20f, 9f); lineTo(21f, 9f); lineTo(14f, 20f); lineTo(-12f, 20f); close()
        }
        canvas.drawPath(face, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 170) }
        val crown = Path().apply {
            moveTo(-28f, -23f); lineTo(-25f, -42f); lineTo(-12f, -31f); lineTo(0f, -46f)
            lineTo(12f, -31f); lineTo(25f, -42f); lineTo(28f, -23f); close()
        }
        canvas.drawPath(crown, motifPaint)
        canvas.drawRoundRect(-28f, -26f, 28f, -20f, 3f, 3f, motifPaint)
        drawSpark(canvas, 34f, -39f, 4f)
    }

    private fun drawEvergreen(canvas: Canvas) {
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 145) }
        val tree = Path().apply {
            moveTo(0f, -43f); lineTo(-20f, -16f); lineTo(-10f, -16f); lineTo(-29f, 9f)
            lineTo(-16f, 9f); lineTo(-34f, 31f); lineTo(34f, 31f); lineTo(16f, 9f)
            lineTo(29f, 9f); lineTo(10f, -16f); lineTo(20f, -16f); close()
        }
        canvas.drawPath(tree, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 170) }
        canvas.drawRect(-5f, 28f, 5f, 42f, motifPaint)
        for ((x, y) in listOf(-13f to -10f, 12f to -1f, -6f to 11f, 17f to 20f, -18f to 19f)) {
            canvas.drawCircle(x, y, 3f, motifPaint)
        }
        drawSnowflake(canvas, -38f, -30f, 5f)
        drawSnowflake(canvas, 40f, 4f, 4f)
    }

    private fun drawTurtleSun(canvas: Canvas) {
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 2.5f
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 145) }
        for (angle in 0 until 360 step 45) {
            val rad = Math.toRadians(angle.toDouble())
            canvas.drawLine((35 * kotlin.math.cos(rad)).toFloat(), (35 * kotlin.math.sin(rad)).toFloat(),
                (45 * kotlin.math.cos(rad)).toFloat(), (45 * kotlin.math.sin(rad)).toFloat(), motifPaint)
        }
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 115) }
        canvas.drawCircle(0f, 0f, 28f, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 185) }
        canvas.drawOval(-28f, -13f, 24f, 21f, motifPaint)
        canvas.drawCircle(27f, -7f, 10f, motifPaint)
        canvas.drawOval(-43f, -12f, -25f, 0f, motifPaint)
        canvas.drawOval(-34f, 12f, -18f, 28f, motifPaint)
        canvas.drawOval(3f, 14f, 19f, 30f, motifPaint)
        canvas.drawOval(5f, -25f, 20f, -10f, motifPaint)
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 2f
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 145) }
        canvas.drawOval(-17f, -8f, 13f, 16f, motifPaint)
        canvas.drawLine(-2f, -8f, -2f, 16f, motifPaint)
    }

    private fun drawNinePetals(canvas: Canvas) {
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 145) }
        for (i in 0 until 9) {
            val angle = Math.toRadians((i * 40 - 90).toDouble())
            val x = (26 * kotlin.math.cos(angle)).toFloat()
            val y = (26 * kotlin.math.sin(angle)).toFloat()
            canvas.save(); canvas.rotate((i * 40).toFloat(), x, y)
            canvas.drawOval(x - 8f, y - 14f, x + 8f, y + 14f, motifPaint)
            canvas.restore()
        }
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 185) }
        canvas.drawCircle(0f, 0f, 12f, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.top, 180) }
        canvas.drawCircle(0f, 0f, 5f, motifPaint)
        drawSpark(canvas, -40f, -8f, 4f); drawSpark(canvas, 40f, 9f, 4f)
    }

    private fun drawSlayer(canvas: Canvas) {
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 4f
        motifPaint.strokeCap = Paint.Cap.ROUND
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 155) }
        canvas.drawArc(-37f, -40f, 37f, 40f, -70f, 250f, false, motifPaint)
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 190) }
        val blade = Path().apply {
            moveTo(7f, 30f); lineTo(29f, -36f); lineTo(14f, -13f); lineTo(-2f, 11f); close()
        }
        canvas.drawPath(blade, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 190) }
        canvas.drawRoundRect(-16f, 8f, 16f, 13f, 2f, 2f, motifPaint)
        canvas.drawRect(-3f, 12f, 3f, 34f, motifPaint)
        drawSpark(canvas, -34f, -31f, 4f); drawSpark(canvas, 37f, 27f, 4f)
    }

    private fun drawDiya(canvas: Canvas) {
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 165) }
        val flame = Path().apply {
            moveTo(0f, -42f); cubicTo(19f, -24f, 15f, -9f, 0f, -3f)
            cubicTo(-15f, -9f, -16f, -25f, 0f, -42f); close()
        }
        canvas.drawPath(flame, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.top, 205) }
        canvas.drawOval(-5f, -24f, 5f, -7f, motifPaint)
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 195) }
        val bowl = Path().apply {
            moveTo(-37f, 1f); cubicTo(-25f, 11f, -25f, 32f, 0f, 38f)
            cubicTo(25f, 32f, 25f, 11f, 37f, 1f); close()
        }
        canvas.drawPath(bowl, motifPaint)
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 2f
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 180) }
        canvas.drawLine(-35f, 2f, 35f, 2f, motifPaint)
        motifPaint.style = Paint.Style.FILL
        drawSpark(canvas, -39f, -27f, 4f); drawSpark(canvas, 39f, -27f, 4f)
    }

    private fun drawAnchor(canvas: Canvas) {
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 5f
        motifPaint.strokeCap = Paint.Cap.ROUND
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 155) }
        canvas.drawLine(0f, -33f, 0f, 25f, motifPaint)
        canvas.drawLine(-23f, -15f, 23f, -15f, motifPaint)
        canvas.drawArc(-34f, -5f, 34f, 47f, 0f, 180f, false, motifPaint)
        canvas.drawCircle(0f, -35f, 8f, motifPaint)
        val left = Path().apply { moveTo(-34f, 25f); lineTo(-32f, 45f); lineTo(-13f, 36f) }
        val right = Path().apply { moveTo(34f, 25f); lineTo(32f, 45f); lineTo(13f, 36f) }
        canvas.drawPath(left, motifPaint); canvas.drawPath(right, motifPaint)
        motifPaint.strokeWidth = 2.4f
        canvas.drawArc(-47f, 20f, -7f, 42f, 190f, 145f, false, motifPaint)
        canvas.drawArc(7f, 20f, 47f, 42f, 205f, 145f, false, motifPaint)
    }

    private fun drawClock(canvas: Canvas) {
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 4f
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 175) }
        canvas.drawCircle(0f, 0f, 32f, motifPaint)
        motifPaint.strokeWidth = 2f
        for (angle in 0 until 360 step 30) {
            val rad = Math.toRadians(angle.toDouble())
            val inner = if (angle % 90 == 0) 26f else 28f
            canvas.drawLine((inner * kotlin.math.cos(rad)).toFloat(), (inner * kotlin.math.sin(rad)).toFloat(),
                (36 * kotlin.math.cos(rad)).toFloat(), (36 * kotlin.math.sin(rad)).toFloat(), motifPaint)
        }
        motifPaint.strokeWidth = 4f
        canvas.drawLine(0f, 0f, 0f, -20f, motifPaint)
        canvas.drawLine(0f, 0f, 17f, 8f, motifPaint)
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.accent, 165) }
        canvas.drawCircle(0f, 0f, 5f, motifPaint)
        for ((x, y) in listOf(-44f to -34f, 44f to -33f, 45f to 35f, -45f to 36f)) drawSpark(canvas, x, y, 5f)
    }

    private fun drawSpark(canvas: Canvas, x: Float, y: Float, radius: Float) {
        motifPaint.style = Paint.Style.FILL
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 165) }
        val path = Path().apply {
            moveTo(x, y - radius); lineTo(x + radius * .24f, y - radius * .24f)
            lineTo(x + radius, y); lineTo(x + radius * .24f, y + radius * .24f)
            lineTo(x, y + radius); lineTo(x - radius * .24f, y + radius * .24f)
            lineTo(x - radius, y); lineTo(x - radius * .24f, y - radius * .24f); close()
        }
        canvas.drawPath(path, motifPaint)
    }

    private fun drawSnowflake(canvas: Canvas, x: Float, y: Float, r: Float) {
        motifPaint.style = Paint.Style.STROKE
        motifPaint.strokeWidth = 1.8f
        motifPaint.color = LauncherThemeManager.run { alpha(theme.highlight, 150) }
        canvas.drawLine(x - r, y, x + r, y, motifPaint)
        canvas.drawLine(x, y - r, x, y + r, motifPaint)
        canvas.drawLine(x - r * .7f, y - r * .7f, x + r * .7f, y + r * .7f, motifPaint)
        canvas.drawLine(x - r * .7f, y + r * .7f, x + r * .7f, y - r * .7f, motifPaint)
        motifPaint.style = Paint.Style.FILL
    }

    override fun setAlpha(alpha: Int) { drawableAlpha = alpha.coerceIn(0, 255); invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { filter = colorFilter; invalidateSelf() }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
