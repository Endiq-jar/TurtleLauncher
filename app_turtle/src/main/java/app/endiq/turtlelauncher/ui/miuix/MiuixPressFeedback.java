package app.endiq.turtlelauncher.ui.miuix;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Implements Miuix's {@code SinkFeedback} and {@code MiuixIndication} for Android Views.
 *
 * This helper operates via {@link #onTouchEvent}, {@link #onHoverEvent},
 * {@link #onDrawableStateChanged} and {@link #drawIndication} called from the owning
 * View subclass — it NEVER installs an external touch/hover listener.
 */
public class MiuixPressFeedback {

    private final View view;
    public float sinkScale = 0.96f;
    public float damping = 0.85f;
    public float response = 0.28f;
    public float cornerRadiusDp = MiuixTheme.CornerRadiiDp.CARD;
    public boolean enableIndication = true;
    public boolean enableSink = true;

    private boolean isPressedState = false;
    private boolean isHoveredState = false;
    private boolean isFocusedState = false;

    private float currentIndicationAlpha = 0f;
    private float targetIndicationAlpha = 0f;
    private ValueAnimator indicationAnimator = null;

    private final Paint indicationPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path squirclePath = new Path();

    public MiuixPressFeedback(View view) {
        this.view = view;
        indicationPaint.setStyle(Paint.Style.FILL);
    }

    public MiuixPressFeedback(View view, float sinkScale, float damping, float response,
                              float cornerRadiusDp, boolean enableIndication, boolean enableSink) {
        this.view = view;
        this.sinkScale = sinkScale;
        this.damping = damping;
        this.response = response;
        this.cornerRadiusDp = cornerRadiusDp;
        this.enableIndication = enableIndication;
        this.enableSink = enableSink;
        indicationPaint.setStyle(Paint.Style.FILL);
    }

    public void onTouchEvent(MotionEvent event) {
        if (!view.isEnabled() || event == null) {
            return;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                setPressedInternal(true);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                setPressedInternal(false);
                break;
            default:
                break;
        }
    }

    public void onHoverEvent(MotionEvent event) {
        if (!view.isEnabled() || event == null) {
            return;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_HOVER_ENTER:
                setHoveredInternal(true);
                break;
            case MotionEvent.ACTION_HOVER_EXIT:
                setHoveredInternal(false);
                break;
            default:
                break;
        }
    }

    public void onDrawableStateChanged() {
        int[] state = view.getDrawableState();
        boolean pressed = false;
        boolean hovered = false;
        boolean focused = false;
        boolean enabled = false;
        for (int s : state) {
            if (s == android.R.attr.state_pressed) {
                pressed = true;
            } else if (s == android.R.attr.state_hovered) {
                hovered = true;
            } else if (s == android.R.attr.state_focused) {
                focused = true;
            } else if (s == android.R.attr.state_enabled) {
                enabled = true;
            }
        }
        if (!enabled) {
            pressed = false;
            hovered = false;
            focused = false;
        }
        boolean stateChanged = (pressed != isPressedState) || (hovered != isHoveredState) || (focused != isFocusedState);
        isPressedState = pressed;
        isHoveredState = hovered;
        isFocusedState = focused;
        if (stateChanged) {
            updateScaleAndIndication();
        }
    }

    private void setPressedInternal(boolean pressed) {
        if (isPressedState != pressed) {
            isPressedState = pressed;
            updateScaleAndIndication();
        }
    }

    private void setHoveredInternal(boolean hovered) {
        if (isHoveredState != hovered) {
            isHoveredState = hovered;
            updateScaleAndIndication();
        }
    }

    private void updateScaleAndIndication() {
        if (enableSink && view.isEnabled() && (view.isClickable() || view.isLongClickable() || view.isFocusable())) {
            float targetScale = isPressedState ? sinkScale : 1f;
            MiuixSpring.animateScale(view, targetScale, damping, response);
        } else if (view.getScaleX() != 1f || view.getScaleY() != 1f) {
            MiuixSpring.animateScale(view, 1f, damping, response);
        }

        if (enableIndication) {
            float newAlpha = 0f;
            if (view.isEnabled() && (view.isClickable() || view.isLongClickable() || view.isFocusable())) {
                if (isHoveredState) newAlpha += MiuixTheme.IndicationAlpha.HOVER;
                if (isFocusedState) newAlpha += MiuixTheme.IndicationAlpha.FOCUS;
                if (isPressedState) newAlpha += MiuixTheme.IndicationAlpha.PRESS;
            }
            newAlpha = Math.max(0f, Math.min(newAlpha, 1f));
            if (newAlpha != targetIndicationAlpha) {
                targetIndicationAlpha = newAlpha;
                if (indicationAnimator != null) {
                    indicationAnimator.cancel();
                }
                float startAlpha = currentIndicationAlpha;
                indicationAnimator = ValueAnimator.ofFloat(startAlpha, newAlpha);
                indicationAnimator.setDuration(150L);
                indicationAnimator.setInterpolator(new LinearInterpolator());
                indicationAnimator.addUpdateListener(anim -> {
                    currentIndicationAlpha = (Float) anim.getAnimatedValue();
                    view.invalidate();
                });
                indicationAnimator.start();
            }
        }
    }

    /** Draws the Miuix indication overlay clipped to a G2-continuous squircle. */
    public void drawIndication(Canvas canvas) {
        if (!enableIndication || currentIndicationAlpha <= 0.001f) {
            return;
        }
        float w = view.getWidth();
        float h = view.getHeight();
        if (w <= 0f || h <= 0f) {
            return;
        }

        int onSurface = MiuixTheme.colors(view.getContext()).onSurface;
        float baseAlpha = Color.alpha(onSurface) / 255f;
        int alphaInt = Math.round(currentIndicationAlpha * baseAlpha * 255f);
        if (alphaInt <= 0) {
            return;
        }

        indicationPaint.setColor(Color.argb(
                alphaInt,
                Color.red(onSurface),
                Color.green(onSurface),
                Color.blue(onSurface)));
        float radiusPx = Math.min(MiuixTheme.dpToPx(view.getContext(), cornerRadiusDp), Math.min(w, h) / 2f);
        MiuixSquircle.buildPath(w, h, radiusPx, MiuixSquircle.SQUIRCLE_EXTENSION, squirclePath);
        canvas.drawPath(squirclePath, indicationPaint);
    }
}
