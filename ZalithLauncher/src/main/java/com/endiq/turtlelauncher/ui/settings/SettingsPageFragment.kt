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

package com.endiq.turtlelauncher.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.ui.widget.SettingsEntry
import com.endiq.turtlelauncher.ui.widget.SettingsRenderer

/**
 * One settings page, built from a declarative entry list.
 *
 * Subclasses only supply [buildEntries]; rendering, persistence and dialog wiring are
 * handled by [SettingsRenderer]. This is what makes ~20 pages affordable: each is a data
 * declaration, not a hand-written fragment.
 */
abstract class SettingsPageFragment : Fragment() {

    private var container: LinearLayout? = null

    /** Rows of this page, in display order. */
    protected abstract fun buildEntries(): List<SettingsEntry>

    override fun onCreateView(
        inflater: LayoutInflater,
        parent: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_settings_page, parent, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        container = view.findViewById(R.id.settings_page_container)
        reload()
    }

    /** Re-renders the page; call after an action that changes several rows at once. */
    protected fun reload() {
        val target = container ?: return
        SettingsRenderer.render(target, buildEntries())
    }

    override fun onDestroyView() {
        container = null
        super.onDestroyView()
    }
}
