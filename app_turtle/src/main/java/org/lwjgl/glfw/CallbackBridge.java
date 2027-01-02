package org.lwjgl.glfw;

import android.content.ClipData;
import android.content.ClipDescription;
import android.view.Choreographer;

import androidx.annotation.Keep;
import androidx.annotation.Nullable;

import app.endiq.turtlelauncher.GrabListener;
import app.endiq.turtlelauncher.LwjglGlfwKeycode;
import app.endiq.turtlelauncher.MainActivity;

import java.util.ArrayList;

import dalvik.annotation.optimization.CriticalNative;

public class CallbackBridge {
    public static final Choreographer sChoreographer = Choreographer.getInstance();
    private static boolean isGrabbing = false;
    private static final ArrayList<GrabListener> grabListeners = new ArrayList<>();
    
    public static final int CLIPBOARD_COPY = 2000;
    public static final int CLIPBOARD_PASTE = 2001;
    public static final int CLIPBOARD_OPEN = 2002;
    
    public static volatile int windowWidth, windowHeight;
    public static volatile int physicalWidth, physicalHeight;
    public static float mouseX, mouseY;

    /** Optional target used while the bundled Rust engine owns the game surface. */
    public interface HostInput {
        void key(int key, boolean pressed);
        void text(String text);
        void cursor(float x, float y);
        void mouseButton(int button, boolean pressed);
        void scroll(double x, double y);
        boolean isGrabbing();
    }

    private static volatile HostInput hostInput;

    public static void setHostInput(HostInput input) {
        hostInput = input;
        setGrabbingState(input != null && input.isGrabbing());
    }

    public static boolean hasHostInput() {
        return hostInput != null;
    }

    /** Synchronizes the cached grab state used by TurtleLauncher's touch controls. */
    public static void setGrabbingState(boolean grabbing) {
        onGrabStateChanged(grabbing);
    }
    public volatile static boolean holdingAlt, holdingCapslock, holdingCtrl,
            holdingNumlock, holdingShift;

    public static void putMouseEventWithCoords(int button, float x, float y) {
        putMouseEventWithCoords(button, true, x, y);
        sChoreographer.postFrameCallbackDelayed(l -> putMouseEventWithCoords(button, false, x, y), 33);
    }
    
    public static void putMouseEventWithCoords(int button, boolean isDown, float x, float y /* , int dz, long nanos */) {
        sendCursorPos(x, y);
        sendMouseKeycode(button, CallbackBridge.getCurrentMods(), isDown);
    }


    public static void sendCursorPos(float x, float y) {
        mouseX = x;
        mouseY = y;
        HostInput input = hostInput;
        if (input != null) input.cursor(x, y);
        else nativeSendCursorPos(mouseX, mouseY);
    }

    public static void sendKeycode(int keycode, char keychar, int scancode, int modifiers, boolean isDown) {
        app.endiq.turtlelauncher.feature.inputstats.InputStatsTracker.onKeyEvent(keycode, isDown);
        HostInput input = hostInput;
        if (input != null) {
            if (keycode != 0) input.key(keycode, isDown);
            if (isDown && keychar != '\u0000') input.text(String.valueOf(keychar));
            return;
        }
        if(keycode != 0) nativeSendKey(keycode,scancode,isDown ? 1 : 0, modifiers);
        if(isDown && keychar != '\u0000') {
            nativeSendCharMods(keychar,modifiers);
            nativeSendChar(keychar);
        }
    }

    public static void sendChar(char keychar, int modifiers){
        HostInput input = hostInput;
        if (input != null) input.text(String.valueOf(keychar));
        else {
            nativeSendCharMods(keychar,modifiers);
            nativeSendChar(keychar);
        }
    }

    public static void sendKeyPress(int keyCode, int modifiers, boolean status) {
        sendKeyPress(keyCode, 0, modifiers, status);
    }

    public static void sendKeyPress(int keyCode, int scancode, int modifiers, boolean status) {
        sendKeyPress(keyCode, '\u0000', scancode, modifiers, status);
    }

    public static void sendKeyPress(int keyCode, char keyChar, int scancode, int modifiers, boolean status) {
        CallbackBridge.sendKeycode(keyCode, keyChar, scancode, modifiers, status);
    }

    public static void sendKeyPress(int keyCode) {
        sendKeyPress(keyCode, CallbackBridge.getCurrentMods(), true);
        sendKeyPress(keyCode, CallbackBridge.getCurrentMods(), false);
    }

    public static void sendMouseButton(int button, boolean status) {
        CallbackBridge.sendMouseKeycode(button, CallbackBridge.getCurrentMods(), status);
    }

    public static void sendMouseKeycode(int button, int modifiers, boolean isDown) {
        app.endiq.turtlelauncher.feature.inputstats.InputStatsTracker.onMouseEvent(button, isDown);
        HostInput input = hostInput;
        if (input != null) input.mouseButton(button, isDown);
        else nativeSendMouseButton(button, isDown ? 1 : 0, modifiers);
    }

    public static void sendMouseKeycode(int keycode) {
        sendMouseKeycode(keycode, CallbackBridge.getCurrentMods(), true);
        sendMouseKeycode(keycode, CallbackBridge.getCurrentMods(), false);
    }
    
    public static void sendScroll(double xoffset, double yoffset) {
        HostInput input = hostInput;
        if (input != null) input.scroll(xoffset, yoffset);
        else nativeSendScroll(xoffset, yoffset);
    }

    public static void sendUpdateWindowSize(int w, int h) {
        if (hostInput == null) nativeSendScreenSize(w, h);
    }

    public static boolean isGrabbing() {
        // Avoid going through the JNI each time.
        return isGrabbing;
    }

    // Called from JRE side
    @SuppressWarnings("unused")
    public static @Nullable String accessAndroidClipboard(int type, String copy) {
        try {
            switch (type) {
                case CLIPBOARD_COPY:
                    if (MainActivity.GLOBAL_CLIPBOARD != null && copy != null) {
                        MainActivity.GLOBAL_CLIPBOARD.setPrimaryClip(ClipData.newPlainText("Copy", copy));
                    }
                    return null;

                case CLIPBOARD_PASTE: {
                    android.content.ClipboardManager clipboard = MainActivity.GLOBAL_CLIPBOARD;
                    if (clipboard == null || !clipboard.hasPrimaryClip()) return "";
                    ClipDescription description = clipboard.getPrimaryClipDescription();
                    if (description == null || !description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN)) return "";
                    ClipData clip = clipboard.getPrimaryClip(); // may STILL be null: race or background restriction
                    if (clip == null || clip.getItemCount() == 0) return "";
                    ClipData.Item item = clip.getItemAt(0);
                    if (item == null) return "";
                    CharSequence text = item.getText(); // null for URI-only items
                    return text != null ? text.toString() : "";
                }

                case CLIPBOARD_OPEN:
                    MainActivity.openLink(copy);
                    return null;
                default: return null;
            }
        } catch (Throwable t) {
            android.util.Log.w("CallbackBridge", "Clipboard access from the game failed; continuing", t);
            return type == CLIPBOARD_PASTE ? "" : null;
        }
    }


    public static int getCurrentMods() {
        int currMods = 0;
        if (holdingAlt) {
            currMods |= LwjglGlfwKeycode.GLFW_MOD_ALT;
        } if (holdingCapslock) {
            currMods |= LwjglGlfwKeycode.GLFW_MOD_CAPS_LOCK;
        } if (holdingCtrl) {
            currMods |= LwjglGlfwKeycode.GLFW_MOD_CONTROL;
        } if (holdingNumlock) {
            currMods |= LwjglGlfwKeycode.GLFW_MOD_NUM_LOCK;
        } if (holdingShift) {
            currMods |= LwjglGlfwKeycode.GLFW_MOD_SHIFT;
        }
        return currMods;
    }

    public static void setModifiers(int keyCode, boolean isDown){
        switch (keyCode){
            case LwjglGlfwKeycode.GLFW_KEY_LEFT_SHIFT:
            case LwjglGlfwKeycode.GLFW_KEY_RIGHT_SHIFT:
                CallbackBridge.holdingShift = isDown;
                return;

            case LwjglGlfwKeycode.GLFW_KEY_LEFT_CONTROL:
            case LwjglGlfwKeycode.GLFW_KEY_RIGHT_CONTROL:
                CallbackBridge.holdingCtrl = isDown;
                return;

            case LwjglGlfwKeycode.GLFW_KEY_LEFT_ALT:
            case LwjglGlfwKeycode.GLFW_KEY_RIGHT_ALT:
                CallbackBridge.holdingAlt = isDown;
                return;

            case LwjglGlfwKeycode.GLFW_KEY_CAPS_LOCK:
                CallbackBridge.holdingCapslock = isDown;
                return;

            case LwjglGlfwKeycode.GLFW_KEY_NUM_LOCK:
                CallbackBridge.holdingNumlock = isDown;
        }
    }

    //Called from JRE side
    @SuppressWarnings("unused")
    private static void onGrabStateChanged(final boolean grabbing) {
        isGrabbing = grabbing;
        sChoreographer.postFrameCallbackDelayed((time) -> {
            // If the grab re-changed, skip notify process
            if(isGrabbing != grabbing) return;

            System.out.println("Grab changed : " + grabbing);
            synchronized (grabListeners) {
                for (GrabListener g : grabListeners) {
                    try {
                        g.onGrabState(grabbing);
                    } catch (Throwable t) {
                        android.util.Log.w("CallbackBridge", "Grab listener failed", t);
                    }
                }
            }

        }, 16);

    }
    public static void addGrabListener(GrabListener listener) {
        synchronized (grabListeners) {
            listener.onGrabState(isGrabbing);
            grabListeners.add(listener);
        }
    }
    public static void removeGrabListener(GrabListener listener) {
        synchronized (grabListeners) {
            grabListeners.remove(listener);
        }
    }

    @Keep @CriticalNative public static native void nativeSetUseInputStackQueue(boolean useInputStackQueue);

    @Keep @CriticalNative private static native boolean nativeSendChar(char codepoint);
    // GLFW: GLFWCharModsCallback deprecated, but is Minecraft still use?
    @Keep @CriticalNative private static native boolean nativeSendCharMods(char codepoint, int mods);
    @Keep @CriticalNative private static native void nativeSendKey(int key, int scancode, int action, int mods);
    // private static native void nativeSendCursorEnter(int entered);
    @Keep @CriticalNative private static native void nativeSendCursorPos(float x, float y);
    @Keep @CriticalNative private static native void nativeSendMouseButton(int button, int action, int mods);
    @Keep @CriticalNative private static native void nativeSendScroll(double xoffset, double yoffset);
    @Keep @CriticalNative private static native void nativeSendScreenSize(int width, int height);
    @Keep public static native void nativeSetWindowAttrib(int attrib, int value);
    @Keep public static native int getCurrentFps();

    static {
        // Dest integration: source native lib "pojavexec" is not part of the dest
        // native build (dest ships turtleexec for its own CallbackBridge). Guard
        // loading so this class can initialize; the org.lwjgl.glfw natives are
        // only invoked from the source game-activity path.
        try { System.loadLibrary("pojavexec"); } catch (UnsatisfiedLinkError ignored) {
            try { System.loadLibrary("turtleexec"); } catch (UnsatisfiedLinkError ignored2) {}
        }
    }
}

