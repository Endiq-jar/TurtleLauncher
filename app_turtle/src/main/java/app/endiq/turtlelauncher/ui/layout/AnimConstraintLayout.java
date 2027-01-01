package app.endiq.turtlelauncher.ui.layout;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.MotionEvent;

import androidx.constraintlayout.widget.ConstraintLayout;

import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.ui.miuix.MiuixPressFeedback;
import app.endiq.turtlelauncher.ui.miuix.MiuixSquircle;
import app.endiq.turtlelauncher.ui.miuix.MiuixTheme;

/**
 * Miuix Card / BasicComponent ConstraintLayout container. Applies a
 * G2-continuous Miuix Squircle outline, Folme spring SinkFeedback (0.96f),
 * and MiuixIndication press/hover/focus overlay.
 */
public class AnimConstraintLayout extends ConstraintLayout {

    private final MiuixPressFeedback pressFeedback;
    private boolean rippleEnabled = true;

    public AnimConstraintLayout(Context context) {
        this(context, null, 0);
    }

    public AnimConstraintLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AnimConstraintLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        pressFeedback = new MiuixPressFeedback(
                this,
                0.96f,
                0.85f,
                0.28f,
                MiuixTheme.CornerRadiiDp.CARD,
                true,
                true);

        TypedArray styleable = context.obtainStyledAttributes(attrs, R.styleable.AnimConstraintLayout);
        setRippleEnabled(styleable.getBoolean(R.styleable.AnimConstraintLayout_ripple_for_constraint, true));
        styleable.recycle();

        setStateListAnimator(null);
        if (getBackground() != null) {
            float radiusPx = MiuixTheme.dpToPx(context, MiuixTheme.CornerRadiiDp.CARD);
            MiuixSquircle.applyOutline(this, radiusPx, true);
        }
    }

    public boolean isRippleEnabled() {
        return rippleEnabled;
    }

    public void setRippleEnabled(boolean value) {
        rippleEnabled = value;
        if (pressFeedback != null) {
            pressFeedback.enableIndication = value;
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
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (pressFeedback != null) {
            pressFeedback.drawIndication(canvas);
        }
    }
}
