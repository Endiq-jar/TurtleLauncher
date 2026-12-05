package com.endiq.turtlelauncher.feature.social

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import com.endiq.turtlelauncher.feature.log.Logging
import com.endiq.turtlelauncher.utils.path.PathManager
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Tiny JSON-file store for the Friends feature's own data.
 *
 * Deliberately separate from the launcher settings file: social data changes far more often
 * (every message, every presence tick), is bigger (message history), and one of the files
 * holds an OAuth refresh token that should not be copied around with the settings backup.
 * Everything lives under `files/social/`.
 *
 * All methods are cheap and synchronous; they are only called from the social worker thread
 * (see [SocialRepository]) with in-memory state as the source of truth, so a failed write
 * degrades to "this session isn't persisted" instead of crashing the UI.
 */
internal object SocialStorage {
    private val gson: Gson = GsonBuilder().disableHtmlEscaping().create()
    private const val TAG = "SocialStorage"

    private fun directory(): File? = runCatching {
        File(PathManager.DIR_FILE, "social").also { directory ->
            if (!directory.isDirectory && !directory.mkdirs()) {
                error("Could not create ${directory.absolutePath}")
            }
        }
    }.getOrNull()

    private fun file(name: String): File? = directory()?.let { File(it, name) }

    fun <T> read(name: String, type: Class<T>): T? {
        val target = file(name) ?: return null
        if (!target.isFile) return null
        return runCatching { gson.fromJson(target.readText(), type) }
            .onFailure { Logging.w(TAG, "Could not read $name", it) }
            .getOrNull()
    }

    fun <T> readList(name: String, type: Class<T>): MutableList<T> {
        val target = file(name) ?: return mutableListOf()
        if (!target.isFile) return mutableListOf()
        val listType = TypeToken.getParameterized(MutableList::class.java, type).type
        return runCatching { gson.fromJson<MutableList<T>>(target.readText(), listType) }
            .onFailure { Logging.w(TAG, "Could not read $name", it) }
            .getOrNull() ?: mutableListOf()
    }

    /** Returns false on failure so security-sensitive callers can refuse to report success. */
    fun write(name: String, value: Any?): Boolean {
        val target = file(name) ?: return false
        return runCatching {
            // Write-then-rename: a process kill mid-write leaves the previous file intact
            // instead of a truncated JSON blob that can never be read again.
            val temp = File(target.parentFile, "$name.tmp")
            try {
                temp.writeText(gson.toJson(value))
                try {
                    Files.move(
                        temp.toPath(),
                        target.toPath(),
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
            } finally {
                if (temp.exists()) temp.delete()
            }
            true
        }.onFailure { Logging.w(TAG, "Could not write $name", it) }.getOrDefault(false)
    }

    fun delete(name: String): Boolean = runCatching {
        val target = file(name) ?: return@runCatching false
        !target.exists() || target.delete()
    }.onFailure { Logging.w(TAG, "Could not delete $name", it) }.getOrDefault(false)
}
