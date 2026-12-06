package com.endiq.turtlelauncher.renderer.renderers

import com.endiq.turtlelauncher.renderer.RendererInterface

/**
 * Panfrost renderer — ported from Zalith Launcher 2's PanfrostRenderer.
 * Mesa gallium panfrost backend, optimized for Mali GPUs.
 * Max compatible up to MC 1.21.4.
 */
object PanfrostRenderer : RendererInterface {
    override fun getRendererId(): String = "gallium_panfrost"

    override fun getUniqueIdentifier(): String = "9b2808c4-11af-4c72-a9c6-94c940396475"

    override val mesaBased: Boolean = true

    override fun getRendererName(): String = "Panfrost (Mali)"

    override fun getRendererSummary(): String = "OpenGL 4.5 (Mali)"

    override fun getMaxMCVersion(): String = "1.21.4"

    override fun getDisplayMaxMCVersion(): String = "1.21.4"

    override fun getRendererEnv(): Lazy<Map<String, String>> = lazy { emptyMap() }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { emptyList() }

    override fun getRendererLibrary(): String = "libOSMesa_2300d.so"

    override fun getRendererEGL(): String = "libEGL.so"

    override fun getNativeRendererId(): String = "gallium_panfrost"
}
