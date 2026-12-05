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

import android.content.Context
import com.endiq.turtlelauncher.ZLApplication
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.components.AbstractUnpackTask
import com.endiq.turtlelauncher.components.InstallableItem
import com.endiq.turtlelauncher.game.multirt.RuntimesManager
import com.endiq.turtlelauncher.path.PathManager
import com.endiq.turtlelauncher.setting.launcherMMKV
import com.endiq.turtlelauncher.utils.device.Architecture
import com.endiq.turtlelauncher.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "UnpackJreTask"

/**
 * Installs a Java runtime by downloading it, instead of unpacking it from the APK.
 *
 * The bundled `assets/runtimes/jre-*` archives were removed from the repository: they cost
 * ~147 MB of APK and forced the launcher to ship every Java major for every ABI. The
 * required runtime is now fetched the first time a matching Minecraft version is launched
 * (see [RuntimeDownloader] for the version mapping) and re-checked every few days.
 *
 * Downstream nothing changed: both archives are streamed into
 * `RuntimesManager.installRuntimeBinPack`, which is the very same call the old
 * bundled-asset path made.
 */
class UnpackJreTask(
    private val context: Context,
    private val jre: Jre
) : AbstractUnpackTask() {

    private var pack: RuntimeDownloader.RuntimePack? = null
    private var isCheckFailed: Boolean = false

    init {
        runCatching {
            pack = RuntimeDownloader.pick(jre.majorVersion)
            if (pack == null) {
                Logger.warning(TAG, "No downloadable runtime for Java ${jre.majorVersion}")
                isCheckFailed = true
            }
        }.onFailure { e ->
            Logger.warning(TAG, "Failed to resolve runtime pack for ${jre.jreName}", e)
            isCheckFailed = true
        }
    }

    fun isCheckFailed() = isCheckFailed

    override suspend fun checkState(): InstallableItem.State {
        val target = pack ?: return InstallableItem.State.NOT_EXISTS

        return runCatching {
            val installed = RuntimesManager.loadInternalRuntimeVersion(jre.jreName)
            val remote = RuntimeDownloader.fetchVersion(target)
            val lastCheck = lastCheckTime()

            when {
                // Not installed yet.
                installed == null -> InstallableItem.State.NOT_STARTED
                // Installed but the CDN has a newer build.
                remote != null && remote != installed -> InstallableItem.State.PENDING
                // Installed and up to date, but due for a re-check.
                RuntimeDownloader.isUpdateDue(lastCheck) -> InstallableItem.State.PENDING
                else -> InstallableItem.State.FINISHED
            }
        }.onFailure { e ->
            Logger.error("CheckJre", "An exception occurred while detecting the Java Runtime.", e)
        }.getOrElse {
            // Could not reach the network: treat as needing attention only if not installed.
            if (RuntimesManager.loadInternalRuntimeVersion(jre.jreName) == null) {
                InstallableItem.State.NOT_STARTED
            } else {
                InstallableItem.State.FINISHED
            }
        }
    }

    override suspend fun run() {
        val target = pack ?: error("No downloadable runtime for Java ${jre.majorVersion}")
        val arch = Architecture.archAsString(ZLApplication.DEVICE_ARCHITECTURE)
        val cacheDir = File(PathManager.DIR_CACHE, "jre-download")

        runCatching {
            updateMessage(context.getString(R.string.unpack_screen_downloading_runtime, target.description))

            val version = RuntimeDownloader.fetchVersion(target)
                ?: error("Could not read runtime version for ${target.internName}")

            val (universal, platform) = RuntimeDownloader.download(
                pack = target,
                archSuffix = arch,
                cacheDir = cacheDir,
                onProgress = { percent ->
                    updateMessage(
                        context.getString(
                            R.string.unpack_screen_downloading_runtime_progress,
                            target.description,
                            percent
                        )
                    )
                }
            )

            updateMessage(context.getString(R.string.unpack_screen_unpacking_runtime, target.description))

            withContext(Dispatchers.IO) {
                universal.inputStream().use { uni ->
                    platform.inputStream().use { plat ->
                        RuntimesManager.installRuntimeBinPack(
                            universalFileInputStream = uni,
                            platformBinsInputStream = plat,
                            name = jre.jreName,
                            binPackVersion = version,
                            updateProgress = { textRes, textArgs ->
                                updateMessage(context.getString(textRes, *textArgs))
                            }
                        )
                    }
                }
                RuntimesManager.postPrepare(jre.jreName)
            }

            writeCheckTime()
            // The archives are large; do not keep them around.
            universal.delete()
            platform.delete()
        }.onFailure {
            Logger.error(TAG, "Runtime install failed for ${jre.jreName}", it)
        }.getOrThrow()
    }

    private fun lastCheckTime(): Long =
        launcherMMKV().getLong(checkTimeKey(), 0L)

    private fun writeCheckTime() {
        launcherMMKV().putLong(checkTimeKey(), System.currentTimeMillis() / 1000L).apply()
    }

    private fun checkTimeKey() = "jre_last_check_${jre.jreName}"
}
