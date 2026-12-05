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
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import com.endiq.turtlelauncher.BuildConfig
import com.endiq.turtlelauncher.databinding.FragmentAboutBinding
import com.endiq.turtlelauncher.path.URL_PROJECT
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment
import com.endiq.turtlelauncher.viewmodel.EventViewModel

/**
 * About screen: version, GPL attribution and project links.
 */
class AboutFragment : BaseScreenFragment() {

    private lateinit var binding: FragmentAboutBinding
    private val eventViewModel: EventViewModel by activityViewModels()

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentAboutBinding.inflate(inflater, container, false).also { binding = it }

    override fun onViewReady(savedInstanceState: Bundle?) {
        binding.aboutVersion.text =
            "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

        binding.rowSourceCode.setOnClickListener {
            eventViewModel.sendEvent(EventViewModel.Event.OpenLink(URL_PROJECT))
        }
        binding.rowUpstream.setOnClickListener {
            eventViewModel.sendEvent(
                EventViewModel.Event.OpenLink("https://github.com/ZalithLauncher/ZalithLauncher2")
            )
        }
        binding.rowLicense.setOnClickListener {
            eventViewModel.sendEvent(
                EventViewModel.Event.OpenLink("https://www.gnu.org/licenses/gpl-3.0.txt")
            )
        }
    }
}
