package app.endiq.turtlelauncher.renderer

/**
 * Launcher renderer implementation.
 *
 * Ported from Zalith Launcher 2's RendererInterface with extended metadata
 * (Mesa-based flag, Zink driver override, SFPEW support, MC version ranges).
 */
interface RendererInterface {
    /**
     * Get the renderer id.
     */
    fun getRendererId(): String

    /**
     * Get the unique renderer id.
     */
    fun getUniqueIdentifier(): String

    /**
     * Whether the renderer is based on Mesa gallium.
     */
    val mesaBased: Boolean get() = false

    /**
     * Whether the renderer depends on the Mesa zink driver and needs
     * driver-selection and desktop GL version overrides at launch time.
     */
    val needsZinkDriverOverride: Boolean get() = false

    /**
     * Whether the renderer supports the SimpleFPEWrapper compatibility layer by default.
     */
    fun supportsSfpewByDefault(): Boolean = false

    /**
     * Get the renderer name.
     */
    fun getRendererName(): String

    /**
     * Get the renderer summary (e.g. OpenGL version).
     */
    fun getRendererSummary(): String? = null

    /**
     * Get the minimum compatible Minecraft version, or null for no lower bound.
     */
    fun getMinMCVersion(): String? = null

    /**
     * Get the minimum compatible Minecraft version (config-aware).
     */
    fun getMinMCVersion(config: ResolvedRendererConfig?): String? = getMinMCVersion()

    /**
     * Get the maximum compatible Minecraft version, or null for no upper bound.
     */
    fun getMaxMCVersion(): String? = null

    /**
     * Get the maximum compatible Minecraft version (config-aware).
     */
    fun getMaxMCVersion(config: ResolvedRendererConfig?): String? = getMaxMCVersion()

    /**
     * Get the display minimum MC version.
     */
    fun getDisplayMinMCVersion(): String? = getMinMCVersion()

    /**
     * Get the display minimum MC version (config-aware).
     */
    fun getDisplayMinMCVersion(config: ResolvedRendererConfig?): String? = getMinMCVersion(config)

    /**
     * Get the display maximum MC version.
     */
    fun getDisplayMaxMCVersion(): String? = getMaxMCVersion()

    /**
     * Get the display maximum MC version (config-aware).
     */
    fun getDisplayMaxMCVersion(config: ResolvedRendererConfig?): String? = getMaxMCVersion(config)

    /**
     * Get the renderer environment variables.
     */
    fun getRendererEnv(): Lazy<Map<String, String>>

    /**
     * Build environment variables for a resolved launch configuration. Renderers that
     * support per-launch options can override this; others use the supplied environment.
     */
    fun getConfiguredEnv(config: ResolvedRendererConfig): Map<String, String> = config.environment

    /**
     * Get the libraries that need dlopen.
     */
    fun getDlopenLibrary(): Lazy<List<String>>

    /**
     * Get the renderer libraries.
     */
    fun getRendererLibrary(): String

    /**
     * Get the EGL name.
     */
    fun getRendererEGL(): String? = null

    /**
     * The native renderer identifier string sent to turtleexec.so's native environment
     * (POJAV_RENDERER). Defaults to [getRendererId].
     */
    fun getNativeRendererId(): String = getRendererId()
}
