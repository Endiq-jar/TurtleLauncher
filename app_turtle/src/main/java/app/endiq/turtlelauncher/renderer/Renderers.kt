package app.endiq.turtlelauncher.renderer

import android.content.Context
import app.endiq.turtlelauncher.feature.log.Logging
import app.endiq.turtlelauncher.renderer.renderers.FreedrenoRenderer
import app.endiq.turtlelauncher.renderer.renderers.GL4ESRenderer
import app.endiq.turtlelauncher.renderer.renderers.KopperZinkRenderer
import app.endiq.turtlelauncher.renderer.renderers.LTWRenderer
import app.endiq.turtlelauncher.renderer.renderers.MobileGluesRenderer
import app.endiq.turtlelauncher.renderer.renderers.NGGL4ESRenderer
import app.endiq.turtlelauncher.renderer.renderers.NWRenderer
import app.endiq.turtlelauncher.renderer.renderers.PanfrostRenderer
import app.endiq.turtlelauncher.renderer.renderers.SFPEWRenderer
import app.endiq.turtlelauncher.renderer.renderers.SentrixRenderer
import app.endiq.turtlelauncher.renderer.renderers.VirGLRenderer
import app.endiq.turtlelauncher.utils.path.PathManager
import app.endiq.turtlelauncher.Tools
import java.io.File

private const val TAG = "Renderers"

/**
 * Launcher renderer registry — ported from Zalith Launcher 2's Renderers.
 * Manages all built-in renderers and plugin-provided renderers.
 */
object Renderers {
    private val renderers: MutableList<RendererInterface> = mutableListOf()
    private var compatibleRenderers: Pair<RenderersList, MutableList<RendererInterface>>? = null
    private var currentRenderer: RendererInterface? = null
    private var isInitialized: Boolean = false

    fun init(reset: Boolean = false) {
        if (isInitialized && !reset) return
        isInitialized = true

        if (reset) {
            renderers.clear()
            compatibleRenderers = null
            currentRenderer = null
        }

        addRenderers(
            NGGL4ESRenderer,
            GL4ESRenderer,
            LTWRenderer,
            KopperZinkRenderer,
            MobileGluesRenderer(),
            VirGLRenderer,
            FreedrenoRenderer,
            PanfrostRenderer,
            SentrixRenderer,
            NWRenderer(),
            SFPEWRenderer()
        )
    }

    /**
     * Get all registered renderers.
     */
    fun getRenderers(): List<RendererInterface> = renderers

    /**
     * Get compatible renderers for the current device.
     */
    fun getCompatibleRenderers(context: Context): Pair<RenderersList, List<RendererInterface>> = compatibleRenderers ?: run {
        val deviceHasVulkan = Tools.checkVulkanSupport(context.packageManager)

        val compatibleRenderers1: MutableList<RendererInterface> = mutableListOf()
        renderers.forEach { renderer ->
            if (renderer.getRendererId() == KopperZinkRenderer.getRendererId() && !deviceHasVulkan) return@forEach

            if (!hasRequiredLibrary(renderer)) {
                Logging.w(TAG, "${renderer.getRendererName()} (${renderer.getRendererId()}) references a library not found in this ABI's jniLibs - excluding it from the picker")
                return@forEach
            }
            compatibleRenderers1.add(renderer)
        }

        val rendererIdentifiers: MutableList<String> = mutableListOf()
        val rendererNames: MutableList<String> = mutableListOf()
        compatibleRenderers1.forEach { renderer ->
            rendererIdentifiers.add(renderer.getUniqueIdentifier())
            rendererNames.add(renderer.getRendererName())
        }

        val rendererPair = Pair(RenderersList(rendererIdentifiers, rendererNames), compatibleRenderers1)
        compatibleRenderers = rendererPair
        rendererPair
    }

    private fun hasRequiredLibrary(renderer: RendererInterface): Boolean {
        fun exists(libName: String): Boolean =
            if (libName.startsWith("/")) File(libName).exists()
            else File(PathManager.DIR_NATIVE_LIB, libName).exists()
        if (!exists(renderer.getRendererLibrary())) return false
        if ((renderer.getRendererId() == SFPEWRenderer.ID || renderer.getRendererId() == MobileGluesRenderer.ID) &&
            (!exists("libSimpleFPEWrapper.so") || !exists("libmobileglues.so"))) return false
        renderer.getRendererEGL()?.let { eglName ->
            if (eglName != "libEGL.so" && !exists(eglName)) return false
        }
        return true
    }

    /**
     * Add multiple renderers.
     */
    fun addRenderers(vararg renderers: RendererInterface) {
        renderers.forEach { renderer ->
            addRenderer(renderer)
        }
    }

    /**
     * Add a single renderer.
     */
    fun addRenderer(renderer: RendererInterface): Boolean {
        return if (renderers.any { it.getUniqueIdentifier() == renderer.getUniqueIdentifier() }) {
            Logging.w(TAG, "The unique identifier of this renderer (${renderer.getRendererName()} - ${renderer.getUniqueIdentifier()}) conflicts with an already loaded renderer. " +
                    "Normally, this shouldn't happen. You deliberately caused this conflict, didn't you, user?")
            false
        } else {
            renderers.add(renderer)
            Logging.i(TAG, "Renderer loaded: ${renderer.getRendererName()} (${renderer.getRendererId()} - ${renderer.getUniqueIdentifier()})")
            true
        }
    }

    /**
     * Set the current renderer by unique identifier.
     */
    fun setCurrentRenderer(context: Context, uniqueIdentifier: String, retryToFirstOnFailure: Boolean = true) {
        if (!isInitialized) throw IllegalStateException("Uninitialized renderer!")
        val compatibleRenderers = getCompatibleRenderers(context).second
        currentRenderer = compatibleRenderers.find { it.getUniqueIdentifier() == uniqueIdentifier } ?: run {
            if (retryToFirstOnFailure) {
                val renderer = compatibleRenderers.firstOrNull()
                if (renderer != null) {
                    Logging.w(TAG, "Incompatible renderer $uniqueIdentifier will be replaced with ${renderer.getUniqueIdentifier()} (${renderer.getRendererName()})")
                    renderer
                } else {
                    Logging.w(TAG, "No compatible renderers are installed; renderer $uniqueIdentifier cannot be selected")
                    null
                }
            } else null
        }
    }

    fun removeRenderers(uniqueIdentifiers: Collection<String>) {
        if (uniqueIdentifiers.isEmpty()) return
        renderers.removeAll { it.getUniqueIdentifier() in uniqueIdentifiers }
        currentRenderer?.let { cur ->
            if (cur.getUniqueIdentifier() in uniqueIdentifiers) currentRenderer = null
        }
        compatibleRenderers = null
    }

    fun getCurrentRenderer(): RendererInterface {
        if (!isInitialized) throw IllegalStateException("Uninitialized renderer!")
        return currentRenderer ?: throw IllegalStateException("Current renderer not set")
    }

    fun isCurrentRendererValid(): Boolean = isInitialized && this.currentRenderer != null
}
