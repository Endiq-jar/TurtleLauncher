package com.endiq.turtlelauncher.feature.mod

import android.content.Context
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.feature.download.utils.ModLoaderUtils
import com.endiq.turtlelauncher.feature.log.Logging
import com.endiq.turtlelauncher.feature.mod.parser.ModInfo
import com.endiq.turtlelauncher.feature.version.Version
import com.endiq.turtlelauncher.setting.AllSettings
import com.endiq.turtlelauncher.task.Task
import com.endiq.turtlelauncher.task.TaskExecutors
import com.endiq.turtlelauncher.ui.dialog.TipDialog
import java.io.File


object ModAutoMaintenance {

    private val MIN_RECHECK_INTERVAL_MS = java.util.concurrent.TimeUnit.HOURS.toMillis(6)

    private data class MaintenanceResult(
        val dependencies: ModDependencyResolver.ResolveResult? = null,
        val updates: List<ModUpdateChecker.UpdateInfo> = emptyList(),
        val mixinConflicts: List<ModConflictDetector.Conflict> = emptyList(),
        val metadataFindings: List<ModMetadataConflictDetector.Finding> = emptyList()
    )

    private fun maintenanceMarkerFile(version: Version): File =
        File(version.getGameDir(), "mods/.turtle_maintenance_check")

    private fun recentlyChecked(version: Version): Boolean {
        val marker = maintenanceMarkerFile(version)
        if (!marker.isFile) return false
        val lastCheck = runCatching { marker.readText().trim().toLong() }.getOrDefault(0L)
        return System.currentTimeMillis() - lastCheck < MIN_RECHECK_INTERVAL_MS
    }

    private fun markChecked(version: Version) {
        runCatching {
            val marker = maintenanceMarkerFile(version)
            marker.parentFile?.mkdirs()
            marker.writeText(System.currentTimeMillis().toString())
        }
    }

    @JvmStatic
    fun runForVersion(
        context: Context,
        version: Version,
        modInfoList: List<ModInfo>,
        onComplete: Runnable
    ) {
        val skipNetworkChecks = recentlyChecked(version)
        val dependencyEnabled = runCatching { AllSettings.autoDependencyInstall.getValue() }.getOrDefault(true) &&
                !runCatching { AllSettings.fastBoot.getValue() }.getOrDefault(false) && !skipNetworkChecks
        val networkAllowed = !runCatching { AllSettings.fastBoot.getValue() }.getOrDefault(false) && !skipNetworkChecks
        val updateCheckEnabled = runCatching { AllSettings.autoModUpdateCheck.getValue() }.getOrDefault(true) && networkAllowed
        val resourcePackUpdatesEnabled = runCatching { AllSettings.autoResourcePackUpdateCheck.getValue() }.getOrDefault(true) && networkAllowed
        val shaderPackUpdatesEnabled = runCatching { AllSettings.autoShaderPackUpdateCheck.getValue() }.getOrDefault(true) && networkAllowed
        val conflictCheckEnabled = runCatching { AllSettings.modConflictDetection.getValue() }.getOrDefault(true)

        if (!dependencyEnabled && !updateCheckEnabled && !resourcePackUpdatesEnabled &&
            !shaderPackUpdatesEnabled && !conflictCheckEnabled
        ) {
            onComplete.run()
            return
        }
        if (dependencyEnabled || updateCheckEnabled || resourcePackUpdatesEnabled || shaderPackUpdatesEnabled) markChecked(version)

        Task.runTask {
            var dependencyResult: ModDependencyResolver.ResolveResult? = null
            var updates: List<ModUpdateChecker.UpdateInfo> = emptyList()
            var mixinConflicts: List<ModConflictDetector.Conflict> = emptyList()
            var metadataFindings: List<ModMetadataConflictDetector.Finding> = emptyList()

            runCatching {
                val versionInfo = version.getVersionInfo()
                val mcVersion = versionInfo?.minecraftVersion
                val loader = versionInfo?.loaderInfo?.firstNotNullOfOrNull { ModLoaderUtils.getModLoader(it.name) }
                val modsFolder = File(version.getGameDir(), "mods")

                if (mcVersion != null && loader != null && modsFolder.isDirectory) {
                    if (dependencyEnabled) {
                        dependencyResult = ModDependencyResolver.resolveMissingDependencies(
                            modsFolder, modInfoList, mcVersion, loader
                        )
                    }
                    if (updateCheckEnabled) {
                        updates = ModUpdateChecker.checkForUpdates(modInfoList, mcVersion, loader)
                    }
                }
                if (mcVersion != null && resourcePackUpdatesEnabled) {
                    val packs = File(version.getGameDir(), "resourcepacks")
                        .listFiles { file -> file.isFile && file.extension.equals("zip", true) }
                        ?.toList().orEmpty()
                    updates = updates + ModUpdateChecker.checkForFileUpdates(
                        packs, mcVersion, null, "Resource pack"
                    )
                }
                if (mcVersion != null && shaderPackUpdatesEnabled) {
                    val shaders = File(version.getGameDir(), "shaderpacks")
                        .listFiles { file -> file.isFile && file.extension.equals("zip", true) }
                        ?.toList().orEmpty()
                    updates = updates + ModUpdateChecker.checkForFileUpdates(
                        shaders, mcVersion, null, "Shader pack"
                    )
                }
                if (conflictCheckEnabled) {
                    if (modsFolder.isDirectory) {
                        mixinConflicts = ModConflictDetector.detectConflicts(modsFolder)
                    }
                    metadataFindings = ModMetadataConflictDetector.detect(modInfoList, loader)
                }
            }.onFailure { e -> Logging.e("ModAutoMaintenance", "Mod auto-maintenance failed", e) }

            MaintenanceResult(dependencyResult, updates, mixinConflicts, metadataFindings)
        }.ended { result ->
            val safeResult = result ?: MaintenanceResult()
            val dependencyResult = safeResult.dependencies
            val updates = safeResult.updates
            val mixinConflicts = safeResult.mixinConflicts
            val metadataFindings = safeResult.metadataFindings

            if ((dependencyResult != null && !dependencyResult.isEmpty) || updates.isNotEmpty() ||
                mixinConflicts.isNotEmpty() || metadataFindings.isNotEmpty()
            ) {
                TaskExecutors.getAndroidUI().execute {
                    if (dependencyResult != null && !dependencyResult.isEmpty) {
                        showDependencyResultDialog(context, dependencyResult)
                    }
                    if (updates.isNotEmpty()) {
                        showUpdateAvailableDialog(context, updates)
                    }
                    if (mixinConflicts.isNotEmpty()) {
                        showConflictWarningDialog(context, mixinConflicts)
                    }
                    if (metadataFindings.isNotEmpty()) {
                        showMetadataWarningDialog(context, metadataFindings)
                    }
                }
            }

            // Dialogs above are fire-and-forget/informational — don't block the launch on them.
            // Keep onComplete on this same (background) executor, matching the threading the
            // pre-existing ModChecker step already ran on.
            onComplete.run()
        }.onThrowable {
            onComplete.run()
        }.execute()
    }

    private fun showDependencyResultDialog(context: Context, result: ModDependencyResolver.ResolveResult) {
        val message = buildString {
            if (result.installed.isNotEmpty()) {
                append(context.getString(R.string.dependency_installer_installed_header, result.installed.size))
                result.installed.forEach { append("\n • ").append(it) }
            }
            if (result.failed.isNotEmpty()) {
                if (isNotEmpty()) append("\n\n")
                append(context.getString(R.string.dependency_installer_failed_header))
                result.failed.forEach { append("\n • ").append(it) }
            }
        }
        if (message.isBlank()) return

        TipDialog.Builder(context)
            .setTitle(R.string.dependency_installer_dialog_title)
            .setMessage(message)
            .setCenterMessage(false)
            .setSelectable(true)
            .setShowCancel(false)
            .setConfirm(R.string.generic_ok)
            .showDialog()
    }

    private fun showUpdateAvailableDialog(context: Context, updates: List<ModUpdateChecker.UpdateInfo>) {
        val message = android.text.SpannableStringBuilder().apply {
            append(context.getString(R.string.content_update_dialog_header, updates.size))
            updates.forEach { update ->
                append("\n • ").append(update.contentType).append(" · ")
                // Highlight each "modName: current → new" entry in green so available
                // updates stand out clearly against the rest of the dialog text.
                val entryStart = length
                append(update.modName).append(": ")
                    .append(update.currentVersion).append(" → ").append(update.newVersionNumber)
                setSpan(
                    android.text.style.ForegroundColorSpan(android.graphics.Color.parseColor("#9CCF93")), // Status: Success
                    entryStart, length,
                    android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }

        TipDialog.Builder(context)
            .setTitle(R.string.content_update_dialog_title)
            .setMessage(message)
            .setCenterMessage(false)
            .setSelectable(true)
            .setConfirm(R.string.mod_update_dialog_update_now)
            .setCancel(R.string.mod_update_dialog_later)
            .setConfirmClickListener { _ -> applyUpdatesInBackground(context, updates) }
            .showDialog()
    }

    private fun showConflictWarningDialog(context: Context, conflicts: List<ModConflictDetector.Conflict>) {
        val message = android.text.SpannableStringBuilder().apply {
            append(context.getString(R.string.mod_conflict_dialog_header, conflicts.size))
            conflicts.forEach { conflict ->
                append("\n • ")
                val entryStart = length
                append(conflict.targetClass)
                setSpan(
                    android.text.style.ForegroundColorSpan(android.graphics.Color.parseColor("#FF8A8A")), // Status: Error
                    entryStart, length,
                    android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                append(" — ").append(conflict.modNames.joinToString(", "))
            }
        }

        TipDialog.Builder(context)
            .setTitle(R.string.mod_conflict_dialog_title)
            .setMessage(message)
            .setCenterMessage(false)
            .setSelectable(true)
            .setShowCancel(false)
            .setConfirm(R.string.generic_ok)
            .showDialog()
    }

    private fun showMetadataWarningDialog(
        context: Context,
        findings: List<ModMetadataConflictDetector.Finding>
    ) {
        val message = buildString {
            append(context.getString(R.string.mod_metadata_conflict_dialog_header, findings.size))
            findings.forEach { finding -> append("\n • ").append(finding.message) }
        }

        TipDialog.Builder(context)
            .setTitle(R.string.mod_metadata_conflict_dialog_title)
            .setMessage(message)
            .setCenterMessage(false)
            .setSelectable(true)
            .setShowCancel(false)
            .setConfirm(R.string.generic_ok)
            .showDialog()
    }

    private fun applyUpdatesInBackground(context: Context, updates: List<ModUpdateChecker.UpdateInfo>) {
        Task.runTask {
            ModUpdateChecker.applyUpdates(updates)
        }.ended(TaskExecutors.getAndroidUI()) { result ->
            val (success, failed) = result ?: Pair(0, updates.size)
            TipDialog.Builder(context)
                .setTitle(R.string.content_update_dialog_title)
                .setMessage(context.getString(R.string.content_update_result_message, success, failed))
                .setShowCancel(false)
                .setConfirm(R.string.generic_ok)
                .showDialog()
        }.onThrowable {
            Logging.e("ModAutoMaintenance", "Failed to apply mod updates")
        }.execute()
    }
}
