package com.endiq.turtlelauncher.context

import android.content.Context
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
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
 * [install] registers a [LayoutInflater.Factory2] on the system LayoutInflater that wraps every
 * inflated [TextView] (and its subclasses: Button, EditText, CheckBox, etc.) with the brand
 * typeface. This is the most reliable way to hardcode a font app-wide without touching every
 * layout or relying on a `@font` resource that may not compile.
 *
 * [install] is idempotent: it only wraps the current factory once per process, so calling it
 * from every [android.app.Activity] does not stack nested wrappers.
 */
object BrandFont {

    /** Asset path, relative to the app's assets root. */
    const val ASSET_PATH = "fonts/04b_30.ttf"

    /** Lazily loaded, process-wide singleton typeface. */
    private var cached: Typeface? = null

    /** The factory instance we installed, so [install] can detect and skip a redundant wrap. */
    private var installedFactory: LayoutInflater.Factory2? = null

    /**
     * Resolve the brand typeface, loading it from assets on first use. Returns the default
     * sans-serif if the asset is somehow missing, so the app never crashes on a font load.
     */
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
     * Apply the brand typeface to every [TextView] a [LayoutInflater] creates.
     *
     * Safe to call repeatedly: if this factory is already installed on the system inflater,
     * it does nothing. Otherwise it captures the current factory (AppCompat's, once
     * `AppCompatActivity` has run), wraps it, and installs the wrapper - so AppCompat's
     * custom-view inflation still runs and our typeface is stamped on top.
     */
    fun install(context: Context) {
        if (installedFactory != null) return

        val brand = typeface(context)
        val previous = LayoutInflater.from(context).factory2

        val wrapper = object : LayoutInflater.Factory2 {
            override fun onCreateView(
                parent: LayoutInflater?,
                name: String?,
                context: Context?,
                attrs: AttributeSet?
            ): View? {
                val view = previous?.onCreateView(parent, name, context, attrs)
                    ?: run {
                        // No prior factory - return null so the system inflater handles the tag
                        // natively. AppCompat always installs a factory before views inflate,
                        // so in practice `previous` is non-null and this branch is unreachable
                        // for AppCompat activities.
                        null
                    }
                if (view is TextView) {
                    // Only stamp the brand font where a default typeface is in place, so any
                    // widget that explicitly set its own typeface (e.g. a monospace toggle)
                    // keeps it.
                    if (view.typeface == null || view.typeface == Typeface.DEFAULT) {
                        view.typeface = brand
                    }
                }
                return view
            }

            override fun onCreateView(
                name: String?,
                context: Context?,
                attrs: AttributeSet?
            ): View? = previous?.onCreateView(name, context, attrs)
        }

        installedFactory = wrapper
        LayoutInflater.setFactory2(wrapper)
    }
}
