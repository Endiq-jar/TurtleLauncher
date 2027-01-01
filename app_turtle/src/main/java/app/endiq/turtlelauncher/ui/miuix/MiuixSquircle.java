package app.endiq.turtlelauncher.ui.miuix;

import android.graphics.Outline;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Build;
import android.view.View;
import android.view.ViewOutlineProvider;

/**
 * Exact port of {@code top.yukonga.miuix.kmp.squircle.SquirclePath}
 * (https://github.com/compose-miuix-ui/miuix).
 *
 * Uses a single cubic Bezier per corner with extended tangent points
 * ({@code extension = 1.1f}) and {@code SQUIRCLE_CONTROL = 0.643f} for
 * G2-continuous superellipse corners matching MIUI/HyperOS.
 */
public final class MiuixSquircle {

    /** Bezier control point ratio as fraction of tile from corner (closer to 1 = sharper). */
    public static final float SQUIRCLE_CONTROL = 0.643f;

    /** Tangent extension factor beyond nominal corner radius ({@code tile = r * extension}). */
    public static final float SQUIRCLE_EXTENSION = 1.1f;

    private MiuixSquircle() {
    }

    public static Path buildPath(float width, float height, float radius) {
        return buildPath(width, height, radius, SQUIRCLE_EXTENSION, new Path());
    }

    public static Path buildPath(float width, float height, float radius, float extension, Path outPath) {
        return buildPath(0f, 0f, width, height, radius, radius, radius, radius, extension, outPath);
    }

    public static Path buildPath(RectF bounds, float radius) {
        return buildPath(bounds, radius, SQUIRCLE_EXTENSION, new Path());
    }

    public static Path buildPath(RectF bounds, float radius, float extension, Path outPath) {
        return buildPath(bounds.left, bounds.top, bounds.right, bounds.bottom,
                radius, radius, radius, radius, extension, outPath);
    }

    public static Path buildPath(float left, float top, float right, float bottom,
                                 float topLeft, float topRight, float bottomRight, float bottomLeft,
                                 float extension, Path outPath) {
        outPath.reset();
        float w = Math.max(right - left, 0f);
        float h = Math.max(bottom - top, 0f);
        if (w <= 0f || h <= 0f) {
            return outPath;
        }

        float maxR = Math.min(w, h) / 2f;
        float tl = clamp(topLeft, 0f, maxR);
        float tr = clamp(topRight, 0f, maxR);
        float br = clamp(bottomRight, 0f, maxR);
        float bl = clamp(bottomLeft, 0f, maxR);

        if (tl == 0f && tr == 0f && br == 0f && bl == 0f) {
            outPath.addRect(left, top, right, bottom, Path.Direction.CW);
            return outPath;
        }

        float tlTile = Math.min(tl * extension, maxR);
        float tlHandle = tlTile * (1f - SQUIRCLE_CONTROL);
        float trTile = Math.min(tr * extension, maxR);
        float trHandle = trTile * (1f - SQUIRCLE_CONTROL);
        float brTile = Math.min(br * extension, maxR);
        float brHandle = brTile * (1f - SQUIRCLE_CONTROL);
        float blTile = Math.min(bl * extension, maxR);
        float blHandle = blTile * (1f - SQUIRCLE_CONTROL);

        // Start from top edge after top-left corner
        outPath.moveTo(left + tlTile, top);

        // Top edge -> top-right corner
        outPath.lineTo(right - trTile, top);
        if (tr > 0f) {
            outPath.cubicTo(
                    right - trHandle, top,
                    right, top + trHandle,
                    right, top + trTile);
        }

        // Right edge -> bottom-right corner
        outPath.lineTo(right, bottom - brTile);
        if (br > 0f) {
            outPath.cubicTo(
                    right, bottom - brHandle,
                    right - brHandle, bottom,
                    right - brTile, bottom);
        }

        // Bottom edge -> bottom-left corner
        outPath.lineTo(left + blTile, bottom);
        if (bl > 0f) {
            outPath.cubicTo(
                    left + blHandle, bottom,
                    left, bottom - blHandle,
                    left, bottom - blTile);
        }

        // Left edge -> top-left corner
        outPath.lineTo(left, top + tlTile);
        if (tl > 0f) {
            outPath.cubicTo(
                    left, top + tlHandle,
                    left + tlHandle, top,
                    left + tlTile, top);
        }

        outPath.close();
        return outPath;
    }

    /** Installs a squircle {@link ViewOutlineProvider} on {@code view} for clipping and shadow projection. */
    public static void applyOutline(View view, float cornerRadiusPx) {
        applyOutline(view, cornerRadiusPx, true);
    }

    public static void applyOutline(final View view, final float cornerRadiusPx, boolean clipToOutline) {
        view.setOutlineProvider(new ViewOutlineProvider() {
            private final Path path = new Path();

            @Override
            public void getOutline(View v, Outline outline) {
                int w = v.getWidth();
                int h = v.getHeight();
                if (w <= 0 || h <= 0) {
                    return;
                }
                float r = clamp(cornerRadiusPx, 0f, Math.min(w, h) / 2f);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    buildPath(w, h, r, SQUIRCLE_EXTENSION, path);
                    outline.setPath(path);
                } else {
                    outline.setRoundRect(0, 0, w, h, r);
                }
            }
        });
        view.setClipToOutline(clipToOutline);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(value, max));
    }
}
