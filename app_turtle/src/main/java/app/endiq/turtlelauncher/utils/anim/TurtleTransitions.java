package app.endiq.turtlelauncher.utils.anim;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.AnimationUtils;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LayoutAnimationController;
import android.view.animation.OvershootInterpolator;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.context.UiPreferences;

/** How a screen arrives. The launcher uses a fixed slide-up transition. */
enum EnterTransition {
    SLIDE_UP("slide_up"),
    SLIDE_DOWN("slide_down"),
    SLIDE_LEFT("slide_left"),
    SLIDE_RIGHT("slide_right"),
    BOUNCE("bounce"),
    FADE_IN("fade_in"),
    ZOOM_IN("zoom_in"),
    ZOOM("zoom"),
    SHEET("sheet");

    final String key;

    EnterTransition(String key) {
        this.key = key;
    }

    static EnterTransition fromKey(String key) {
        for (EnterTransition t : values()) {
            if (t.key.equals(key)) {
                return t;
            }
        }
        return SLIDE_UP;
    }
}

/** How a screen leaves. The launcher uses a fixed slide-up transition. */
enum ExitTransition {
    SLIDE_UP("slide_up"),
    SLIDE_DOWN("slide_down"),
    SLIDE_LEFT("slide_left"),
    SLIDE_RIGHT("slide_right"),
    BOUNCE("bounce"),
    FADE_OUT("fade_out"),
    ZOOM_OUT("zoom_out"),
    ZOOM("zoom"),
    SHEET("sheet");

    final String key;

    ExitTransition(String key) {
        this.key = key;
    }

    static ExitTransition fromKey(String key) {
        for (ExitTransition t : values()) {
            if (t.key.equals(key)) {
                return t;
            }
        }
        return SLIDE_UP;
    }
}

/**
 * The launcher-wide motion gate and screen/list/view transition player.
 *
 * Faithful port of the source system (which played its tweens through the
 * vendored {@code com.endiq.anim} AnimPlayer library); the enter/exit motions
 * themselves are rebuilt here with plain view-property animators so they do
 * not pull that library in. A fragment transition can fire while the launcher
 * is stopped behind a live Minecraft session; ticking animators nobody is
 * looking at burns CPU at the worst possible moment, so an active game
 * session is treated exactly like the user's own "disable animations" toggle.
 */
public final class TurtleTransitions {

    private TurtleTransitions() {
    }

    private static final int MAX_ANIMATED_ROWS = 8;
    private static final long ENTER_DURATION_MS = 320L;
    private static final float ANIMATION_SCALE_OFF = 0f;

    private static volatile Context appContext;
    private static volatile Boolean systemAllowsAnimations;
    public static volatile boolean gameSessionActive = false;

    public static void init(Context context) {
        appContext = context.getApplicationContext();
    }

    public static void setGameSessionActive(boolean active) {
        gameSessionActive = active;
    }

    private static Context context() {
        return appContext;
    }

    /** The single gate for "should we animate right now". */
    public static boolean isEnabled() {
        if (gameSessionActive) {
            return false;
        }
        Context context = appContext;
        if (context != null && !UiPreferences.isAnimationsEnabled(context)) {
            return false;
        }
        return systemAllowsAnimations();
    }

    /** Cleared when the launcher resumes, so system changes are picked up. */
    public static void onResume() {
        systemAllowsAnimations = null;
    }

    private static boolean systemAllowsAnimations() {
        Boolean cached = systemAllowsAnimations;
        if (cached != null) {
            return cached;
        }
        boolean allowed = querySystemAllowsAnimations();
        systemAllowsAnimations = allowed;
        return allowed;
    }

    private static boolean querySystemAllowsAnimations() {
        Context context = appContext;
        if (context == null) {
            return true;
        }
        try {
            float scale = Settings.Global.getFloat(
                    context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f);
            return scale != ANIMATION_SCALE_OFF;
        } catch (RuntimeException e) {
            return true;
        }
    }

    // ============================== Screens ==============================

    public static EnterTransition enter() {
        return EnterTransition.SLIDE_UP;
    }

    public static ExitTransition exit() {
        return ExitTransition.SLIDE_UP;
    }

    public static void applyEnter(View view) {
        playEnter(view, enter(), 0L, null, null);
    }

    public static void applyExit(View view) {
        playExit(view, exit(), 0L, null, null);
    }

    // ============================== Views ==============================

    public interface AnimCallback {
        void run();
    }

    /**
     * Plays the configured enter/exit animation on a standalone view. Returns
     * false (and does nothing) when animations are off.
     */
    public static boolean animateView(View view, boolean appearing) {
        return animateView(view, appearing, null, null);
    }

    public static boolean animateView(View view, boolean appearing, AnimCallback onStart, AnimCallback onEnd) {
        if (!isEnabled()) {
            return false;
        }
        if (appearing) {
            playEnter(view, enter(), 0L, onStart, onEnd);
        } else {
            playExit(view, exit(), 0L, onStart, onEnd);
        }
        return true;
    }

    public static AnimatorSet sheetEnterAnimator(View view) {
        return buildEnter(view, EnterTransition.SHEET);
    }

    public static AnimatorSet sheetExitAnimator(View view) {
        return buildExit(view, ExitTransition.SHEET);
    }

    /** Animates a group of views, each one a beat after the last. */
    public static void stagger(List<View> views) {
        stagger(views, 45L);
    }

    public static void stagger(List<View> views, long stepMs) {
        if (!isEnabled() || views == null) {
            return;
        }
        int index = 0;
        for (View view : views) {
            if (view == null) {
                continue;
            }
            playEnter(view, enter(), index * stepMs, null, null);
            index++;
        }
    }

    /**
     * Staggered entry for every row currently on screen in a list. Never
     * animates during a scroll, and caps how many rows animate at once.
     */
    public static void animateList(RecyclerView recyclerView) {
        animateList(recyclerView, 28L);
    }

    public static void animateList(RecyclerView recyclerView, long stepMs) {
        if (!isEnabled()) {
            return;
        }
        if (!(recyclerView.getItemAnimator() instanceof TurtleItemAnimator)) {
            recyclerView.setItemAnimator(new TurtleItemAnimator());
        }
        if (recyclerView.getScrollState() != RecyclerView.SCROLL_STATE_IDLE) {
            return;
        }
        List<View> children = new ArrayList<>();
        for (int i = 0; i < recyclerView.getChildCount() && children.size() < MAX_ANIMATED_ROWS; i++) {
            View child = recyclerView.getChildAt(i);
            if (child != null && child.isAttachedToWindow()) {
                children.add(child);
            }
        }
        stagger(children, stepMs);
    }

    /** Layout animation used for the first population of a list. */
    public static LayoutAnimationController listLayoutAnimationController(Context context) {
        int animationRes;
        switch (enter()) {
            case SLIDE_LEFT:
                animationRes = R.anim.item_slide_left;
                break;
            case SLIDE_RIGHT:
                animationRes = R.anim.item_slide_right;
                break;
            case FADE_IN:
            case ZOOM_IN:
            case ZOOM:
                animationRes = R.anim.item_fade_in;
                break;
            case SLIDE_UP:
                animationRes = R.anim.item_rise_up;
                break;
            default:
                animationRes = R.anim.item_fall_down;
                break;
        }
        return listLayoutAnimationController(context, animationRes);
    }

    public static LayoutAnimationController listLayoutAnimationController(Context context, int animationRes) {
        LayoutAnimationController controller =
                new LayoutAnimationController(AnimationUtils.loadAnimation(context, animationRes));
        controller.setDelay(0.12f);
        controller.setOrder(LayoutAnimationController.ORDER_NORMAL);
        return controller;
    }

    /**
     * Installs the launcher-wide list motion on every RecyclerView below {@code root}.
     * Idempotent: a list already carrying the animator or already entered is skipped.
     */
    public static void installMotion(View root) {
        if (root == null) {
            return;
        }
        List<RecyclerView> recyclers = new ArrayList<>();
        collectRecyclerViews(root, recyclers);
        for (RecyclerView recyclerView : recyclers) {
            if (!isEnabled()) {
                if (recyclerView.getItemAnimator() instanceof TurtleItemAnimator) {
                    recyclerView.setItemAnimator(null);
                }
                continue;
            }
            if (!(recyclerView.getItemAnimator() instanceof TurtleItemAnimator)) {
                recyclerView.setItemAnimator(new TurtleItemAnimator());
            }
            Object entered = recyclerView.getTag(R.id.turtle_list_entered);
            if (!Boolean.TRUE.equals(entered)) {
                RecyclerView.Adapter<?> adapter = recyclerView.getAdapter();
                int count = adapter != null ? adapter.getItemCount() : 0;
                if (count > 0) {
                    recyclerView.setTag(R.id.turtle_list_entered, Boolean.TRUE);
                    recyclerView.post(() -> animateList(recyclerView));
                }
            }
        }
    }

    private static void collectRecyclerViews(View view, List<RecyclerView> out) {
        if (view instanceof RecyclerView) {
            out.add((RecyclerView) view);
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectRecyclerViews(group.getChildAt(i), out);
            }
        }
    }

    /**
     * Press feedback for plain views: squashes on touch and springs back on
     * release, so tapping a plain button feels like tapping something.
     */
    public static void attachPressFeedback(View view) {
        attachPressFeedback(view, 0.94f);
    }

    public static void attachPressFeedback(final View view, final float scale) {
        if (!isEnabled()) {
            return;
        }
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(scale).scaleY(scale)
                            .setDuration(110).setInterpolator(new DecelerateInterpolator()).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f)
                            .setDuration(180)
                            .setInterpolator(new OvershootInterpolator(2.0f)).start();
                    if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                        v.performClick();
                    }
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    /** Show/hide a view with the configured transition, including the visibility flip. */
    public static void setVisibilityAnimated(final View view, boolean visible) {
        final int target = visible ? View.VISIBLE : View.GONE;
        if (view.getVisibility() == target) {
            return;
        }
        if (!isEnabled()) {
            view.setVisibility(target);
            return;
        }
        view.setVisibility(View.VISIBLE);
        animateView(view, visible, null, () -> view.setVisibility(target));
    }

    // ============================== tween builders ==============================

    private static AnimatorSet buildEnter(View view, EnterTransition transition) {
        float w = Math.max(view.getWidth(), 1);
        float h = Math.max(view.getHeight(), 1);
        List<Animator> parts = new ArrayList<>();
        parts.add(ObjectAnimator.ofFloat(view, View.ALPHA, 0f, 1f));
        switch (transition) {
            case SLIDE_UP:
                parts.add(ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, h * 0.12f, 0f));
                break;
            case SLIDE_DOWN:
                parts.add(ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, -h * 0.12f, 0f));
                break;
            case SLIDE_LEFT:
                parts.add(ObjectAnimator.ofFloat(view, View.TRANSLATION_X, -w * 0.12f, 0f));
                break;
            case SLIDE_RIGHT:
                parts.add(ObjectAnimator.ofFloat(view, View.TRANSLATION_X, w * 0.12f, 0f));
                break;
            case BOUNCE:
                parts.add(ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, h * 0.2f, 0f));
                parts.add(ObjectAnimator.ofFloat(view, View.SCALE_X, 0.92f, 1f));
                parts.add(ObjectAnimator.ofFloat(view, View.SCALE_Y, 0.92f, 1f));
                break;
            case FADE_IN:
                parts.add(ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, h * 0.04f, 0f));
                break;
            case ZOOM_IN:
                parts.add(ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, h * 0.08f, 0f));
                parts.add(ObjectAnimator.ofFloat(view, View.SCALE_X, 0.86f, 1f));
                parts.add(ObjectAnimator.ofFloat(view, View.SCALE_Y, 0.86f, 1f));
                break;
            case ZOOM:
                parts.add(ObjectAnimator.ofFloat(view, View.SCALE_X, 0.8f, 1f));
                parts.add(ObjectAnimator.ofFloat(view, View.SCALE_Y, 0.8f, 1f));
                break;
            case SHEET:
                parts.add(ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, h, 0f));
                break;
            default:
                break;
        }
        AnimatorSet set = new AnimatorSet();
        set.playTogether(parts);
        set.setDuration(ENTER_DURATION_MS);
        set.setInterpolator(transition == EnterTransition.BOUNCE
                ? new OvershootInterpolator(1.4f) : new DecelerateInterpolator(1.6f));
        return set;
    }

    private static AnimatorSet buildExit(View view, ExitTransition transition) {
        float w = Math.max(view.getWidth(), 1);
        float h = Math.max(view.getHeight(), 1);
        List<Animator> parts = new ArrayList<>();
        parts.add(ObjectAnimator.ofFloat(view, View.ALPHA, 1f, 0f));
        switch (transition) {
            case SLIDE_UP:
                parts.add(ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, 0f, h * 0.12f));
                break;
            case SLIDE_DOWN:
                parts.add(ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, 0f, -h * 0.12f));
                break;
            case SLIDE_LEFT:
                parts.add(ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0f, -w * 0.12f));
                break;
            case SLIDE_RIGHT:
                parts.add(ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0f, w * 0.12f));
                break;
            case BOUNCE:
                parts.add(ObjectAnimator.ofFloat(view, View.SCALE_X, 1f, 0.92f));
                parts.add(ObjectAnimator.ofFloat(view, View.SCALE_Y, 1f, 0.92f));
                break;
            case FADE_OUT:
                break;
            case ZOOM_OUT:
            case ZOOM:
                parts.add(ObjectAnimator.ofFloat(view, View.SCALE_X, 1f, 0.86f));
                parts.add(ObjectAnimator.ofFloat(view, View.SCALE_Y, 1f, 0.86f));
                break;
            case SHEET:
                parts.add(ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, 0f, h));
                break;
            default:
                break;
        }
        AnimatorSet set = new AnimatorSet();
        set.playTogether(parts);
        set.setDuration(240L);
        set.setInterpolator(new AccelerateInterpolator(1.4f));
        return set;
    }

    private static void playEnter(View view, EnterTransition transition, long delay, AnimCallback onStart, AnimCallback onEnd) {
        AnimatorSet set = buildEnter(view, transition);
        set.setStartDelay(delay);
        if (onStart != null || onEnd != null) {
            set.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationStart(Animator animation) {
                    if (onStart != null) {
                        onStart.run();
                    }
                }

                @Override
                public void onAnimationEnd(Animator animation) {
                    resetViewProps(view);
                    if (onEnd != null) {
                        onEnd.run();
                    }
                }
            });
        } else {
            set.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    resetViewProps(view);
                }
            });
        }
        set.start();
    }

    private static void playExit(View view, ExitTransition transition, long delay, AnimCallback onStart, AnimCallback onEnd) {
        AnimatorSet set = buildExit(view, transition);
        set.setStartDelay(delay);
        set.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationStart(Animator animation) {
                if (onStart != null) {
                    onStart.run();
                }
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                resetViewProps(view);
                if (onEnd != null) {
                    onEnd.run();
                }
            }
        });
        set.start();
    }

    private static void resetViewProps(View view) {
        view.setAlpha(1f);
        view.setTranslationX(0f);
        view.setTranslationY(0f);
        view.setScaleX(1f);
        view.setScaleY(1f);
    }
}
