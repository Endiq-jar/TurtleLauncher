package com.endiq.turtlelauncher.renderer

import com.endiq.turtlelauncher.renderer.renderers.SFPEWRenderer
import com.endiq.turtlelauncher.renderer.renderers.GL4ESRenderer
import com.endiq.turtlelauncher.renderer.renderers.MobileGluesRenderer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RendererCatalogTest {
    @Test
    fun onlyExplicitlyDocumentedTranslationLayersReceiveThatClassification() {
        assertTrue(RendererCatalog.usesAndroidOpenGlTranslationLayer(GL4ESRenderer.getRendererId()))
        assertTrue(RendererCatalog.usesAndroidOpenGlTranslationLayer(SFPEWRenderer.ID))
        assertFalse(RendererCatalog.usesAndroidOpenGlTranslationLayer(MobileGluesRenderer.ID))
        assertFalse(RendererCatalog.usesAndroidOpenGlTranslationLayer("third-party-renderer"))
    }
}
