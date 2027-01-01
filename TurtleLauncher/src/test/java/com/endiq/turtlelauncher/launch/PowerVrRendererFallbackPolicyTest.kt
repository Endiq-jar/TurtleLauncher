package com.endiq.turtlelauncher.launch

import com.endiq.turtlelauncher.renderer.renderers.KopperZinkRenderer
import com.endiq.turtlelauncher.renderer.renderers.LTWRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PowerVrRendererFallbackPolicyTest {
    private val allRenderers = setOf(LTWRenderer.UNIQUE_ID, KopperZinkRenderer.getUniqueIdentifier())

    @Test
    fun `PowerVR GLES renderer falls back to known-good LTW first`() {
        assertEquals(
            LTWRenderer.UNIQUE_ID,
            PowerVrRendererFallbackPolicy.select(
                isPowerVr = true,
                supportsAffectedMinecraft = true,
                selectedRendererId = "mobileglues-plugin",
                selectedNativeRendererId = "opengles",
                compatibleRendererIds = allRenderers
            )
        )
    }

    @Test
    fun `Kopper Zink is only the fallback when LTW is unavailable`() {
        assertEquals(
            KopperZinkRenderer.getUniqueIdentifier(),
            PowerVrRendererFallbackPolicy.select(
                isPowerVr = true,
                supportsAffectedMinecraft = true,
                selectedRendererId = "mobileglues-plugin",
                selectedNativeRendererId = "opengles",
                compatibleRendererIds = setOf(KopperZinkRenderer.getUniqueIdentifier())
            )
        )
    }

    @Test
    fun `leave working and unaffected renderer selections alone`() {
        assertNull(PowerVrRendererFallbackPolicy.select(
            isPowerVr = true,
            supportsAffectedMinecraft = true,
            selectedRendererId = LTWRenderer.UNIQUE_ID,
            selectedNativeRendererId = "opengles",
            compatibleRendererIds = allRenderers
        ))
        assertNull(PowerVrRendererFallbackPolicy.select(
            isPowerVr = false,
            supportsAffectedMinecraft = true,
            selectedRendererId = "mobileglues-plugin",
            selectedNativeRendererId = "opengles",
            compatibleRendererIds = allRenderers
        ))
        assertNull(PowerVrRendererFallbackPolicy.select(
            isPowerVr = true,
            supportsAffectedMinecraft = false,
            selectedRendererId = "mobileglues-plugin",
            selectedNativeRendererId = "opengles",
            compatibleRendererIds = allRenderers
        ))
        assertNull(PowerVrRendererFallbackPolicy.select(
            isPowerVr = true,
            supportsAffectedMinecraft = true,
            selectedRendererId = "desktop-renderer",
            selectedNativeRendererId = "desktopgl",
            compatibleRendererIds = allRenderers
        ))
    }
}
