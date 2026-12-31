package com.endiq.turtlelauncher.feature.unpack

import android.content.Context
import com.endiq.turtlelauncher.feature.log.Logging
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Loads individual badge PNGs directly and extracts the compressed cape art pack once. */
object BundledCosmeticAssets {
    private const val TAG = "BundledCosmeticAssets"
    private const val STAMP = "cosmetic_assets_version"
    private const val VERSION = "5"
    private val packs = listOf("bundled_capes")

    @JvmStatic
    fun unpackIfNeeded(context: Context) {
        val root = File(context.filesDir, "cosmetic_assets")
        val stamp = File(context.filesDir, STAMP)
        if (stamp.isFile && runCatching { stamp.readText() }.getOrNull() == VERSION &&
            packs.all { File(root, it).isDirectory }
        ) return

        try {
            root.mkdirs()
            // Version 4 and earlier expanded the obsolete badges.zip into filesDir. New badge PNGs
            // are individual APK assets, so remove only that generated cache and keep cape data.
            File(root, "badges").deleteRecursively()
            packs.forEach { category -> extractPack(context, category, File(root, category)) }
            val temp = File(context.filesDir, "$STAMP.tmp")
            temp.writeText(VERSION)
            check(temp.renameTo(stamp) || (temp.copyTo(stamp, overwrite = true).exists() && temp.delete())) {
                "Could not save bundled cosmetic asset version."
            }
        } catch (error: Exception) {
            stamp.delete()
            Logging.e(TAG, "Failed to extract bundled badge and cape artwork", error)
            throw error
        }
    }

    /** Opens an extracted asset; transparently repairs a missing file for existing installations. */
    @JvmStatic
    fun open(context: Context, relativePath: String): InputStream {
        val normalized = relativePath.replace('\\', '/')
        require(!normalized.startsWith('/') && normalized.split('/').none { it == ".." }) {
            "Invalid bundled cosmetic asset path."
        }
        val category = normalized.substringBefore('/')
        require((category == "badges" || category in packs) && normalized.contains('/')) {
            "Unknown bundled cosmetic asset."
        }
        if (category == "badges") return context.applicationContext.assets.open(normalized)

        var file = File(File(context.filesDir, "cosmetic_assets"), normalized)
        if (!file.isFile) {
            extractPack(context, category, File(context.filesDir, "cosmetic_assets/$category"))
            file = File(File(context.filesDir, "cosmetic_assets"), normalized)
        }
        check(file.isFile) { "Bundled cosmetic asset is missing: $relativePath" }
        return file.inputStream()
    }

    private fun extractPack(context: Context, category: String, destination: File) {
        destination.mkdirs()
        context.assets.open("$category.zip").use { asset ->
            ZipInputStream(asset).use { zip ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val name = entry.name.replace('\\', '/')
                        require(name.isNotBlank() && !name.startsWith('/') &&
                            name.split('/').none { it == ".." } && File(name).name == name
                        ) { "Unsafe path in bundled asset archive." }
                        val output = File(destination, name)
                        FileOutputStream(output).use { stream ->
                            while (true) {
                                val count = zip.read(buffer)
                                if (count < 0) break
                                stream.write(buffer, 0, count)
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
    }
}
