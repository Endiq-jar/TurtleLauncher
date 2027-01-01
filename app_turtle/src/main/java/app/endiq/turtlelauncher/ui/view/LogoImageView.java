package app.endiq.turtlelauncher.ui.view;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;

import androidx.appcompat.widget.AppCompatImageView;

import app.endiq.turtlelauncher.utils.anim.AnimatedLogo;

/**
 * XML logo with the same static source and layout contract as an ImageView.
 * Animated logos only play while hovered, pressed/focused or clicked; a
 * standalone logo has no clickable parent to borrow those interactions from,
 * so it opts into receiving them itself.
 */
public class LogoImageView extends AppCompatImageView {

    public LogoImageView(Context context) {
        this(context, null, 0);
    }

    public LogoImageView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public LogoImageView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        TypedArray values = context.obtainStyledAttributes(attrs, new int[]{android.R.attr.src});
        int source = values.getResourceId(0, 0);
        values.recycle();
        if (source != 0) {
            if (AnimatedLogo.isAnimatedLogo(source)) {
                setClickable(true);
                setFocusable(true);
            }
            AnimatedLogo.bind(this, source);
        }
    }

    @Override
    public boolean performClick() {
        // Keyboard/gamepad/accessibility clicks may not produce touch events on
        // this view - make sure they still earn one play-through.
        AnimatedLogo.playOnce(this);
        return super.performClick();
    }
}
