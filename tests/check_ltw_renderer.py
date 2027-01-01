#!/usr/bin/env python3
"""Static regression checks for the bundled LTW renderer integration."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
source_root = ROOT / "TurtleLauncher/src/main"
renderer = (source_root / "java/com/endiq/turtlelauncher/renderer/renderers/LTWRenderer.kt").read_text()
registry = (source_root / "java/com/endiq/turtlelauncher/renderer/Renderers.kt").read_text()
catalog = (source_root / "java/com/endiq/turtlelauncher/renderer/RendererCatalog.kt").read_text()
launch = (source_root / "java/com/endiq/turtlelauncher/launch/LaunchGame.kt").read_text()
manager = (source_root / "java/com/endiq/turtlelauncher/ui/fragment/settings/RendererManagerFragment.kt").read_text()
jre_utils = (source_root / "java/net/endiq/launcher/utils/JREUtils.java").read_text()

assert 'const val ID = "ltw"' in renderer
assert 'override fun getRendererLibrary(): String = "libltw.so"' in renderer
assert 'override fun getRendererEGL(): String = "libEGL.so"' in renderer, (
    "SDL needs Android's full EGL implementation; LTW only wraps selected EGL calls"
)
assert 'override fun getNativeRendererId(): String = "opengles"' in renderer
assert 'envMap.put("SDL_EGL_LIBRARY", resolveSdlEglLibrary(eglLibraryName))' in jre_utils
assert '"libEGL.so".equals(eglLibraryName)' in jre_utils, (
    "System EGL must stay a soname instead of being prefixed with the app native directory"
)
assert 'envMap.put("SDL_OPENGL_LIBRARY", sdlGraphicsLib)' in jre_utils
sdl_hook = (source_root / "jni/sdlhook/sdl_hook.c").read_text()
assert 'strcmp(base != NULL ? base + 1 : library, "libltw.so") == 0' in sdl_hook
assert 'dlopen("libltw.so", RTLD_NOW | RTLD_LOCAL)' in sdl_hook
for symbol in ("eglCreateContext", "eglDestroyContext", "eglMakeCurrent", "eglGetProcAddress"):
    assert f'dlsym(sLtwHandle, "{symbol}")' in sdl_hook, f"LTW {symbol} wrapper must be routed"
for symbol in ("eglChooseConfig", "eglSwapBuffers"):
    assert f'if (strcmp(name, "{symbol}") == 0)' in sdl_hook, f"SDL must retain system EGL {symbol} routing"
assert 'return injectEglProxy(name, sOrigEglGetProcAddress(name));' in sdl_hook
assert "LTWRenderer," in registry
assert "LTWRenderer.ID to Entry(" in catalog
assert "supportsShaderPacks = true" in catalog.split("LTWRenderer.ID to Entry(", 1)[1].split("),", 1)[0]
assert "usesAndroidOpenGlTranslationLayer = true" in catalog.split("LTWRenderer.ID to Entry(", 1)[1].split("),", 1)[0]
fallback_policy = (source_root / "java/com/endiq/turtlelauncher/launch/PowerVrRendererFallbackPolicy.kt").read_text()
assert "PowerVrRendererFallbackPolicy.select(" in launch
assert "LTWRenderer.UNIQUE_ID in compatibleRendererIds" in fallback_policy, (
    "PowerVR GLES renderer failures should prefer the verified LTW build"
)
assert "KopperZinkRenderer.getUniqueIdentifier() in compatibleRendererIds" in fallback_policy, (
    "Kopper Zink is only a secondary fallback when LTW isn't available"
)
assert "NGGL4ESRenderer.getUniqueIdentifier()" not in launch
assert '"ltw" in name' in manager, "bundled LTW should suppress the obsolete plugin download card"

for abi in ("arm64-v8a", "armeabi-v7a", "x86", "x86_64"):
    library = source_root / f"jniLibs/{abi}/libltw.so"
    assert library.is_file() and library.stat().st_size > 0, f"Missing LTW native library for {abi}"

print("Bundled LTW renderer integration checks passed")
