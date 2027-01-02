package app.endiq.turtlelauncher.renderer

import app.endiq.turtlelauncher.feature.log.Logging
import app.endiq.turtlelauncher.plugins.driver.DriverPluginManager
import app.endiq.turtlelauncher.plugins.renderer.RendererPluginManager
import app.endiq.turtlelauncher.setting.AllSettings
import app.endiq.turtlelauncher.utils.path.PathManager
import app.endiq.turtlelauncher.exec.TurtleExec
import org.lwjgl.glfw.CallbackBridge
import java.io.File

/**
 * Optional native renderer helpers used alongside (not instead of) TurtleLauncher's runtime bridge.
 * All native setup is best-effort: failure leaves the existing renderer/loading path intact.
 */
object TurtleNativeRendererSupport {
    private const val TAG = "TurtleNativeRenderer"

    /** Prepare the selected renderer before TurtleLauncher preloads its GL/Vulkan libraries. */
    @JvmStatic
    fun prepareForGame() {
        if (!Renderers.isCurrentRendererValid()) return
        if (RendererPluginManager.selectedRendererPlugin != null) return

        try {
            System.loadLibrary("turtleexec")
            TurtleExec.setNativeLibraryDir(PathManager.DIR_NATIVE_LIB)
            TurtleExec.setUseBigCoreAffinity(AllSettings.bigCoreAffinity.getValue())
            TurtleExec.setDisplayParams(
                CallbackBridge.physicalWidth.coerceAtLeast(0),
                CallbackBridge.physicalHeight.coerceAtLeast(0),
                0f
            )

            val renderer = Renderers.getCurrentRenderer()
            val eglName = renderer.getRendererEGL()
            if (!eglName.isNullOrBlank()) {
                val eglPath = if (eglName.startsWith('/')) eglName else {
                    File(PathManager.DIR_NATIVE_LIB, eglName).takeIf { it.isFile }?.absolutePath ?: eglName
                }
                val prepared = TurtleExec.prepareEgl(eglPath, true, false, 0)
                Logging.i(TAG, "EGL namespace preparation ${if (prepared) "succeeded" else "was unavailable"} for $eglPath")
            }

            // Turnip/Mesa's Zink path is the only built-in renderer that asks for a
            // user-selected Vulkan implementation. Other renderers retain Android's loader.
            if (renderer.needsZinkDriverOverride) prepareVulkanDriver()
        } catch (failure: Throwable) {
            Logging.w(TAG, "Turtle native renderer setup failed; continuing with the existing runtime bridge", failure)
        }
    }

    private fun prepareVulkanDriver() {
        val driver = DriverPluginManager.getDriver()
        val driverDir = File(driver.path)
        if (!driverDir.isDirectory) {
            Logging.w(TAG, "Selected Vulkan driver directory is missing: ${driver.path}")
            return
        }

        val mainLibrary = sequenceOf(
            "libvulkan_freedreno.so",
            "libvulkan_adreno.so",
            "libvulkan.so"
        ).map { File(driverDir, it) }.firstOrNull { it.isFile }
            ?: driverDir.listFiles()?.firstOrNull {
                it.isFile && it.name.startsWith("libvulkan") && it.name.endsWith(".so")
            }

        if (mainLibrary == null) {
            Logging.i(TAG, "No standalone Vulkan driver library found in ${driverDir.absolutePath}; using the system driver")
            return
        }

        val customSearchPath = if (driverDir.canonicalFile == File(PathManager.DIR_NATIVE_LIB).canonicalFile) {
            null
        } else {
            driverDir.absolutePath
        }
        val qglConfig = File(PathManager.DIR_GAME_HOME, "qgl_config.txt")
        if (qglConfig.isFile) TurtleExec.setQglConfigPath(qglConfig.absolutePath)

        TurtleExec.configureCustomVulkanDriver(mainLibrary.name, customSearchPath)
        TurtleExec.preloadVulkan()
        Logging.i(TAG, "Configured TurtleExec Vulkan driver ${mainLibrary.absolutePath}")
    }
}
