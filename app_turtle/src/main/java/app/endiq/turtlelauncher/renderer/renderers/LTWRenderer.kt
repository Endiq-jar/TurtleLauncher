package app.endiq.turtlelauncher.renderer.renderers

import app.endiq.turtlelauncher.renderer.RendererInterface

/**
 * Large Thin Wrapper (LTW), bundled for every Android ABI in jniLibs.
 * LTW wraps the system EGL provider and translates desktop OpenGL calls to GLES.
 */
object LTWRenderer : RendererInterface {
    const val ID = "ltw"
    const val UNIQUE_ID = "30295681-41cf-441b-9e9d-6d9490da9b07"

    override fun getRendererId(): String = ID

    override fun getUniqueIdentifier(): String = UNIQUE_ID

    override fun getRendererName(): String = "LTW"

    override fun getRendererSummary(): String = "OpenGL 3.3 (GLES translation)"

    override fun getRendererEnv(): Lazy<Map<String, String>> = lazy { emptyMap() }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { emptyList() }

    override fun getRendererLibrary(): String = "libltw.so"

    // SDL needs the complete EGL API (eglGetDisplay/eglInitialize as well as context
    // functions). LTW only wraps selected EGL calls, so keep SDL on Android's EGL and
    // load LTW separately through SDL_OPENGL_LIBRARY / org.lwjgl.opengl.libname.
    override fun getRendererEGL(): String = "libEGL.so"

    // The launcher still creates a GLES context; LTW translates desktop OpenGL calls
    // on top of the system EGL provider.
    override fun getNativeRendererId(): String = "opengles"
}
