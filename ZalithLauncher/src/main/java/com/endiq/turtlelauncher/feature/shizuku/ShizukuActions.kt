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

import android.os.Build
import com.endiq.turtlelauncher.BuildConfig
import com.endiq.turtlelauncher.setting.CpuSettings
import com.endiq.turtlelauncher.setting.ShizukuSettings
import com.endiq.turtlelauncher.utils.logging.Logger

private const val TAG = "ShizukuActions"

/**
 * The privileged operations the launcher performs through Shizuku.
 *
 * Every action is best-effort and reports what happened; none of them throw. They are
 * only ever reached when [ShizukuManager.isReady] is true.
 */
object ShizukuActions {

    /** One attempted action and what actually happened, for the settings screen. */
    data class ActionOutcome(
        val label: String,
        val ok: Boolean,
        val detail: String = ""
    )

    /** The process name of the running game, as declared in the manifest. */
    private fun gameProcessName() = "${BuildConfig.APPLICATION_ID}:game"

    /**
     * Privileged logcat dump.
     *
     * An unprivileged process only sees its own lines, so this runs as the shell user and
     * returns the full system log — including tombstones, SurfaceFlinger and
     * ActivityManager kill messages that explain a native crash the game's own log never
     * got to write.
     *
     * @return the log text, or "" when Shizuku is unavailable or the command failed.
     */
    @JvmOverloads
    fun dumpLogcat(maxLines: Int = 4000): String {
        if (!ShizukuManager.isReady) return ""
        val result = ShizukuShell.run("logcat -d -v threadtime -t $maxLines", timeoutSeconds = 20)
        if (!result.ran) return ""
        return result.stdout
    }

    /**
     * Grants the permissions that normally require hunting through system Settings.
     */
    fun grantPermissions(): List<ActionOutcome> {
        val packageName = BuildConfig.APPLICATION_ID
        val outcomes = mutableListOf<ActionOutcome>()

        // All-files access is an AppOps grant, not a runtime permission.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            outcomes += attempt("All files access") {
                ShizukuShell.run("appops set $packageName MANAGE_EXTERNAL_STORAGE allow")
            }
        }

        // Needed on Android 13+ for download and game notifications.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            outcomes += attempt("Notifications") {
                ShizukuShell.run("pm grant $packageName android.permission.POST_NOTIFICATIONS")
            }
        }

        // Legacy storage permissions only mean anything below Android 10.
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            outcomes += attempt("Storage (legacy)") {
                val read = ShizukuShell.run(
                    "pm grant $packageName android.permission.READ_EXTERNAL_STORAGE"
                )
                val write = ShizukuShell.run(
                    "pm grant $packageName android.permission.WRITE_EXTERNAL_STORAGE"
                )
                if (read.ok && write.ok) read else write
            }
        }

        // Without the whitelist Android can suspend the launcher's background work
        // mid-session, which is one way a game "just closes".
        outcomes += attempt("Battery optimization exemption") {
            ShizukuShell.run("dumpsys deviceidle whitelist +$packageName")
        }

        return outcomes
    }

    /**
     * System-level changes that keep a long, memory-hungry session alive.
     *
     * All of these are documented `adb shell` workarounds for Android behaviours that hurt
     * this kind of app.
     */
    fun applyPerformanceTweaks(): List<ActionOutcome> {
        val packageName = BuildConfig.APPLICATION_ID
        val outcomes = mutableListOf<ActionOutcome>()

        // Android 14 caps "phantom processes" at 32. Minecraft is started by forking a JVM
        // out of the app, so on a long-running device this limit is hit and the game is
        // killed with no Java-visible reason. Biggest cause of "black screen, then closes".
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            outcomes += attempt("Disable phantom-process monitoring") {
                ShizukuShell.run(
                    "settings put global settings_enable_monitor_phantom_procs false"
                )
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            outcomes += attempt("Raise phantom-process limit") {
                val global = ShizukuShell.run(
                    "settings put global max_phantom_processes 2147483647"
                )
                // device_config is where ActivityManager reads it on 12L+; `settings` is the
                // older path. Either succeeding is enough.
                val config = ShizukuShell.run(
                    "device_config put activity_manager max_phantom_processes 2147483647"
                )
                if (global.ok || config.ok) global else config
            }
        }

        // AOT-compile the hot paths so cold start is not running interpreted while the game
        // also wants the CPU. Slow, hence the generous timeout.
        outcomes += attempt("Compile launcher for speed") {
            ShizukuShell.run("cmd package compile -f -m speed-profile $packageName", timeoutSeconds = 120)
        }

        outcomes += attempt("Raise game process priority") { boostGameProcessPriority() }

        // CPU affinity, applied only when the user opted in under CPU settings.
        if (CpuSettings.bigCoreAffinity.getValue()) {
            outcomes += attempt("Pin game to performance cores") { pinToBigCores() }
        }

        return outcomes
    }

    /**
     * Applies the keep-alive tweaks from the launch path.
     *
     * Runs on its own short-lived daemon thread: the shared task pool is deprioritised for
     * the whole session and already busy with launch work, so a shell command queued there
     * could sit behind it for seconds — exactly when the phantom-process tweak needs to
     * have landed. Nothing waits on the result.
     */
    @JvmStatic
    fun applyBeforeLaunchIfEnabled() {
        // Cheap synchronous checks first: with no Shizuku installed this returns without
        // even creating a thread.
        if (!ShizukuSettings.shizukuEnabled.getValue()) return
        if (!ShizukuSettings.shizukuAutoPerformance.getValue()) return
        if (!ShizukuManager.isReady) return

        Thread({
            runCatching { applyPerformanceTweaks() }
                .onFailure { Logger.warning(TAG, "Automatic performance tweaks failed", it) }
        }, "turtle-shizuku-boost").apply { isDaemon = true; start() }
    }

    private fun boostGameProcessPriority(): ShizukuShell.Result {
        val pids = findPidsOf(gameProcessName())
        if (pids.isEmpty()) {
            return ShizukuShell.Result("", "The game process is not running right now", -1, ran = true)
        }
        var last = ShizukuShell.Result("", "no renice attempted", -1, ran = true)
        for (pid in pids) {
            last = ShizukuShell.run("renice -n -10 -p $pid")
        }
        return last
    }

    /**
     * Moves the game process onto the highest-numbered (usually fastest) CPU cluster.
     *
     * Derived from the online CPU set rather than a hard-coded mask, so it degrades on
     * big.LITTLE layouts of any size.
     */
    private fun pinToBigCores(): ShizukuShell.Result {
        val pids = findPidsOf(gameProcessName())
        if (pids.isEmpty()) {
            return ShizukuShell.Result("", "The game process is not running right now", -1, ran = true)
        }
        val cores = runCatching {
            Runtime.getRuntime().availableProcessors()
        }.getOrDefault(0)
        if (cores <= 1) {
            return ShizukuShell.Result("", "single-core device", -1, ran = true)
        }
        // Upper half of the core range: the performance cluster on typical SoCs.
        val mask = (cores / 2 until cores).fold(0) { acc, core -> acc or (1 shl core) }
        var last = ShizukuShell.Result("", "no taskset attempted", -1, ran = true)
        for (pid in pids) {
            last = ShizukuShell.run("taskset -p ${Integer.toHexString(mask)} $pid")
        }
        return last
    }

    private fun findPidsOf(processName: String): List<Int> {
        val structured = ShizukuShell.run("ps -A -o PID,NAME")
        if (structured.ok) {
            val pids = structured.stdout.lineSequence().mapNotNull { line ->
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size >= 2 && parts[1] == processName) parts[0].toIntOrNull() else null
            }.toList()
            if (pids.isNotEmpty()) return pids
        }

        // Fallback: last whitespace-separated field of `ps -A` is the process name.
        val raw = ShizukuShell.run("ps -A")
        if (!raw.ok) return emptyList()
        return raw.stdout.lineSequence().mapNotNull { line ->
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size >= 2 && parts.last() == processName) parts[0].toIntOrNull() else null
        }.toList()
    }

    private fun attempt(label: String, block: () -> ShizukuShell.Result): ActionOutcome {
        val result = runCatching { block() }.getOrElse { t ->
            Logger.warning(TAG, "Shizuku action failed: $label", t)
            ShizukuShell.Result("", t.message ?: "failed", -1, ran = false)
        }
        return ActionOutcome(label, result.ok, result.summary())
    }
}
