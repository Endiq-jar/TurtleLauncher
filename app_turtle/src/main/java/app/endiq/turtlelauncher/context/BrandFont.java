package app.endiq.turtlelauncher.context;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * App-wide brand font (the 04b_30 pixel TTF from assets/fonts/04b_30.ttf).
 *
 * The font ships as an asset rather than a {@code @font/} resource: aapt2's font
 * compiler rejects this font's unusual table set and fails the build, while
 * {@link Typeface#createFromAsset} routes through Android's native font loader.
 *
 * A user-selected system sans / serif / monospace face may be used instead
 * (Appearance settings). Launcher UI only, never the Minecraft renderer.
 */
public final class BrandFont {

    /** Asset path, relative to the app's assets root. */
    public static final String ASSET_PATH = "fonts/04b_30.ttf";

    /**
     * 04b_30 under-reports its line height, so wrap_content TextViews measure
     * shorter than the glyphs and visually overlap their neighbours. Every
     * stamping path adds this flat extra line spacing to compensate.
     */
    private static final float EXTRA_LINE_SPACING_DP = 4f;

    private static volatile Typeface cached;

    private BrandFont() {
    }

    /** Resolve the required brand typeface, loading it from assets on first use. */
    public static Typeface typeface(Context context) {
        Typeface local = cached;
        if (local != null) {
            return local;
        }
        synchronized (BrandFont.class) {
            if (cached == null) {
                try {
                    cached = Typeface.createFromAsset(context.getAssets(), ASSET_PATH);
                } catch (Throwable t) {
                    throw new IllegalStateException("Required launcher brand font is unavailable: " + ASSET_PATH, t);
                }
            }
            return cached;
        }
    }

    /** Return the brand face with a requested style (Android synthesizes bold/italic as needed). */
    public static Typeface typeface(Context context, int style) {
        return Typeface.create(typeface(context), style);
    }

    /** Resolve the optional user-selected launcher family, falling back to the branded face. */
    public static Typeface selectedTypeface(Context context, int style) {
        String family = UiPreferences.getFontFamily(context);
        String systemFamily;
        switch (family == null ? "" : family) {
            case "sans-serif":
            case "sans-serif-condensed":
            case "serif":
            case "monospace":
                systemFamily = family;
                break;
            default:
                systemFamily = null;
                break;
        }
        return systemFamily == null ? typeface(context, style) : Typeface.create(systemFamily, style);
    }

    /** Recursively walk {@code root} and stamp the selected launcher typeface on every TextView. */
    public static void applyTo(Context context, View root) {
        stamp(context, root);
    }

    /**
     * Stamp the selected launcher typeface onto a single {@link TextView}, overriding
     * any other typeface. The view's own style (bold/italic) is preserved; Android
     * synthesizes faux bold/italic because 04b_30 ships a single weight. This is the
     * single choke point used by the view inflater.
     */
    public static void stampTextView(Context context, TextView tv) {
        int style = tv.getTypeface() != null ? tv.getTypeface().getStyle() : Typeface.NORMAL;
        tv.setTypeface(selectedTypeface(context, style), style);
        float extraPx = EXTRA_LINE_SPACING_DP * context.getResources().getDisplayMetrics().density;
        tv.setLineSpacing(extraPx, 1f);
    }

    /** Create a programmatic {@link TextView} that already carries the brand typeface. */
    public static TextView newTextView(Context context) {
        TextView tv = new TextView(context);
        tv.setTypeface(selectedTypeface(context, Typeface.NORMAL));
        float extraPx = EXTRA_LINE_SPACING_DP * context.getResources().getDisplayMetrics().density;
        tv.setLineSpacing(extraPx, 1f);
        return tv;
    }

    /** Apply the brand typeface to a {@link Paint} used for canvas-drawn launcher text. */
    public static void stampPaint(Context context, Paint paint) {
        paint.setTypeface(selectedTypeface(context, Typeface.NORMAL));
    }

    private static void stamp(Context context, View view) {
        if (view instanceof TextView) {
            stampTextView(context, (TextView) view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            int count = group.getChildCount();
            for (int i = 0; i < count; i++) {
                stamp(context, group.getChildAt(i));
            }
        }
    }
}
