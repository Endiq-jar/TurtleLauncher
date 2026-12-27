package net.endiq.launcher.tasks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NativeArchiveResolverTest {
    @Test
    fun `mojang build uses repository and version from metadata`() {
        val result = NativeArchiveResolver.resolve(
            "net/java/dev/jna/jna/5.19.1-mojang/jna-5.19.1-mojang.jar",
            "https://libraries.minecraft.net/net/java/dev/jna/jna/5.19.1-mojang/jna-5.19.1-mojang.jar",
            "https://libraries.minecraft.net/",
        )
        assertEquals(
            "net/java/dev/jna/jna/5.19.1-mojang/jna-5.19.1-mojang.aar",
            result.path,
        )
        assertEquals(
            "https://libraries.minecraft.net/net/java/dev/jna/jna/5.19.1-mojang/jna-5.19.1-mojang.aar",
            result.url,
        )
    }

    @Test
    fun `artifact url is authoritative even when repository root differs`() {
        val result = NativeArchiveResolver.resolve(
            "net/java/dev/jna/jna/5.13.0/jna-5.13.0.jar",
            "https://repo.maven.apache.org/maven2/net/java/dev/jna/jna/5.13.0/jna-5.13.0.jar",
            "https://libraries.minecraft.net/",
        )
        assertEquals(
            "https://repo.maven.apache.org/maven2/net/java/dev/jna/jna/5.13.0/jna-5.13.0.aar",
            result.url,
        )
    }

    @Test
    fun `rejects unsafe path and non jar artifact`() {
        assertThrows(IllegalArgumentException::class.java) {
            NativeArchiveResolver.resolve("../jna.jar", null, null)
        }
        assertThrows(IllegalArgumentException::class.java) {
            NativeArchiveResolver.resolve("jna-5.19.1.aar", null, null)
        }
    }
}
