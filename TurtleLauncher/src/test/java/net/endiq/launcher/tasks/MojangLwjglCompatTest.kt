package net.endiq.launcher.tasks

import net.endiq.launcher.value.DependentLibrary
import net.endiq.launcher.value.MinecraftLibraryArtifact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MojangLwjglCompatTest {
    @Test
    fun `26 4 mojang SDL module resolves to Android 3 4 3 artifact`() {
        val artifact = MojangLwjglCompat.resolve("org.lwjgl:lwjgl-sdl:3.4.3-mojang")
        assertNotNull(artifact)
        assertEquals("org.lwjgl:lwjgl-sdl:3.4.3", artifact!!.coordinate)
        assertEquals("org/lwjgl/lwjgl-sdl/3.4.3/lwjgl-sdl-3.4.3.jar", artifact.path)
        assertEquals(998483, artifact.size)
        assertEquals(
            "https://github.com/MojoLauncher/unilwjgl3-builder/releases/download/v3.4.3-r6/lwjgl-sdl-3.4.3.jar",
            artifact.url,
        )
    }

    @Test
    fun `Mojang Freetype qualifier and 26 3 modules share the matched release`() {
        assertEquals(
            "org.lwjgl:lwjgl-freetype:3.4.3",
            MojangLwjglCompat.resolve("org.lwjgl:lwjgl-freetype:3.4.3-mojang-2.15.0.3")?.coordinate,
        )
        assertEquals(
            "org.lwjgl:lwjgl:3.4.3",
            MojangLwjglCompat.resolve("org.lwjgl:lwjgl:3.4.3-mojang")?.coordinate,
        )
    }

    @Test
    fun `does not rewrite desktop classifiers unknown modules or other LWJGL versions`() {
        assertNull(MojangLwjglCompat.resolve("org.lwjgl:lwjgl:3.4.3-mojang:natives-linux"))
        assertNull(MojangLwjglCompat.resolve("org.lwjgl:lwjgl-glfw:3.4.3-mojang"))
        assertNull(MojangLwjglCompat.resolve("org.lwjgl:lwjgl:3.4.2-mojang"))
        assertNull(MojangLwjglCompat.resolve("com.example:lwjgl:3.4.3-mojang"))
    }

    @Test
    fun `library metadata is atomically redirected to Android artifact coordinates`() {
        val library = DependentLibrary().apply {
            name = "org.lwjgl:lwjgl-sdl:3.4.3-mojang"
            downloads = DependentLibrary.LibraryDownloads(MinecraftLibraryArtifact())
        }

        assertTrue(MojangLwjglCompat.apply(library))
        assertEquals("org.lwjgl:lwjgl-sdl:3.4.3", library.name)
        assertEquals("org/lwjgl/lwjgl-sdl/3.4.3/lwjgl-sdl-3.4.3.jar", library.downloads.artifact.path)
        assertEquals("f5b6ed7c6abade3b9f4c66869ec4012c1b421dc0", library.downloads.artifact.sha1)
        assertFalse(MojangLwjglCompat.apply(DependentLibrary().apply { name = "org.lwjgl:lwjgl-sdl:3.4.3" }))
    }
}
