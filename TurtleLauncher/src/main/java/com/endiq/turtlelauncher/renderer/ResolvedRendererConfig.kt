package com.endiq.turtlelauncher.renderer

/**
 * Resolved renderer configuration for a launch session.
 *
 * Ported concept from Zalith Launcher 2's ResolvedRendererConfig, simplified
 * for TurtleLauncher's infrastructure.
 */
data class ResolvedRendererConfig(
    /** Environment variables to merge into the renderer's launch environment. */
    val environment: Map<String, String> = emptyMap(),
    /** Whether the SFPEW compatibility layer is enabled. */
    val sfpewLayerEnabled: Boolean? = null,
    /** JSON-serializable fields written to renderer-specific config files. */
    val jsonFields: Map<String, Any> = emptyMap()
)
