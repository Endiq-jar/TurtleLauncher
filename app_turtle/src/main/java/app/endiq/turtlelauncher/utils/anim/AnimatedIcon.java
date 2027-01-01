package app.endiq.turtlelauncher.utils.anim;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.util.Property;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;


import java.util.ArrayList;
import java.util.List;

import app.endiq.turtlelauncher.R;

/**
 * Interaction animations for every vector icon in the launcher and a kinetic
 * companion for the animated WebP logos in {@link AnimatedLogo}.
 *
 * Nothing moves on its own: hover loops, press loops while held, click/tap
 * plays exactly one full play-through, focus loops while focused. Each icon
 * gets a distinct motion (semantic styles first, then a stable per-resource
 * seed pool). Styles animate view properties only (scale / rotation /
 * translation / alpha), which is GPU-composited and allocation-light.
 */
public final class AnimatedIcon {

    private AnimatedIcon() {
    }

    public enum Style {
        // General icon vocabulary.
        PULSE, POP, HEARTBEAT, BOUNCE_Y, DROP, LIFT, LAUNCH, SLIDE_X,
        SPIN, GEAR, SHAKE, WOBBLE, WIGGLE, SWING, BLINK, SCAN, TADA, FLIP_X, FLIP_Y,
        // Extra kinetic vocabulary - each one is a visibly different keyframe set.
        ORBIT, JELLO, RUBBER, TWIST, ZOOM_FLIP, DROP_BOUNCE, SPIN_POP,
        SWING_Y, PENDULUM, SKATE, DRIFT, ELASTIC, RIPPLE, HOVER, FLOAT,
        NUDGE, CROSS, TILT,
        // Logo-only family. Never returned by styleFor; assigned by logoStyleFor.
        LOGO_GLIDE, LOGO_BOUNCE, LOGO_TWIST, LOGO_SHIMMER, LOGO_RATTLE,
        LOGO_SWAY, LOGO_PULSE
    }

    /** Every non-logo style, used as the stable fallback pool. */
    private static final Style[] KINETIC = {
            Style.PULSE, Style.BOUNCE_Y, Style.WOBBLE, Style.POP,
            Style.SWING, Style.FLIP_X, Style.LIFT, Style.TADA,
            Style.ORBIT, Style.JELLO, Style.RUBBER, Style.TWIST,
            Style.ZOOM_FLIP, Style.DROP_BOUNCE, Style.SPIN_POP,
            Style.SWING_Y, Style.PENDULUM, Style.SKATE, Style.DRIFT,
            Style.ELASTIC, Style.RIPPLE, Style.HOVER, Style.FLOAT,
            Style.NUDGE, Style.CROSS, Style.TILT, Style.SLIDE_X,
            Style.GEAR, Style.SCAN, Style.LAUNCH,
    };

    /** Style for an icon resource, by resource entry name (stable across runs). */
    public static Style styleFor(String entryName) {
        String n = entryName.toLowerCase();
        // File-type family (ic_filetype_*): each type moves its own way.
        if (n.contains("filetype_folder")) return Style.BOUNCE_Y;
        if (n.contains("filetype_jar")) return Style.DROP;
        if (n.contains("filetype_zip")) return Style.POP;
        if (n.contains("filetype_json")) return Style.SCAN;
        if (n.contains("filetype_code")) return Style.FLIP_X;
        if (n.contains("filetype_text")) return Style.SWING;
        if (n.contains("filetype_image")) return Style.BLINK;
        if (n.contains("filetype_audio")) return Style.WOBBLE;
        if (n.contains("filetype_video")) return Style.PULSE;
        if (n.contains("filetype_data")) return Style.FLIP_Y;
        if (n.contains("filetype_config")) return Style.GEAR;
        if (n.contains("filetype_apk")) return Style.TADA;
        if (n.contains("filetype_pdf")) return Style.SLIDE_X;
        if (n.contains("filetype_font")) return Style.WIGGLE;
        if (n.contains("filetype_3d")) return Style.SPIN;
        if (n.contains("filetype_file")) return Style.LIFT;

        // Navigation / lifecycle.
        if (n.contains("refresh") || n.contains("reset") || n.contains("spinner")) return Style.SPIN;
        if (n.contains("loading")) return Style.ORBIT;
        if (n.contains("favorite") || n.contains("heart")) return Style.HEARTBEAT;
        // Specific channel downloads before the generic rule so Alpha/Beta/Release
        // do not all collapse into the same DROP.
        if (n.contains("download_alpha")) return Style.DROP_BOUNCE;
        if (n.contains("download_beta")) return Style.PENDULUM;
        if (n.contains("download_release")) return Style.LAUNCH;
        if (n.contains("download") || n.contains("extract") || n.contains("chevron_down")) return Style.DROP;
        if (n.contains("chevron") || n.contains("arrow") || n.contains("launch_link")) return Style.SLIDE_X;
        if (n.contains("eye") || n.contains("screenshot")) return Style.BLINK;
        if (n.contains("search")) return Style.SCAN;
        if (n.contains("delete") || n.contains("disabled") || n.contains("crash")) return Style.SHAKE;
        if (n.contains("close") || n.contains("cancel")) return Style.WIGGLE;
        if (n.contains("warning") || n.contains("help") || n.contains("about") || n.contains("alert")) return Style.SWING;
        if (n.contains("music") || n.contains("speaker") || n.contains("emotes")) return Style.WOBBLE;
        if (n.contains("play")) return Style.PULSE;
        if (n.contains("add")) return Style.POP;
        if (n.contains("share") || n.contains("logout")) return Style.LAUNCH;
        if (n.contains("check") || n.contains("tasks")) return Style.POP;
        if (n.contains("copy") || n.contains("paste") || n.contains("file") || n.contains("folder")
                || n.contains("document") || n.contains("zip")) return Style.LIFT;
        if (n.contains("chat") || n.contains("_ai") || n.contains("ai_")) return Style.TADA;
        if (n.contains("edit") || n.contains("hair") || n.contains("skin") || n.contains("cape")
                || n.contains("move") || n.contains("handle")) return Style.WIGGLE;
        if (n.contains("globe") || n.contains("friends") || n.contains("network") || n.contains("accounts")) return Style.FLIP_Y;
        if (n.contains("setting") || n.contains("optimization") || n.contains("git")) return Style.GEAR;

        // Icon-specific vocabulary.
        if (n.contains("home")) return Style.LIFT;
        if (n.contains("bolt")) return Style.NUDGE;
        if (n.contains("pin")) return Style.DROP_BOUNCE;
        if (n.contains("more")) return Style.BOUNCE_Y;
        if (n.contains("gamepad")) return Style.TILT;
        if (n.contains("puzzle") || n.contains("modpack")) return Style.TWIST;
        if (n.contains("anvil")) return Style.DROP_BOUNCE;
        if (n.contains("keyboard")) return Style.NUDGE;
        if (n.contains("cursor") || n.contains("drag") || n.contains("view_handle")) return Style.SKATE;
        if (n.contains("storage")) return Style.RIPPLE;
        if (n.contains("profile")) return Style.LIFT;
        if (n.contains("resource_pack") || n.contains("shader")) return Style.ORBIT;
        if (n.contains("saves")) return Style.LIFT;
        if (n.contains("java") || n.contains("openjdk") || n.contains("neoforge")
                || n.contains("optifine") || n.contains("curseforge") || n.contains("discord")
                || n.contains("github")) return Style.TADA;
        if (n.contains("menu_emotes")) return Style.WOBBLE;
        if (n.contains("menu_mouse_keyboard") || n.contains("menu_custom_controls")) return Style.TILT;
        if (n.contains("menu_close_clear_cancel")) return Style.WIGGLE;
        if (n.contains("menu_delete_forever")) return Style.SHAKE;
        if (n.contains("menu_accounts")) return Style.FLIP_Y;
        if (n.contains("menu_home") || n.contains("menu_settings")) return Style.GEAR;
        int hash = (n.hashCode() >>> 1) % KINETIC.length;
        return KINETIC[hash < 0 ? -hash : hash];
    }

    /** Slow, logo-specific transform family. One distinct style per shipped logo. */
    public static Style logoStyleFor(int resource) {
        if (resource == R.drawable.ic_turtle_full) return Style.LOGO_GLIDE;
        if (resource == R.drawable.ic_minecraft) return Style.LOGO_BOUNCE;
        if (resource == R.drawable.ic_command_block) return Style.LOGO_TWIST;
        if (resource == R.drawable.app_name_title) return Style.LOGO_SHIMMER;
        if (resource == R.drawable.ic_old_cobblestone) return Style.LOGO_RATTLE;
        if (resource == R.drawable.ic_old_grass_block) return Style.LOGO_SWAY;
        return Style.LOGO_PULSE;
    }

    /** Reads {@code android:src} / {@code app:srcCompat} from XML attrs (0 when absent). */
    public static int readSource(Context context, AttributeSet attrs) {
        if (attrs == null) {
            return 0;
        }
        android.content.res.TypedArray values = context.obtainStyledAttributes(
                attrs, new int[]{android.R.attr.src, androidx.appcompat.R.attr.srcCompat});
        int compat = values.getResourceId(1, 0);
        int source = compat != 0 ? compat : values.getResourceId(0, 0);
        values.recycle();
        return source;
    }

    /** Routes WebP logos to {@link AnimatedLogo} and everything else to the icon styles. */
    public static void bindAny(ImageView view, int resource) {
        if (resource == 0) {
            return;
        }
        if (AnimatedLogo.isAnimatedLogo(resource)) {
            clear(view);
            AnimatedLogo.bind(view, resource);
        } else {
            bind(view, resource);
        }
    }

    public static void playOnceAny(ImageView view) {
        playOnce(view);
        AnimatedLogo.playOnce(view);
    }

    public static void bind(ImageView view, int resource) {
        AnimatedLogo.clear(view); // a view is either a vector icon or a WebP logo
        clear(view);
        if (resource == 0 || !TurtleTransitions.isEnabled()) {
            return;
        }
        String name;
        try {
            name = view.getResources().getResourceEntryName(resource);
        } catch (Exception e) {
            name = "icon_" + resource;
        }
        install(view, styleFor(name), name.hashCode());
    }

    /**
     * Binds a style to any {@link ImageView} whose resource name is not available at runtime
     * (images set programmatically by an adapter, avatars, thumbnails).
     */
    public static void bindNamed(ImageView view, String key) {
        bindNamed(view, key, styleFor(key));
    }

    public static void bindNamed(ImageView view, String key, Style style) {
        AnimatedLogo.clear(view);
        clear(view);
        if (!TurtleTransitions.isEnabled()) {
            return;
        }
        install(view, style, key.hashCode());
    }

    /** Binds an explicit style + seed. Used for programmatic / recycled image views. */
    public static void bindStyled(ImageView view, Style style) {
        bindStyled(view, style, style.ordinal());
    }

    public static void bindStyled(ImageView view, Style style, int seed) {
        AnimatedLogo.clear(view);
        clear(view);
        if (!TurtleTransitions.isEnabled()) {
            return;
        }
        install(view, style, seed);
    }

    /**
     * Adds the kinetic layer to a WebP logo without touching its {@link AnimatedLogo} request.
     * Also the fallback that keeps logos moving on API 26/27, where
     * {@code AnimatedImageDrawable} does not exist.
     */
    public static void bindLogoMotion(ImageView view, int resource) {
        clear(view);
        if (resource == 0 || !TurtleTransitions.isEnabled()) {
            return;
        }
        install(view, logoStyleFor(resource), resource * 31 + 17);
    }

    private static void install(ImageView view, Style style, int seed) {
        // A stable camera distance keeps rotationX/rotationY from clipping through the
        // view's own bounds on tall icons.
        view.setCameraDistance(12000f * view.getResources().getDisplayMetrics().density);
        view.setTag(R.id.animated_icon_request, new Request(view, style, seed));
    }

    /** One play-through for clicks without a touch sequence. No-op if playing. */
    public static void playOnce(ImageView view) {
        Object tag = view.getTag(R.id.animated_icon_request);
        if (tag instanceof Request) {
            ((Request) tag).playOnceIfIdle();
        }
    }

    public static void clear(ImageView view) {
        Object tag = view.getTag(R.id.animated_icon_request);
        if (tag instanceof Request) {
            ((Request) tag).close();
        }
        view.setTag(R.id.animated_icon_request, null);
    }

    // -- cycle factory -------------------------------------------------------

    private static ObjectAnimator anim(View view, Property<View, Float> property, float... values) {
        return ObjectAnimator.ofFloat(view, property, values);
    }

    /**
     * Builds one distinct keyframe cycle. {@code seed} is derived from the resource
     * name: it flips the travel direction for every other icon and varies amplitude
     * (0.86x .. 1.14x) and duration, so even the same {@link Style} never looks
     * repeated across neighbouring icons.
     */
    private static AnimatorSet cycle(View view, Style style, int seed) {
        float d = 2f * view.getResources().getDisplayMetrics().density; // 2dp travel unit
        // >>> keeps Int.MIN_VALUE non-negative; abs() would leave it negative.
        int key = seed >>> 1;
        float amp = 0.86f + (key % 29) / 100f;
        float dir = ((key / 29) % 2 == 0) ? 1f : -1f;

        List<Animator> parts = new ArrayList<>();
        switch (style) {
            case PULSE:
                parts.add(anim(view, View.SCALE_X, 1f, s(1.18f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.18f, amp), 1f));
                break;
            case POP:
                parts.add(anim(view, View.SCALE_X, 1f, s(1.3f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.3f, amp), 1f));
                break;
            case HEARTBEAT:
                parts.add(anim(view, View.SCALE_X, 1f, s(1.28f, amp), 1f, s(1.18f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.28f, amp), 1f, s(1.18f, amp), 1f));
                break;
            case BOUNCE_Y:
                parts.add(anim(view, View.TRANSLATION_Y, 0f, t(-1.6f * d, amp, dir), 0f, t(-0.7f * d, amp, dir), 0f));
                break;
            case DROP:
                parts.add(anim(view, View.TRANSLATION_Y, 0f, t(1.6f * d, amp, dir), 0f, t(0.6f * d, amp, dir), 0f));
                break;
            case LIFT:
                parts.add(anim(view, View.TRANSLATION_Y, 0f, t(-1.5f * d, amp, dir), 0f));
                parts.add(anim(view, View.SCALE_X, 1f, s(1.06f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.06f, amp), 1f));
                break;
            case LAUNCH:
                parts.add(anim(view, View.TRANSLATION_X, 0f, t(d, amp, dir), 0f));
                parts.add(anim(view, View.TRANSLATION_Y, 0f, t(-d, amp, dir), 0f));
                break;
            case SLIDE_X:
                parts.add(anim(view, View.TRANSLATION_X, 0f, t(1.6f * d, amp, dir), 0f));
                break;
            case SPIN:
                parts.add(anim(view, View.ROTATION, 0f, 360f * dir));
                break;
            case GEAR:
                parts.add(anim(view, View.ROTATION, 0f, r(35f, amp, dir), 0f));
                break;
            case SHAKE:
                parts.add(anim(view, View.TRANSLATION_X,
                        0f, t(-d, amp, dir), t(d, amp, dir), t(-0.6f * d, amp, dir), t(0.6f * d, amp, dir), 0f));
                break;
            case WOBBLE:
                parts.add(anim(view, View.ROTATION, 0f, r(-8f, amp, dir), r(6f, amp, dir), r(-4f, amp, dir), 0f));
                parts.add(anim(view, View.TRANSLATION_X, 0f, t(-0.5f * d, amp, dir), t(0.5f * d, amp, dir), 0f));
                break;
            case WIGGLE:
                parts.add(anim(view, View.ROTATION, 0f, r(-12f, amp, dir), r(12f, amp, dir), 0f));
                break;
            case SWING:
                parts.add(anim(view, View.ROTATION, 0f, r(14f, amp, dir), r(-10f, amp, dir), r(5f, amp, dir), 0f));
                break;
            case BLINK:
                parts.add(anim(view, View.SCALE_Y, 1f, s(0.12f, amp), 1f));
                break;
            case SCAN:
                parts.add(anim(view, View.SCALE_X, 1f, s(1.16f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.16f, amp), 1f));
                parts.add(anim(view, View.ROTATION, 0f, r(-10f, amp, dir), 0f));
                break;
            case TADA:
                parts.add(anim(view, View.SCALE_X, 1f, s(0.9f, amp), s(1.12f, amp), s(1.16f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(0.9f, amp), s(1.12f, amp), s(1.16f, amp), 1f));
                parts.add(anim(view, View.ROTATION, 0f, r(-3f, amp, dir), r(3f, amp, dir), r(-3f, amp, dir), 0f));
                break;
            case FLIP_X:
                parts.add(anim(view, View.ROTATION_X, 0f, 360f * dir));
                break;
            case FLIP_Y:
                parts.add(anim(view, View.ROTATION_Y, 0f, 360f * dir));
                break;
            case ORBIT:
                parts.add(anim(view, View.ROTATION, 0f, 360f * dir));
                parts.add(anim(view, View.SCALE_X, 1f, s(0.92f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(0.92f, amp), 1f));
                break;
            case JELLO:
                parts.add(anim(view, View.SCALE_X, 1f, s(1.22f, amp), s(0.94f, amp), s(1.08f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(0.82f, amp), s(1.1f, amp), s(0.96f, amp), 1f));
                break;
            case RUBBER:
                parts.add(anim(view, View.SCALE_X, 1f, s(1.28f, amp), s(0.92f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(0.78f, amp), s(1.06f, amp), 1f));
                break;
            case TWIST:
                parts.add(anim(view, View.ROTATION, 0f, r(-18f, amp, dir), r(18f, amp, dir), 0f));
                parts.add(anim(view, View.ROTATION_Y, 0f, r(22f, amp, dir), 0f));
                break;
            case ZOOM_FLIP:
                parts.add(anim(view, View.SCALE_X, 1f, s(0.82f, amp), s(1.12f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(0.82f, amp), s(1.12f, amp), 1f));
                parts.add(anim(view, View.ROTATION_X, 0f, r(18f, amp, dir), r(-18f, amp, dir), 0f));
                break;
            case DROP_BOUNCE:
                parts.add(anim(view, View.TRANSLATION_Y, 0f, t(2.4f * d, amp, dir), 0f, t(1f * d, amp, dir), 0f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(0.86f, amp), s(1.04f, amp), 1f));
                break;
            case SPIN_POP:
                parts.add(anim(view, View.ROTATION, 0f, 360f * dir));
                parts.add(anim(view, View.SCALE_X, 1f, s(0.8f, amp), s(1.15f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(0.8f, amp), s(1.15f, amp), 1f));
                break;
            case SWING_Y:
                parts.add(anim(view, View.ROTATION, 0f, r(12f, amp, dir), r(-9f, amp, dir), 0f));
                break;
            case PENDULUM:
                parts.add(anim(view, View.ROTATION, 0f, r(-18f, amp, dir), r(18f, amp, dir), r(-12f, amp, dir), r(12f, amp, dir), 0f));
                break;
            case SKATE:
                parts.add(anim(view, View.TRANSLATION_X, 0f, t(-1.4f * d, amp, dir), t(1.4f * d, amp, dir), 0f));
                parts.add(anim(view, View.ROTATION, 0f, r(-5f, amp, dir), r(5f, amp, dir), 0f));
                break;
            case DRIFT:
                parts.add(anim(view, View.TRANSLATION_Y, 0f, t(-1.3f * d, amp, dir), 0f));
                parts.add(anim(view, View.TRANSLATION_X, 0f, t(0.6f * d, amp, dir), 0f));
                parts.add(anim(view, View.ALPHA, 1f, 0.82f, 1f));
                break;
            case ELASTIC:
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.35f, amp), s(0.9f, amp), s(1.06f, amp), 1f));
                parts.add(anim(view, View.SCALE_X, 1f, s(0.85f, amp), s(1.08f, amp), 1f));
                break;
            case RIPPLE:
                parts.add(anim(view, View.SCALE_X, 1f, s(1.22f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.22f, amp), 1f));
                parts.add(anim(view, View.ALPHA, 1f, 0.7f, 1f));
                break;
            case HOVER:
                parts.add(anim(view, View.TRANSLATION_Y, 0f, t(-1.2f * d, amp, dir), 0f));
                parts.add(anim(view, View.SCALE_X, 1f, s(1.08f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.08f, amp), 1f));
                break;
            case FLOAT:
                parts.add(anim(view, View.TRANSLATION_Y, 0f, t(-1.8f * d, amp, dir), 0f));
                parts.add(anim(view, View.ROTATION, 0f, r(-3f, amp, dir), 0f));
                break;
            case NUDGE:
                parts.add(anim(view, View.TRANSLATION_X, 0f, t(0.8f * d, amp, dir), 0f));
                parts.add(anim(view, View.SCALE_X, 1f, s(1.08f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.08f, amp), 1f));
                break;
            case CROSS:
                parts.add(anim(view, View.ROTATION, 0f, r(-7f, amp, dir), r(7f, amp, dir), 0f));
                parts.add(anim(view, View.SCALE_X, 1f, s(1.12f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.12f, amp), 1f));
                break;
            case TILT:
                parts.add(anim(view, View.ROTATION_Y, 0f, r(35f, amp, dir), r(-25f, amp, dir), 0f));
                break;
            case LOGO_GLIDE:
                parts.add(anim(view, View.ROTATION, 0f, r(3.5f, amp, dir), r(-3f, amp, dir), 0f));
                parts.add(anim(view, View.TRANSLATION_Y, 0f, t(-3f * d, amp, dir), 0f));
                parts.add(anim(view, View.SCALE_X, 1f, s(1.04f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.04f, amp), 1f));
                break;
            case LOGO_BOUNCE:
                parts.add(anim(view, View.TRANSLATION_Y, 0f, t(-6f * d, amp, dir), 0f, t(-2f * d, amp, dir), 0f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(0.92f, amp), s(1.06f, amp), 1f));
                parts.add(anim(view, View.SCALE_X, 1f, s(1.05f, amp), s(0.97f, amp), 1f));
                break;
            case LOGO_TWIST:
                parts.add(anim(view, View.ROTATION_Y, 0f, r(28f, amp, dir), r(-22f, amp, dir), 0f));
                parts.add(anim(view, View.SCALE_X, 1f, s(1.06f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.06f, amp), 1f));
                break;
            case LOGO_SHIMMER:
                parts.add(anim(view, View.TRANSLATION_X, 0f, t(2f * d, amp, dir), t(-2f * d, amp, dir), 0f));
                parts.add(anim(view, View.ALPHA, 1f, 0.86f, 1f));
                parts.add(anim(view, View.SCALE_X, 1f, s(1.05f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.05f, amp), 1f));
                break;
            case LOGO_RATTLE:
                parts.add(anim(view, View.TRANSLATION_X, 0f, t(-1.4f * d, amp, dir), t(1.4f * d, amp, dir), t(-0.8f * d, amp, dir), 0f));
                parts.add(anim(view, View.ROTATION, 0f, r(-3f, amp, dir), r(3f, amp, dir), 0f));
                break;
            case LOGO_SWAY:
                parts.add(anim(view, View.ROTATION, 0f, r(7f, amp, dir), r(-6f, amp, dir), r(3f, amp, dir), 0f));
                break;
            case LOGO_PULSE:
            default:
                parts.add(anim(view, View.SCALE_X, 1f, s(1.12f, amp), 1f));
                parts.add(anim(view, View.SCALE_Y, 1f, s(1.12f, amp), 1f));
                parts.add(anim(view, View.TRANSLATION_Y, 0f, t(-1.5f * d, amp, dir), 0f));
                break;
        }

        boolean isLogo = style.name().startsWith("LOGO_");
        long durationMs;
        if (isLogo) {
            durationMs = 1150L + (key % 450);
        } else if (style == Style.SPIN || style == Style.FLIP_X || style == Style.FLIP_Y || style == Style.ORBIT) {
            durationMs = 850L + (key % 220);
        } else {
            durationMs = 640L + (key % 200);
        }
        AnimatorSet set = new AnimatorSet();
        set.playTogether(parts);
        set.setDuration(durationMs);
        if (style == Style.SPIN || style == Style.FLIP_X || style == Style.FLIP_Y || style == Style.ORBIT) {
            set.setInterpolator(new LinearInterpolator());
        } else if (style == Style.POP || style == Style.TADA || style == Style.JELLO || style == Style.RUBBER
                || style == Style.ELASTIC || style == Style.SPIN_POP || style == Style.LOGO_BOUNCE) {
            set.setInterpolator(new OvershootInterpolator(1.35f));
        } else {
            set.setInterpolator(new AccelerateDecelerateInterpolator());
        }
        return set;
    }

    private static float r(float value, float amp, float dir) {
        return value * amp * dir;
    }

    private static float t(float value, float amp, float dir) {
        return value * amp * dir;
    }

    private static float s(float value, float amp) {
        return 1f + (value - 1f) * amp;
    }

    // -- request -------------------------------------------------------------

    private static final class Request implements View.OnAttachStateChangeListener, InteractionListener {

        private final ImageView view;
        private final Style style;
        private final int seed;

        private View target;
        private InteractionWiring wiring;
        private ViewTreeObserver focusObserver;

        private boolean hovered = false;
        private boolean pressed = false;
        private boolean focused = false;
        /** Interaction ended: let the current sweep finish, then rest. */
        private boolean finishing = false;
        private boolean running = false;
        private AnimatorSet animator;
        private boolean closed = false;

        private final ViewTreeObserver.OnGlobalFocusChangeListener focusListener;

        Request(ImageView view, Style style, int seed) {
            this.view = view;
            this.style = style;
            this.seed = seed;
            // Created here (not as a field initializer) so the lambda may safely
            // read the blank-final view field assigned above.
            this.focusListener = (oldFocus, newFocus) -> {
                boolean now = newFocus != null && (newFocus == this.view || InteractionWiring.isWithin(newFocus, target));
                if (now != focused) {
                    focused = now;
                    if (now) {
                        update();
                    } else {
                        finishSoon();
                    }
                }
            };
            view.addOnAttachStateChangeListener(this);
            if (view.isAttachedToWindow()) {
                onViewAttachedToWindow(view);
            }
        }

        @Override
        public void onHover(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_HOVER_ENTER:
                case MotionEvent.ACTION_HOVER_MOVE:
                    if (!hovered) {
                        hovered = true;
                        update();
                    }
                    break;
                case MotionEvent.ACTION_HOVER_EXIT:
                    if (hovered) {
                        hovered = false;
                        finishSoon();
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
                    finishSoon();
                    break;
                case MotionEvent.ACTION_CANCEL:
                    pressed = false;
                    finishSoon();
                    break;
                default:
                    break;
            }
        }

        private boolean isInteracting() {
            return hovered || pressed || focused;
        }

        private void update() {
            if (isInteracting()) {
                finishing = false;
                startCycle();
            } else {
                finishSoon();
            }
        }

        private void finishSoon() {
            finishing = true;
            if (!running) {
                finishing = false;
                resetProps();
            }
        }

        void playOnceIfIdle() {
            if (running || closed || !TurtleTransitions.isEnabled()) {
                return;
            }
            finishing = true;
            startCycle();
        }

        private void startCycle() {
            if (running || closed || !TurtleTransitions.isEnabled()) {
                return;
            }
            switch (style) {
                case SWING:
                case PENDULUM:
                    // Hang from the top edge like a bell.
                    view.setPivotX(view.getWidth() / 2f);
                    view.setPivotY(0f);
                    break;
                case SWING_Y:
                case LOGO_SWAY:
                    // Hinge from the bottom edge.
                    view.setPivotX(view.getWidth() / 2f);
                    view.setPivotY(view.getHeight());
                    break;
                case ORBIT:
                    // Off-centre rotation: a true orbit instead of a plain spin.
                    view.setPivotX(view.getWidth() * 0.15f);
                    view.setPivotY(view.getHeight() / 2f);
                    break;
                default:
                    view.setPivotX(view.getWidth() / 2f);
                    view.setPivotY(view.getHeight() / 2f);
                    break;
            }
            running = true;
            animator = cycle(view, style, seed);
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    running = false;
                    animator = null;
                    resetProps();
                    // Hover/press/focus keeps looping; a finished tap rests.
                    if (!closed && isInteracting()) {
                        startCycle();
                    } else {
                        finishing = false;
                    }
                }

                @Override
                public void onAnimationCancel(Animator animation) {
                    running = false;
                    animator = null;
                    resetProps();
                }
            });
            animator.start();
        }

        private void resetProps() {
            view.setScaleX(1f);
            view.setScaleY(1f);
            view.setRotation(0f);
            view.setRotationX(0f);
            view.setRotationY(0f);
            view.setTranslationX(0f);
            view.setTranslationY(0f);
            view.setAlpha(1f);
            view.setPivotX(view.getWidth() / 2f);
            view.setPivotY(view.getHeight() / 2f);
        }

        private void stopNow() {
            finishing = false;
            if (animator != null) {
                animator.cancel(); // cancel() also resets via the listener
            }
            animator = null;
            running = false;
            resetProps();
        }

        // -- wiring / lifecycle ----------------------------------------------

        @Override
        public void onViewAttachedToWindow(View v) {
            removeWiring();
            View resolved = InteractionWiring.resolveTarget(view);
            target = resolved;
            wiring = InteractionWiring.of(resolved);
            wiring.attach(this);
            hovered = resolved.isHovered();
            focused = resolved.isFocused() || view.isFocused();
            ViewTreeObserver observer = view.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.addOnGlobalFocusChangeListener(focusListener);
                focusObserver = observer;
            }
        }

        @Override
        public void onViewDetachedFromWindow(View v) {
            hovered = false;
            pressed = false;
            focused = false;
            stopNow();
            removeWiring();
        }

        private void removeWiring() {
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

        void close() {
            if (closed) {
                return;
            }
            closed = true;
            stopNow();
            removeWiring();
            view.removeOnAttachStateChangeListener(this);
        }
    }
}
