package app.endiq.turtlelauncher.renderer.renderers

import app.endiq.turtlelauncher.renderer.RendererInterface

/**
 * Sentrix 1.0.0, built into TurtleLauncher from the upstream GPL-3.0 sources.
 * Unlike the upstream launcher plugin, this renderer does not require the Sentrix APK.
 */
object SentrixRenderer : RendererInterface {
    const val ID = "sentrix"
    const val UNIQUE_ID = "c3b111b1-3b71-4e16-b8ca-21d758f039b7"

    override fun getRendererId(): String = ID

    override fun getUniqueIdentifier(): String = UNIQUE_ID

    override fun getRendererName(): String = "Sentrix"

    override fun getRendererSummary(): String = "OpenGL ES 3.0+"

    override fun getMinMCVersion(): String = "1.17"

    override fun getDisplayMinMCVersion(): String = "1.17+"

    override fun getRendererEnv(): Lazy<Map<String, String>> = lazy {
        mapOf(
            "LIBGL_ES" to "3",
            "LIBGL_EGL" to "libsentrix.so",
            "LIBGL_NOBANNER" to "1",
            "SENTRIX_PROFILE" to "low",
            "SENTRIX_LEGACY" to "auto",
            "SENTRIX_INDEX_CACHE_KB" to "1024",
            "SENTRIX_SHADER_CACHE_KB" to "2048"
        )
    }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { emptyList() }

    override fun getRendererLibrary(): String = "libsentrix.so"

    override fun getRendererEGL(): String = "libsentrix.so"

    // Sentrix implements its own POJAV renderer backend and must not be remapped to
    // the launcher's default OpenGL ES backend.
    override fun getNativeRendererId(): String = "opengles3"
}
