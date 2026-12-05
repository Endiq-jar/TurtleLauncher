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
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.ui.activities.ControlEditorActivity
import com.endiq.turtlelauncher.ui.widget.ControlCanvasView
import com.endiq.turtlelauncher.viewmodel.EditorViewModel
import java.io.File

private const val ARG_CONTROL_PATH = "ARG_CONTROL_PATH"

/**
 * Control layout editor screen.
 *
 * View replacement for the Compose `ControlEditor`: a [ControlCanvasView] renders and edits
 * the widgets, and the FAB persists the layout through [EditorViewModel].
 */
class ControlEditorFragment : Fragment() {

    private val editorViewModel: EditorViewModel by activityViewModels()
    private var controlPath: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        controlPath = savedInstanceState?.getString(ARG_CONTROL_PATH)
            ?: arguments?.getString(ARG_CONTROL_PATH)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_control_editor, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val canvas = view.findViewById<ControlCanvasView>(R.id.control_editor_canvas)
        canvas.bind(editorViewModel)

        view.findViewById<View>(R.id.control_editor_save).setOnClickListener {
            val file = controlPath?.let(::File) ?: return@setOnClickListener
            editorViewModel.save(file) {
                (activity as? ControlEditorActivity)?.finish()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        controlPath?.let { outState.putString(ARG_CONTROL_PATH, it) }
    }

    companion object {
        fun newInstance(controlPath: String): ControlEditorFragment =
            ControlEditorFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_CONTROL_PATH, controlPath)
                }
            }
    }
}
