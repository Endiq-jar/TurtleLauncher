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

package com.endiq.turtlelauncher.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.ui.activities.VMActivity
import com.endiq.turtlelauncher.ui.activities.VMOperation

/**
 * In-game overlay.
 *
 * View replacement for the Compose `GameScreen` container: it stacks the native game
 * surface, the handler chrome (log panel / info box) and the control layout.
 *
 * The Compose original rendered the surface through `AndroidView`; here the `TextureView`
 * created by [VMActivity] is simply attached to `game_surface_container`.
 */
class GameOverlayFragment : Fragment() {

    private lateinit var surfaceContainer: ViewGroup
    private lateinit var handlerOverlay: ViewGroup
    private lateinit var loading: View

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_game_overlay, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        surfaceContainer = view.findViewById(R.id.game_surface_container)
        handlerOverlay = view.findViewById(R.id.game_handler_overlay)
        loading = view.findViewById(R.id.game_loading)

        val activity = activity as? VMActivity ?: return
        activity.observeOperation { operation ->
            when (operation) {
                is VMOperation.Loading -> {
                    loading.isVisible = true
                    handlerOverlay.removeAllViews()
                }
                is VMOperation.Layout -> {
                    loading.isVisible = false
                    handlerOverlay.removeAllViews()
                    handlerOverlay.addView(
                        operation.session.handler.createGameContentView(handlerOverlay)
                    )
                }
            }
        }
    }

    companion object {
        /** Attaches the game's [android.view.TextureView] to this fragment's surface slot. */
        fun attachSurface(fragment: GameOverlayFragment, surface: View) {
            fragment.surfaceContainer.removeAllViews()
            (surface.parent as? ViewGroup)?.removeView(surface)
            fragment.surfaceContainer.addView(
                surface,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
    }
}
