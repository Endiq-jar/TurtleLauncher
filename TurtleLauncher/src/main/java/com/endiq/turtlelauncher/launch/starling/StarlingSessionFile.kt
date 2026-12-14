package com.endiq.turtlelauncher.launch.starling

import android.system.Os
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.SecureRandom
import java.util.Locale

/**
 * The one-shot Microsoft or Ely.by session file understood by Starling's AuthSession::load.
 *
 * Starling's native engine (the same `libhorizon_android.so` contract) deletes the file after
 * reading it and refuses files that are older than two minutes or readable by group/other.
 * Keep this separate from the account store: a launch writes a fresh file, never a reusable
 * token cache.
 */
internal object StarlingSessionFile {
    private const val MAX_AGE_MS = 120_000L
    private val random = SecureRandom()

    @Throws(IOException::class)
    fun write(
        directory: File,
        name: String,
        uuid: String,
        accessToken: String,
        provider: String,
        xuid: String? = null,
    ): File {
        val playerName = name.trim()
        val profileUuid = uuid.trim()
        val token = accessToken.trim()
        require(playerName.isNotEmpty() && playerName.length <= 16) {
            "The account has no valid Minecraft name"
        }
        require(isUuid(profileUuid)) { "The account has no valid Minecraft UUID" }
        require(token.isNotEmpty() && token != "0") {
            "The account has no access token"
        }
        require(provider in setOf("msa", "ely")) {
            "Starling does not support this account provider"
        }

        if (!directory.isDirectory && !directory.mkdirs()) {
            throw IOException("Cannot create ${directory.absolutePath}")
        }
        Os.chmod(directory.absolutePath, 0b111000000)
        deleteStaleSessions(directory)

        val fileName = buildString {
            append("session-")
            val bytes = ByteArray(12)
            random.nextBytes(bytes)
            for (byte in bytes) {
                append(String.format(Locale.ROOT, "%02x", byte.toInt() and 0xff))
            }
            append(".json")
        }
        val file = File(directory, fileName)
        if (!file.createNewFile()) {
            throw IOException("Cannot create a unique Starling session file")
        }

        return try {
            // Set permissions before writing the token, not after it has reached the filesystem.
            Os.chmod(file.absolutePath, 0b110000000)
            val body = JSONObject().apply {
                put("name", playerName)
                put("uuid", profileUuid)
                put("access_token", token)
                put("user_type", provider)
                if (provider == "msa") {
                    xuid?.trim()?.takeIf { it.isNotEmpty() && it != "0" }?.let { put("xuid", it) }
                }
            }
            FileOutputStream(file).use { output ->
                output.write(body.toString().toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            file
        } catch (error: Throwable) {
            file.delete()
            throw if (error is IOException) error else IOException("Cannot write the Starling session", error)
        }
    }

    private fun isUuid(value: String): Boolean {
        val hex = value.filter { it != '-' }
        return hex.length == 32 && hex.any { it != '0' } &&
            hex.all { it.digitToIntOrNull(16) != null }
    }

    private fun deleteStaleSessions(directory: File) {
        val now = System.currentTimeMillis()
        directory.listFiles()?.forEach { file ->
            if (file.isFile && file.name.startsWith("session-") && file.name.endsWith(".json") &&
                now - file.lastModified() > MAX_AGE_MS
            ) {
                file.delete()
            }
        }
    }
}
