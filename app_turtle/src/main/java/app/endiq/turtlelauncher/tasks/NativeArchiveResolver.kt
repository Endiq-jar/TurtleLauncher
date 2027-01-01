package app.endiq.turtlelauncher.tasks

import java.net.URI

/** Resolves the Android-native AAR that accompanies a metadata-declared JNA artifact. */
internal object NativeArchiveResolver {
    data class Artifact(val path: String, val url: String)

    /**
     * Mojang's JNA artifact is versioned in the version JSON and can live on a repository other
     * than Maven Central (notably the `*-mojang` builds). Reuse the metadata URL's repository and
     * change only its artifact extension; use the library repository URL only when no artifact URL
     * was supplied. Never guess a fixed Maven host for a version-specific artifact.
     */
    @JvmStatic
    fun resolve(
        artifactPath: String?,
        artifactUrl: String?,
        repositoryUrl: String?,
    ): Artifact {
        val jarPath = artifactPath?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("JNA metadata does not include an artifact path")
        require(!jarPath.startsWith('/') && jarPath.split('/').none { it == ".." || it == "." }) {
            "JNA metadata contains an unsafe artifact path"
        }
        require(jarPath.endsWith(".jar", ignoreCase = true)) {
            "JNA metadata artifact is not a JAR: $jarPath"
        }
        val aarPath = jarPath.dropLast(4) + ".aar"
        val declaredUrl = artifactUrl?.takeIf { it.isNotBlank() }
        val aarUrl = if (declaredUrl != null) {
            val uri = URI(declaredUrl)
            require(uri.scheme == "https" || uri.scheme == "http") { "Unsupported JNA artifact URL" }
            require(uri.path?.endsWith(".jar", ignoreCase = true) == true) {
                "JNA metadata URL does not end in .jar: $declaredUrl"
            }
            URI(uri.scheme, uri.userInfo, uri.host, uri.port,
                uri.path.dropLast(4) + ".aar", uri.query, uri.fragment).toASCIIString()
        } else {
            val base = repositoryUrl?.takeIf { it.isNotBlank() } ?: "https://libraries.minecraft.net/"
            URI(base.trimEnd('/') + "/" + aarPath).toASCIIString()
        }
        return Artifact(aarPath, aarUrl)
    }
}
