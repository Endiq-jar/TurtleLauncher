package com.endiq.turtlelauncher.context

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

/**
 * App-wide brand font (the 04b_30 pixel TTF, replacing the former proxima_nova_extrabold).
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
 * The brand typeface is mandatory in the launcher UI: [stampTextView] always replaces
 * whatever typeface a TextView was created with (theme fontFamily, `android:typeface`,
 * or a programmatic `setTypeface`) while preserving its bold/italic style flags. There is
 * deliberately no user-selectable font-family override anymore. This object is only used
 * by launcher activities/fragments/dialogs; Minecraft rendering code never calls it.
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

    /**
     * Recursively walk [root] and stamp the brand typeface on every [TextView], regardless
     * of any explicit theme/layout/programmatic typeface it currently has.
     *
     * Safe to call repeatedly; the typeface is cached after the first load.
     */
    @JvmStatic
    fun applyTo(context: Context, root: View) {
        val brand = typeface(context)
        stamp(brand, root)
    }

    /**
     * Stamp the brand typeface onto a single [TextView], overriding any other typeface.
     * The TextView's own style (bold/italic) is preserved on the brand face; Android will
     * synthesize faux bold/italic because 04b_30 ships a single weight.
     *
     * This is the single choke point used by the view inflater, so every TextView inflated
     * from XML anywhere in the app gets the brand font.
     */
    @JvmStatic
    fun stampTextView(context: Context, tv: TextView) {
        val brand = typeface(context)
        val style = tv.typeface?.style ?: Typeface.NORMAL
        tv.setTypeface(brand, style)
        tv.setLineSpacing(net.endiq.launcher.Tools.dpToPx(EXTRA_LINE_SPACING_DP), 1f)
    }

    /** Create a programmatic [TextView] that already carries the mandatory brand typeface. */
    @JvmStatic
    fun newTextView(context: Context): TextView = TextView(context).also {
        it.typeface = typeface(context)
        it.setLineSpacing(net.endiq.launcher.Tools.dpToPx(EXTRA_LINE_SPACING_DP), 1f)
    }

    /** Apply the brand typeface to a [Paint] used for canvas-drawn launcher text. */
    @JvmStatic
    fun stampPaint(context: Context, paint: Paint) {
        paint.typeface = typeface(context)
    }

    private fun stamp(brand: Typeface, view: View) {
        if (view is TextView) {
            view.setTypeface(brand, view.typeface?.style ?: Typeface.NORMAL)
            view.setLineSpacing(net.endiq.launcher.Tools.dpToPx(EXTRA_LINE_SPACING_DP), 1f)
        }
        if (view is ViewGroup) {
            val count = view.childCount
            for (i in 0 until count) {
                stamp(brand, view.getChildAt(i))
            }
        }
    }
}
