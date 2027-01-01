package app.endiq.turtlelauncher.launch

import app.endiq.turtlelauncher.renderer.renderers.KopperZinkRenderer
import app.endiq.turtlelauncher.renderer.renderers.LTWRenderer

/** Per-launch safety fallback for RenderPearl's GL-context failure on PowerVR. */
internal object PowerVrRendererFallbackPolicy {
    fun select(
        isPowerVr: Boolean,
        supportsAffectedMinecraft: Boolean,
        selectedRendererId: String,
        selectedNativeRendererId: String?,
        compatibleRendererIds: Set<String>
    ): String? {
        if (!isPowerVr || !supportsAffectedMinecraft || selectedNativeRendererId != "opengles") return null
        if (selectedRendererId == LTWRenderer.UNIQUE_ID) return null

        // Prefer LTW: its refreshed binaries have been confirmed working on this device.
        // Zink is only a secondary option if LTW isn't present for the current ABI.
        return when {
            LTWRenderer.UNIQUE_ID in compatibleRendererIds -> LTWRenderer.UNIQUE_ID
            KopperZinkRenderer.getUniqueIdentifier() in compatibleRendererIds ->
                KopperZinkRenderer.getUniqueIdentifier()
            else -> null
        }
    }
}
