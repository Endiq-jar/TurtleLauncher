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

package com.endiq.turtlelauncher.ui.screens.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.feature.shizuku.ShizukuActions
import com.endiq.turtlelauncher.feature.shizuku.ShizukuManager
import com.endiq.turtlelauncher.feature.shizuku.ShizukuState
import com.endiq.turtlelauncher.feature.shizuku.ShizukuStatus
import com.endiq.turtlelauncher.setting.ShizukuSettings
import com.endiq.turtlelauncher.ui.widget.SettingsEntry
import com.endiq.turtlelauncher.ui.widget.SettingsRenderer
import com.endiq.turtlelauncher.utils.network.openLink
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SHIZUKU_SITE = "https://shizuku.rikka.app/download/"

/**
 * Shizuku integration page.
 *
 * Unlike the other settings pages this one is not purely declarative: it shows live
 * connection state and runs privileged actions, so it owns its own layout and drives
 * [ShizukuManager] directly. The two behaviour toggles still go through
 * [SettingsRenderer] to stay consistent with the rest of the app.
 */
class ShizukuSettingsFragment : Fragment() {

    private lateinit var stateLabel: TextView
    private lateinit var detail: TextView
    private lateinit var requestPermission: MaterialButton
    private lateinit var progress: LinearProgressIndicator
    private lateinit var outcomes: TextView

    private var unregister: (() -> Unit)? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_settings_shizuku, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        stateLabel = view.findViewById(R.id.shizuku_state_label)
        detail = view.findViewById(R.id.shizuku_detail)
        requestPermission = view.findViewById(R.id.shizuku_request_permission)
        progress = view.findViewById(R.id.shizuku_progress)
        outcomes = view.findViewById(R.id.shizuku_outcomes)

        // Behaviour toggles, rendered through the shared renderer.
        val behaviour = view.findViewById<LinearLayout>(R.id.shizuku_behaviour_container)
        SettingsRenderer.render(
            behaviour,
            listOf(
                SettingsEntry.Toggle(
                    titleRes = R.string.xml_shizuku_enabled,
                    summaryRes = R.string.xml_shizuku_enabled_summary,
                    unit = ShizukuSettings.shizukuEnabled
                ),
                SettingsEntry.Toggle(
                    titleRes = R.string.xml_shizuku_auto_performance,
                    summaryRes = R.string.xml_shizuku_auto_performance_summary,
                    unit = ShizukuSettings.shizukuAutoPerformance
                )
            )
        )

        requestPermission.setOnClickListener {
            ShizukuManager.requestPermission()
            ShizukuManager.refreshNow()
        }

        view.findViewById<View>(R.id.shizuku_refresh).setOnClickListener {
            ShizukuManager.refreshNow()
        }

        view.findViewById<View>(R.id.shizuku_install).setOnClickListener {
            openLink(requireContext(), SHIZUKU_SITE)
        }

        view.findViewById<View>(R.id.shizuku_grant_permissions).setOnClickListener {
            runActions { ShizukuActions.grantPermissions() }
        }

        view.findViewById<View>(R.id.shizuku_performance).setOnClickListener {
            runActions { ShizukuActions.applyPerformanceTweaks() }
        }

        view.findViewById<View>(R.id.shizuku_logcat).setOnClickListener {
            runActions {
                val dump = ShizukuActions.dumpLogcat()
                listOf(
                    ShizukuActions.ActionOutcome(
                        label = "System logcat",
                        ok = dump.isNotBlank(),
                        detail = if (dump.isBlank()) {
                            "No output"
                        } else {
                            "${dump.lineSequence().count()} lines captured"
                        }
                    )
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        unregister = ShizukuManager.addListener(::renderStatus)
    }

    override fun onStop() {
        unregister?.invoke()
        unregister = null
        super.onStop()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    /** Runs a privileged action off the main thread and reports the outcome. */
    private fun runActions(block: () -> List<ShizukuActions.ActionOutcome>) {
        if (!ShizukuManager.isReady) {
            renderOutcomes(
                listOf(
                    ShizukuActions.ActionOutcome(
                        label = "Shizuku",
                        ok = false,
                        detail = "Not ready — grant access first"
                    )
                )
            )
            return
        }

        progress.isVisible = true
        outcomes.isVisible = false
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching(block).getOrElse { t ->
                    listOf(
                        ShizukuActions.ActionOutcome(
                            label = "Unexpected error",
                            ok = false,
                            detail = t.message ?: t::class.java.simpleName
                        )
                    )
                }
            }
            progress.isVisible = false
            renderOutcomes(result)
        }
    }

    private fun renderOutcomes(list: List<ShizukuActions.ActionOutcome>) {
        outcomes.isVisible = true
        outcomes.text = list.joinToString("\n") { outcome ->
            val mark = if (outcome.ok) "✔" else "✘"
            "$mark ${outcome.label}: ${outcome.detail}"
        }
    }

    private fun renderStatus(status: ShizukuStatus) {
        stateLabel.text = when (status.state) {
            ShizukuState.NOT_INSTALLED -> getString(R.string.xml_shizuku_state_not_installed)
            ShizukuState.NOT_RUNNING -> getString(R.string.xml_shizuku_state_not_running)
            ShizukuState.PERMISSION_DENIED -> getString(R.string.xml_shizuku_state_denied)
            ShizukuState.READY -> getString(R.string.xml_shizuku_state_ready)
        }
        detail.text = buildString {
            append(status.detail)
            if (status.state == ShizukuState.READY) {
                if (status.version > 0) append("\nShizuku v${status.version}")
                append("\nUID ${status.uid}")
            }
        }
        requestPermission.isVisible = status.state == ShizukuState.PERMISSION_DENIED
    }
}
