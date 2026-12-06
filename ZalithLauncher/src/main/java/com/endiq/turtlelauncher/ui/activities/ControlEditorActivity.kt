/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.endiq.turtlelauncher.ui.activities

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import com.movtery.layer_controller.layout.ControlLayout
import com.movtery.layer_controller.layout.loadLayoutFromFile
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.setting.RendererSettings
import com.endiq.turtlelauncher.ui.base.BaseViewActivity
import com.endiq.turtlelauncher.ui.fragments.ControlEditorFragment
import com.endiq.turtlelauncher.viewmodel.EditorViewModel
import dagger.hilt.android.AndroidEntryPoint
import java.io.File

private const val BUNDLE_CONTROL = "BUNDLE_CONTROL"

@AndroidEntryPoint
class ControlEditorActivity : BaseViewActivity() {
    override fun isIgnoreNotch(): Boolean = RendererSettings.gameFullScreen.getValue()

    override fun getTaskDescriptionTitle(): String = getString(R.string.control_manage_info_edit)

    /** 编辑器 */
    private val editorViewModel: EditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        /** 控制布局绝对路径 */
        val controlPath: String = intent.extras?.getString(BUNDLE_CONTROL) ?: return runFinish()
        /** 控制布局文件 */
        val controlFile: File = File(controlPath).takeIf { it.isFile && it.exists() } ?: return runFinish()
        /** 控制布局 */
        val layout: ControlLayout = runCatching {
            loadLayoutFromFile(controlFile)
        }.getOrNull() ?: return runFinish()

        //初始化控制布局
        editorViewModel.initLayout(layout)

        //加载样式收藏柜
        editorViewModel.styleCabinet.load()

        //绑定返回键按下事件，防止直接退出导致控制布局丢失所有变更
        //提醒用户保存并退出
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                editorViewModel.onBackPressed(context = this@ControlEditorActivity) {
                    this@ControlEditorActivity.finish()
                }
            }
        })

        // The control editor is rendered by ControlEditorFragment, which owns the
        // Compose-free view that hosts the draggable widgets.
        setContentView(R.layout.activity_control_editor)
        applyLauncherTheme()

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(
                    R.id.control_editor_container,
                    ControlEditorFragment.newInstance(controlFile.absolutePath)
                )
                .commit()
        }

    }
}

/**
 * 开启控制布局编辑器
 */
fun startEditorActivity(context: Context, file: File) {
    val intent = Intent(context, ControlEditorActivity::class.java).apply {
        putExtra(BUNDLE_CONTROL, file.absolutePath)
    }
    context.startActivity(intent)
}