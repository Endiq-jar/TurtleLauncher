package app.endiq.turtlelauncher.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.animation.LinearInterpolator;

import androidx.appcompat.widget.AppCompatEditText;

import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.ui.miuix.MiuixSquircle;
import app.endiq.turtlelauncher.ui.miuix.MiuixSquircleDrawable;
import app.endiq.turtlelauncher.ui.miuix.MiuixTheme;

/**
 * Exact Android View port of Miuix TextField: 16dp G2-continuous squircle
 * container, animated 0dp -> 2dp primary border on focus (150ms), muted hint
 * color and themed text color unless the layout says otherwise.
 */
public class AnimEditText extends AppCompatEditText {

    private MiuixSquircleDrawable squircleDrawable;
    private ValueAnimator borderAnimator;
    private final float maxStrokeWidthPx;

    public AnimEditText(Context context) {
        this(context, null, android.R.attr.editTextStyle);
    }

    public AnimEditText(Context context, AttributeSet attrs) {
        this(context, attrs, android.R.attr.editTextStyle);
    }

    public AnimEditText(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        maxStrokeWidthPx = MiuixTheme.dpToPx(context, 2f);

        setStateListAnimator(null);
        MiuixTheme.MiuixColorScheme colors = MiuixTheme.colors(context);

        int explicitBgRes = 0;
        boolean hasBgAttr = false;
        boolean hasTextColor = false;
        boolean hasHintColor = false;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(
                    attrs,
                    new int[]{
                            android.R.attr.background,
                            android.R.attr.textColor,
                            android.R.attr.textColorHint,
                    });
            hasBgAttr = a.hasValue(0);
            explicitBgRes = a.getResourceId(0, 0);
            hasTextColor = a.hasValue(1);
            hasHintColor = a.hasValue(2);
            a.recycle();
        }

        if (!hasTextColor) {
            setTextColor(colors.onBackground);
        }
        if (!hasHintColor) {
            setHintTextColor(colors.onSecondaryContainer);
        }

        if (!hasBgAttr || explicitBgRes == R.drawable.background_edit_box) {
            float radiusPx = MiuixTheme.dpToPx(context, MiuixTheme.CornerRadiiDp.TEXT_FIELD);
            MiuixSquircleDrawable drawable = new MiuixSquircleDrawable(
                    colors.secondaryContainer,
                    radiusPx,
                    colors.primary,
                    0f,
                    colors.onSurface,
                    false);
            squircleDrawable = drawable;
            setBackground(drawable);
            MiuixSquircle.applyOutline(this, radiusPx, true);

            int hPad = Math.round(MiuixTheme.dpToPx(context, 14f));
            int vPad = Math.round(MiuixTheme.dpToPx(context, 10f));
            if (getPaddingLeft() == 0 && getPaddingRight() == 0) {
                setPadding(hPad, Math.max(getPaddingTop(), vPad), hPad, Math.max(getPaddingBottom(), vPad));
            }
        }
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect);
        MiuixSquircleDrawable drawable = squircleDrawable;
        if (drawable == null) {
            return;
        }
        if (borderAnimator != null) {
            borderAnimator.cancel();
        }
        float startWidth = drawable.getStrokeWidth();
        float targetWidth = focused ? maxStrokeWidthPx : 0f;
        if (startWidth == targetWidth) {
            return;
        }
        borderAnimator = ValueAnimator.ofFloat(startWidth, targetWidth);
        borderAnimator.setDuration(150L);
        borderAnimator.setInterpolator(new LinearInterpolator());
        borderAnimator.addUpdateListener(anim -> drawable.setStrokeWidth((Float) anim.getAnimatedValue()));
        borderAnimator.start();
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (changed) {
            setPivotX(getWidth() / 2f);
            setPivotY(getHeight() / 2f);
        }
    }
}
