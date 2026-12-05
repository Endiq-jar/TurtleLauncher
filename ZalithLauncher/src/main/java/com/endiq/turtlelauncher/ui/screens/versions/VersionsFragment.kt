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

package com.endiq.turtlelauncher.ui.screens.versions

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.FragmentVersionsBinding
import com.endiq.turtlelauncher.game.version.installed.Version
import com.endiq.turtlelauncher.game.version.installed.VersionType
import com.endiq.turtlelauncher.game.version.installed.VersionsManager
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment
import com.endiq.turtlelauncher.ui.widget.VersionListAdapter
import com.endiq.turtlelauncher.viewmodel.EventViewModel
import kotlinx.coroutines.launch

/**
 * Versions screen.
 *
 * XML/View replacement for the Compose `VersionsManageScreen`: search field, filter chips
 * and the installed version list with per-item Play / Manage actions.
 */
class VersionsFragment : BaseScreenFragment() {

    private lateinit var binding: FragmentVersionsBinding
    private val eventViewModel: EventViewModel by activityViewModels()

    private var allVersions: List<Version> = emptyList()
    private var query: String = ""
    private var filter: Filter = Filter.ALL

    private enum class Filter { ALL, MODDED, VANILLA }

    private val adapter by lazy {
        VersionListAdapter(
            onPlay = { version ->
                eventViewModel.sendEvent(EventViewModel.Event.Launch.Game(version))
            },
            onManage = { version ->
                VersionsManager.saveCurrentVersion(version.getVersionName())
                findNavController().navigate(R.id.nav_home)
            },
            onSelected = { version ->
                VersionsManager.saveCurrentVersion(version.getVersionName())
            }
        )
    }

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentVersionsBinding.inflate(inflater, container, false).also { binding = it }

    override fun onViewReady(savedInstanceState: Bundle?) {
        binding.versionsList.adapter = adapter
        binding.versionsList.itemAnimator = null

        binding.searchInput.doAfterTextChanged { text ->
            query = text?.toString().orEmpty()
            applyFilter()
        }

        binding.filterChips.setOnCheckedStateChangeListener { _, checkedIds ->
            filter = when (checkedIds.firstOrNull()) {
                R.id.filter_modded -> Filter.MODDED
                R.id.filter_vanilla -> Filter.VANILLA
                else -> Filter.ALL
            }
            applyFilter()
        }

        binding.fabInstall.setOnClickListener { findNavController().navigate(R.id.nav_download) }
        binding.versionsEmpty.setOnActionClickListener {
            findNavController().navigate(R.id.nav_download)
        }

        observeVersions()
    }

    private fun observeVersions() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                VersionsManager.versions.collect { versions ->
                    allVersions = versions
                    applyFilter()
                }
            }
        }
    }

    private fun applyFilter() {
        val filtered = allVersions.filter { version ->
            val matchesQuery = query.isBlank() ||
                    version.getVersionName().contains(query, ignoreCase = true)
            val matchesFilter = when (filter) {
                Filter.ALL -> true
                Filter.MODDED -> version.versionType == VersionType.MODLOADERS
                Filter.VANILLA -> version.versionType == VersionType.VANILLA
            }
            matchesQuery && matchesFilter
        }

        adapter.submitList(filtered)
        val empty = filtered.isEmpty()
        binding.versionsEmpty.visibility = if (empty) android.view.View.VISIBLE else android.view.View.GONE
        binding.versionsList.visibility = if (empty) android.view.View.GONE else android.view.View.VISIBLE
    }
}
