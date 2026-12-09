package com.endiq.turtlelauncher.context

import android.content.Context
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
 * The font is applied through two complementary hooks, so it covers every UI surface:
 *
 *  1. [com.endiq.turtlelauncher.ui.miuix.MiuixViewInflater] — the app's registered
 *     `viewInflaterClass`. Its `createView` calls [stampTextView] on every TextView it
 *     inflates, which catches activities, fragments, dialogs, popups and any other view
 *     inflated from XML anywhere in the app.
 *  2. [BaseActivity.setContentView] overrides — a walk of the content view catches any
 *     TextView built programmatically before it is attached.
 *
 * [stampTextView] only overrides TextViews that are still on a *default* system typeface
 * ([Typeface.DEFAULT] or [Typeface.DEFAULT_BOLD]), so the accessibility font-family setting
 * (sans-serif, serif, monospace, …) still wins when explicitly picked.
 */
object BrandFont {

    /** Asset path, relative to the app's assets root. */
    const val ASSET_PATH = "fonts/04b_30.ttf"

    /** Lazily loaded, process-wide singleton typeface. */
    private var cached: Typeface? = null

    /**
     * Resolve the brand typeface, loading it from assets on first use. Returns the default
     * sans-serif if the asset is somehow missing, so the app never crashes on a font load.
     */
    @JvmStatic
    fun typeface(context: Context): Typeface {
        cached?.let { return it }
        val tf = try {
            Typeface.createFromAsset(context.assets, ASSET_PATH)
        } catch (t: Throwable) {
            Typeface.SANS_SERIF
        }
        cached = tf
        return tf
    }

    /**
     * Recursively walk [root] and stamp the brand typeface on every [TextView] still using a
     * default system typeface. Widgets that explicitly set their own typeface (e.g. the
     * accessibility serif/monospace overlays) are left untouched.
     *
     * Safe to call repeatedly; the typeface is cached after the first load.
     */
    @JvmStatic
    fun applyTo(context: Context, root: View) {
        val brand = typeface(context)
        stamp(brand, root)
    }

    /**
     * Stamp the brand typeface onto a single [TextView] if it is still using a default system
     * typeface ([Typeface.DEFAULT] or [Typeface.DEFAULT_BOLD]). The TextView's own style
     * (bold/italic) is preserved on the brand face.
     *
     * This is the single choke point used by the view inflater, so every TextView inflated
     * from XML anywhere in the app gets the brand font.
     */
    @JvmStatic
    fun stampTextView(context: Context, tv: TextView) {
        val brand = typeface(context)
        val current = tv.typeface
        if (current == null || current == Typeface.DEFAULT || current == Typeface.DEFAULT_BOLD) {
            tv.setTypeface(brand, current?.style ?: Typeface.NORMAL)
        }
    }

    private fun stamp(brand: Typeface, view: View) {
        if (view is TextView) {
            val current = view.typeface
            if (current == null || current == Typeface.DEFAULT || current == Typeface.DEFAULT_BOLD) {
                view.setTypeface(brand, current?.style ?: Typeface.NORMAL)
            }
        }
        if (view is ViewGroup) {
            val count = view.childCount
            for (i in 0 until count) {
                stamp(brand, view.getChildAt(i))
            }
        }
    }
}
