package com.endiq.turtlelauncher.renderer

import com.endiq.turtlelauncher.renderer.renderers.GL4ESRenderer
import com.endiq.turtlelauncher.renderer.renderers.FreedrenoRenderer
import com.endiq.turtlelauncher.renderer.renderers.KopperZinkRenderer
import com.endiq.turtlelauncher.renderer.renderers.LTWRenderer
import com.endiq.turtlelauncher.renderer.renderers.MobileGluesRenderer
import com.endiq.turtlelauncher.renderer.renderers.NGGL4ESRenderer
import com.endiq.turtlelauncher.renderer.renderers.NWRenderer
import com.endiq.turtlelauncher.renderer.renderers.PanfrostRenderer
import com.endiq.turtlelauncher.renderer.renderers.SFPEWRenderer
import com.endiq.turtlelauncher.renderer.renderers.SentrixRenderer
import com.endiq.turtlelauncher.renderer.renderers.VirGLRenderer

/**
 * Cross-cutting renderer metadata that doesn't belong on [RendererInterface] itself —
 * compatibility plugins don't have it, and it's about how renderers relate to each other
 * (recommendation badge), not any one renderer's own behavior.
 *
 * Ported and updated from Zalith Launcher 2's renderer set.
 */
object RendererCatalog {
    enum class Badge { RECOMMENDED, STABLE, EXPERIMENTAL }

    data class Entry(
        /** Inclusive lower bound, e.g. "1.16.5". Null = no lower bound. */
        val minMinecraftVersion: String? = null,
        /** Inclusive upper bound, e.g. "1.21.4". Null = no upper bound. */
        val maxMinecraftVersion: String? = null,
        val badge: Badge,
        /**
         * Whether shader packs (Iris/OptiFine-style) actually render under this renderer.
         * Mesa gallium backends (VirGL, Kopper Zink, MobileGlues) support shaders.
         */
        val supportsShaderPacks: Boolean = false,
        /**
         * True only where the renderer is an Android OpenGL translation layer.
         */
        val usesAndroidOpenGlTranslationLayer: Boolean = false
    )

    private val entries: Map<String, Entry> = mapOf(
        GL4ESRenderer.getRendererId() to Entry(
            maxMinecraftVersion = "1.21.4",
            badge = Badge.STABLE,
            usesAndroidOpenGlTranslationLayer = true
        ),
        NGGL4ESRenderer.getRendererId() to Entry(
            maxMinecraftVersion = "26.4",
            badge = Badge.STABLE,
            usesAndroidOpenGlTranslationLayer = true
        ),
        LTWRenderer.ID to Entry(
            badge = Badge.STABLE,
            supportsShaderPacks = true,
            usesAndroidOpenGlTranslationLayer = true
        ),
        MobileGluesRenderer.ID to Entry(
            badge = Badge.RECOMMENDED,
            supportsShaderPacks = true
        ),
        NWRenderer.ID to Entry(badge = Badge.EXPERIMENTAL),
        VirGLRenderer.getRendererId() to Entry(
            maxMinecraftVersion = "26.4",
            badge = Badge.EXPERIMENTAL,
            supportsShaderPacks = true
        ),
        KopperZinkRenderer.getRendererId() to Entry(
            maxMinecraftVersion = "26.4",
            badge = Badge.STABLE,
            supportsShaderPacks = true
        ),
        FreedrenoRenderer.getRendererId() to Entry(
            maxMinecraftVersion = "26.4",
            badge = Badge.EXPERIMENTAL
        ),
        PanfrostRenderer.getRendererId() to Entry(
            maxMinecraftVersion = "1.21.4",
            badge = Badge.EXPERIMENTAL
        ),
        SFPEWRenderer.ID to Entry(
            badge = Badge.EXPERIMENTAL,
            usesAndroidOpenGlTranslationLayer = true
        ),
        SentrixRenderer.ID to Entry(
            minMinecraftVersion = "1.17",
            badge = Badge.STABLE,
            usesAndroidOpenGlTranslationLayer = true
        )
    )

    fun get(rendererId: String): Entry? = entries[rendererId]

    fun supportsShaderPacks(rendererId: String): Boolean = entries[rendererId]?.supportsShaderPacks ?: false

    fun usesAndroidOpenGlTranslationLayer(rendererId: String): Boolean =
        entries[rendererId]?.usesAndroidOpenGlTranslationLayer ?: false
}
