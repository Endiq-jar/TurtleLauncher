package app.endiq.turtlelauncher.ui.activity;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import app.endiq.turtlelauncher.context.LauncherThemeManager;

/** Theme-aware orbit art used by the first-run onboarding step. */
public class ExtractionOrbitView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float progress = 0f;

    public ExtractionOrbitView(Context context) {
        this(context, null, 0);
    }

    public ExtractionOrbitView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ExtractionOrbitView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public void setProgress(float value) {
        progress = Math.max(0f, Math.min(value, 1f));
        invalidate();
    }

    public float getProgress() {
        return progress;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        LauncherThemeManager.Preset palette = LauncherThemeManager.current(getContext());
        float density = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = Math.min(getWidth(), getHeight()) * .34f;
        if (radius <= 0f) {
            return;
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(LauncherThemeManager.alpha(palette.accent, 24));
        canvas.drawCircle(cx, cy, radius * 1.55f, paint);
        paint.setColor(LauncherThemeManager.alpha(palette.highlight, 16));
        canvas.drawCircle(cx, cy, radius * 1.15f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.25f * density);
        paint.setColor(LauncherThemeManager.alpha(palette.highlight, 62));
        canvas.drawCircle(cx, cy, radius * 1.34f, paint);
        paint.setStrokeWidth(3.5f * density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(LauncherThemeManager.alpha(palette.highlight, 48));
        canvas.drawArc(new RectF(cx - radius, cy - radius, cx + radius, cy + radius), -90f, 360f, false, paint);
        paint.setColor(palette.accent);
        canvas.drawArc(new RectF(cx - radius, cy - radius, cx + radius, cy + radius), -90f, 360f * progress, false, paint);

        // Three luminous component tiles orbit the emblem, echoing the chosen onboarding art.
        paint.setStyle(Paint.Style.FILL);
        float tileSize = 10f * density;
        int[] colors = new int[]{palette.highlight, palette.accent, palette.onAccent};
        for (int index = 0; index <= 2; index++) {
            double angle = Math.toRadians(-140.0 + index * 120.0);
            float distance = radius * 1.34f;
            float x = cx + (float) Math.cos(angle) * distance;
            float y = cy + (float) Math.sin(angle) * distance;
            paint.setColor(LauncherThemeManager.alpha(colors[index], 35));
            canvas.drawRoundRect(x - tileSize, y - tileSize, x + tileSize, y + tileSize, 5f * density, 5f * density, paint);
            paint.setColor(colors[index]);
            canvas.drawRoundRect(x - tileSize * .52f, y - tileSize * .52f, x + tileSize * .52f, y + tileSize * .52f,
                    3f * density, 3f * density, paint);
        }
    }
}
