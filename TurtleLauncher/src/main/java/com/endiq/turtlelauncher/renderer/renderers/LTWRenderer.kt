package com.endiq.turtlelauncher.renderer.renderers

import com.endiq.turtlelauncher.renderer.RendererInterface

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

    // LTW is both the GL wrapper and the EGL entry point; it loads the platform EGL
    // implementation internally unless LIBGL_EGL explicitly selects another provider.
    override fun getRendererEGL(): String = "libltw.so"

    // The launcher still creates a GLES context; LTW intercepts EGL proc lookup and
    // provides the desktop OpenGL API on top of it.
    override fun getNativeRendererId(): String = "opengles"
}
