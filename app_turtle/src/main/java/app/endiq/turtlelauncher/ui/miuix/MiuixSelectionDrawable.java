package app.endiq.turtlelauncher.ui.miuix;

import android.animation.ArgbEvaluator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/**
 * Exact Android Drawable port of Miuix {@code Checkbox} and {@code RadioButton}:
 * circular 22dp indicator, unchecked fill {@code secondary}, checked fill
 * {@code primary}, animated white round-cap checkmark
 * ({@code (7.59, 12.08) -> (10.3, 14.9) -> (15.48, 8.22)} in 23x23 viewport)
 * or animated inner radio circle.
 */
public class MiuixSelectionDrawable extends Drawable {

    private final Context context;
    private final boolean isRadio;
    private final int sizePx;
    private final int padPx;
    private final ArgbEvaluator argbEvaluator = new ArgbEvaluator();

    private float progress = 0f;
    private boolean controlEnabled = true;

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path fullCheckPath = new Path();
    private final Path trimmedCheckPath = new Path();
    private final PathMeasure pathMeasure = new PathMeasure();

    public MiuixSelectionDrawable(Context context, boolean isRadio, float sizeDp) {
        this.context = context;
        this.isRadio = isRadio;
        float density = context.getResources().getDisplayMetrics().density;
        this.sizePx = Math.round(sizeDp * density);
        this.padPx = Math.round(2f * density);
        bgPaint.setStyle(Paint.Style.FILL);
        fgPaint.setStyle(isRadio ? Paint.Style.FILL : Paint.Style.STROKE);
        fgPaint.setStrokeCap(Paint.Cap.ROUND);
        fgPaint.setStrokeJoin(Paint.Join.ROUND);
    }

    public float getProgress() {
        return progress;
    }

    public void setProgress(float value) {
        progress = Math.max(0f, Math.min(value, 1f));
        invalidateSelf();
    }

    public boolean isControlEnabled() {
        return controlEnabled;
    }

    public void setControlEnabled(boolean value) {
        controlEnabled = value;
        invalidateSelf();
    }

    @Override
    public int getIntrinsicWidth() {
        return sizePx + padPx * 2;
    }

    @Override
    public int getIntrinsicHeight() {
        return sizePx + padPx * 2;
    }

    @Override
    public void draw(Canvas canvas) {
        android.graphics.Rect b = getBounds();
        if (b.isEmpty()) {
            return;
        }
        MiuixTheme.MiuixColorScheme colors = MiuixTheme.colors(context);

        float cx = b.exactCenterX();
        float cy = b.exactCenterY();
        float diameter = Math.min(b.width(), b.height()) - padPx * 2f;
        float radius = Math.max(diameter / 2f, 1f);

        float p = Math.max(0f, Math.min(progress, 1f));
        int uncheckedBg = controlEnabled ? colors.secondary : colors.disabledSecondary;
        int checkedBg = controlEnabled ? colors.primary : colors.disabledPrimary;
        bgPaint.setColor((Integer) argbEvaluator.evaluate(p, uncheckedBg, checkedBg));
        canvas.drawCircle(cx, cy, radius, bgPaint);

        if (p > 0.01f) {
            int fgColor = controlEnabled ? colors.onPrimary : colors.disabledOnPrimary;
            fgPaint.setColor(fgColor);

            if (isRadio) {
                fgPaint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, radius * 0.44f * p, fgPaint);
            } else {
                fgPaint.setStyle(Paint.Style.STROKE);
                fgPaint.setStrokeWidth(diameter * 0.095f);

                float left = cx - radius;
                float top = cy - radius;
                float scale = diameter / 23f;

                fullCheckPath.reset();
                fullCheckPath.moveTo(left + 7.59f * scale, top + 12.08f * scale);
                fullCheckPath.lineTo(left + 10.3f * scale, top + 14.9f * scale);
                fullCheckPath.lineTo(left + 15.48f * scale, top + 8.22f * scale);

                pathMeasure.setPath(fullCheckPath, false);
                float length = pathMeasure.getLength();
                trimmedCheckPath.reset();
                pathMeasure.getSegment(0f, length * p, trimmedCheckPath, true);
                canvas.drawPath(trimmedCheckPath, fgPaint);
            }
        }
    }

    @Override
    public void setAlpha(int alpha) {
        bgPaint.setAlpha(alpha);
        fgPaint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        bgPaint.setColorFilter(colorFilter);
        fgPaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
