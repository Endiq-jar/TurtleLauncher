/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 * Based on Zalith Launcher 2, Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.endiq.turtlelauncher.feature.shizuku

import com.endiq.turtlelauncher.utils.logging.Logger
import rikka.shizuku.Shizuku
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val TAG = "ShizukuShell"

/**
 * Runs shell commands through Shizuku's remote process API.
 *
 * Everything is time-boxed: the remote `waitFor()` has no timeout of its own, so a latch
 * enforces the deadline and the process is destroyed when it expires.
 */
object ShizukuShell {

    /** Outcome of one command. [ok] is a convenience for `ran && exitCode == 0`. */
    data class Result(
        val stdout: String,
        val stderr: String,
        val exitCode: Int,
        val ran: Boolean
    ) {
        val ok: Boolean get() = ran && exitCode == 0

        /** Human-readable one-liner for the settings screen. */
        fun summary(): String = when {
            !ran -> "unavailable"
            ok -> "ok"
            else -> (stderr.ifBlank { stdout }).trim().take(200).ifBlank { "exit $exitCode" }
        }
    }

    private val UNAVAILABLE = Result("", "Shizuku is not available", -1, ran = false)

    /**
     * Runs [command] with `sh -c`.
     *
     * @param timeoutSeconds how long to wait before killing the remote process.
     */
    @JvmOverloads
    fun run(command: String, timeoutSeconds: Long = 15): Result {
        if (!ShizukuManager.isReady) return UNAVAILABLE

        val process = newRemoteProcess(arrayOf("sh", "-c", command))
            ?: return Result(
                "",
                "This Shizuku version does not expose a process API",
                -1,
                ran = false
            )

        val stdout = StringBuilder()
        val stderr = StringBuilder()

        val outReader = Thread({
            runCatching {
                process.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { stdout.appendLine(it) }
                }
            }
        }, "turtle-shizuku-out").apply { isDaemon = true; start() }

        val errReader = Thread({
            runCatching {
                process.errorStream.bufferedReader().useLines { lines ->
                    lines.forEach { stderr.appendLine(it) }
                }
            }
        }, "turtle-shizuku-err").apply { isDaemon = true; start() }

        val exitCode = try {
            val finished = CountDownLatch(1)
            Thread({
                runCatching { process.waitFor() }
                finished.countDown()
            }, "turtle-shizuku-wait").apply { isDaemon = true; start() }

            val completed = finished.await(timeoutSeconds, TimeUnit.SECONDS)
            if (!completed) {
                runCatching { process.destroy() }
                Logger.warning(TAG, "Command timed out after ${timeoutSeconds}s: $command")
            }
            outReader.join(2_000)
            errReader.join(2_000)
            if (!completed) -1 else runCatching { process.exitValue() }.getOrDefault(0)
        } catch (t: Throwable) {
            Logger.warning(TAG, "Failed to run command: $command", t)
            -1
        } finally {
            runCatching { process.destroy() }
        }

        return Result(stdout.toString(), stderr.toString(), exitCode, ran = true)
    }

    /**
     * Reflective call to Shizuku's `newProcess(...)`.
     *
     * @return the remote process, or null when this Shizuku build cannot provide one.
     */
    private fun newRemoteProcess(cmd: Array<String>): Process? {
        return runCatching {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            method.invoke(null, cmd, null, null) as? Process
        }.onFailure {
            Logger.warning(TAG, "Shizuku's process API is unavailable on this build", it)
        }.getOrNull()
    }
}
