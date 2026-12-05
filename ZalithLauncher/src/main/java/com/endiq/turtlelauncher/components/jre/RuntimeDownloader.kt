/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 * Based on Zalith Launcher 2, Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.endiq.turtlelauncher.components.jre

import com.endiq.turtlelauncher.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val TAG = "RuntimeDownloader"

/**
 * Downloads Java runtimes on demand instead of shipping them in the APK.
 *
 * Mirrors the 4-tier mapping used by Mojo Launcher and the old TurtleLauncher:
 *
 * | Java | Minecraft |
 * |------|-----------|
 * | 8    | 1.16.5 and below |
 * | 17   | 1.18 – 1.20.4 |
 * | 21   | 1.20.5 – 1.21.11 |
 * | 25   | 26.1 and later |
 *
 * A runtime is published as two archives under `<base>/<cdnPath>/`:
 * `universal.tar.xz` (class libraries) and `bin-<arch>.tar.xz` (the JVM binaries), plus
 * a plain-text `version`. Both archives are handed straight to
 * [com.endiq.turtlelauncher.game.multirt.RuntimesManager.installRuntimeBinPack], which is
 * the same path the old bundled-asset installer used — so nothing downstream changes.
 */
object RuntimeDownloader {

    /** CDN root. Same host the old launcher used. */
    private const val DEFAULT_DOWNLOAD_BASE = "https://mojolauncher.github.io/jre-download/"

    /** Re-check a runtime for updates at most this often. */
    private const val UPDATE_INTERVAL_SECONDS = 3L * 24L * 60L * 60L

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * A downloadable runtime.
     *
     * @param major Java major version.
     * @param internName name used inside the launcher, e.g. `Internal-17`.
     * @param cdnPath directory under [downloadBase] holding the archives.
     */
    data class RuntimePack(
        val major: Int,
        val internName: String,
        val cdnPath: String
    ) {
        val description: String
            get() = when (major) {
                8 -> "Java 8 (MC 1.16.5 and below)"
                17 -> "Java 17 (MC 1.18 - 1.20.4)"
                21 -> "Java 21 (MC 1.20.5 - 1.21.11)"
                25 -> "Java 25 (MC 26.1 and later)"
                else -> "Java $major"
            }
    }

    /** Every runtime the launcher knows how to fetch. */
    val packs: List<RuntimePack> = listOf(
        RuntimePack(8, "Internal-8", "components/jre-legacy"),
        RuntimePack(17, "Internal-17", "components/jre-new"),
        RuntimePack(21, "Internal-21", "components/jre-21"),
        RuntimePack(25, "Internal-25", "components/jre-25")
    )

    /** @return the pack for exactly [major], or the nearest higher one, or the highest. */
    fun pick(major: Int): RuntimePack? =
        packs.firstOrNull { it.major == major }
            ?: packs.filter { it.major >= major }.minByOrNull { it.major }
            ?: packs.maxByOrNull { it.major }

    /** Overridable for testing / mirrors. */
    var downloadBase: String = DEFAULT_DOWNLOAD_BASE

    /**
     * Fetches the `version` string for [pack].
     *
     * This doubles as the freshness marker: the installed runtime is considered current
     * when its stored version equals this value.
     */
    suspend fun fetchVersion(pack: RuntimePack): String? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(downloadBase + pack.cdnPath + "/version")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                response.body?.string()?.trim()
            }
        }.onFailure {
            Logger.warning(TAG, "Failed to fetch version for ${pack.internName}", it)
        }.getOrNull()
    }

    /**
     * Downloads both archives of [pack] into [cacheDir].
     *
     * @param onProgress receives a 0..100 percentage.
     * @return the two cached files, universal first.
     */
    suspend fun download(
        pack: RuntimePack,
        archSuffix: String,
        cacheDir: File,
        onProgress: (Int) -> Unit = {}
    ): Pair<File, File> = withContext(Dispatchers.IO) {
        cacheDir.mkdirs()
        val base = downloadBase + pack.cdnPath + "/"
        val universal = File(cacheDir, "${pack.internName}-universal.tar.xz")
        val platform = File(cacheDir, "${pack.internName}-bin-$archSuffix.tar.xz")

        Logger.info(TAG, "Downloading ${pack.internName} from $base")
        downloadFile(base + "universal.tar.xz", universal) { onProgress(it * 45 / 100) }
        downloadFile(base + "bin-$archSuffix.tar.xz", platform) { onProgress(45 + it * 45 / 100) }
        onProgress(90)

        universal to platform
    }

    /**
     * True when [installedVersion] is missing or older than [UPDATE_INTERVAL_SECONDS].
     *
     * The caller stores the last check time; a missing timestamp means "never checked".
     */
    fun isUpdateDue(lastCheckEpochSeconds: Long): Boolean {
        if (lastCheckEpochSeconds <= 0L) return true
        val elapsed = System.currentTimeMillis() / 1000L - lastCheckEpochSeconds
        return elapsed > UPDATE_INTERVAL_SECONDS
    }

    /**
     * Streams [url] into [target], reporting 0..100 as it goes.
     */
    private fun downloadFile(url: String, target: File, onProgress: (Int) -> Unit) {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Download failed for $url: HTTP ${response.code}")
            }
            val body = response.body ?: throw IOException("Empty body for $url")
            val total = body.contentLength()

            target.parentFile?.mkdirs()
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var written = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        written += read
                        if (total > 0) {
                            onProgress((written * 100 / total).toInt().coerceIn(0, 100))
                        }
                    }
                }
            }
        }
    }
}
