package com.endiq.turtlelauncher.renderer.renderers

import com.endiq.turtlelauncher.renderer.RendererInterface

/**
 * Kopper Zink renderer — ported from Zalith Launcher 2's KopperZinkRenderer.
 * Vulkan-backed OpenGL via Mesa's zink gallium driver.
 * Requires device Vulkan support — gate availability at the call site.
 */
object KopperZinkRenderer : RendererInterface {
    override fun getRendererId(): String = "opengles3_desktopgl_zink_kopper"

    override fun getUniqueIdentifier(): String = "0fa435e2-46df-45c9-906c-b29606aaef00"

    override val mesaBased: Boolean = true

    override val needsZinkDriverOverride: Boolean = true

    override fun getRendererName(): String = "Kopper Zink"

    override fun getRendererSummary(): String = "OpenGL 4.6 (Vulkan)"

    override fun getMaxMCVersion(): String = "26.3-snapshot-3"

    override fun getDisplayMaxMCVersion(): String = "26.2"

    override fun getRendererEnv(): Lazy<Map<String, String>> = lazy {
        mapOf(
            "LIBGL_ES" to "3"
        )
    }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { emptyList() }

    override fun getRendererLibrary(): String = "libglxshim.so"

    override fun getRendererEGL(): String = "libEGL_mesa.so"

    override fun getNativeRendererId(): String = "vulkan_zink"
}
