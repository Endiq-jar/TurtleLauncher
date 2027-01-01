package app.endiq.turtlelauncher.utils.anim;

import android.graphics.ImageDecoder;
import android.graphics.drawable.Animatable2;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.ImageView;

import androidx.core.content.ContextCompat;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.context.UiPreferences;

/**
 * Finite animated WebP logos (grass block, command block, classic blocks, app
 * title, turtle).
 *
 * The statics in {@code res/drawable} are the poster frame and the API 26/27
 * fallback. The animated copies in {@code res/raw} are decoded off the UI
 * thread but are <b>never auto-played</b>: a logo only moves while the user is
 * interacting with it (hover, press, focus; a plain tap gets one full
 * play-through). As soon as the interaction ends the static poster is restored.
 * Interaction is observed on the nearest clickable ancestor when there is one.
 */
public final class AnimatedLogo {

    private AnimatedLogo() {
    }

    private static final ExecutorService DECODE_EXECUTOR = Executors.newFixedThreadPool(2);

    private static int rawResourceFor(int resource) {
        if (resource == R.drawable.ic_minecraft) return R.raw.ic_minecraft;
        if (resource == R.drawable.ic_turtle_full) return R.raw.ic_turtle_full_animated;
        if (resource == R.drawable.ic_command_block) return R.raw.ic_command_block;
        if (resource == R.drawable.app_name_title) return R.raw.app_name_title;
        if (resource == R.drawable.ic_old_cobblestone) return R.raw.ic_old_cobblestone;
        if (resource == R.drawable.ic_old_grass_block) return R.raw.ic_old_grass_block;
        return 0;
    }

    /** True when {@code resource} has an animated counterpart that {@link #bind} can play. */
    public static boolean isAnimatedLogo(int resource) {
        return rawResourceFor(resource) != 0;
    }

    public static void bind(final ImageView view, final int resource) {
        AnimatedIcon.clear(view); // a view is either a WebP logo or a vector icon
        clear(view);
        // The turtle is the launcher's replaceable logo: when the user picked another one
        // it replaces the artwork, and its animated WebP is skipped, since that frame set
        // belongs to the built-in turtle and would bring it back.
        Drawable picked = null;
        if (resource == R.drawable.ic_turtle_full) {
            picked = customLogoOrNull(view);
        }
        final Drawable staticDrawable = picked != null ? picked
                : ContextCompat.getDrawable(view.getContext(), resource);
        view.setImageDrawable(staticDrawable);
        // Kinetic layer: every logo has its own slow transform style. It is independent
        // of WebP decoding, so logos still move on API 26/27 and while frames load.
        AnimatedIcon.bindLogoMotion(view, resource);
        if (picked != null) {
            return;
        }
        prepare(view, resource, staticDrawable, drawable -> {
            view.setImageDrawable(drawable);
            // AnimatedIconButton.setImageDrawable() drops its icon request, so make
            // sure a logo hosted by one keeps its kinetic layer after frame swaps.
            AnimatedIcon.bindLogoMotion(view, resource);
        });
    }

    /**
     * Same interaction-gated playback for a logo used as watermark art inside a
     * {@link LayerDrawable}. The static layer already in place stays as the poster.
     */
    public static void bindWatermark(ImageView view, final LayerDrawable layers, final int layerIndex, int resource) {
        AnimatedIcon.clear(view);
        clear(view);
        Drawable staticDrawable = layers.getDrawable(layerIndex);
        AnimatedIcon.bindLogoMotion(view, resource);
        prepare(view, resource, staticDrawable, drawable -> {
            if (drawable != null) {
                layers.setDrawable(layerIndex, drawable);
            }
        });
    }

    /**
     * One full play-through for clicks that produce no touch sequence on the view
     * (keyboard/gamepad Enter, accessibility click). No-op while already playing.
     */
    public static void playOnce(ImageView view) {
        // One transform sweep even when the animated frames cannot play (API < 28,
        // reduced motion, decode still in flight).
        AnimatedIcon.playOnce(view);
        Object tag = view.getTag(R.id.animated_logo_request);
        if (tag instanceof Request) {
            ((Request) tag).playOnceIfIdle();
        }
    }

    public static void clear(ImageView view) {
        Object tag = view.getTag(R.id.animated_logo_request);
        if (tag instanceof Request) {
            ((Request) tag).close();
        }
        view.setTag(R.id.animated_logo_request, null);
        // Drop the logo's kinetic request too. AnimatedIcon.clear() only closes its own
        // tag, so this cannot recurse back into AnimatedLogo.
        AnimatedIcon.clear(view);
    }

    /** The user's picked logo as a drawable, or null when the built-in turtle should be used. */
    static Drawable customLogoOrNull(ImageView view) {
        String path = UiPreferences.getCustomLogoPath(view.getContext());
        if (path == null || path.isEmpty()) {
            return null;
        }
        File file = new File(path);
        if (!file.exists()) {
            return null;
        }
        return Drawable.createFromPath(file.getAbsolutePath());
    }

    private interface ShowCallback {
        void show(Drawable drawable);
    }

    private static void prepare(final ImageView view, int resource, Drawable staticDrawable, final ShowCallback show) {
        // Android 13 / API 33's AnimatedImageDrawable can crash inside its framework end
        // callback dispatcher on some OEM builds (including ColorOS 13). Keep the bundled
        // static poster there; AnimatedIcon still supplies the lightweight transform motion.
        if (Build.VERSION.SDK_INT < 28 || Build.VERSION.SDK_INT == 33 || !TurtleTransitions.isEnabled()) {
            return;
        }
        final int raw = rawResourceFor(resource);
        if (raw == 0) {
            return;
        }
        // The request exists (and tracks hover/press/focus) before decoding finishes,
        // so an interaction that started during the decode still gets its animation.
        final Request request = new Request(view, staticDrawable, show);
        view.setTag(R.id.animated_logo_request, request);
        // Decoding is never on the scroll/UI thread. Small frames cap decoded memory.
        DECODE_EXECUTOR.execute(() -> {
            Drawable decoded;
            try {
                decoded = ImageDecoder.decodeDrawable(ImageDecoder.createSource(view.getResources(), raw));
            } catch (Throwable t) {
                decoded = null;
            }
            if (!(decoded instanceof AnimatedImageDrawable)) {
                return;
            }
            final AnimatedImageDrawable drawable = (AnimatedImageDrawable) decoded;
            view.post(() -> {
                if (view.getTag(R.id.animated_logo_request) != request) {
                    return;
                }
                request.install(drawable);
            });
        });
    }

    private static final class Request implements View.OnAttachStateChangeListener, InteractionListener {

        private final ImageView view;
        private final Drawable staticDrawable;
        private final ShowCallback show;

        private AnimatedImageDrawable animated;
        /** View whose hover/press/focus drives playback (row/card, or the logo itself). */
        private View target;
        private InteractionWiring wiring;
        private ViewTreeObserver focusObserver;

        private boolean hovered = false;
        private boolean pressed = false;
        private boolean focused = false;
        /** A tap/press ended: finish the current sweep once, then back to the poster. */
        private boolean finishing = false;
        private boolean showingAnimated = false;
        private boolean closed = false;

        /** Fed by {@link InteractionWiring}, the shared hover/touch listeners of the target row. */
        @Override
        public void onHover(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_HOVER_ENTER:
                case MotionEvent.ACTION_HOVER_MOVE:
                    // HOVER_MOVE also (re)arms hover after a pause/resume missed the ENTER.
                    if (!hovered) {
                        hovered = true;
                        update();
                    }
                    break;
                case MotionEvent.ACTION_HOVER_EXIT:
                    if (hovered) {
                        hovered = false;
                        update();
                    }
                    break;
                default:
                    break;
            }
        }

        @Override
        public void onTouch(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pressed = true;
                    update();
                    break;
                case MotionEvent.ACTION_UP:
                    pressed = false;
                    finishAfterTap();
                    break;
                case MotionEvent.ACTION_CANCEL:
                    pressed = false;
                    update();
                    break;
                default:
                    break;
            }
        }

        private final ViewTreeObserver.OnGlobalFocusChangeListener focusListener;

        Request(ImageView view, Drawable staticDrawable, ShowCallback show) {
            this.view = view;
            this.staticDrawable = staticDrawable;
            this.show = show;
            // Created here (not as a field initializer) so the lambda may safely
            // read the blank-final view field assigned above.
            this.focusListener = (oldFocus, newFocus) -> {
                boolean nowFocused = newFocus != null && (newFocus == this.view || InteractionWiring.isWithin(newFocus, target));
                if (nowFocused != focused) {
                    focused = nowFocused;
                    update();
                }
            };
            view.addOnAttachStateChangeListener(this);
            if (view.isAttachedToWindow()) {
                onViewAttachedToWindow(view);
            }
        }

        void install(AnimatedImageDrawable drawable) {
            if (closed || Build.VERSION.SDK_INT < 28) {
                return;
            }
            animated = drawable;
            if (staticDrawable != null) {
                drawable.setAlpha(staticDrawable.getAlpha());
            }
            drawable.registerAnimationCallback(new Animatable2.AnimationCallback() {
                @Override
                public void onAnimationEnd(Drawable d) {
                    if (finishing && !isInteracting()) {
                        stopNow();
                    }
                }
            });
            // Deliberately not started/shown yet: only an interaction (possibly one
            // already in progress while we decoded) may set it in motion.
            update();
        }

        void playOnceIfIdle() {
            if (Build.VERSION.SDK_INT < 28) {
                return;
            }
            AnimatedImageDrawable drawable = animated;
            if (drawable == null) {
                return;
            }
            if (finishing || drawable.isRunning() || !TurtleTransitions.isEnabled()) {
                return;
            }
            finishing = true;
            drawable.setRepeatCount(0); // exactly one sweep
            showAnimated();
            drawable.start();
        }

        private boolean isInteracting() {
            return hovered || pressed || focused;
        }

        private void update() {
            if (isInteracting()) {
                playLooping();
            } else if (!finishing) {
                stopNow();
            }
        }

        private void playLooping() {
            if (closed || Build.VERSION.SDK_INT < 28) {
                return;
            }
            AnimatedImageDrawable drawable = animated;
            if (drawable == null) {
                return;
            }
            if (!TurtleTransitions.isEnabled()) {
                stopNow();
                return;
            }
            finishing = false;
            drawable.setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);
            showAnimated();
            if (!drawable.isRunning()) {
                drawable.start();
            }
        }

        private void finishAfterTap() {
            if (hovered || focused) {
                update();
                return;
            }
            if (Build.VERSION.SDK_INT < 28) {
                return;
            }
            AnimatedImageDrawable drawable = animated;
            if (drawable == null) {
                return;
            }
            if (drawable.isRunning()) {
                // End at the next loop boundary; the end callback restores the poster.
                finishing = true;
                drawable.setRepeatCount(0);
            } else {
                playOnceIfIdle();
            }
        }

        private void stopNow() {
            finishing = false;
            if (Build.VERSION.SDK_INT >= 28 && animated != null) {
                animated.stop();
            }
            if (showingAnimated) {
                showingAnimated = false;
                show.show(staticDrawable);
            }
        }

        private void showAnimated() {
            if (!showingAnimated) {
                showingAnimated = true;
                show.show(animated);
            }
        }

        // -- interaction target wiring --------------------------------------

        private void installTargetListeners() {
            removeTargetListeners();
            View resolved = InteractionWiring.resolveTarget(view);
            target = resolved;
            wiring = InteractionWiring.of(resolved);
            wiring.attach(this);
            // Seed from the live state in case the pointer/focus is already here.
            hovered = resolved.isHovered();
            focused = resolved.isFocused() || view.isFocused();
            ViewTreeObserver observer = view.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.addOnGlobalFocusChangeListener(focusListener);
                focusObserver = observer;
            }
        }

        private void removeTargetListeners() {
            if (wiring != null) {
                wiring.detach(this);
            }
            wiring = null;
            target = null;
            if (focusObserver != null && focusObserver.isAlive()) {
                focusObserver.removeOnGlobalFocusChangeListener(focusListener);
            }
            focusObserver = null;
        }

        // -- attach / lifecycle ---------------------------------------------

        @Override
        public void onViewAttachedToWindow(View v) {
            installTargetListeners();
        }

        @Override
        public void onViewDetachedFromWindow(View v) {
            hovered = false;
            pressed = false;
            focused = false;
            stopNow();
            removeTargetListeners();
        }

        void close() {
            if (closed) {
                return;
            }
            closed = true;
            stopNow();
            removeTargetListeners();
            view.removeOnAttachStateChangeListener(this);
            if (Build.VERSION.SDK_INT >= 28 && animated != null) {
                animated.clearAnimationCallbacks();
            }
            animated = null;
        }
    }
}
