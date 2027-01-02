package app.endiq.turtlelauncher.tasks

import app.endiq.turtlelauncher.utils.maven.MavenName
import app.endiq.turtlelauncher.value.DependentLibrary
import app.endiq.turtlelauncher.value.LibraryArtifact

/**
 * Selects the Android-capable LWJGL 3.4.3 artifacts for Mojang's 26.3/26.4
 * `*-mojang` LWJGL coordinates. The desktop Mojang builds are not the same
 * Android-targeted set required by SDL launches. MojoLauncher applies the same
 * coordinate substitution in its published 26.4-pre2 substitutions catalog;
 * this table records only module coordinates, checksums and release URLs (no
 * MojoLauncher source is copied).
 *
 * Source catalog: https://github.com/MojoLauncher/MojoLauncher/tree/v3_openjdk
 * Android builds: https://github.com/MojoLauncher/unilwjgl3-builder/releases/tag/v3.4.3-r6
 */
object MojangLwjglCompat {
    data class Artifact(
        val coordinate: String,
        val path: String,
        val sha1: String,
        val size: Int,
        val url: String,
    )

    private const val VERSION = "3.4.3"
    private const val RELEASE = "https://github.com/MojoLauncher/unilwjgl3-builder/releases/download/v3.4.3-r6"

    // SHA-1 and byte sizes are from the matching published release manifest.
    private val artifacts = mapOf(
        "lwjgl" to Artifact("org.lwjgl:lwjgl:$VERSION", "org/lwjgl/lwjgl/$VERSION/lwjgl-$VERSION.jar", "03bb9e0f4274dc711de74c8516b14430c94063ef", 944809, "$RELEASE/lwjgl-$VERSION.jar"),
        "lwjgl-freetype" to Artifact("org.lwjgl:lwjgl-freetype:$VERSION", "org/lwjgl/lwjgl-freetype/$VERSION/lwjgl-freetype-$VERSION.jar", "e4c10b5b2555d19bb5fd67dfeaccb85ac51198b5", 469925, "$RELEASE/lwjgl-freetype-$VERSION.jar"),
        "lwjgl-jemalloc" to Artifact("org.lwjgl:lwjgl-jemalloc:$VERSION", "org/lwjgl/lwjgl-jemalloc/$VERSION/lwjgl-jemalloc-$VERSION.jar", "54004cbc0d60da680a6f9e9de148b8999d68943c", 39399, "$RELEASE/lwjgl-jemalloc-$VERSION.jar"),
        "lwjgl-openal" to Artifact("org.lwjgl:lwjgl-openal:$VERSION", "org/lwjgl/lwjgl-openal/$VERSION/lwjgl-openal-$VERSION.jar", "7eb4d79999a0481e1ed999a07457b595934784c2", 146864, "$RELEASE/lwjgl-openal-$VERSION.jar"),
        "lwjgl-opengl" to Artifact("org.lwjgl:lwjgl-opengl:$VERSION", "org/lwjgl/lwjgl-opengl/$VERSION/lwjgl-opengl-$VERSION.jar", "524d805805e76003be58fefe0b2b9d86aa27c662", 956018, "$RELEASE/lwjgl-opengl-$VERSION.jar"),
        "lwjgl-sdl" to Artifact("org.lwjgl:lwjgl-sdl:$VERSION", "org/lwjgl/lwjgl-sdl/$VERSION/lwjgl-sdl-$VERSION.jar", "f5b6ed7c6abade3b9f4c66869ec4012c1b421dc0", 998483, "$RELEASE/lwjgl-sdl-$VERSION.jar"),
        "lwjgl-shaderc" to Artifact("org.lwjgl:lwjgl-shaderc:$VERSION", "org/lwjgl/lwjgl-shaderc/$VERSION/lwjgl-shaderc-$VERSION.jar", "fe834170fbd7cd33b4e7d0f6df8fdc4c3f29077c", 147082, "$RELEASE/lwjgl-shaderc-$VERSION.jar"),
        "lwjgl-spng" to Artifact("org.lwjgl:lwjgl-spng:$VERSION", "org/lwjgl/lwjgl-spng/$VERSION/lwjgl-spng-$VERSION.jar", "fbff8af075ebe082fffe79fd4eaaa52197fcbb48", 116943, "$RELEASE/lwjgl-spng-$VERSION.jar"),
        "lwjgl-spvc" to Artifact("org.lwjgl:lwjgl-spvc:$VERSION", "org/lwjgl/lwjgl-spvc/$VERSION/lwjgl-spvc-$VERSION.jar", "585b2acc192bf3f4cfb8c77c7ea52e8cc618b6f4", 143450, "$RELEASE/lwjgl-spvc-$VERSION.jar"),
        "lwjgl-stb" to Artifact("org.lwjgl:lwjgl-stb:$VERSION", "org/lwjgl/lwjgl-stb/$VERSION/lwjgl-stb-$VERSION.jar", "53a84cd9de0b86177cddc303ce113d430c67dd3d", 139351, "$RELEASE/lwjgl-stb-$VERSION.jar"),
        "lwjgl-vma" to Artifact("org.lwjgl:lwjgl-vma:$VERSION", "org/lwjgl/lwjgl-vma/$VERSION/lwjgl-vma-$VERSION.jar", "c3b89792403ac7b2a007a3b1737eca735d60711b", 106689, "$RELEASE/lwjgl-vma-$VERSION.jar"),
        "lwjgl-vulkan" to Artifact("org.lwjgl:lwjgl-vulkan:$VERSION", "org/lwjgl/lwjgl-vulkan/$VERSION/lwjgl-vulkan-$VERSION.jar", "ee80efb2684917197f29ec60ba595158a16d77e4", 9061040, "$RELEASE/lwjgl-vulkan-$VERSION.jar"),
    )

    /** Resolve only named LWJGL Java artifacts; desktop classifier coordinates are never remapped. */
    @JvmStatic
    fun resolve(coordinate: String?): Artifact? {
        if (coordinate == null) return null
        val parts = coordinate.split(':')
        if (parts.size != 3 || parts[0] != "org.lwjgl") return null
        val version = parts[2]
        if (version != "3.4.3-mojang" &&
            !version.startsWith("3.4.3-mojang-")
        ) return null
        return artifacts[parts[1]]
    }

    /** Replace Mojang's desktop artifact metadata with the Android LWJGL release metadata. */
    @JvmStatic
    fun apply(library: DependentLibrary): Boolean {
        val replacement = resolve(library.name?.toString()) ?: return false
        val artifact = library.downloads?.artifact ?: LibraryArtifact().also {
            library.downloads = DependentLibrary.LibraryDownloads(it)
        }
        val parts = replacement.coordinate.split(":")
        library.name = MavenName(parts[0], parts[1], parts[2])
        artifact.path = replacement.path
        artifact.sha1 = replacement.sha1
        artifact.size = replacement.size
        artifact.url = replacement.url
        return true
    }
}
