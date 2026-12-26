package com.endiq.turtlelauncher.launch

import com.endiq.turtlelauncher.renderer.renderers.MobileGluesRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LegacyMinecraftCompatTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `resolveRequiredJava maps legacy and modern Minecraft versions accurately`() {
        assertEquals(25, LaunchArgs.resolveRequiredJava("26.4", 21))
        assertEquals(25, LaunchArgs.resolveRequiredJava("26.4.1", 21))
        assertEquals(25, LaunchArgs.resolveRequiredJava("26.5", 21))
        assertEquals(25, LaunchArgs.resolveRequiredJava("27.0", 21))
        assertEquals(25, LaunchArgs.resolveRequiredJava("26.3", 21))
        assertEquals(25, LaunchArgs.resolveRequiredJava("26.2", 21))
        assertEquals(21, LaunchArgs.resolveRequiredJava("1.21.11", 21))
        assertEquals(21, LaunchArgs.resolveRequiredJava("1.21.4", 21))
        assertEquals(21, LaunchArgs.resolveRequiredJava("1.21.1", 21))
        assertEquals(8, LaunchArgs.resolveRequiredJava("1.9", 8))
        assertEquals(8, LaunchArgs.resolveRequiredJava("1.8", 8))
        assertEquals(8, LaunchArgs.resolveRequiredJava("1.8.9", 8))
        assertEquals(8, LaunchArgs.resolveRequiredJava("1.7.10", 8))
        assertEquals(8, LaunchArgs.resolveRequiredJava("1.12.2", 8))
        assertEquals(8, LaunchArgs.resolveRequiredJava("1.16.4", 8))
        assertEquals(8, LaunchArgs.resolveRequiredJava("1.16.5", 8))
        assertEquals(8, LaunchArgs.resolveRequiredJava("b1.7.3", 0))
        assertEquals(8, LaunchArgs.resolveRequiredJava("20w51a", 8))
        assertEquals(17, LaunchArgs.resolveRequiredJava("21w19a", 16))
        assertEquals(17, LaunchArgs.resolveRequiredJava("1.17", 16))
        assertEquals(17, LaunchArgs.resolveRequiredJava("1.17.1", 16))
        assertEquals(17, LaunchArgs.resolveRequiredJava("1.18.2", 17))
        assertEquals(17, LaunchArgs.resolveRequiredJava("1.20.4", 17))
        assertEquals(21, LaunchArgs.resolveRequiredJava("24w14a", 21))
        assertEquals(21, LaunchArgs.resolveRequiredJava("1.20.5", 21))
        assertEquals(25, LaunchArgs.resolveRequiredJava("26.1.2", 21))
    }

    @Test
    fun `Java runtime validation accepts a compatible JVM and rejects a too-old one`() {
        assertTrue(LaunchArgs.isRuntimeCompatible(25, 25))
        assertTrue(LaunchArgs.isRuntimeCompatible(25, 26))
        assertFalse(LaunchArgs.isRuntimeCompatible(25, 21))
        assertTrue(LaunchArgs.isRuntimeCompatible(8, 8))
        assertFalse(LaunchArgs.isRuntimeCompatible(8, 17))
        assertFalse(LaunchArgs.isRuntimeCompatible(17, 0))
    }

    @Test
    fun `MobileGlues requiresFixedFunctionWrapper activates strictly below 1_17`() {
        assertTrue(MobileGluesRenderer.requiresFixedFunctionWrapper("1.0"))
        assertTrue(MobileGluesRenderer.requiresFixedFunctionWrapper("1.7.10"))
        assertTrue(MobileGluesRenderer.requiresFixedFunctionWrapper("1.8.9"))
        assertTrue(MobileGluesRenderer.requiresFixedFunctionWrapper("1.12.2"))
        assertTrue(MobileGluesRenderer.requiresFixedFunctionWrapper("1.16.4"))
        assertTrue(MobileGluesRenderer.requiresFixedFunctionWrapper("1.16.5"))
        assertTrue(MobileGluesRenderer.requiresFixedFunctionWrapper("b1.7.3"))
        assertTrue(MobileGluesRenderer.requiresFixedFunctionWrapper("a1.2.6"))
        assertTrue(MobileGluesRenderer.requiresFixedFunctionWrapper("20w51a"))

        assertFalse(MobileGluesRenderer.requiresFixedFunctionWrapper("21w10a"))
        assertFalse(MobileGluesRenderer.requiresFixedFunctionWrapper("1.17"))
        assertFalse(MobileGluesRenderer.requiresFixedFunctionWrapper("1.17.1"))
        assertFalse(MobileGluesRenderer.requiresFixedFunctionWrapper("1.20.1"))
        assertFalse(MobileGluesRenderer.requiresFixedFunctionWrapper("1.21.4"))
        assertFalse(MobileGluesRenderer.requiresFixedFunctionWrapper("26.3"))
    }

    @Test
    fun `MobileGluesRenderer switches between SFPEW layer on legacy and direct MobileGlues on 1_17+`() {
        val gameDir = tempFolder.newFolder("mc-instance")
        val renderer = MobileGluesRenderer()

        renderer.prepareForGame(gameDir, "1.12.2")
        assertEquals("libSimpleFPEWrapper.so", renderer.getRendererLibrary())
        assertEquals("libSimpleFPEWrapper.so", renderer.getRendererEGL())
        assertEquals(listOf("libmobileglues.so"), renderer.getDlopenLibrary().value)

        renderer.prepareForGame(gameDir, "1.20.4")
        assertEquals("libmobileglues.so", renderer.getRendererLibrary())
        assertEquals("libmobileglues.so", renderer.getRendererEGL())
        assertTrue(renderer.getDlopenLibrary().value.isEmpty())

        // Angelica provides its own OpenGL 3.3+ backend on 1.7.10, so SFPEW must stay off.
        val modsDir = File(gameDir, "mods").apply { mkdirs() }
        File(modsDir, "angelica-1.0.0.jar").writeBytes(ByteArray(4))
        renderer.prepareForGame(gameDir, "1.7.10")
        assertEquals("libmobileglues.so", renderer.getRendererLibrary())
        assertEquals("libmobileglues.so", renderer.getRendererEGL())
    }
}
