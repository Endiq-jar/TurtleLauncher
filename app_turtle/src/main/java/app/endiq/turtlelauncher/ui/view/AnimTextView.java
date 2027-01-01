package app.endiq.turtlelauncher.ui.view;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.MotionEvent;

import androidx.appcompat.widget.AppCompatTextView;

import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.ui.miuix.MiuixPressFeedback;
import app.endiq.turtlelauncher.ui.miuix.MiuixSquircle;

/**
 * Interactive Miuix TextView with G2-continuous squircle clipping,
 * MiuixIndication press/hover/focus overlay, and Folme spring SinkFeedback.
 * Set {@code app:ripple_for_text="true"} to enable the indication overlay.
 */
public class AnimTextView extends AppCompatTextView {

    private final MiuixPressFeedback pressFeedback;
    private boolean rippleEnabled = false;

    public AnimTextView(Context context) {
        this(context, null, android.R.attr.textViewStyle);
    }

    public AnimTextView(Context context, AttributeSet attrs) {
        this(context, attrs, android.R.attr.textViewStyle);
    }

    public AnimTextView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        pressFeedback = new MiuixPressFeedback(
                this,
                0.95f,
                0.85f,
                0.26f,
                12f,
                false,
                true);

        setStateListAnimator(null);
        TypedArray styleable = context.obtainStyledAttributes(attrs, R.styleable.AnimTextView);
        setRippleEnabled(styleable.getBoolean(R.styleable.AnimTextView_ripple_for_text, false));
        styleable.recycle();

        if (getBackground() != null) {
            float radiusPx = 12f * getResources().getDisplayMetrics().density;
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
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (pressFeedback != null) {
            pressFeedback.drawIndication(canvas);
        }
    }
}
