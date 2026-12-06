package com.endiq.turtlelauncher.renderer.renderers

import com.endiq.turtlelauncher.renderer.RendererInterface
import com.endiq.turtlelauncher.utils.path.PathManager
import java.io.File

/**
 * VirGL renderer — ported from Zalith Launcher 2's VirGLRenderer.
 * Mesa gallium virgl backend for GPU-accelerated OpenGL emulation.
 */
object VirGLRenderer : RendererInterface {
    override fun getRendererId(): String = "gallium_virgl"

    override fun getUniqueIdentifier(): String = "a3ccc1fe-de3f-4a81-8c45-2485181b63b3"

    override val mesaBased: Boolean = true

    override fun getRendererName(): String = "VirGLRenderer"

    override fun getRendererSummary(): String = "OpenGL 4.6 (GPU)"

    override fun getMaxMCVersion(): String = "26.3-snapshot-3"

    override fun getDisplayMaxMCVersion(): String = "26.2"

    override fun getRendererEnv(): Lazy<Map<String, String>> = lazy {
        mapOf(
            "VTEST_SOCKET_NAME" to File(PathManager.DIR_CACHE, ".virgl_test").absolutePath
        )
    }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { emptyList() }

    override fun getRendererLibrary(): String = "libOSMesa_2121.so"

    override fun getRendererEGL(): String = "libEGL.so"

    override fun getNativeRendererId(): String = "gallium_virgl"
}
