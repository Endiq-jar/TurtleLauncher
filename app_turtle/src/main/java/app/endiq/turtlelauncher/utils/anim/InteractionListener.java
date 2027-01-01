package app.endiq.turtlelauncher.utils.anim;

import android.view.MotionEvent;

/** Receives raw hover/touch events of an interaction target (see {@link InteractionWiring}). */
public interface InteractionListener {
    void onHover(MotionEvent event);

    void onTouch(MotionEvent event);
}
