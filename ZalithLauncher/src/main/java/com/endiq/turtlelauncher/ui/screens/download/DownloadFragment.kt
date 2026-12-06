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

package com.endiq.turtlelauncher.ui.screens.download

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.FragmentDownloadBinding
import com.endiq.turtlelauncher.game.versioninfo.MinecraftVersion
import com.endiq.turtlelauncher.game.versioninfo.MinecraftVersions
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch

/**
 * Download screen.
 *
 * XML/View replacement for the Compose `DownloadScreen` (game versions tab).
 * The version manifest is fetched through the same downloader the Compose screen used;
 * the other tabs (mods, resource packs, shaders, modpacks) reuse the download sub-screens.
 */
        private val DIFF = object : DiffUtil.ItemCallback<MinecraftVersion>() {
            override fun areItemsTheSame(a: MinecraftVersion, b: MinecraftVersion) =
                a.version.id == b.version.id

            override fun areContentsTheSame(a: MinecraftVersion, b: MinecraftVersion) =
                a.version.id == b.version.id
        }

class DownloadFragment : BaseScreenFragment() {

    private lateinit var binding: FragmentDownloadBinding
    private val adapter by lazy { DownloadVersionAdapter() }

    private var allVersions: List<MinecraftVersion> = emptyList()
    private var query: String = ""
    private var tabIndex: Int = 0

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentDownloadBinding.inflate(inflater, container, false).also { binding = it }

    override fun onViewReady(savedInstanceState: Bundle?) {
        binding.downloadList.adapter = adapter
        binding.downloadList.itemAnimator = null

        binding.downloadSearchInput.doAfterTextChanged { text ->
            query = text?.toString().orEmpty()
            applyFilter()
        }

        binding.downloadTabs.addOnTabSelectedListener(
            object : com.google.android.material.tabs.TabLayout.OnTabSelectedListener {
                override fun onTabSelected(tab: com.google.android.material.tabs.TabLayout.Tab) {
                    tabIndex = tab.position
                    applyFilter()
                }
                override fun onTabUnselected(tab: com.google.android.material.tabs.TabLayout.Tab) = Unit
                override fun onTabReselected(tab: com.google.android.material.tabs.TabLayout.Tab) = Unit
            }
        )

        loadVersions()
    }

    private fun loadVersions() {
        binding.downloadLoading.isVisible = true
        binding.downloadEmpty.isVisible = false

        viewLifecycleOwner.lifecycleScope.launch {
            val result = runCatching {
                MinecraftVersions.refreshVersions()
                MinecraftVersions.allVersions.value
            }
            binding.downloadLoading.isVisible = false
            result.onSuccess { versions ->
                allVersions = versions
                applyFilter()
            }.onFailure {
                binding.downloadEmpty.isVisible = true
            }
        }
    }

    private fun applyFilter() {
        // The game tab lists every version; other categories are handled by the addon
        // download screens, so they show the same list filtered by name for now.
        val filtered = allVersions.filter { version ->
            query.isBlank() || version.version.id.contains(query, ignoreCase = true)
        }
        adapter.submitList(filtered)
        binding.downloadEmpty.isVisible = filtered.isEmpty()
        binding.downloadList.isVisible = filtered.isNotEmpty()
    }

    private inner class DownloadVersionAdapter :
        ListAdapter<MinecraftVersion, DownloadVersionAdapter.VH>(DIFF) {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_download_version, parent, false)
            return VH(view)
        }

        override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

        inner class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val name: TextView = itemView.findViewById(R.id.download_item_name)
            private val summary: TextView = itemView.findViewById(R.id.download_item_summary)
            private val tag: TextView = itemView.findViewById(R.id.download_item_tag)
            private val action: MaterialButton = itemView.findViewById(R.id.download_item_action)

            fun bind(version: MinecraftVersion) {
                name.text = version.version.id
                summary.text = version.version.releaseTime
                tag.text = version.type.name
                action.setOnClickListener {
                    // Installation is driven by the existing install flow, which the
                    // original DownloadScreen reached through VersionInstallScreen.
                    findNavController().navigate(
                        R.id.nav_download,
                        bundleOf("installVersionId" to version.version.id)
                    )
                }
            }
        }

    }
}
