package com.endiq.turtlelauncher.bridge;

import java.io.File;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.InvocationTargetException;

/**
 * Java-8-compatible guest entry point and lightweight Java agent, independent of
 * GLFW and LWJGL ABI versions.
 *
 * <p>This class is the guest JVM's main class for every launch (see LaunchArgs.kt);
 * it runs under the plain system classloader and then hands over to the real main
 * class named by {@code -Dturtlelauncher.realMainClass}. Its jar
 * ({@code turtle-filedialogs.jar}) is also passed as a {@code -javaagent} so
 * {@link LwjglDlopenTransformer} can rewrite {@code DynamicLinkLoader.dlopen} in
 * every classloader (system, Fabric/Quilt Knot, Forge/NeoForge Modular, legacy
 * Launchwrapper) without touching or loading LWJGL in the system classloader.
 *
 * <p><b>Classloader rule this class must obey:</b> never load a game native library
 * ({@code libpojavexec}, {@code liblwjgl*}, {@code liblwjgl_tinyfd}) or touch an
 * LWJGL class from here unless the game itself will also run under this same system
 * classloader. The JVM binds every {@code System.load}/{@code System.loadLibrary}
 * to the <i>caller's</i> classloader and refuses to load the same library into a
 * second one ("Native Library ... already loaded in another classloader"). Mod
 * loaders (Fabric/Quilt Knot, Forge/NeoForge BootstrapLauncher, legacy Launchwrapper)
 * load their own copy of LWJGL in a child classloader, so anything loaded here first
 * is poison for them: their LWJGL/GLFW static init fails on {@code libpojavexec} or
 * {@code liblwjgl}, and LWJGL's {@code Library} then reports the misleading
 * "Failed to locate library: liblwjgl*.so" (it discards the real
 * {@code UnsatisfiedLinkError}) even though the file sits right there on
 * {@code java.library.path}.
 *
 * <p>{@code libturtlefiledialogs.so} is our own launcher-side JNI helper (never
 * loaded directly by LWJGL or any mod loader — LWJGL's NFD bindings instead load
 * {@code liblwjgl_nfd.so} / {@code liblwjgl_nfd_portal.so}). Loading
 * {@code turtlefiledialogs} lazily on this system classloader lets {@link #dlopenBridge}
 * and {@link #prepareSdlMainReady} execute native {@code dlopen()} /
 * {@code SDL_SetMainReady()} inside the Android app classloader linker namespace
 * across both vanilla and mod-loader SDL launches without ever touching LWJGL or
 * {@code libpojavexec} on the system classloader.
 */
public final class GameFileDialogs {
    private static volatile boolean turtleBridgeLoaded;

    private static native void nativeInstallFileDialogs();
    private static native long nativeDlopen(long filenamePtr, int mode);
    private static native boolean nativePrepareSdlMainReady();

    private GameFileDialogs() { }

    public static void premain(String agentArgs, Instrumentation inst) {
        installAgent(inst);
    }

    public static void agentmain(String agentArgs, Instrumentation inst) {
        installAgent(inst);
    }

    private static void installAgent(Instrumentation inst) {
        if (inst == null) return;
        inst.addTransformer(new LwjglDlopenTransformer(), false);
    }

    /**
     * Invoked by transformed {@code org.lwjgl.system.linux.DynamicLinkLoader.dlopen}
     * in any classloader (system, Knot, Forge Modular, etc.). Executes {@code dlopen}
     * from {@code libturtlefiledialogs.so} so bionic resolves libraries inside the
     * Android app classloader linker namespace (preserving the single ART-initialized
     * {@code libSDL3.so} instance and redirecting {@code libvulkan.so} to the launcher's
     * custom Vulkan driver handle when configured).
     */
    public static long dlopenBridge(long filenamePtr, int mode) {
        ensureTurtleBridgeLoaded();
        return nativeDlopen(filenamePtr, mode);
    }

    public static void main(String[] args) throws Throwable {
        // LWJGL's loader diagnostics print the exact paths tried and the exact
        // underlying exception for a native-load failure, where Library would
        // otherwise only report a generic cause-discarding "Failed to locate
        // library: X". But org.lwjgl.util.Debug is not free: it switches on
        // per-call validation across the bindings and a MemoryUtil allocator
        // that captures a stack trace for every native allocation - a heavy,
        // constant FPS/heat tax on the render thread. It used to be enabled
        // unconditionally here (left over from native-load crash hunting);
        // now it only turns on when the launcher's renderer debug logging
        // setting passes -Dturtlelauncher.lwjglDebug=true. Plain system
        // properties either way - classloader-neutral, safe for every launch.
        if (Boolean.getBoolean("turtlelauncher.lwjglDebug")) {
            System.setProperty("org.lwjgl.util.Debug", "true");
            System.setProperty("org.lwjgl.util.DebugLoader", "true");
        }

        String realMainClass = System.getProperty("turtlelauncher.realMainClass");
        boolean sameClassLoader = runsOnSystemClassLoader(realMainClass);
        boolean sdlBootstrap = Boolean.getBoolean("turtlelauncher.sdlBootstrap");

        if (sameClassLoader) {
            installSystemClassLoaderNatives(sdlBootstrap);
        } else {
            // Mod-loader launch: stay away from LWJGL and libpojavexec entirely
            // (see class doc). For GLFW launches, the loader's own GLFW copy loads
            // libpojavexec/LWJGL natives in the child classloader; for SDL launches
            // (MC 26.3+), LwjglDlopenTransformer routes DynamicLinkLoader.dlopen
            // through dlopenBridge() without touching any LWJGL class here.
            System.err.println("TurtleLauncher: " + realMainClass
                + " loads the game in a child classloader; leaving LWJGL natives "
                + "for that classloader to load.");
        }

        if (sdlBootstrap) {
            prepareSdlMainReady();
        }

        if (realMainClass == null || realMainClass.isEmpty()) {
            throw new IllegalStateException("Missing game main class");
        }
        try {
            Class.forName(realMainClass).getMethod("main", String[].class).invoke(null, (Object) args);
        } catch (InvocationTargetException error) {
            throw error.getCause();
        }
    }

    /**
     * Marks SDL3's main-ready flag directly via JNI on the already-loaded ART
     * {@code libSDL3.so} instance, without touching {@code org.lwjgl.sdl.SDLMain}
     * (which would trigger {@code org.lwjgl.system.Library.<clinit>} and poison
     * {@code liblwjgl.so} on the system classloader before Knot/Forge starts).
     */
    public static void prepareSdlMainReady() {
        try {
            ensureTurtleBridgeLoaded();
            if (nativePrepareSdlMainReady()) {
                System.out.println("TurtleSDL3: SDL_SetMainReady applied via native bridge (classloader-clean)");
            } else {
                System.err.println("TurtleSDL3: nativePrepareSdlMainReady could not resolve libSDL3.so/SDL_SetMainReady");
            }
        } catch (Throwable error) {
            System.err.println("TurtleSDL3: failed to prepare SDL_SetMainReady: " + error);
        }
    }

    private static void ensureTurtleBridgeLoaded() {
        if (turtleBridgeLoaded) return;
        synchronized (GameFileDialogs.class) {
            if (turtleBridgeLoaded) return;
            System.loadLibrary("turtlefiledialogs");
            turtleBridgeLoaded = true;
        }
    }

    /**
     * True only when the game's LWJGL classes will be loaded by this same system
     * classloader - i.e. an unmodified vanilla entry point. Everything else
     * (Fabric/Quilt {@code KnotClient}, Forge/NeoForge {@code BootstrapLauncher},
     * {@code net.minecraft.launchwrapper.Launch}, unknown mains) re-loads the game
     * in a child classloader and must return false. Defaulting unknown mains to
     * false is the fail-safe direction: the worst case is losing the TinyFD dialog
     * overrides below, never a poisoned native library.
     */
    private static boolean runsOnSystemClassLoader(String realMainClass) {
        return "net.minecraft.client.main.Main".equals(realMainClass)
            || "net.minecraft.client.Minecraft".equals(realMainClass);
    }

    /**
     * Vanilla-only early native setup, correct here solely because the game shares
     * this classloader.
     *
     * <p>Note on {@code libpojavexec}: its guest {@code JNI_OnLoad} unconditionally
     * looks up {@code org/lwjgl/glfw/GLFW} (without null checks). On GLFW launches
     * ({@code !sdlBootstrap}) that caches this classloader's {@code GLFW} class for
     * the input bridge; on vanilla SDL launches ({@code sdlBootstrap}) {@code GLFW}
     * is unused and version-mismatched against {@code lwjgl-3.4.3+}, while
     * {@link LwjglDlopenTransformer} already handles the {@code DynamicLinkLoader.dlopen}
     * hook, so {@code libpojavexec} is intentionally skipped for SDL launches.
     */
    private static void installSystemClassLoaderNatives(boolean sdlBootstrap) {
        try {
            if (!sdlBootstrap) {
                System.loadLibrary("pojavexec");
            }
            ensureTurtleBridgeLoaded();
            nativeInstallFileDialogs();
        } catch (UnsatisfiedLinkError error) {
            System.err.println("TurtleFileDialogs: native bridge unavailable: " + error);
        }
        preloadLwjglCoreLibrary();
    }

    /**
     * Vanilla-only diagnostic aid (same-classloader launches): loads the LWJGL core
     * library (named by -Dorg.lwjgl.libname) by absolute path up front, so if it is
     * genuinely missing/unloadable the log shows the real path tried and the real
     * UnsatisfiedLinkError instead of LWJGL Library's cause-discarding "Failed to
     * locate library". This must never run for child-classloader launches: the
     * System.load would bind the library to the system classloader and the game
     * classloader's own load would then fail with "already loaded in another
     * classloader" - the exact crash the runsOnSystemClassLoader gate prevents.
     */
    private static void preloadLwjglCoreLibrary() {
        String libName = System.getProperty("org.lwjgl.libname", "lwjgl");
        String fileName = "lib" + libName + ".so";
        String libraryPath = System.getProperty("java.library.path", "");
        System.err.println("TurtleLauncher: looking for " + fileName + " on java.library.path=" + libraryPath);
        for (String dir : libraryPath.split(File.pathSeparator)) {
            if (dir.isEmpty()) continue;
            File candidate = new File(dir, fileName);
            boolean exists = candidate.isFile();
            System.err.println("TurtleLauncher:   " + candidate + " exists=" + exists);
            if (!exists) continue;
            try {
                System.load(candidate.getAbsolutePath());
                System.err.println("TurtleLauncher: preloaded " + candidate + " successfully");
                return;
            } catch (UnsatisfiedLinkError error) {
                System.err.println("TurtleLauncher: failed to preload " + candidate + ": " + error);
            }
        }
        System.err.println("TurtleLauncher: " + fileName + " not found on java.library.path (" + libraryPath
            + "); LWJGL/GLFW init will likely crash. Reinstall the app if this persists.");
    }
}
