package com.endiq.turtlelauncher.renderer.renderers

import com.endiq.turtlelauncher.feature.log.Logging
import com.endiq.turtlelauncher.renderer.RendererInterface
import com.endiq.turtlelauncher.renderer.ResolvedRendererConfig
import com.endiq.turtlelauncher.renderer.mobileglues.MobileGluesSettings
import com.endiq.turtlelauncher.utils.path.PathManager
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

private const val TAG = "MobileGluesRenderer"

/**
 * MobileGlues renderer — ported from Zalith Launcher 2's MobileGluesRenderer.
 * OpenGL 4.0 translation layer with full config support (SFPEW layer, ANGLE,
 * multidraw, GLSL cache, FSR, extension toggles) written to config.json.
 */
class MobileGluesRenderer : RendererInterface {
    companion object {
        const val ID = "opengles3_mobileglues"
    }

    override fun getRendererId(): String = ID

    override fun getUniqueIdentifier(): String = "acaf8100-bbaf-4d68-b30d-38bf42fcd640"

    override fun supportsSfpewByDefault(): Boolean = true

    override fun getRendererName(): String = "MobileGlues"

    override fun getRendererSummary(): String = "OpenGL 4.0"

    override fun getMinMCVersion(config: ResolvedRendererConfig?): String? =
        // Without the SFPEW compatibility layer, versions before 1.17 lose FPE support
        if (config?.sfpewLayerEnabled == false) "1.17" else null

    override fun getRendererEnv(): Lazy<Map<String, String>> = lazy {
        getConfiguredEnv(ResolvedRendererConfig(
            environment = mapOf(
                "LIBGL_ES" to "3",
                "LIBGL_EGL" to "libmobileglues.so"
            ),
            sfpewLayerEnabled = true
        ))
    }

    override fun getConfiguredEnv(config: ResolvedRendererConfig): Map<String, String> {
        val mgDir = File(PathManager.DIR_FILES_PRIVATE, "mobileglues")
        writeMobileGluesConfig(mgDir, config.jsonFields)
        return config.environment + ("MG_DIR_PATH" to mgDir.absolutePath)
    }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { emptyList() }

    override fun getRendererLibrary(): String = "libmobileglues.so"

    override fun getRendererEGL(): String = "libmobileglues.so"

    override fun getNativeRendererId(): String = "opengles"

    private fun writeMobileGluesConfig(mgDir: File, fields: Map<String, Any>) {
        val managedKeysFile = File(mgDir, "launcher-keys")
        val previousKeys = if (managedKeysFile.isFile) {
            runCatching { managedKeysFile.readLines().filterTo(mutableSetOf()) { it.isNotBlank() } }
                .getOrElse {
                    Logging.w(TAG, "Failed to read the launcher-managed MobileGlues keys.")
                    emptySet()
                }
        } else emptySet()
        val currentKeys = fields.keys
        if (currentKeys.isEmpty() && previousKeys.isEmpty()) return

        val configFile = File(mgDir, "config.json")
        val oldConfig = if (configFile.isFile) {
            runCatching { configFile.readText() }.getOrNull()
        } else null
        val json = runCatching { oldConfig?.let(::JSONObject) ?: JSONObject() }.getOrElse { JSONObject() }

        runCatching {
            previousKeys.filter { it !in currentKeys }.forEach(json::remove)
            fields.forEach { (key, value) ->
                when (value) {
                    is String -> json.put(key, value)
                    is Boolean -> json.put(key, value)
                    is Int -> json.put(key, value)
                    is Double -> json.put(key, value)
                    is Float -> json.put(key, value)
                    is Long -> json.put(key, value)
                }
            }
        }.onFailure {
            Logging.w(TAG, "Failed to merge the MobileGlues configuration.")
            return
        }

        val newConfig = json.toString()
        if (newConfig != oldConfig && !writeFileAtomically(configFile, newConfig)) return
        if (currentKeys != previousKeys) {
            if (currentKeys.isEmpty()) {
                if (managedKeysFile.exists() && !managedKeysFile.delete()) {
                    Logging.w(TAG, "Failed to clear the launcher-managed MobileGlues keys.")
                }
            } else {
                writeFileAtomically(managedKeysFile, currentKeys.sorted().joinToString("\n"))
            }
        }
    }

    private fun writeFileAtomically(file: File, content: String): Boolean {
        val tmpFile = File(file.absoluteFile.parentFile, "${file.name}.tmp")
        return runCatching {
            val parent = requireNotNull(file.absoluteFile.parentFile)
            if (!parent.isDirectory) parent.mkdirs()
            FileOutputStream(tmpFile).use { stream ->
                stream.write(content.toByteArray())
                stream.fd.sync()
            }
            runCatching {
                Files.move(
                    tmpFile.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                )
            }.getOrElse {
                Files.move(tmpFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            true
        }.onFailure {
            tmpFile.delete()
            Logging.w(TAG, "Failed to write ${file.name}.")
        }.getOrDefault(false)
    }
}
