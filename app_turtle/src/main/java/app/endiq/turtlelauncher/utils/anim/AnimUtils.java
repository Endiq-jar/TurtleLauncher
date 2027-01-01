package app.endiq.turtlelauncher.utils.anim;

import android.view.View;

/**
 * Visibility fade helpers used across the launcher UI. Faithful port of the
 * source AnimUtils (its Task/ViewAnimUtils plumbing replaced with direct
 * view-property animation and TurtleTransitions).
 */
public final class AnimUtils {

    private AnimUtils() {
    }

    public interface AnimationListener {
        void onStart();

        void onEnd();
    }

    public static void setVisibilityAnim(View view, boolean shouldShow) {
        setVisibilityAnim(view, shouldShow, 300, null);
    }

    public static void setVisibilityAnim(View view, boolean shouldShow, AnimationListener listener) {
        setVisibilityAnim(view, shouldShow, 300, listener);
    }

    public static void setVisibilityAnim(View view, boolean shouldShow, int duration) {
        setVisibilityAnim(view, shouldShow, duration, null);
    }

    public static void setVisibilityAnim(View view, boolean shouldShow, int duration, AnimationListener listener) {
        setVisibilityAnim(view, 0, shouldShow, duration, listener);
    }

    public static void playVisibilityAnim(final View view, final boolean visible) {
        final int targetVisibility = visible ? View.VISIBLE : View.GONE;
        if (view.getVisibility() == targetVisibility) {
            return;
        }
        if (!TurtleTransitions.isEnabled()) {
            view.setVisibility(targetVisibility);
            return;
        }
        view.setVisibility(View.VISIBLE);
        TurtleTransitions.animateView(view, visible, null, () -> view.setVisibility(targetVisibility));
    }

    /**
     * Convenience helper for hide animations.
     *
     * @param view        the view to animate
     * @param startDelay  delay before the animation starts
     * @param shouldShow  true: show, false: hide
     * @param duration    how long the animation runs
     * @param listener    animation listener for the start/end callbacks
     */
    public static void setVisibilityAnim(final View view, int startDelay, final boolean shouldShow,
                                         int duration, final AnimationListener listener) {
        if (listener != null) {
            listener.onStart();
        }

        if (shouldShow && view.getVisibility() != View.VISIBLE) {
            fadeAnim(view, startDelay, 0f, 1f, duration, () -> {
                view.setVisibility(View.VISIBLE);
                if (listener != null) {
                    listener.onEnd();
                }
            });
        } else if (!shouldShow && view.getVisibility() != View.GONE) {
            fadeAnim(view, startDelay, view.getAlpha(), 0f, duration, () -> {
                view.setVisibility(View.GONE);
                if (listener != null) {
                    listener.onEnd();
                }
            });
        }
    }

    /**
     * Convenience helper for fade in/out animations.
     *
     * @param view        the view to animate
     * @param startDelay  delay before the animation starts
     * @param begin       starting alpha
     * @param end         ending alpha
     * @param duration    how long the animation runs
     * @param endAction   task executed when the animation ends
     */
    public static void fadeAnim(final View view, long startDelay, float begin, float end,
                                int duration, final Runnable endAction) {
        if ((view.getVisibility() != View.VISIBLE && end == 0f)
                || (view.getVisibility() == View.VISIBLE && end == 1f && view.getAlpha() == 1f)) {
            if (endAction != null) {
                endAction.run();
            }
            return;
        }
        view.setVisibility(View.VISIBLE);
        view.setAlpha(begin);
        view.animate()
                .alpha(end)
                .setStartDelay(startDelay)
                .setDuration(duration)
                .withEndAction(endAction);
    }
}
