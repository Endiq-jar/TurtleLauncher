package com.endiq.turtlelauncher.context

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

/**
 * Launcher typography: readable system sans by default, with the bundled 04b_30 pixel face available as an optional brand choice.
 *
 * The font ships as an asset at [ASSET_PATH] rather than a `@font/` resource. A TTF placed in
 * `res/font/` is compiled by aapt2's font compiler at build time, which rejects this font's
 * unusual table set (hdmx, OS/2 version 0, non-standard unitsPerEm) and fails `assembleRelease`.
 * Loading it from assets via [Typeface.createFromAsset] routes through Android's native font
 * loader instead, so the build never touches the TTF and the font applies everywhere.
 *
 * Inflation hooks stamp standard AppCompat widgets immediately. Activity/fragment lifecycle
 * passes and dialog-root walks then catch custom views and views created outside that inflater;
 * programmatic TextViews, toasts and canvas Paints have dedicated helpers. This is scoped to
 * launcher UI only, never the Minecraft renderer.
 *
 * The system sans-serif typeface is the default. The bundled pixel face remains available when
 * explicitly selected by the user; this object is only used by launcher
 * activities/fragments/dialogs, never by Minecraft rendering code.
 */
object BrandFont {

    /** Asset path, relative to the app's assets root. */
    const val ASSET_PATH = "fonts/04b_30.ttf"

    /**
     * 04b_30's unusual table set (see class doc) under-reports its own line height to Android's
     * text layout, so any `wrap_content` TextView - and any two stacked in a vertical
     * LinearLayout/column - measures shorter than the glyphs actually need and visually
     * overlaps its neighbor (seen on the sidebar brand title, version-row info chips, and the
     * game-path title/path pair). Every stamping path below adds this as flat extra line
     * spacing to compensate; it only ever adds room, so it does not regress already-correct
     * single-line text.
     */
    private const val EXTRA_LINE_SPACING_DP = 4f

    /** Lazily loaded, process-wide singleton typeface. */
    private var cached: Typeface? = null

    /**
     * Resolve the required brand typeface, loading it from assets on first use. Fail loudly
     * instead of silently substituting a system font if the bundled asset is broken.
     */
    @JvmStatic
    fun typeface(context: Context): Typeface {
        cached?.let { return it }
        val tf = try {
            Typeface.createFromAsset(context.assets, ASSET_PATH)
        } catch (t: Throwable) {
            throw IllegalStateException("Required launcher brand font is unavailable: $ASSET_PATH", t)
        }
        cached = tf
        return tf
    }

    /** Return the brand face with a requested style (Android synthesizes bold/italic as needed). */
    @JvmStatic
    fun typeface(context: Context, style: Int): Typeface = Typeface.create(typeface(context), style)

    /** Resolve the optional user-selected launcher family, falling back to the branded face. */
    @JvmStatic
    fun selectedTypeface(context: Context, style: Int = Typeface.NORMAL): Typeface {
        val family = runCatching {
            com.endiq.turtlelauncher.setting.AllSettings.fontFamily.getValue()
        }.getOrDefault("default")
        val systemFamily = when (family) {
            "default" -> "sans-serif"
            "sans-serif", "sans-serif-condensed", "serif", "monospace" -> family
            "brand" -> null
            else -> "sans-serif"
        }
        return if (systemFamily == null) typeface(context, style) else Typeface.create(systemFamily, style)
    }

    /** True only when the user explicitly chooses the bundled pixel typeface. */
    private fun usesBrandFont(): Boolean {
        val family = runCatching {
            com.endiq.turtlelauncher.setting.AllSettings.fontFamily.getValue()
        }.getOrDefault("default")
        return family == "brand"
    }

    /**
     * Recursively walk [root] and stamp the selected launcher typeface on every [TextView],
     * regardless of any explicit theme/layout/programmatic typeface it currently has.
     *
     * Safe to call repeatedly; the typeface is cached after the first load.
     */
    @JvmStatic
    fun applyTo(context: Context, root: View) {
        stamp(context, root)
    }

    /**
     * Stamp the selected launcher typeface onto a single [TextView], overriding any other typeface.
     * The TextView's own style (bold/italic) is preserved on the brand face; Android will
     * synthesize faux bold/italic because 04b_30 ships a single weight.
     *
     * This is the single choke point used by the view inflater, so every TextView inflated
     * from XML anywhere in the app gets the brand font.
     */
    @JvmStatic
    fun stampTextView(context: Context, tv: TextView) {
        val style = tv.typeface?.style ?: Typeface.NORMAL
        tv.setTypeface(selectedTypeface(context, style), style)
        tv.setLineSpacing(if (usesBrandFont()) net.endiq.launcher.Tools.dpToPx(EXTRA_LINE_SPACING_DP) else 0f, 1f)
    }

    /** Create a programmatic [TextView] that already carries the mandatory brand typeface. */
    @JvmStatic
    fun newTextView(context: Context): TextView = TextView(context).also {
        it.typeface = selectedTypeface(context)
        it.setLineSpacing(if (usesBrandFont()) net.endiq.launcher.Tools.dpToPx(EXTRA_LINE_SPACING_DP) else 0f, 1f)
    }

    /** Apply the brand typeface to a [Paint] used for canvas-drawn launcher text. */
    @JvmStatic
    fun stampPaint(context: Context, paint: Paint) {
        paint.typeface = selectedTypeface(context)
    }

    private fun stamp(context: Context, view: View) {
        if (view is TextView) {
            val style = view.typeface?.style ?: Typeface.NORMAL
            view.setTypeface(selectedTypeface(context, style), style)
            view.setLineSpacing(if (usesBrandFont()) net.endiq.launcher.Tools.dpToPx(EXTRA_LINE_SPACING_DP) else 0f, 1f)
        }
        if (view is ViewGroup) {
            val count = view.childCount
            for (i in 0 until count) {
                stamp(context, view.getChildAt(i))
            }
        }
    }
}
