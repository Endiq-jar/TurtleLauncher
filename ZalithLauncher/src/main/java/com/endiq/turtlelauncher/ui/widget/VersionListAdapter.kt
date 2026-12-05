/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.endiq.turtlelauncher.ui.widget

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.game.version.installed.Version
import com.endiq.turtlelauncher.game.version.installed.VersionType
import com.google.android.material.button.MaterialButton

/**
 * RecyclerView adapter backing the installed-version lists.
 *
 * The XML counterpart of the Compose `VersionCard` + `LazyColumn` used by the original
 * Home and Versions screens.
 */
class VersionListAdapter(
    private val onPlay: (Version) -> Unit,
    private val onManage: (Version) -> Unit,
    private val onSelected: (Version) -> Unit = {}
) : ListAdapter<Version, VersionListAdapter.VersionViewHolder>(DIFF) {

    private var selectedName: String? = null

    fun setSelected(versionName: String?) {
        val previous = selectedName
        selectedName = versionName
        currentList.indexOfFirst { it.getVersionName() == previous }
            .takeIf { it >= 0 }?.let(::notifyItemChanged)
        currentList.indexOfFirst { it.getVersionName() == versionName }
            .takeIf { it >= 0 }?.let(::notifyItemChanged)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VersionViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_version, parent, false)
        return VersionViewHolder(view)
    }

    override fun onBindViewHolder(holder: VersionViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class VersionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val card = itemView.findViewById<View>(R.id.version_card)
        private val name: TextView = itemView.findViewById(R.id.version_name)
        private val summary: TextView = itemView.findViewById(R.id.version_summary)
        private val tag: TextView = itemView.findViewById(R.id.version_tag)
        private val tagSecondary: TextView = itemView.findViewById(R.id.version_tag_secondary)
        private val icon: ImageView = itemView.findViewById(R.id.version_icon)
        private val play: MaterialButton = itemView.findViewById(R.id.version_play)
        private val more: MaterialButton = itemView.findViewById(R.id.version_more)

        fun bind(version: Version) {
            val versionName = version.getVersionName()
            name.text = versionName

            summary.text = runCatching { version.getVersionSummary() }.getOrDefault("")

            val valid = runCatching { version.isValid() }.getOrDefault(false)
            play.isEnabled = valid
            summary.isVisible = summary.text.isNotEmpty()

            // Version type tag (vanilla / modded)
            tag.isVisible = true
            tag.text = when (version.versionType) {
                VersionType.MODLOADERS -> itemView.context.getString(R.string.download_category_mod)
                VersionType.VANILLA -> itemView.context.getString(R.string.download_game_type_release)
                VersionType.UNKNOWN -> itemView.context.getString(R.string.xml_version_tag_unknown)
            }

            tagSecondary.isVisible = !valid
            if (!valid) tagSecondary.text = itemView.context.getString(R.string.xml_version_tag_unknown)

            icon.setImageResource(R.drawable.ic_box)

            // Highlight the current selection
            val isSelected = versionName == selectedName
            (card as? com.google.android.material.card.MaterialCardView)?.apply {
                strokeWidth = if (isSelected) (2 * resources.displayMetrics.density).toInt() else
                    (1 * resources.displayMetrics.density).toInt()
                strokeColor = if (isSelected)
                    com.google.android.material.color.MaterialColors.getColor(this,
                        com.google.android.material.R.attr.colorPrimary)
                else
                    com.google.android.material.color.MaterialColors.getColor(this,
                        com.google.android.material.R.attr.colorOutlineVariant)
            }

            play.setOnClickListener { onPlay(version) }
            more.setOnClickListener { onManage(version) }
            card.setOnClickListener { onSelected(version) }
            card.setOnLongClickListener { onManage(version); true }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Version>() {
            override fun areItemsTheSame(oldItem: Version, newItem: Version) =
                oldItem.getVersionName() == newItem.getVersionName()

            override fun areContentsTheSame(oldItem: Version, newItem: Version) =
                oldItem.getVersionName() == newItem.getVersionName()
        }
    }
}
