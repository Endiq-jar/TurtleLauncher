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

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.FragmentHomeBinding
import com.endiq.turtlelauncher.game.account.AccountsManager
import com.endiq.turtlelauncher.game.version.installed.VersionsManager
import com.endiq.turtlelauncher.ui.activities.MainActivity
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment
import com.endiq.turtlelauncher.ui.widget.VersionListAdapter
import com.endiq.turtlelauncher.viewmodel.EventViewModel
import kotlinx.coroutines.launch

/**
 * Home screen.
 *
 * XML/View replacement for the Compose `LauncherScreen` + `MainScreen` home content:
 * shows the selected version hero card, the active account, the installed version list
 * and quick navigation chips.
 */
class HomeFragment : BaseScreenFragment() {

    private lateinit var binding: FragmentHomeBinding
    private val eventViewModel: EventViewModel by activityViewModels()

    private val versionsAdapter by lazy {
        VersionListAdapter(
            onPlay = { version ->
                eventViewModel.sendEvent(EventViewModel.Event.Launch.Game(version))
            },
            onManage = { findNavController().navigate(R.id.nav_versions) },
            onSelected = { version ->
                VersionsManager.saveCurrentVersion(version.getVersionName())
            }
        )
    }

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentHomeBinding.inflate(inflater, container, false).also { binding = it }

    override fun onViewReady(savedInstanceState: Bundle?) {
        binding.versionList.adapter = versionsAdapter
        binding.versionList.itemAnimator = null

        setupNavigation()
        observeVersions()
        observeAccount()
    }

    private fun setupNavigation() {
        binding.buttonLaunch.setOnClickListener {
            val version = selectedVersion()
            if (version != null) {
                eventViewModel.sendEvent(EventViewModel.Event.Launch.Game(version))
            } else {
                findNavController().navigate(R.id.nav_versions)
            }
        }

        binding.buttonSwitchAccount.setOnClickListener {
            findNavController().navigate(R.id.nav_accounts)
        }
        binding.accountCard.setOnClickListener { findNavController().navigate(R.id.nav_accounts) }

        binding.chipVersions.setOnClickListener { findNavController().navigate(R.id.nav_versions) }
        binding.chipDownload.setOnClickListener { findNavController().navigate(R.id.nav_download) }
        binding.chipMultiplayer.setOnClickListener { findNavController().navigate(R.id.nav_multiplayer) }
        binding.chipSettings.setOnClickListener { findNavController().navigate(R.id.nav_settings) }

        binding.buttonEmptyInstall.setOnClickListener {
            findNavController().navigate(R.id.nav_download)
        }
        binding.selectedVersionCard.setOnClickListener {
            findNavController().navigate(R.id.nav_versions)
        }
    }

    private fun selectedVersion() = VersionsManager.currentVersion.value

    private fun observeVersions() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    VersionsManager.versions.collect { versions ->
                        versionsAdapter.submitList(versions)
                        val empty = versions.isEmpty()
                        binding.versionList.isVisible = !empty
                        binding.versionEmptyState.isVisible = empty
                    }
                }
                launch {
                    VersionsManager.currentVersion.collect { version ->
                        binding.selectedVersionName.text = version?.getVersionName()
                            ?: getString(R.string.xml_main_no_version)
                        binding.selectedVersionSummary.text = version?.let {
                            runCatching { it.getVersionSummary() }.getOrDefault("")
                        }?.takeIf { it.isNotBlank() }
                            ?: getString(R.string.xml_main_no_version_summary)
                        binding.buttonLaunch.isEnabled = version != null
                        versionsAdapter.setSelected(version?.getVersionName())
                    }
                }
            }
        }
    }

    private fun observeAccount() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    AccountsManager.currentAccountFlow.collect { account ->
                        binding.accountName.text = account?.username
                            ?: getString(R.string.xml_main_no_account)
                        binding.accountSummary.text = account?.accountType
                            ?: getString(R.string.xml_main_no_account_summary)
                    }
                }
                launch {
                    AccountsManager.accountsFlow.collect { accounts ->
                        binding.buttonSwitchAccount.text =
                            if (accounts.isEmpty()) getString(R.string.xml_accounts_action_add)
                            else getString(R.string.nav_accounts)
                    }
                }
            }
        }
    }
}
