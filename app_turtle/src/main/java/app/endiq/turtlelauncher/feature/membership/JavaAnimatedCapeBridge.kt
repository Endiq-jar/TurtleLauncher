package app.endiq.turtlelauncher.feature.membership

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import app.endiq.turtlelauncher.feature.download.enums.ModLoader
import app.endiq.turtlelauncher.feature.download.utils.ModLoaderUtils
import app.endiq.turtlelauncher.feature.mod.ModrinthDirectApi
import app.endiq.turtlelauncher.feature.version.Version
import app.endiq.turtlelauncher.launch.starling.StarlingUtils
import app.endiq.turtlelauncher.feature.unpack.BundledCosmeticAssets
import app.endiq.turtlelauncher.Tools
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Properties
import java.util.zip.ZipFile

/**
 * Normal-Java Fabric bridge for animated capes. Open Capes is an opt-in, client-side Fabric mod;
 * it reads frame strips from config/capecreator/design.png and animates them in its cape layer.
 * The Rust runtime is deliberately not touched by this bridge.
 */
object JavaAnimatedCapeBridge {
    private const val MODRINTH_PROJECT = "open-capes"
    private const val OPEN_CAPES_ID = "capecreator"
    private const val FABRIC_API_ID = "fabric-api"
    private const val CAPE_WIDTH = 10
    private const val CAPE_HEIGHT = 16
    private const val MAX_MOD_BYTES = 48L * 1024 * 1024

    fun isJavaFabricProfile(version: Version?): Boolean {
        if (version == null || StarlingUtils.isStarlingVersion(version)) return false
        val loader = version.getVersionInfo()?.loaderInfo
            ?.firstNotNullOfOrNull { ModLoaderUtils.getModLoader(it.name) }
        return loader == ModLoader.FABRIC && !version.getVersionInfo()?.minecraftVersion.isNullOrBlank()
    }

    /** Runs on a worker thread. Installs Open Capes (and Fabric API if absent) after user consent. */
    fun installAndApply(context: Context, version: Version, cape: MembershipCape): String {
        require(isJavaFabricProfile(version)) {
            "Animated capes need a compatible Java/Fabric game profile. This profile can still use the static cape."
        }
        val mcVersion = requireNotNull(version.getVersionInfo()?.minecraftVersion)
        val mods = File(version.getGameDir(), "mods").apply { mkdirs() }

        if (!hasModId(mods, FABRIC_API_ID)) {
            installMod(mods, "fabric-api", mcVersion, FABRIC_API_ID)
        }
        if (!hasModId(mods, OPEN_CAPES_ID)) {
            installMod(mods, MODRINTH_PROJECT, mcVersion, OPEN_CAPES_ID)
        }

        writeOpenCapesDesign(context, File(version.getGameDir(), "config/capecreator"), cape)
        return "${cape.title} is set up for animated rendering in this Java/Fabric profile. Other players may not see a client-side cape. Restart the game to load the mod and cape."
    }

    /** Writes Open Capes' frame-strip format, retaining 2x/4x resolution for imported GIF designs. */
    private fun writeOpenCapesDesign(context: Context, config: File, cape: MembershipCape) {
        val frameCount = cape.frameCount.coerceIn(1, 64)
        require(cape.animationFps in setOf(1, 2, 4, 6, 8, 12, 16, 20)) {
            "${cape.title} has an unsupported cape animation speed."
        }
        val frames = if (cape.openCapesHighRes) {
            val path = "${cape.assetDirectory}/open_hq_${cape.id}.png"
            val stacked = BundledCosmeticAssets.open(context, path).use { BitmapFactory.decodeStream(it) }
                ?: error("Could not decode the high-resolution animation for ${cape.title}.")
            try {
                require(stacked.width == 20 || stacked.width == 40) {
                    "${cape.title} must use a supported 2x or 4x Open Capes frame size."
                }
                val frameHeight = stacked.width * CAPE_HEIGHT / CAPE_WIDTH
                require(stacked.height == frameHeight * frameCount) {
                    "${cape.title} has an invalid high-resolution frame strip."
                }
                List(frameCount) { index ->
                    Bitmap.createBitmap(stacked, 0, index * frameHeight, stacked.width, frameHeight)
                }
            } finally {
                stacked.recycle()
            }
        } else {
            (0 until frameCount).map { frame ->
                val name = if (frame == 0) "${cape.id}.png" else "${cape.id}_frame$frame.png"
                BundledCosmeticAssets.open(context, "${cape.assetDirectory}/$name").use { BitmapFactory.decodeStream(it) }
                    ?: error("Could not decode the cape frame ${cape.title}.")
            }
        }
        try {
            val frameWidth = frames.first().width
            val frameHeight = frames.first().height
            require(frames.all { it.width == frameWidth && it.height == frameHeight }) {
                "${cape.title} animation frames have inconsistent dimensions."
            }
            config.mkdirs()
            val strip = Bitmap.createBitmap(frameWidth, frameHeight * frames.size, Bitmap.Config.ARGB_8888)
            try {
                frames.forEachIndexed { index, bitmap ->
                    val pixels = if (cape.openCapesHighRes) {
                        require(bitmap.width in setOf(20, 40) && bitmap.height == bitmap.width * CAPE_HEIGHT / CAPE_WIDTH) {
                            "${cape.title} must use a supported 2x or 4x Open Capes animation frame."
                        }
                        IntArray(frameWidth * frameHeight).also {
                            bitmap.getPixels(it, 0, frameWidth, 0, 0, frameWidth, frameHeight)
                        }
                    } else {
                        require(bitmap.width == 64 && bitmap.height == 32) {
                            "${cape.title} must use a standard 64×32 Minecraft cape atlas."
                        }
                        IntArray(CAPE_WIDTH * CAPE_HEIGHT).also {
                            bitmap.getPixels(it, 0, CAPE_WIDTH, 1, 1, CAPE_WIDTH, CAPE_HEIGHT)
                        }
                    }
                    strip.setPixels(pixels, 0, frameWidth, 0, index * frameHeight, frameWidth, frameHeight)
                }
                preserveExistingOpenCapesDesign(config, strip)
                writePngAtomically(strip, File(config, "design.png"))
                saveCapeInOpenCapesLibrary(strip, config, cape)
                val settingsFile = File(config, "settings.properties")
                val settings = Properties().apply {
                    settingsFile.takeIf { it.isFile }?.inputStream()?.bufferedReader()?.use { load(it) }
                    setProperty("enabled", "true")
                    setProperty("fps", cape.animationFps.toString())
                    setProperty("inside", "auto")
                    setProperty("edges", "auto")
                    setProperty("current", "Turtle ${cape.title}")
                }
                val temp = File(config, "settings.properties.tmp")
                temp.outputStream().bufferedWriter().use { settings.store(it, "Turtle Launcher cape settings") }
                check(temp.renameTo(settingsFile) || (temp.copyTo(settingsFile, overwrite = true).exists() && temp.delete())) {
                    "Could not save the Java cape settings."
                }
            } finally {
                strip.recycle()
            }
        } finally {
            frames.forEach(Bitmap::recycle)
        }
    }

    /** Preserve an existing hand-made Open Capes design before replacing its active selection. */
    private fun preserveExistingOpenCapesDesign(config: File, replacement: Bitmap) {
        val design = File(config, "design.png")
        if (!design.isFile) return
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(design.absolutePath, bounds)
        val existing = if (bounds.outWidth == replacement.width && bounds.outHeight == replacement.height) {
            BitmapFactory.decodeFile(design.absolutePath)
        } else null
        val sameDesign = existing?.let { bitmap ->
            try {
                val pixels = IntArray(replacement.width * replacement.height)
                val newPixels = IntArray(pixels.size)
                bitmap.getPixels(pixels, 0, replacement.width, 0, 0, replacement.width, replacement.height)
                replacement.getPixels(newPixels, 0, replacement.width, 0, 0, replacement.width, replacement.height)
                pixels.contentEquals(newPixels)
            } finally {
                bitmap.recycle()
            }
        } ?: false
        if (sameDesign) return

        val saved = File(config, "saved").apply { mkdirs() }
        val backupName = "User design backup ${System.currentTimeMillis()}"
        design.copyTo(File(saved, "$backupName.png"), overwrite = false)
        File(config, "settings.properties").takeIf { it.isFile }?.let { source ->
            source.copyTo(File(saved, "$backupName.properties"), overwrite = false)
        }
    }

    private fun saveCapeInOpenCapesLibrary(strip: Bitmap, config: File, cape: MembershipCape) {
        val saved = File(config, "saved").apply { mkdirs() }
        val safeTitle = "Turtle ${cape.title}".replace(Regex("[^A-Za-z0-9 _-]"), "").take(48)
        writePngAtomically(strip, File(saved, "$safeTitle.png"))
        val properties = Properties().apply {
            setProperty("fps", cape.animationFps.toString())
            setProperty("inside", "auto")
            setProperty("edges", "auto")
        }
        File(saved, "$safeTitle.properties").outputStream().bufferedWriter().use {
            properties.store(it, "Turtle Launcher animated cape")
        }
    }

    private fun writePngAtomically(bitmap: Bitmap, destination: File) {
        val temp = File(destination.parentFile, destination.name + ".tmp")
        FileOutputStream(temp).use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "Could not encode cape texture." }
            output.fd.sync()
        }
        check(temp.renameTo(destination) || (temp.copyTo(destination, overwrite = true).exists() && temp.delete())) {
            "Could not replace ${destination.name}."
        }
    }

    private fun installMod(mods: File, slug: String, mcVersion: String, expectedModId: String) {
        val version = ModrinthDirectApi.findCompatibleVersion(slug, mcVersion, ModLoader.FABRIC)
            ?: throw IllegalStateException("No $slug build is available for Minecraft $mcVersion on Fabric.")
        val primary = ModrinthDirectApi.primaryFileOf(version)
            ?: throw IllegalStateException("Modrinth did not provide a downloadable $slug file.")
        val url = primary.get("url")?.takeIf { it.isJsonPrimitive }?.asString
            ?.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: throw IllegalStateException("Modrinth returned no secure download link for $slug.")
        val name = primary.get("filename")?.takeIf { it.isJsonPrimitive }?.asString
            ?: "$slug.jar"
        require(name.endsWith(".jar", ignoreCase = true) && File(name).name == name &&
            '/' !in name && '\\' !in name && name != "." && name != ".."
        ) {
            "Modrinth returned an unsafe mod filename."
        }

        val target = File(mods, name)
        val partial = File(mods, "$name.turtle-download")
        runCatching { partial.delete() }
        try {
            ModrinthDirectApi.downloadTo(url, partial)
            require(partial.isFile && partial.length() in 1L..MAX_MOD_BYTES) {
                "The downloaded $slug file is empty or too large."
            }
            val expectedSha1 = primary.getAsJsonObject("hashes")?.get("sha1")
                ?.takeIf { it.isJsonPrimitive }?.asString
            if (!expectedSha1.isNullOrBlank()) {
                val actual = MessageDigest.getInstance("SHA-1").digest(partial.readBytes())
                    .joinToString("") { "%02x".format(it) }
                require(actual.equals(expectedSha1, ignoreCase = true)) { "The downloaded $slug file failed its SHA-1 check." }
            }
            require(modId(partial) == expectedModId) { "The downloaded file is not the expected $slug Fabric mod." }
            check(!target.exists()) { "A file named ${target.name} already exists in this profile's mods folder." }
            check(partial.renameTo(target) || (partial.copyTo(target).exists() && partial.delete())) {
                "Could not install $slug into the profile's mods folder."
            }
        } finally {
            partial.delete()
        }
    }

    private fun hasModId(mods: File, id: String): Boolean =
        mods.listFiles { file -> file.isFile && file.extension.equals("jar", true) }
            .orEmpty().any { modId(it) == id }

    private fun modId(file: File): String? = runCatching {
        ZipFile(file).use { zip ->
            val entry = zip.getEntry("fabric.mod.json") ?: return@use null
            zip.getInputStream(entry).bufferedReader().use { reader ->
                Tools.GLOBAL_GSON.fromJson(reader, com.google.gson.JsonObject::class.java)
                    ?.get("id")?.takeIf { it.isJsonPrimitive }?.asString
            }
        }
    }.getOrNull()

}
