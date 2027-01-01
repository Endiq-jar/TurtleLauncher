package app.endiq.turtlelauncher.utils.anim;

import android.view.View;

import java.util.HashSet;
import java.util.Set;

import app.endiq.turtlelauncher.R;

/**
 * One shared pair of hover/touch listeners per interaction target, fanning out to
 * every animated logo/icon bound inside it (a row can carry several). Listeners
 * never consume events, and the last detach restores the target exactly.
 *
 * The target is the nearest clickable/focusable ancestor of the animated view (a
 * list row, a card, the version selector...), so the whole row counts as
 * "hovered or clicked", not just the pixels of the icon.
 */
public final class InteractionWiring {

    /** How far up the hierarchy to look for the clickable row/card owning a view. */
    public static final int MAX_PARENT_HOPS = 5;

    private final View target;
    private final Set<InteractionListener> listeners = new HashSet<>();

    private final View.OnHoverListener hoverListener = (v, event) -> {
        for (InteractionListener l : new HashSet<>(listeners)) {
            l.onHover(event);
        }
        return false;
    };

    private final View.OnTouchListener touchListener = (v, event) -> {
        for (InteractionListener l : new HashSet<>(listeners)) {
            l.onTouch(event);
        }
        return false;
    };

    private InteractionWiring(View target) {
        this.target = target;
    }

    public void attach(InteractionListener listener) {
        if (listeners.isEmpty()) {
            target.setOnHoverListener(hoverListener);
            target.setOnTouchListener(touchListener);
        }
        listeners.add(listener);
    }

    public void detach(InteractionListener listener) {
        listeners.remove(listener);
        if (listeners.isEmpty()) {
            target.setOnHoverListener(null);
            target.setOnTouchListener(null);
            target.setTag(R.id.animated_logo_target, null);
        }
    }

    public static InteractionWiring of(View target) {
        Object existing = target.getTag(R.id.animated_logo_target);
        if (existing instanceof InteractionWiring) {
            return (InteractionWiring) existing;
        }
        InteractionWiring wiring = new InteractionWiring(target);
        target.setTag(R.id.animated_logo_target, wiring);
        return wiring;
    }

    /** The view itself, or its nearest clickable/focusable ancestor within a few hops. */
    public static View resolveTarget(View view) {
        View current = view;
        for (int i = 0; i < MAX_PARENT_HOPS; i++) {
            if (current == null) {
                return view;
            }
            if (current.isClickable() || current.isFocusable()) {
                return current;
            }
            Object parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return view;
    }

    /** True when {@code child} is {@code ancestor} or nested inside it (bounded walk). */
    public static boolean isWithin(View child, View ancestor) {
        if (ancestor == null) {
            return false;
        }
        View current = child;
        for (int i = 0; i < MAX_PARENT_HOPS + 1; i++) {
            if (current == ancestor) {
                return true;
            }
            Object parent = current == null ? null : current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return false;
    }
}
