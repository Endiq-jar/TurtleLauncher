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
 * [applyTo] walks a view tree and stamps the brand typeface onto every [TextView] (and its
 * subclasses: Button, EditText, CheckBox, etc.) that still uses the default typeface. This is
 * wired into [com.endiq.turtlelauncher.ui.activity.BaseActivity.setContentView] so every
 * activity's layout gets the font, with no AppCompat conflict and no `@font` resource.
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
     * Recursively walk [root] and set the brand typeface on every [TextView] that is still
     * using the default typeface. Widgets that explicitly set their own typeface (e.g. a
     * monospace toggle) are left untouched.
     *
     * Safe to call repeatedly; the typeface is cached after the first load.
     */
    @JvmStatic
    fun applyTo(context: Context, root: View) {
        val brand = typeface(context)
        stamp(brand, root)
    }

    private fun stamp(brand: Typeface, view: View) {
        if (view is TextView) {
            if (view.typeface == null || view.typeface == Typeface.DEFAULT) {
                view.typeface = brand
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
