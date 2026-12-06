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

package com.endiq.turtlelauncher.ui.screens.home

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.endiq.turtlelauncher.BuildConfig
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.FragmentHomeBinding
import com.endiq.turtlelauncher.game.version.installed.VersionsManager
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment
import com.endiq.turtlelauncher.utils.logging.Logger
import com.endiq.turtlelauncher.viewmodel.EventViewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "HomeFragment"

/**
 * Home dashboard.
 *
 * XML/View port of the old TurtleLauncher's `MainMenuFragment` + `fragment_launcher.xml`:
 * top-bar quick actions, a left quick-action rail, today's-statistics cards (weekly
 * playtime chart, Friends/LAN, community links), the last-game-log preview, and a right
 * play panel with the selected version and launch button.
 *
 * The old screen's in-house animated views (`AnimatedIconButton`, `AnimButton`,
 * `AnimRelativeLayout`, `AnimPlayer`) have no counterpart here, so interaction is plain
 * ripple-backed Views. The weekly chart is a genuine port — see
 * [com.endiq.turtlelauncher.ui.widget.WeeklyPlaytimeChartView].
 *
 * Playtime history and task counting are not yet backed by a data source in this
 * codebase; the chart renders the seven-day window with zeroes and the task badge stays
 * hidden until those features land. Nothing here fabricates numbers.
 */
class HomeFragment : BaseScreenFragment() {

    private lateinit var binding: FragmentHomeBinding
    private val eventViewModel: EventViewModel by activityViewModels()

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentHomeBinding.inflate(inflater, container, false).also { binding = it }

    override fun onViewReady(savedInstanceState: Bundle?) {
        bindTopBar()
        bindQuickActionRail()
        bindPlayPanel()
        bindCommunityCards()
        bindFooter()

        observeVersions()
        loadPlaytimeChart()
        loadLastLogPreview()
    }

    // ------------------------------------------------------------------ top bar

    private fun bindTopBar() {
        binding.topBarAccountButton.setOnClickListener {
            findNavController().navigate(R.id.nav_accounts)
        }
        binding.topBarStorageButton.setOnClickListener {
            // Files has no dedicated destination yet; versions is the closest browser.
            findNavController().navigate(R.id.nav_versions)
        }
        binding.topBarDownloadButton.setOnClickListener {
            findNavController().navigate(R.id.nav_download)
        }
        binding.topBarTasksButton.setOnClickListener {
            openUrl(GITHUB_URL)
        }
        binding.topBarMusicButton.setOnClickListener {
            findNavController().navigate(R.id.nav_settings_discord_music)
        }
        binding.topBarCursorButton.setOnClickListener {
            // The cursor editor lives in the control settings group.
            findNavController().navigate(R.id.nav_settings_control)
        }
        binding.topBarAiButton.setOnClickListener {
            findNavController().navigate(R.id.nav_settings_ai)
        }
        binding.topBarSettingsButton.setOnClickListener {
            findNavController().navigate(R.id.nav_settings)
        }
    }

    // ------------------------------------------------------------------ rail

    private fun bindQuickActionRail() {
        binding.railModsButton.setOnClickListener {
            // No mod browser destination yet — versions is where mods are managed.
            findNavController().navigate(R.id.nav_versions)
        }
        binding.railControlsButton.setOnClickListener {
            findNavController().navigate(R.id.nav_settings_control)
        }
        binding.railInstallJarButton.setOnClickListener {
            findNavController().navigate(R.id.nav_download)
        }
        binding.railFriendsButton.setOnClickListener {
            findNavController().navigate(R.id.nav_multiplayer)
        }
        binding.railShareLogsButton.setOnClickListener {
            findNavController().navigate(R.id.nav_settings_misc_advanced)
        }
        binding.railModpackButton.setOnClickListener {
            findNavController().navigate(R.id.nav_download)
        }
    }

    // ------------------------------------------------------------------ play panel

    private fun bindPlayPanel() {
        binding.playButton.setOnClickListener {
            val version = VersionsManager.currentVersion.value
            if (version != null) {
                eventViewModel.sendEvent(EventViewModel.Event.Launch.Game(version))
            } else {
                findNavController().navigate(R.id.nav_download)
            }
        }
        binding.versionSelector.setOnClickListener { findNavController().navigate(R.id.nav_versions) }
        binding.versionName.setOnClickListener { findNavController().navigate(R.id.nav_versions) }
        binding.managerProfileButton.setOnClickListener {
            findNavController().navigate(R.id.nav_settings_game_launch)
        }
    }

    // ------------------------------------------------------------------ cards

    private fun bindCommunityCards() {
        binding.terracottaButton.setOnClickListener { findNavController().navigate(R.id.nav_multiplayer) }
        binding.linkDiscordButton.setOnClickListener { openUrl(DISCORD_URL) }
        binding.linkWebsiteButton.setOnClickListener { openUrl(WEBSITE_URL) }
        binding.linkYoutubeButton.setOnClickListener { openUrl(YOUTUBE_URL) }
        binding.lastLogCard.setOnClickListener { findNavController().navigate(R.id.nav_settings_misc_advanced) }
    }

    private fun bindFooter() {
        binding.footerAppName.text = getString(R.string.home_top_bar_title)
        binding.footerVersionText.text = BuildConfig.VERSION_NAME
        binding.footerGithubButton.setOnClickListener { openUrl(GITHUB_URL) }
    }

    private fun openUrl(url: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            Logger.warning(TAG, "No activity for $url")
        }
    }

    // ------------------------------------------------------------------ data

    private fun observeVersions() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                VersionsManager.currentVersion.collect { version ->
                    binding.versionName.text = version?.getVersionName()
                        ?: getString(R.string.home_version_none)

                    val summary = version?.let {
                        runCatching { it.getVersionSummary() }.getOrNull()
                    }.orEmpty()
                    binding.versionInfo.isVisible = summary.isNotBlank()
                    binding.versionInfo.text = summary

                    binding.playButton.isEnabled = version != null
                }
            }
        }
    }

    /**
     * Feeds the seven-day chart. Playtime is not persisted yet, so this fills the
     * window with zeroes — the chart's own "no data" rendering — rather than inventing
     * a history. Swap in the real source here once it exists.
     */
    private fun loadPlaytimeChart() {
        binding.statsChart.setData(FloatArray(7))
    }

    /**
     * Shows the tail of the most recent game log, if one is on disk.
     */
    private fun loadLastLogPreview() {
        viewLifecycleOwner.lifecycleScope.launch {
            val preview = withContext(Dispatchers.IO) {
                runCatching { readLatestLogTail() }.getOrNull()
            }
            binding.lastLogPreview.text = preview
                ?: getString(R.string.home_last_log_none)
        }
    }

    /** @return the last few non-blank lines of the newest `latest.log`, or null. */
    private fun readLatestLogTail(): String? {
        val candidates = listOfNotNull(
            VersionsManager.currentVersion.value?.let {
                runCatching { File(it.getVersionPath(), "logs/latest.log") }.getOrNull()
            }
        )
        val log = candidates.firstOrNull { it.isFile }
            ?: candidates.firstOrNull { it.parentFile?.isDirectory == true }
            ?: return null
        if (!log.isFile) return null

        val lines = log.useLines { seq -> seq.toList() }
            .filter { it.isNotBlank() }
        if (lines.isEmpty()) return null
        return lines.takeLast(LOG_PREVIEW_LINES).joinToString("\n")
    }

    private companion object {
        const val LOG_PREVIEW_LINES = 3
        const val GITHUB_URL = "https://github.com/Endiq-jar/TurtleLauncher"
        const val DISCORD_URL = "https://discord.gg/turtlelauncher"
        const val WEBSITE_URL = "https://github.com/Endiq-jar/TurtleLauncher"
        const val YOUTUBE_URL = "https://www.youtube.com/@turtlelauncher"
    }
}
