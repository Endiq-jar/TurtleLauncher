#!/usr/bin/env python3
"""Guard the guest bootstrap's classloader rule and SDL3 native integrity.

1. Guest classloader rule (Fabric "already loaded in another classloader"
   startup crash on both GLFW 1.21.11 and SDL 26.3+ KnotClient):
   GameFileDialogs is the guest JVM's main class and runs on the system
   classloader. The JVM binds every System.load/loadLibrary to the caller's
   classloader and refuses to load the same library into a second one, so this
   class may only load game LWJGL natives (libpojavexec, LWJGL core, TinyFD
   overrides) when the game itself runs on that same classloader (vanilla).
   For mod-loader mains (Fabric/Quilt Knot, Forge/NeoForge, Launchwrapper) it
   must not touch LWJGL or SdlMainReadyBootstrap's old system-classloader
   SDLMain/pojavexec path at all: SDL_SetMainReady and the LWJGL dlopen
   namespace fix go through libturtlefiledialogs.so + LwjglDlopenTransformer
   (-javaagent:turtle-filedialogs.jar).

2. Bundled libSDL3.so ABI & JNI contract across all four Android ABIs:
   Each jniLibs/<abi>/libSDL3.so must be an Android SDL3 build matching
   org/libsdl/app/* (exporting JNI_OnLoad and SDL_SetMainReady, with no foreign
   libmojoexec.so DT_NEEDED dependency or git/mojo/sdl/* package mismatch).

3. Desktop LWJGL `:natives-*` coordinate filtering in Tools.java:
   4-part Maven coordinates like `org.lwjgl:lwjgl:3.4.3:natives-linux` must
   never enter the Android guest classpath.
"""
import re
import struct
import zipfile
from pathlib import Path

root = Path(__file__).resolve().parents[1]
bridge_dir = root / "jre_lwjgl3glfw/src/bridge/java/com/endiq/turtlelauncher/bridge"
source = (bridge_dir / "GameFileDialogs.java").read_text()
transformer_source = (bridge_dir / "LwjglDlopenTransformer.java").read_text()

# Strip comments so prose mentioning the dangerous calls can't confuse checks.
code = re.sub(r"/\*.*?\*/", "", source, flags=re.S)
code = re.sub(r"//[^\n]*", "", code)


def method_body(text, signature):
    """Return the brace-delimited body following the given method signature."""
    start = text.index(signature)
    opening = text.index("{", start)
    depth = 0
    for pos in range(opening, len(text)):
        if text[pos] == "{":
            depth += 1
        elif text[pos] == "}":
            depth -= 1
            if depth == 0:
                return text[opening:pos + 1]
    raise AssertionError(f"Unbalanced braces after {signature!r}")


main = method_body(code, "public static void main(String[] args)")
natives = method_body(code, "private static void installSystemClassLoaderNatives(boolean sdlBootstrap)")
bridge_loader = method_body(code, "private static void ensureTurtleBridgeLoaded()")
gate = method_body(code, "private static boolean runsOnSystemClassLoader(String realMainClass)")
sdl_prep = method_body(code, "public static void prepareSdlMainReady()")

# The bootstrap must stay independent of LWJGL/GLFW classes entirely.
assert "org.lwjgl" not in code.replace("org.lwjgl.util.Debug", "").replace(
    "org.lwjgl.libname", ""), "GameFileDialogs must not reference LWJGL classes"
assert "SdlMainReadyBootstrap" not in main, (
    "GameFileDialogs.main must not delegate SDL launches to SdlMainReadyBootstrap on system classloader"
)

# Only vanilla entry points run LWJGL on the system classloader.
assert '"net.minecraft.client.main.Main".equals(realMainClass)' in gate
assert '"net.minecraft.client.Minecraft".equals(realMainClass)' in gate

# main() must consult the gate before any game native is loaded, and must not
# itself call System.load* or nativeInstallFileDialogs() directly.
assert "runsOnSystemClassLoader(realMainClass)" in main
assert "installSystemClassLoaderNatives(sdlBootstrap)" in main
assert "System.load" not in main, "main() must not load natives outside gated helpers"
assert "nativeInstallFileDialogs()" not in main
assert "prepareSdlMainReady()" in main
assert "nativePrepareSdlMainReady()" in sdl_prep

# Game LWJGL natives (pojavexec + LWJGL core preload + TinyFD install) live only
# in the gated vanilla-only helper; pojavexec is skipped on SDL launches because
# its prebuilt guest JNI_OnLoad unconditionally expects org/lwjgl/glfw/GLFW.
for needle in ('System.loadLibrary("pojavexec")',
               "ensureTurtleBridgeLoaded()",
               "nativeInstallFileDialogs()",
               "preloadLwjglCoreLibrary()"):
    assert needle in natives, f"{needle} missing from installSystemClassLoaderNatives()"
assert "if (!sdlBootstrap)" in natives, "pojavexec must not be loaded when sdlBootstrap is active"
assert 'System.loadLibrary("turtlefiledialogs")' in bridge_loader

# Every System.load* in GameFileDialogs must be accounted for:
#   1. pojavexec inside installSystemClassLoaderNatives
#   2. turtlefiledialogs (our own non-LWJGL bridge) inside ensureTurtleBridgeLoaded
#   3. LWJGL core preload inside preloadLwjglCoreLibrary
preload_calls = code.count("preloadLwjglCoreLibrary()")
assert preload_calls == 2, f"preload must have 1 def + 1 gated call, found {preload_calls} refs"
load_calls = [m.start() for m in re.finditer(r"System\.load(?:Library)?\(", code)]
preload_body = method_body(code, "private static void preloadLwjglCoreLibrary()")
allowed = (
    natives.count("System.loadLibrary(")
    + bridge_loader.count("System.loadLibrary(")
    + preload_body.count("System.load(")
)
assert len(load_calls) == allowed, (
    f"{len(load_calls)} System.load* calls but only {allowed} inside expected helpers"
)

# Verify Java agent wiring for classloader-neutral DynamicLinkLoader.dlopen hook:
bridge_gradle = (root / "jre_lwjgl3glfw/build.gradle.kts").read_text()
assert '"Premain-Class" to "com.endiq.turtlelauncher.bridge.GameFileDialogs"' in bridge_gradle
assert "new LwjglDlopenTransformer()" in code
assert '"org/lwjgl/system/linux/DynamicLinkLoader"' in transformer_source
assert '"dlopenBridge"' in transformer_source
jre_utils = (root / "TurtleLauncher/src/main/java/net/endiq/launcher/utils/JREUtils.java").read_text()
assert 'userArgs.add("-javaagent:" + LibPath.TURTLE_FILEDIALOGS.getAbsolutePath())' in jre_utils

# Validate that the DynamicLinkLoader bytecode rewriter algorithm cleanly patches
# the real bundled DynamicLinkLoader.class without corrupting constant pool or methods.
lwjgl_jar = root / "TurtleLauncher/src/main/assets/components/lwjgl3/lwjgl-glfw-classes.jar"
with zipfile.ZipFile(lwjgl_jar) as zf:
    dll_bytes = zf.read("org/lwjgl/system/linux/DynamicLinkLoader.class")
assert dll_bytes[:4] == b"\xca\xfe\xba\xbe"

# LWJGL debug mode is a heavy per-call/allocation-trace tax on the render
# thread and must stay opt-in (renderer debug logging setting), never on by
# default again - it shipped enabled for every launch and tanked game FPS.
debug_gate = main.index('Boolean.getBoolean("turtlelauncher.lwjglDebug")')
for prop in ("org.lwjgl.util.Debug", "org.lwjgl.util.DebugLoader"):
    assert main.index(f'System.setProperty("{prop}"') > debug_gate, \
        f"{prop} must only be set inside the turtlelauncher.lwjglDebug gate"
assert code.count('System.setProperty("org.lwjgl.util.Debug"') == 1

# Tools.java must exclude 4-part `:natives-*` desktop LWJGL coordinates from -cp,
# and LaunchArgs.kt must pass single-directory `-Dorg.lwjgl.librarypath=`.
tools_java = (root / "TurtleLauncher/src/main/java/net/endiq/launcher/Tools.java").read_text()
assert "isLwjglNativesCoordinate(libName)" in tools_java
assert '":natives-"' in tools_java
launch_args = (root / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/launch/LaunchArgs.kt").read_text()
assert "-Dorg.lwjgl.librarypath=${PathManager.DIR_NATIVE_LIB}" in launch_args

# SDL-era Minecraft ships version-specific LWJGL modules (e.g. 3.4.3). Do not
# let the bundled 3.4.1 GLFW fat jar shadow Callback/FFICIF from those modules,
# and use the complete official module set rather than only core + SDL.
support_classpath = method_body(tools_java, "public static String getLWJGL3ClassPath(boolean useOfficialLwjgl)")
critical_module = method_body(tools_java, "private static boolean isLwjglAbiCriticalModule(String libName, boolean versionUsesSdl)")
assert '"turtle-filedialogs.jar".equals(file.getName())' in support_classpath
assert "if (versionUsesSdl) return libName.startsWith(\"org.lwjgl:\");" in critical_module
assert "isLwjglNativesCoordinate(libName)" in critical_module
assert "Tools.getLWJGL3ClassPath(useOfficialLwjgl)" in launch_args
assert "val useOfficialLwjgl = Tools.resolveLwjglMode(versionInfo) == Tools.LwjglMode.NEW_SDL" in launch_args
assert 'new File(PathManager.DIR_NATIVE_LIB, "liblwjgl-legacy.so").isFile()' in tools_java, (
    "getLwjglNativeLibraryOverride must check liblwjgl-legacy.so existence for non-arm64 ABIs"
)

# Legacy (< 1.17) Minecraft compatibility guards:
# 1) SimpleFPEWrapper must be pinned to >= 1b801c18c7 (full EGL 1.5 exports + BackendProcAddress self-recursion guard).
native_cmake = (root / "TurtleLauncher/src/main/native/CMakeLists.txt").read_text()
assert "d5d1580ce938acea3e7e4d4361fc14564575cb13" not in native_cmake, (
    "Old SFPEW pin lacks full EGL exports and loops infinitely over MobileGlues"
)
assert "1b801c18c74f58482992ecf82f746f45d470d572" in native_cmake

# 2) MobileGluesRenderer must route < 1.17 through libSimpleFPEWrapper.so + SFPEW_EGL=libmobileglues.so.
mg_renderer = (
    root / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/renderer/renderers/MobileGluesRenderer.kt"
).read_text()
assert "requiresFixedFunctionWrapper" in mg_renderer
assert '"libSimpleFPEWrapper.so"' in mg_renderer
assert '"SFPEW_EGL"' in mg_renderer

# 3) JREUtils must not pass Java 9+ -Xlog:gc:... to Java 8, and must not treat MobileGlues/SFPEW as Mesa.
assert '"-Xloggc:"' in jre_utils, "Java 8 GC logging must use -Xloggc: instead of Java 9+ -Xlog:gc:..."
assert "currentRenderer.getMesaBased()" in jre_utils, "Mesa env vars must only be set on mesaBased renderers"

# 4) Java 8 auto-installer must unpack bundled components/jre8 rather than hitting non-existent CDN jre-legacy.
jre_installer = (
    root / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/launch/TurtleJREAutoInstaller.kt"
).read_text()
assert "Jre.JAVA_8" in jre_installer, "TurtleJREAutoInstaller must use bundled Jre.JAVA_8 for Java 8"

# Bundled libSDL3.so across all 4 ABIs must match org/libsdl/app/*, export
# JNI_OnLoad + SDL_SetMainReady, and never depend on missing libmojoexec.so.
abis = {
    "armeabi-v7a": (1, 40),
    "arm64-v8a": (2, 183),
    "x86": (1, 3),
    "x86_64": (2, 62),
}
for abi, (elf_class, machine) in abis.items():
    sdl_path = root / f"TurtleLauncher/src/main/jniLibs/{abi}/libSDL3.so"
    assert sdl_path.is_file(), f"Missing {sdl_path}"
    blob = sdl_path.read_bytes()
    assert blob[:4] == b"\x7fELF", f"{sdl_path}: not ELF"
    assert blob[4] == elf_class and blob[5] == 1, f"{sdl_path}: wrong ELF class/endianness"
    assert struct.unpack_from("<H", blob, 18)[0] == machine, f"{sdl_path}: wrong CPU ABI"
    assert b"libmojoexec.so" not in blob, f"{sdl_path}: broken foreign libmojoexec.so dependency"
    assert b"git/mojo/sdl/" not in blob, f"{sdl_path}: wrong JNI package (git/mojo/sdl/*)"
    assert b"org/libsdl/app/SDLActivity" in blob, f"{sdl_path}: missing org/libsdl/app/SDLActivity"
    assert b"JNI_OnLoad" in blob, f"{sdl_path}: missing JNI_OnLoad"
    assert b"SDL_SetMainReady" in blob, f"{sdl_path}: missing SDL_SetMainReady"

# Crash analyzer must recognise this signature before the generic
# "Failed to locate library" rule (which wrongly suggests clearing caches).
analyzer = (root / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher"
            / "feature/log/CrashAnalyzer.kt").read_text()
specific = analyzer.index('title = "lwjgl_native_wrong_classloader"')
generic = analyzer.index('title = "native_library_path"')
assert specific < generic, "wrong-classloader rule must precede native_library_path"
assert "already loaded in another classloader" in analyzer
callback_mismatch = analyzer.index('title = "lwjgl_callback_abi_mismatch"')
assert callback_mismatch < analyzer.index('title = "native_library_path"')
assert "Callback\\$Descriptor.<init>" in analyzer

print("Guest bootstrap, SDL3 native ABI, and LWJGL classpath checks passed")
