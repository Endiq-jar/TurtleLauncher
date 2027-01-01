package git.mojo.sdl;

import android.app.Activity;
import android.view.Surface;

import git.mojo.sdl.audio.SDLAudioManager;
import git.mojo.sdl.input.SDLControllerManager;

/**
 * Initializes the MojoSDL Android JNI callbacks for TurtleLauncher's embedded
 * host Activity. Keep this adapter in the same package as SDL so it can set the
 * package-private host context without replacing the launcher's custom SDL UI.
 */
public final class TurtleSdlHostBridge {
    private TurtleSdlHostBridge() {}

    public static synchronized String initialize(Activity activity) {
        // Loading SDL runs its static initializer, which loads libSDL3 and calls
        // nativeSetupJNI() for git.mojo.sdl.SDL. Querying the version also makes
        // the initialization ordering explicit before registering dependent JNI.
        String version = SDL.nativeGetVersion();
        SDLAudioManager.nativeSetupJNI();
        SDLControllerManager.nativeSetupJNI();
        SDL.setContext(activity);
        SDLAudioManager.initialize();
        SDLControllerManager.initialize();
        return version;
    }

    public static void setNativeSurface(Surface surface) {
        SDL.setNativeSurface(surface);
    }

    public static void reset() {
        SDL.setNativeSurface(null);
        SDL.setContext(null);
    }

    public static void surfaceCreated() {
        SDL.onNativeSurfaceCreated();
    }

    public static void surfaceChanged() {
        SDL.onNativeSurfaceChanged();
    }

    public static void surfaceDestroyed() {
        SDL.onNativeSurfaceDestroyed();
    }

    public static void resize(int width, int height, int densityDpi, float refreshRate) {
        float density = (float) densityDpi / 160.0f;
        SDL.nativeSetScreenResolution(width, height, width, height, density, refreshRate);
        SDL.onNativeResize();
    }

    public static void insetsChanged(int left, int right, int top, int bottom) {
        SDL.onNativeInsetsChanged(left, right, top, bottom);
    }

    public static void rotationChanged(int rotation) {
        SDL.onNativeRotationChanged(rotation);
    }

    public static void setNaturalOrientation(int orientation) {
        SDL.nativeSetNaturalOrientation(orientation);
    }

    public static void pinchStart() {
        SDL.onNativePinchStart(0.0f, 0.0f, 0.0f, 0.0f);
    }

    public static void pinchUpdate(float scale) {
        SDL.onNativePinchUpdate(scale, 0.0f, 0.0f, 0.0f, 0.0f);
    }

    public static void pinchEnd() {
        SDL.onNativePinchEnd();
    }
}
