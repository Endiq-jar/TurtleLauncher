package app.endiq.turtlelauncher.ui.view;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;

import androidx.appcompat.widget.AppCompatCheckBox;

import app.endiq.turtlelauncher.ui.miuix.MiuixPressFeedback;
import app.endiq.turtlelauncher.ui.miuix.MiuixSelectionDrawable;
import app.endiq.turtlelauncher.ui.miuix.MiuixSpring;
import app.endiq.turtlelauncher.ui.miuix.MiuixTheme;

/**
 * Exact Android View port of Miuix Checkbox: 22dp circular indicator
 * (secondary unchecked -> primary checked), animated path-trimmed white
 * checkmark, spring SinkFeedback (0.88f) on press with haptic feedback.
 */
public class AnimCheckBox extends AppCompatCheckBox {

    private final MiuixSelectionDrawable selectionDrawable;
    private ValueAnimator progressAnimator;
    private final MiuixPressFeedback pressFeedback;

    public AnimCheckBox(Context context) {
        this(context, null, android.R.attr.checkboxStyle);
    }

    public AnimCheckBox(Context context, AttributeSet attrs) {
        this(context, attrs, android.R.attr.checkboxStyle);
    }

    public AnimCheckBox(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        selectionDrawable = new MiuixSelectionDrawable(context, false, 22f);
        pressFeedback = new MiuixPressFeedback(
                this,
                0.88f,
                0.9f,
                0.22f,
                MiuixTheme.CornerRadiiDp.CARD,
                false,
                true);

        setStateListAnimator(null);
        setBackground(null);
        setButtonDrawable(selectionDrawable);
        selectionDrawable.setControlEnabled(isEnabled());
        selectionDrawable.setProgress(isChecked() ? 1f : 0f);
        if (getText() != null && getText().length() > 0 && getCompoundDrawablePadding() == 0) {
            setCompoundDrawablePadding(Math.round(MiuixTheme.dpToPx(context, 8f)));
        }
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (selectionDrawable != null) {
            selectionDrawable.setControlEnabled(enabled);
        }
    }

    @Override
    public void setChecked(boolean checked) {
        boolean changed = isChecked() != checked;
        super.setChecked(checked);
        if (selectionDrawable == null) {
            return;
        }
        float target = checked ? 1f : 0f;
        if (changed && isAttachedToWindow() && getWidth() > 0) {
            if (progressAnimator != null) {
                progressAnimator.cancel();
            }
            float start = selectionDrawable.getProgress();
            if (Math.abs(start - target) > 0.01f) {
                progressAnimator = MiuixSpring.animateFloat(
                        start,
                        target,
                        0.85f,
                        700f,
                        240L,
                        value -> selectionDrawable.setProgress(value));
            } else {
                selectionDrawable.setProgress(target);
            }
        } else {
            if (progressAnimator != null) {
                progressAnimator.cancel();
            }
            selectionDrawable.setProgress(target);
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
        if (event != null && event.getActionMasked() == MotionEvent.ACTION_UP && isEnabled()) {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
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
}
