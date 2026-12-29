package dev.horizon.android;

import androidx.annotation.Keep;

/** JNI input surface exported by the bundled Horizon Rust engine. */
@Keep
public final class HorizonInput {
    private HorizonInput() {}

    static {
        System.loadLibrary("horizon_android");
    }

    @Keep public static native void nativeKey(int glfwKey, boolean pressed);
    @Keep public static native void nativeCursor(float x, float y);
    @Keep public static native void nativeMouseButton(int button, boolean pressed);
    @Keep public static native void nativeScroll(double x, double y);
    @Keep public static native void nativeText(String text);
    @Keep public static native boolean nativeIsGrabbed();
    @Keep public static native void nativeSetMenuMouseCapture(boolean enabled, float x, float y);
}
