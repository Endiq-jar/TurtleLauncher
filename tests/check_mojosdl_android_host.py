#!/usr/bin/env python3
"""Ensure Minecraft 26.3+ initializes MojoSDL's matching Android JNI bindings."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "TurtleLauncher/src/main"

build = (ROOT / "TurtleLauncher/build.gradle.kts").read_text()
sdlhook_build = (ROOT / ".github/workflows/build-sdlhook.yml").read_text()
sdlhook_native = (APP / "jni/sdlhook/sdl_dlsym_hook.c").read_text()
sdlhook_readme = (APP / "jni/sdlhook/README.md").read_text()
assert '"src/main/native/mojosdl/jni_bindings/src/main/java"' in build
assert '"src/main/native/turtleexec/jni_bindings/src/main/java"' in build

prep = (APP / "java/com/endiq/turtlelauncher/launch/SdlAndroidJniPrep.kt").read_text()
sdl_hook = (APP / "java/com/endiq/turtlelauncher/launch/SdlHook.kt").read_text()
bridge = (APP / "java/com/endiq/turtlelauncher/game/sdl/SdlBridge.kt").read_text()
host = (APP / "java/git/mojo/sdl/TurtleSdlHostBridge.java").read_text()
surface = (APP / "java/org/libsdl/app/SDLSurface.java").read_text()
proguard = (ROOT / "TurtleLauncher/proguard-rules.pro").read_text()

assert "SdlBridge.setupJNI(activity)" in prep
assert 'System.loadLibrary("bytehook")' in sdl_hook
assert 'System.loadLibrary("sdlhook")' in sdl_hook
assert sdl_hook.index('System.loadLibrary("bytehook")') < sdl_hook.index('System.loadLibrary("sdlhook")')
assert '"$OUT/$abi/libbytehook.so" -llog -ldl' in sdlhook_build
assert "-Wl,--no-undefined" in sdlhook_build
assert 'Shared library: [libbytehook.so]' in sdlhook_build
assert "ByteHook is an explicit ELF dependency" in sdlhook_readme
assert "already present as an ELF dependency" in sdlhook_native
assert "installFailure" in sdl_hook and "native hook installation failed without details" in prep
for abi in ("arm64-v8a", "armeabi-v7a", "x86", "x86_64"):
    assert (ROOT / f"TurtleLauncher/src/main/jniLibs/{abi}/libbytehook.so").is_file(), f"Missing ByteHook for {abi}"
    assert (ROOT / f"TurtleLauncher/src/main/jniLibs/{abi}/libsdlhook.so").is_file(), f"Missing SDL hook for {abi}"
assert "check(SdlHook.install())" in prep
assert "validateUiSetup(uiSetupCompleted, uiFailure.get())" in prep
assert "setupAbandoned.set(true)" in prep
assert "if (setupAbandoned.get()) return@runOnUiThread" in prep
assert "check(SdlBridge.sdlEnabled)" in prep
assert "fun validateUiSetup(completed: Boolean, failure: Throwable?)" in prep
assert "refusing to launch with uninitialized MojoSDL Android JNI" in prep
assert "throw IllegalStateException(" in prep
assert "TurtleSdlHostBridge.initialize(activity)" in bridge
assert "SDL.nativeGetVersion()" in host  # initializes git.mojo.sdl.SDL's static JNI setup
assert "SDLAudioManager.nativeSetupJNI()" in host
assert "SDLControllerManager.nativeSetupJNI()" in host
assert "-keep class git.mojo.sdl.** { *; }" in proguard
assert "SDL.setContext(activity)" in host
assert "public static void reset()" in host
assert "registers its Android callbacks against git.mojo.sdl.*" in (APP / "java/com/endiq/turtlelauncher/feature/log/CrashAnalyzer.kt").read_text()
assert "TurtleSdlHostBridge.surfaceCreated()" in surface
assert "TurtleSdlHostBridge.surfaceChanged()" in surface
assert "TurtleSdlHostBridge.surfaceDestroyed()" in surface
assert "TurtleSdlHostBridge.resize(" in surface
assert "SDLActivity.onNativeSurfaceCreated()" not in surface
assert "SDLActivity.onNativeAccel(" not in surface, (
    "MojoSDL does not register the legacy org.libsdl.app SDL2 accelerometer JNI callback"
)
assert "TurtleSdlHostBridge.rotationChanged(newRotation)" in surface, (
    "Keep display rotation forwarding while avoiding the unsupported accelerometer JNI callback"
)

print("MojoSDL Android host/JNI bindings are bundled, initialized, and used by the SDL surface callbacks.")
