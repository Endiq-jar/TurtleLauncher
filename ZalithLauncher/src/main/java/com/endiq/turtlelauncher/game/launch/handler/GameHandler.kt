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

package com.endiq.turtlelauncher.game.launch.handler

import android.app.Activity
import android.graphics.Rect
import android.util.Size
import android.view.KeyEvent
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import com.endiq.turtlelauncher.bridge.ZLBridge
import com.endiq.turtlelauncher.game.control.ControlManager
import com.endiq.turtlelauncher.game.input.EfficientAndroidLWJGLKeycode
import com.endiq.turtlelauncher.game.input.LWJGLCharSender
import com.endiq.turtlelauncher.game.launch.GameLauncher
import com.endiq.turtlelauncher.game.launch.LaunchConfig
import com.endiq.turtlelauncher.game.launch.MCOptions
import com.endiq.turtlelauncher.game.launch.loadLanguage
import com.endiq.turtlelauncher.game.sdl.SdlBridge
import com.endiq.turtlelauncher.game.sdl.handleGamepadKeyEvent
import com.endiq.turtlelauncher.game.version.installed.GraphicsApi
import com.endiq.turtlelauncher.game.version.installed.utils.isLowerVer
import com.endiq.turtlelauncher.setting.ControlSettings
import com.endiq.turtlelauncher.setting.GameUiSettings
import com.endiq.turtlelauncher.setting.enums.GamepadInputMode
import com.endiq.turtlelauncher.terracotta.Terracotta
import com.endiq.turtlelauncher.ui.control.input.TextInputMode
import com.endiq.turtlelauncher.ui.screens.game.elements.LogState
import com.endiq.turtlelauncher.ui.control.gamepad.isGamepadKeyEvent
import com.endiq.turtlelauncher.ui.screens.game.elements.LogPanelView
import com.endiq.turtlelauncher.viewmodel.ErrorViewModel
import com.endiq.turtlelauncher.ui.screens.game.elements.observableLogState
import com.endiq.turtlelauncher.viewmodel.EventViewModel
import com.endiq.turtlelauncher.viewmodel.GamepadViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.libsdl.app.SDLActivity
import org.lwjgl.glfw.CallbackBridge

class GameHandler(
    val activity: Activity,
    config: LaunchConfig,
    errorViewModel: ErrorViewModel,
    eventViewModel: EventViewModel,
    private val gamepadViewModel: GamepadViewModel,
    gameLauncher: GameLauncher,
    onExit: (code: Int) -> Unit
) : AbstractHandler(
    type = HandlerType.GAME,
    errorViewModel = errorViewModel,
    eventViewModel = eventViewModel,
    launcher = gameLauncher,
    onExit = onExit
) {
    private val version = config.version
    private val account = config.account

    private val _inputArea = MutableStateFlow<Rect?>(null)
    override val inputArea = _inputArea.asStateFlow()

    private var isGameRendering = false
    var showGameInfo: Boolean = true

    /**
     * 日志展示状态
     */
    var logState: LogState = observableLogState().value

    override suspend fun execute(
        surface: Surface,
        screenSize: Size,
        scope: CoroutineScope
    ) {
        ZLBridge.setupBridgeWindow(surface)

        MCOptions.setup(activity, version)

        MCOptions.apply {
            set("fullscreen", "false")
            set("touchscreen", "false")

//            //关闭文本转语音功能
//            set("options.narrator", "0")
//            set("narrator", "0")

            if (version.getVersionInfo()!!.minecraftVersion.isLowerVer("1.13")) {
                //fix: 牢版本按键事件
                //shift + w -> 87 错误的触发了F11，切换全屏
                set("key_key.fullscreen", "0")
                //输入字符@ -> 64 错误的触发了F6，触发“开始/停止直播”
                set("key_key.streamStartStop", "0")
                set("key_key.streamPauseUnpause", "0")
            }

            set("overrideWidth", screenSize.width.toString())
            set("overrideHeight", screenSize.height.toString())

            val graphicsApi = version.getGraphicsApi()
            val graphicsOption = "preferredGraphicsBackend"
            when (graphicsApi) {
                GraphicsApi.DEFAULT, GraphicsApi.DEFAULT_OPENGL -> {
                    if (!containsKey(graphicsOption)) {
                        set(graphicsOption, graphicsApi.option)
                    }
                }
                else -> set(graphicsOption, graphicsApi.option)
            }

            loadLanguage(version.getVersionInfo()!!.minecraftVersion)
            save()
        }

        super.execute(surface, screenSize, scope)
    }

    override fun onPause() {
    }

    override fun onResume() {
        ControlManager.refresh()
        eventViewModel.sendEvent(EventViewModel.Event.Game.OnResume)
    }

    override fun onDestroy() {
        Terracotta.setWaiting(false)
    }

    override fun onGraphicOutput() {
        if (!isGameRendering) {
            isGameRendering = true
            showGameInfo = false
            //游戏已经开始渲染，如果日志状态为渲染前显示，则在这里关闭日志
            if (logState == LogState.SHOW_BEFORE_LOADING) {
                logState = LogState.CLOSE
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun shouldIgnoreKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP && (event.flags and KeyEvent.FLAG_CANCELED) != 0) return false

        if (event.isGamepadKeyEvent()) {
            if (ControlSettings.gamepadControl.flow.value && gamepadViewModel.checkModePrompt()) {
                //模式选择询问完成前，吞掉所有手柄按键输入
                return false
            }
            if (ControlSettings.gamepadControl.flow.value && ControlSettings.gamepadInputMode.flow.value == GamepadInputMode.SdlDirect) {
                //SDL 直通模式下，按键原样交给 SDL native
                if (SdlBridge.sdlEnabled) {
                    //让控制布局等注册方感知到手柄使用中
                    gamepadViewModel.notifyActivity()
                    handleGamepadKeyEvent(event)
                    try {
                        SDLActivity.handleKeyEvent(null, event.keyCode, event, null)
                    } catch (_: UnsatisfiedLinkError) {
                        //SDL native 未就绪时忽略
                    }
                }
                return false
            }
            return if (ControlSettings.gamepadControl.flow.value) {
                //开启时，提前发送事件，在UI层处理（或重映射）
                gamepadViewModel.sendKeyEvent(event)
                false
            } else {
                //已禁用手柄控制，避免继续向下被当作键盘事件进行处理
                if (GameUiSettings.showMenuBall.flow.value) {
                    //开启游戏菜单悬浮窗时，完全无响应
                    false
                } else {
                    true
                }
            }
        }
        //已在VMActivity绑定onBackPressedDispatcher，这里不应该继续向下处理
        if (event.keyCode == KeyEvent.KEYCODE_BACK) return true

        if ((event.flags and KeyEvent.FLAG_SOFT_KEYBOARD) == KeyEvent.FLAG_SOFT_KEYBOARD) {
            if (event.keyCode == KeyEvent.KEYCODE_ENTER) {
                LWJGLCharSender.sendEnter()
                return false
            }
            //输入法产生的字符类按键事件不能转发给游戏
            if (event.unicodeChar != 0) return true
        }

        EfficientAndroidLWJGLKeycode.getIndexByKey(event.keyCode).takeIf { it >= 0 }?.let { index ->
            EfficientAndroidLWJGLKeycode.execKey(event, index)
            return false
        }

        return when (event.keyCode) {
            KeyEvent.KEYCODE_UNKNOWN,
            KeyEvent.ACTION_MULTIPLE,
            KeyEvent.ACTION_UP
                 -> false

            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_UP
                 -> true

            else -> (event.flags and KeyEvent.FLAG_FALLBACK) != KeyEvent.FLAG_FALLBACK
        }
    }

    override fun sendMouseRight(isPressed: Boolean) {
        CallbackBridge.sendMouseButton(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT.toInt(), isPressed)
    }

    override fun createGameContentView(parent: ViewGroup): View {
        // The game surface itself is created by VMActivity's TextureView; this view hosts
        // the overlay chrome (info box, log panel).
        return LogPanelView(parent.context).apply {
            currentLogState = logState
            onLogStateChange = { logState = it }
        }
    }
}
