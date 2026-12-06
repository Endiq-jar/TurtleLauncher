package com.endiq.turtlelauncher.renderer.renderers

import com.endiq.turtlelauncher.renderer.RendererInterface

/**
 * GL4ES renderer — ported from Zalith Launcher 2's GL4ESRenderer.
 * Plain GL4ES translation layer, max compatible up to MC 1.21.4.
 */
object GL4ESRenderer : RendererInterface {
    override fun getRendererId(): String = "opengles2"

    override fun getUniqueIdentifier(): String = "8b52d82d-8f6d-4d3a-a767-dc93f8b72fc7"

    override fun getRendererName(): String = "GL4ES"

    override fun getRendererSummary(): String = "OpenGL ES 2.0"

    override fun getMaxMCVersion(): String = "1.21.4"

    override fun getDisplayMaxMCVersion(): String = "1.21.4"

    override fun getRendererEnv(): Lazy<Map<String, String>> = lazy { emptyMap() }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { emptyList() }

    override fun getRendererLibrary(): String = "libgl4es_114.so"

    override fun getRendererEGL(): String = "libEGL.so"

    override fun getNativeRendererId(): String = "opengles"
}
