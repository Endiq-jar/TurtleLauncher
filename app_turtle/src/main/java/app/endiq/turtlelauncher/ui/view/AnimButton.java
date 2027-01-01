package app.endiq.turtlelauncher.ui.view;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;

import androidx.appcompat.widget.AppCompatButton;

import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.ui.miuix.MiuixPressFeedback;
import app.endiq.turtlelauncher.ui.miuix.MiuixSquircle;
import app.endiq.turtlelauncher.ui.miuix.MiuixSquircleDrawable;
import app.endiq.turtlelauncher.ui.miuix.MiuixTheme;

/**
 * Miuix-styled Button: 16dp G2-continuous Miuix Squircle surface, Secondary /
 * Primary / Danger / Transparent color schemes, Folme spring SinkFeedback
 * (0.94f) and MiuixIndication state overlay. Layouts that write a plain
 * {@code <Button>} inflate as this class (see MiuixViewInflater); subclasses in
 * the Java control editor keep working because the class is open for extension.
 */
public class AnimButton extends AppCompatButton {

    public enum MiuixButtonStyle {
        SECONDARY,
        PRIMARY,
        DANGER,
        TRANSPARENT
    }

    private MiuixSquircleDrawable squircleBackground;
    private final MiuixPressFeedback pressFeedback;

    public AnimButton(Context context) {
        this(context, null, R.attr.buttonStyle);
    }

    public AnimButton(Context context, AttributeSet attrs) {
        this(context, attrs, R.attr.buttonStyle);
    }

    public AnimButton(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        pressFeedback = new MiuixPressFeedback(
                this,
                0.94f,
                0.85f,
                0.28f,
                MiuixTheme.CornerRadiiDp.BUTTON,
                true,
                true);

        setAllCaps(false);
        setStateListAnimator(null);
        setElevation(0f);

        int explicitBgRes = 0;
        boolean hasBgAttr = false;
        boolean hasTextColorAttr = false;
        if (attrs != null) {
            android.content.res.TypedArray a = context.obtainStyledAttributes(
                    attrs,
                    new int[]{android.R.attr.background, android.R.attr.textColor});
            hasBgAttr = a.hasValue(0);
            explicitBgRes = a.getResourceId(0, 0);
            hasTextColorAttr = a.hasValue(1);
            a.recycle();
        }

        MiuixButtonStyle initialStyle;
        if (hasBgAttr && explicitBgRes == 0) {
            initialStyle = MiuixButtonStyle.TRANSPARENT;
        } else if (explicitBgRes == android.R.color.transparent) {
            initialStyle = MiuixButtonStyle.TRANSPARENT;
        } else if (explicitBgRes == R.drawable.bg_launch_button
                || explicitBgRes == R.drawable.background_pill_filled
                || explicitBgRes == R.drawable.background_pill_install) {
            initialStyle = MiuixButtonStyle.PRIMARY;
        } else if (explicitBgRes != 0) {
            initialStyle = MiuixButtonStyle.SECONDARY;
        } else if (isPrimaryActionId(getId())) {
            initialStyle = MiuixButtonStyle.PRIMARY;
        } else {
            initialStyle = MiuixButtonStyle.SECONDARY;
        }
        applyMiuixStyle(initialStyle, hasTextColorAttr);

        // Ensure comfortable Miuix button padding when none was specified
        int hPad = Math.round(MiuixTheme.dpToPx(context, 14f));
        int vPad = Math.round(MiuixTheme.dpToPx(context, 8f));
        if (getPaddingLeft() == 0 && getPaddingRight() == 0) {
            setPadding(hPad, Math.max(getPaddingTop(), vPad), hPad, Math.max(getPaddingBottom(), vPad));
        }
    }

    private boolean isPrimaryActionId(int viewId) {
        return viewId == R.id.confirm_button
                || viewId == R.id.play_button
                || viewId == R.id.update_button
                || viewId == R.id.install_button
                || viewId == R.id.notice_got_button
                || viewId == R.id.crash_repair_button;
    }

    public void applyMiuixStyle(MiuixButtonStyle style) {
        applyMiuixStyle(style, false);
    }

    public void applyMiuixStyle(MiuixButtonStyle style, boolean preserveExplicitTextColor) {
        MiuixTheme.MiuixColorScheme colors = MiuixTheme.colors(getContext());
        float radiusPx = MiuixTheme.dpToPx(getContext(), MiuixTheme.CornerRadiiDp.BUTTON);

        int[][] states = new int[][]{
                new int[]{-android.R.attr.state_enabled},
                new int[]{},
        };

        switch (style) {
            case TRANSPARENT:
                squircleBackground = null;
                super.setBackgroundColor(Color.TRANSPARENT);
                pressFeedback.enableIndication = true;
                break;
            case PRIMARY: {
                ColorStateList fillColors = new ColorStateList(
                        states,
                        new int[]{colors.disabledPrimaryButton, colors.primary});
                ColorStateList textColors = new ColorStateList(
                        states,
                        new int[]{colors.disabledOnPrimaryButton, colors.onPrimary});
                MiuixSquircleDrawable drawable = new MiuixSquircleDrawable(
                        colors.primary,
                        radiusPx,
                        Color.TRANSPARENT,
                        0f,
                        colors.onPrimary,
                        true);
                drawable.setFillColorStateList(fillColors);
                squircleBackground = drawable;
                super.setBackground(drawable);
                pressFeedback.enableIndication = false;
                if (!preserveExplicitTextColor) {
                    setTextColor(textColors);
                }
                MiuixSquircle.applyOutline(this, radiusPx, true);
                break;
            }
            case DANGER: {
                ColorStateList fillColors = new ColorStateList(
                        states,
                        new int[]{colors.disabledSecondaryVariant, colors.error});
                ColorStateList textColors = new ColorStateList(
                        states,
                        new int[]{colors.disabledOnSecondaryVariant, colors.onPrimary});
                MiuixSquircleDrawable drawable = new MiuixSquircleDrawable(
                        colors.error,
                        radiusPx,
                        Color.TRANSPARENT,
                        0f,
                        colors.onPrimary,
                        true);
                drawable.setFillColorStateList(fillColors);
                squircleBackground = drawable;
                super.setBackground(drawable);
                pressFeedback.enableIndication = false;
                setTextColor(textColors);
                MiuixSquircle.applyOutline(this, radiusPx, true);
                break;
            }
            case SECONDARY:
            default: {
                ColorStateList fillColors = new ColorStateList(
                        states,
                        new int[]{colors.disabledSecondaryVariant, colors.secondaryVariant});
                ColorStateList textColors = new ColorStateList(
                        states,
                        new int[]{colors.disabledOnSecondaryVariant, colors.onSecondaryVariant});
                MiuixSquircleDrawable drawable = new MiuixSquircleDrawable(
                        colors.secondaryVariant,
                        radiusPx,
                        Color.TRANSPARENT,
                        0f,
                        colors.onSurface,
                        true);
                drawable.setFillColorStateList(fillColors);
                squircleBackground = drawable;
                super.setBackground(drawable);
                pressFeedback.enableIndication = false;
                if (!preserveExplicitTextColor) {
                    setTextColor(textColors);
                }
                MiuixSquircle.applyOutline(this, radiusPx, true);
                break;
            }
        }
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (changed) {
            setPivotX(getWidth() / 2f);
            setPivotY(getHeight() / 2f);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (pressFeedback != null) {
            pressFeedback.onTouchEvent(event);
        }
        if (event != null && event.getActionMasked() == MotionEvent.ACTION_DOWN && isEnabled()) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean onHoverEvent(MotionEvent event) {
        if (pressFeedback != null) {
            pressFeedback.onHoverEvent(event);
        }
        return super.onHoverEvent(event);
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (pressFeedback != null) {
            pressFeedback.onDrawableStateChanged();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (pressFeedback != null) {
            pressFeedback.drawIndication(canvas);
        }
    }
}
