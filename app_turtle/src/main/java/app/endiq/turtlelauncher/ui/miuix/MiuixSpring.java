package app.endiq.turtlelauncher.ui.miuix;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.view.View;


/**
 * Exact port of {@code top.yukonga.miuix.kmp.anim.MiuixEasing} and
 * {@code ...utils.SpringUtils} (https://github.com/compose-miuix-ui/miuix).
 */
public final class MiuixSpring {

    public static final float DEFAULT_DAMPING = 0.85f;
    public static final float DEFAULT_RESPONSE = 0.3f;

    private MiuixSpring() {
    }

    /**
     * Converts Folme {@code (damping, response)} parameters into physical spring stiffness:
     * {@code stiffness = (2 * PI / response)^2}.
     */
    public static float stiffnessFromResponse(float response) {
        float r = Math.max(response, 0.05f);
        double omega = 2.0 * Math.PI / r;
        return (float) (omega * omega);
    }

    /**
     * Evaluates an analytical damped harmonic oscillator step response at time {@code seconds}.
     */
    public static float evaluateSpring(float seconds) {
        return evaluateSpring(seconds, DEFAULT_DAMPING, stiffnessFromResponse(DEFAULT_RESPONSE));
    }

    public static float evaluateSpring(float seconds, float dampingRatio, float stiffness) {
        if (seconds <= 0f) {
            return 0f;
        }
        float zeta = Math.max(dampingRatio, 0.05f);
        float omega0 = (float) Math.sqrt(Math.max(stiffness, 1f));
        if (zeta < 0.999f) {
            float omegaD = omega0 * (float) Math.sqrt(1f - zeta * zeta);
            double envelope = Math.exp(-zeta * omega0 * seconds);
            double harmonic = Math.cos(omegaD * seconds) + (zeta * omega0 / omegaD) * Math.sin(omegaD * seconds);
            return (float) (1f - envelope * harmonic);
        } else {
            double envelope = Math.exp(-omega0 * seconds);
            return (float) (1f - (1f + omega0 * seconds) * envelope);
        }
    }

    /**
     * Creates an Android {@link TimeInterpolator} using Folme spring parameters
     * {@code (damping, response)}.
     */
    public static TimeInterpolator folmeInterpolator(float damping, float response, long durationMs) {
        float stiffness = stiffnessFromResponse(response);
        float totalSeconds = Math.max(durationMs / 1000f, 0.1f);
        return fraction -> {
            if (fraction <= 0f) {
                return 0f;
            } else if (fraction >= 1f) {
                return 1f;
            } else {
                return evaluateSpring(fraction * totalSeconds, damping, stiffness);
            }
        };
    }

    public static TimeInterpolator folmeInterpolator(float damping, float response) {
        long durationMs = Math.max(180L, Math.min(650L, (long) (response * 1100f)));
        return folmeInterpolator(damping, response, durationMs);
    }

    /**
     * Creates an Android {@link TimeInterpolator} from raw {@code (dampingRatio, stiffness)}
     * parameters (matching Compose {@code spring(dampingRatio, stiffness)} in Miuix components).
     */
    public static TimeInterpolator springInterpolator(float dampingRatio, float stiffness, long durationMs) {
        float totalSeconds = Math.max(durationMs / 1000f, 0.1f);
        return fraction -> {
            if (fraction <= 0f) {
                return 0f;
            } else if (fraction >= 1f) {
                return 1f;
            } else {
                return evaluateSpring(fraction * totalSeconds, dampingRatio, stiffness);
            }
        };
    }

    /** Exact port of {@code DecelerateEasing(degree)} from MiuixEasing. */
    public static TimeInterpolator decelerateEasing(float degree) {
        float exponent = 2f * degree;
        return fraction -> {
            float f = Math.max(0f, Math.min(1f, fraction));
            return (float) (1f - Math.pow(1f - f, exponent));
        };
    }

    public static TimeInterpolator decelerateEasing() {
        return decelerateEasing(1.5f);
    }

    /** Exact port of {@code AccelerateEasing(degree)} from MiuixEasing. */
    public static TimeInterpolator accelerateEasing(float degree) {
        float exponent = 2f * degree;
        return fraction -> {
            float f = Math.max(0f, Math.min(1f, fraction));
            return (float) Math.pow(f, exponent);
        };
    }

    public static TimeInterpolator accelerateEasing() {
        return accelerateEasing(1.5f);
    }

    /** Exact port of {@code SinOutEasing} from MiuixEasing. */
    public static TimeInterpolator sinOutEasing() {
        return fraction -> {
            float f = Math.max(0f, Math.min(1f, fraction));
            return (float) Math.sin(f * Math.PI / 2f);
        };
    }

    public interface FloatUpdateListener {
        void onUpdate(float value);
    }

    /** Animates a float property with a Folme spring curve. */
    public static ValueAnimator animateFloat(float from, float to, float dampingRatio, float stiffness,
                                             long durationMs, FloatUpdateListener onUpdate) {
        ValueAnimator animator = ValueAnimator.ofFloat(from, to);
        animator.setDuration(durationMs);
        animator.setInterpolator(springInterpolator(dampingRatio, stiffness, durationMs));
        animator.addUpdateListener(animation -> onUpdate.onUpdate((Float) animation.getAnimatedValue()));
        animator.start();
        return animator;
    }

    /** Animates a {@link View}'s scale with Miuix {@code SinkFeedback} spring physics. */
    public static void animateScale(View view, float targetScale) {
        animateScale(view, targetScale, DEFAULT_DAMPING, DEFAULT_RESPONSE);
    }

    public static void animateScale(View view, float targetScale, float damping, float response) {
        long durationMs = Math.max(180L, Math.min(420L, (long) (response * 1000f)));
        view.animate()
                .scaleX(targetScale)
                .scaleY(targetScale)
                .setDuration(durationMs)
                .setInterpolator(folmeInterpolator(damping, response, durationMs))
                .start();
    }
}
