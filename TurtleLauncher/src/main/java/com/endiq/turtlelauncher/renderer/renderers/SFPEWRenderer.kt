package com.endiq.turtlelauncher.renderer.renderers

import com.endiq.turtlelauncher.renderer.RendererInterface
import com.endiq.turtlelauncher.renderer.mobileglues.MobileGluesSettings
import java.io.File

/**
 * SFPEW / SimpleFPEWrapper renderer — retained from original TurtleLauncher.
 * TeamPojavLauncher's SFPEW/MobileGlues chain.
 */
class SFPEWRenderer : RendererInterface {
    companion object {
        const val ID = "SFPEW"
    }

    @Volatile
    private var angelica = false

    fun prepareForGame(directory: File) {
        angelica = File(directory, "mods").listFiles()?.any {
            it.isFile && it.extension.equals("jar", true) && it.name.contains("angelica", true)
        } == true
    }

    override fun getRendererId(): String = ID

    override fun getNativeRendererId(): String = "opengles"

    override fun getUniqueIdentifier(): String = "0fed5da3-0eb4-4c45-99e2-1d88f50dbef2"

    override fun getRendererName(): String = "SFPEW / MobileGlues"

    override fun getRendererSummary(): String = "OpenGL ES 2.0 (FPE Wrapper)"

    override fun getRendererEnv(): Lazy<Map<String, String>> = lazy {
        mapOf("MG_DIR_PATH" to MobileGluesSettings.prepareDirectory()) +
            if (angelica) emptyMap() else mapOf("SFPEW_EGL" to "libmobileglues.so")
    }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { listOf("libmobileglues.so") }

    override fun getRendererLibrary(): String = if (angelica) "libmobileglues.so" else "libSimpleFPEWrapper.so"

    override fun getRendererEGL(): String = getRendererLibrary()
}
