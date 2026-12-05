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

package com.endiq.turtlelauncher.ui.screens.multiplayer

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.FragmentMultiplayerBinding
import com.endiq.turtlelauncher.terracotta.Terracotta
import com.endiq.turtlelauncher.terracotta.TerracottaState
import com.endiq.turtlelauncher.ui.base.BaseScreenFragment
import kotlinx.coroutines.launch

/**
 * Multiplayer (Terracotta) screen.
 *
 * XML/View replacement for the Compose `MultiplayerScreen`. The Terracotta client is
 * unchanged; the fragment only binds the room controls to it.
 */
class MultiplayerFragment : BaseScreenFragment() {

    private lateinit var binding: FragmentMultiplayerBinding

    override fun createBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentMultiplayerBinding.inflate(inflater, container, false).also { binding = it }

    override fun onViewReady(savedInstanceState: Bundle?) {
        binding.buttonCreateRoom.setOnClickListener {
            val roomName = binding.createRoomName.text?.toString()?.trim().orEmpty()
            if (roomName.isEmpty()) {
                binding.createRoomNameLayout.error = getString(R.string.generic_cannot_empty)
                return@setOnClickListener
            }
            binding.createRoomNameLayout.error = null
            startRoom(roomName, join = false)
        }

        binding.buttonJoinRoom.setOnClickListener {
            val code = binding.joinRoomCode.text?.toString()?.trim().orEmpty()
            if (code.isEmpty()) {
                binding.joinRoomCodeLayout.error = getString(R.string.generic_cannot_empty)
                return@setOnClickListener
            }
            binding.joinRoomCodeLayout.error = null
            startRoom(code, join = true)
        }

        observeState()
    }

    private fun startRoom(value: String, join: Boolean) {
        setBusy(true)
        val result = runCatching {
            // Rooms are hosted/joined through the unchanged Terracotta client.
            Terracotta.setWaiting(manual = false)
            if (join) {
                Terracotta.setGuesting(room = value, player = null, extraNodes = null)
            } else {
                Terracotta.setScanning(room = value, player = null, extraNodes = null)
            }
        }
        result.onFailure { throwable ->
            setBusy(false)
            binding.multiplayerStatus.text = throwable.message
            Toast.makeText(requireContext(), throwable.message, Toast.LENGTH_LONG).show()
        }
    }

    private fun setBusy(busy: Boolean) {
        binding.multiplayerProgress.isVisible = busy
        binding.buttonCreateRoom.isEnabled = !busy
        binding.buttonJoinRoom.isEnabled = !busy
    }

    private fun observeState() {
        // Connection state is published by the Terracotta layer; the fragment renders the
        // latest status string and drives the progress bar.
        viewLifecycleOwner.lifecycleScope.launch {
            Terracotta.state.collect { state ->
                val busy = state != null && state !is TerracottaState.Waiting &&
                        state !is TerracottaState.HostOK && state !is TerracottaState.GuestOK
                setBusy(busy)
                binding.multiplayerStatus.text = when (state) {
                    null, is TerracottaState.Waiting -> getString(R.string.terracotta_terracotta)
                    is TerracottaState.Exception -> getString(state.getEnumType().textRes)
                    is TerracottaState.Ready -> getString(state.localStringRes())
                }
            }
        }
    }
}
