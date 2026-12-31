#!/usr/bin/env python3
"""Guard the Mojo-style deferred LWJGL hook installation path."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
source = ROOT / "TurtleLauncher/src/main/jni"
hook = (source / "native_library_hook.c").read_text()
bridge = (source / "input_bridge_v3.c").read_text()
makefile = (source / "Android.mk").read_text()

assert "native_library_hook.c" in makefile
assert "installNativeLibraryLoadHook(pojav_environ->runtimeJNIEnvPtr_JRE)" in bridge
assert "if (!installNativeLibraryLoadHook" in bridge
assert 'strcmp(filename, "liblwjgl.so") == 0' in hook
assert "installLwjglDlopenHook(env);" in hook
assert "installEMUIIteratorMititgation(env);" in hook
assert "jdk/internal/loader/NativeLibraries" in hook
assert "hookedNativeLibrariesLoadJdk17" in hook
assert "hookedNativeLibrariesLoad(" in hook
assert "hookedClassLoaderNativeLibraryLoad" in hook
assert "Java_jdk_internal_loader_NativeLibraries_load" in hook
assert "original_load.jdk21(env, cls, lib, name, isBuiltin, throwExceptionIfFail)" in hook
assert "original_load.jdk17(env, cls, lib, name, isBuiltin, isJNI, throwExceptionIfFail)" in hook

print("Deferred LWJGL native-load hook checks passed")
