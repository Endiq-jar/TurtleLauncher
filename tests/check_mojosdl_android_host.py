#!/usr/bin/env python3
"""Ensure Minecraft 26.3+ initializes MojoSDL's matching Android JNI bindings."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "TurtleLauncher/src/main"

build = (ROOT / "TurtleLauncher/build.gradle.kts").read_text()
assert '"src/main/native/mojosdl/jni_bindings/src/main/java"' in build
assert '"src/main/native/turtleexec/jni_bindings/src/main/java"' in build

prep = (APP / "java/com/endiq/turtlelauncher/launch/SdlAndroidJniPrep.kt").read_text()
bridge = (APP / "java/com/endiq/turtlelauncher/game/sdl/SdlBridge.kt").read_text()
host = (APP / "java/git/mojo/sdl/TurtleSdlHostBridge.java").read_text()
surface = (APP / "java/org/libsdl/app/SDLSurface.java").read_text()
proguard = (ROOT / "TurtleLauncher/proguard-rules.pro").read_text()

assert "SdlBridge.setupJNI(activity)" in prep
assert "check(SdlHook.install())" in prep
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

print("MojoSDL Android host/JNI bindings are bundled, initialized, and used by the SDL surface callbacks.")
