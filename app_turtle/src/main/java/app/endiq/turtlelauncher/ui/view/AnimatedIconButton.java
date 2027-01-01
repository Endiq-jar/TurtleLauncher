package app.endiq.turtlelauncher.ui.view;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.MotionEvent;

import androidx.appcompat.widget.AppCompatImageButton;

import app.endiq.turtlelauncher.ui.miuix.MiuixPressFeedback;
import app.endiq.turtlelauncher.utils.anim.AnimatedIcon;

/**
 * Miuix IconButton + animated vector icon button. Combines {@link AnimatedIcon}
 * keyframe animation with Miuix capsule indication and Folme spring
 * SinkFeedback (0.90f).
 */
public class AnimatedIconButton extends AppCompatImageButton {

    private boolean suppressRebind = false;
    private final MiuixPressFeedback pressFeedback;

    public AnimatedIconButton(Context context) {
        this(context, null, androidx.appcompat.R.attr.imageButtonStyle);
    }

    public AnimatedIconButton(Context context, AttributeSet attrs) {
        this(context, attrs, androidx.appcompat.R.attr.imageButtonStyle);
    }

    public AnimatedIconButton(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        pressFeedback = new MiuixPressFeedback(
                this,
                0.90f,
                0.85f,
                0.25f,
                20f,
                true,
                true);

        TypedArray values = context.obtainStyledAttributes(
                attrs,
                new int[]{android.R.attr.src, androidx.appcompat.R.attr.srcCompat});
        int source = values.getResourceId(0, 0);
        if (source == 0) {
            source = values.getResourceId(1, 0);
        }
        values.recycle();
        if (source != 0) {
            bindSource(source);
        }
    }

    @Override
    public void setImageResource(int resId) {
        super.setImageResource(resId);
        if (!suppressRebind) {
            bindSource(resId);
        }
    }

    @Override
    public void setImageDrawable(Drawable drawable) {
        if (!suppressRebind) {
            AnimatedIcon.clear(this);
        }
        super.setImageDrawable(drawable);
    }

    /**
     * WebP logos are routed to AnimatedLogo and vector icons get an AnimatedIcon style by
     * {@code bindAny}; anything else simply keeps the drawable already applied.
     * {@code suppressRebind} covers the {@code setImageDrawable} calls AnimatedLogo.bind
     * makes while it swaps in its frames, so binding a logo cannot clear the binding
     * again mid-flight.
     */
    private void bindSource(int resId) {
        suppressRebind = true;
        try {
            if (resId == 0) {
                AnimatedIcon.clear(this);
            } else {
                AnimatedIcon.bindAny(this, resId);
            }
        } finally {
            suppressRebind = false;
        }
    }

    @Override
    public boolean performClick() {
        AnimatedIcon.playOnceAny(this);
        return super.performClick();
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
        if (pressFeedback != null) {
            pressFeedback.drawIndication(canvas);
        }
        super.onDraw(canvas);
    }
}
