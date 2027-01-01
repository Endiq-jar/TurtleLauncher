package app.endiq.turtlelauncher.ui.miuix;

import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.animation.LinearInterpolator;

import androidx.annotation.ColorInt;

/**
 * Drawable that renders a G2-continuous Miuix Squircle surface with optional
 * stroke and integrated {@code MiuixIndication} state overlay
 * ({@code HOVER = 0.06f}, {@code FOCUS = 0.08f}, {@code PRESS = 0.10f}).
 */
public class MiuixSquircleDrawable extends Drawable {

    private ColorStateList fillColorList;
    private ColorStateList strokeColorList;

    private float cornerRadius;
    private float strokeWidth;
    private int indicationColor;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint indicationPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path fillPath = new Path();
    private final Path strokePath = new Path();
    private final RectF boundsF = new RectF();
    private final RectF strokeBoundsF = new RectF();

    private float currentIndicationAlpha = 0f;
    private float targetIndicationAlpha = 0f;
    private ValueAnimator indicationAnimator = null;

    public boolean enableIndication = true;

    public MiuixSquircleDrawable(@ColorInt int fillColor, float cornerRadiusPx) {
        this(fillColor, cornerRadiusPx, Color.TRANSPARENT, 0f, Color.WHITE, true);
    }

    public MiuixSquircleDrawable(@ColorInt int fillColor, float cornerRadiusPx,
                                 @ColorInt int strokeColor, float strokeWidthPx,
                                 @ColorInt int indicationBaseColor, boolean enableIndication) {
        this.fillColorList = ColorStateList.valueOf(fillColor);
        this.strokeColorList = ColorStateList.valueOf(strokeColor);
        this.cornerRadius = cornerRadiusPx;
        this.strokeWidth = strokeWidthPx;
        this.indicationColor = indicationBaseColor;
        this.enableIndication = enableIndication;

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(fillColor);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(strokeWidthPx);
        strokePaint.setColor(strokeColor);
        indicationPaint.setStyle(Paint.Style.FILL);
    }

    public float getCornerRadius() {
        return cornerRadius;
    }

    public void setCornerRadius(float value) {
        if (cornerRadius != value) {
            cornerRadius = value;
            rebuildPaths();
            invalidateSelf();
        }
    }

    public float getStrokeWidth() {
        return strokeWidth;
    }

    public void setStrokeWidth(float value) {
        if (strokeWidth != value) {
            strokeWidth = value;
            strokePaint.setStrokeWidth(value);
            rebuildPaths();
            invalidateSelf();
        }
    }

    public int getIndicationColor() {
        return indicationColor;
    }

    public void setIndicationColor(@ColorInt int value) {
        indicationColor = value;
        invalidateSelf();
    }

    public void setFillColor(@ColorInt int color) {
        fillColorList = ColorStateList.valueOf(color);
        fillPaint.setColor(color);
        invalidateSelf();
    }

    public void setFillColorStateList(ColorStateList colors) {
        fillColorList = colors;
        fillPaint.setColor(colors.getColorForState(getState(), colors.getDefaultColor()));
        invalidateSelf();
    }

    public void setStroke(@ColorInt int color, float widthPx) {
        strokeColorList = ColorStateList.valueOf(color);
        strokePaint.setColor(color);
        setStrokeWidth(widthPx);
        rebuildPaths();
        invalidateSelf();
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        boundsF.set(bounds);
        rebuildPaths();
    }

    private void rebuildPaths() {
        if (boundsF.isEmpty()) {
            return;
        }
        MiuixSquircle.buildPath(boundsF, cornerRadius, MiuixSquircle.SQUIRCLE_EXTENSION, fillPath);
        if (strokeWidth > 0f) {
            float inset = strokeWidth / 2f;
            strokeBoundsF.set(
                    boundsF.left + inset,
                    boundsF.top + inset,
                    boundsF.right - inset,
                    boundsF.bottom - inset);
            float strokeRadius = Math.max(cornerRadius - inset, 0f);
            MiuixSquircle.buildPath(strokeBoundsF, strokeRadius, MiuixSquircle.SQUIRCLE_EXTENSION, strokePath);
        }
    }

    @Override
    public boolean isStateful() {
        return true;
    }

    @Override
    protected boolean onStateChange(int[] stateSet) {
        boolean changed = false;
        int newFill = fillColorList.getColorForState(stateSet, fillColorList.getDefaultColor());
        if (fillPaint.getColor() != newFill) {
            fillPaint.setColor(newFill);
            changed = true;
        }
        int newStroke = strokeColorList.getColorForState(stateSet, strokeColorList.getDefaultColor());
        if (strokePaint.getColor() != newStroke) {
            strokePaint.setColor(newStroke);
            changed = true;
        }

        if (enableIndication) {
            boolean isEnabled = false;
            boolean isPressed = false;
            boolean isHovered = false;
            boolean isFocused = false;
            for (int s : stateSet) {
                if (s == android.R.attr.state_enabled) {
                    isEnabled = true;
                } else if (s == android.R.attr.state_pressed) {
                    isPressed = true;
                } else if (s == android.R.attr.state_hovered) {
                    isHovered = true;
                } else if (s == android.R.attr.state_focused) {
                    isFocused = true;
                }
            }
            float newTarget = 0f;
            if (isEnabled) {
                if (isHovered) newTarget += MiuixTheme.IndicationAlpha.HOVER;
                if (isFocused) newTarget += MiuixTheme.IndicationAlpha.FOCUS;
                if (isPressed) newTarget += MiuixTheme.IndicationAlpha.PRESS;
            }
            newTarget = Math.max(0f, Math.min(newTarget, 1f));
            if (newTarget != targetIndicationAlpha) {
                animateIndicationTo(newTarget);
                changed = true;
            }
        }
        return changed || super.onStateChange(stateSet);
    }

    private void animateIndicationTo(float target) {
        targetIndicationAlpha = target;
        if (indicationAnimator != null) {
            indicationAnimator.cancel();
        }
        float start = currentIndicationAlpha;
        if (start == target) {
            return;
        }
        indicationAnimator = ValueAnimator.ofFloat(start, target);
        indicationAnimator.setDuration(150L);
        indicationAnimator.setInterpolator(new LinearInterpolator());
        indicationAnimator.addUpdateListener(anim -> {
            currentIndicationAlpha = (Float) anim.getAnimatedValue();
            invalidateSelf();
        });
        indicationAnimator.start();
    }

    @Override
    public void draw(Canvas canvas) {
        if (boundsF.isEmpty()) {
            return;
        }
        if (Color.alpha(fillPaint.getColor()) > 0) {
            canvas.drawPath(fillPath, fillPaint);
        }
        if (enableIndication && currentIndicationAlpha > 0.001f) {
            float baseAlpha = Color.alpha(indicationColor) / 255f;
            int alphaInt = Math.round(currentIndicationAlpha * baseAlpha * 255f);
            alphaInt = Math.max(0, Math.min(alphaInt, 255));
            if (alphaInt > 0) {
                indicationPaint.setColor(Color.argb(
                        alphaInt,
                        Color.red(indicationColor),
                        Color.green(indicationColor),
                        Color.blue(indicationColor)));
                canvas.drawPath(fillPath, indicationPaint);
            }
        }
        if (strokeWidth > 0f && Color.alpha(strokePaint.getColor()) > 0) {
            canvas.drawPath(strokePath, strokePaint);
        }
    }

    @Override
    public void getOutline(Outline outline) {
        Rect b = getBounds();
        if (b.isEmpty()) {
            return;
        }
        float r = Math.max(0f, Math.min(cornerRadius, Math.min(b.width(), b.height()) / 2f));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !fillPath.isEmpty()) {
            outline.setPath(fillPath);
        } else {
            outline.setRoundRect(b, r);
        }
        outline.setAlpha(Math.max(0f, Math.min(Color.alpha(fillPaint.getColor()) / 255f, 1f)));
    }

    @Override
    public void setAlpha(int alpha) {
        fillPaint.setAlpha(alpha);
        strokePaint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        fillPaint.setColorFilter(colorFilter);
        strokePaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
