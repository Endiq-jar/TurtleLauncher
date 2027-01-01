package app.endiq.turtlelauncher.ui.view;

import android.content.Context;
import android.util.AttributeSet;

import androidx.appcompat.widget.AppCompatImageView;

import app.endiq.turtlelauncher.utils.anim.AnimatedIcon;

/**
 * Drop-in ImageView for launcher icons: same attributes/layout contract, but the
 * icon animates on hover / press / focus / click (see {@link AnimatedIcon}, and
 * {@code AnimatedLogo} for the WebP logos this also routes to). Re-binding
 * follows {@link #setImageResource}, which is how most adapters swap icons.
 */
public class AnimatedIconView extends AppCompatImageView {

    public AnimatedIconView(Context context) {
        this(context, null, 0);
    }

    public AnimatedIconView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AnimatedIconView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        int source = AnimatedIcon.readSource(context, attrs);
        if (source != 0) {
            AnimatedIcon.bindAny(this, source);
        }
    }

    @Override
    public void setImageResource(int resId) {
        super.setImageResource(resId);
        if (resId != 0) {
            AnimatedIcon.bindAny(this, resId);
        } else {
            AnimatedIcon.clear(this);
        }
    }

    @Override
    public boolean performClick() {
        AnimatedIcon.playOnceAny(this);
        return super.performClick();
    }
}
