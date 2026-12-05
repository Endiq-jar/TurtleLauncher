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

package com.endiq.turtlelauncher.ui.base

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.LayoutRes
import androidx.fragment.app.Fragment
import androidx.viewbinding.ViewBinding

/**
 * Shared base for every XML screen.
 *
 * Unlike the Compose `BaseScreen` it replaces, each screen is a Fragment with a
 * generated ViewBinding. Subclasses only implement [createBinding] and [onViewReady].
 */
abstract class BaseScreenFragment : Fragment() {

    private var _binding: ViewBinding? = null
    protected val binding: ViewBinding
        get() = requireNotNull(_binding) { "Binding accessed outside of the view lifecycle" }

    /** Provide the inflated view binding for this screen. */
    protected abstract fun createBinding(inflater: LayoutInflater, container: ViewGroup?): ViewBinding

    /** Called once the view hierarchy and binding are ready. */
    protected open fun onViewReady(savedInstanceState: Bundle?) = Unit

    /** Called when the fragment view is destroyed. */
    protected open fun onViewDestroyed() = Unit

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val created = createBinding(inflater, container)
        _binding = created
        return created.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        onViewReady(savedInstanceState)
    }

    override fun onDestroyView() {
        onViewDestroyed()
        _binding = null
        super.onDestroyView()
    }
}
